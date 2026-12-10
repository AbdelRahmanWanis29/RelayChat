import argparse
import concurrent.futures
import csv
import pathlib
import statistics
import sys
import time
import uuid

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1] / "support"))
from relay_client import Client, decode, encode

PAYLOAD = ("RelayChat | مرحبًا {network} \\t\n0123456789 " * 8)[:220]
PASSWORD = "benchmark-only-password"


def distribution(values):
    ordered = sorted(values)
    return statistics.mean(ordered), statistics.median(ordered), ordered[(95 * len(ordered) + 99) // 100 - 1]


def experiment(client_list, thread, recipients, mode, batch, samples, pool):
    sender, *others = client_list
    for client in client_list:
        client.open(mode)
    before = sender.http("/metrics")["totalDeliveries"]
    rows = []
    for index in range(-8, samples):
        client_id = str(uuid.uuid4())
        command = {"type": "SEND", "conversationId": thread, "content": PAYLOAD, "clientId": client_id}
        deliveries = [pool.submit(client.message, client_id) for client in others[:recipients]]
        started = time.perf_counter_ns()
        send_size = sender.send(command)
        _, ack_at, _ = sender.message(client_id, "ACK")
        results = [future.result() for future in deliveries]
        assert all(frame["message"]["content"] == PAYLOAD for frame, _, _ in results)
        if index >= 0:
            rows.append({"batch": batch, "protocol": mode, "recipients": recipients, "sample": index + 1,
                         "content_bytes": len(PAYLOAD.encode()), "send_bytes": send_size,
                         "message_bytes": results[0][2], "ack_ms": (ack_at - started) / 1e6,
                         "last_delivery_ms": (max(result[1] for result in results) - started) / 1e6})
    end = time.monotonic() + 4
    expected = (samples + 8) * (recipients + 1)
    while sender.http("/metrics")["totalDeliveries"] - before < expected and time.monotonic() < end:
        time.sleep(.05)
    delta = sender.http("/metrics")["totalDeliveries"] - before
    assert delta == expected, (mode, recipients, delta, expected)
    raw = others[0].last_frame
    loops = 3000
    started = time.perf_counter_ns()
    for _ in range(loops):
        encode(mode, command)
    encode_us = (time.perf_counter_ns() - started) / (1000 * loops)
    started = time.perf_counter_ns()
    for _ in range(loops):
        decode(mode, raw)
    decode_us = (time.perf_counter_ns() - started) / (1000 * loops)
    for row in rows:
        row.update(live_copies_per_send=delta // (samples + 8), client_encode_us=encode_us, client_decode_us=decode_us)
    for client in client_list:
        client.close()
    return rows


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base", default="http://127.0.0.1:8080")
    parser.add_argument("--samples", type=int, default=40)
    parser.add_argument("--runs", type=int, default=2)
    parser.add_argument("--out", type=pathlib.Path, default=pathlib.Path("benchmark-results.csv"))
    args = parser.parse_args()
    if args.samples < 10 or args.runs < 2:
        parser.error("Use at least 10 samples and 2 runs.")
    clients = [Client(args.base) for _ in range(4)]
    prefix = "bench_" + uuid.uuid4().hex[:7] + "_"
    ids = [client.account(prefix + str(index), PASSWORD) for index, client in enumerate(clients)]
    direct = clients[0].http("/conversations/direct", {"userId": ids[1]})["id"]
    group = clients[0].http("/groups", {"name": "Fan-out trial", "memberIds": ids[1:]}, 201)["id"]
    modes = [("json", direct, 1), ("compact", direct, 1), ("json", group, 3)]
    rows = []
    with concurrent.futures.ThreadPoolExecutor(max_workers=3) as pool:
        for run in range(1, args.runs + 1):
            for mode, thread, count in modes if run % 2 else reversed(modes):
                rows.extend(experiment(clients, thread, count, mode, run, args.samples, pool))
    with args.out.open("w", newline="", encoding="utf-8") as file:
        output = csv.DictWriter(file, rows[0].keys())
        output.writeheader()
        output.writerows(rows)
    for mode, _, count in modes:
        bucket = [row for row in rows if row["protocol"] == mode and row["recipients"] == count]
        ack = distribution([row["ack_ms"] for row in bucket])
        delivery = distribution([row["last_delivery_ms"] for row in bucket])
        unique_runs = [next(row for row in bucket if row["batch"] == run) for run in range(1, args.runs + 1)]
        print(f"{mode} -> {count} peer(s), n={len(bucket)}: ACK mean/median/p95 {tuple(round(n, 3) for n in ack)} ms,"
              f" last peer {tuple(round(n, 3) for n in delivery)} ms,"
              f" SEND {statistics.median(row['send_bytes'] for row in bucket):g} B,"
              f" MESSAGE {statistics.median(row['message_bytes'] for row in bucket):g} B,"
              f" encode/decode {statistics.mean(row['client_encode_us'] for row in unique_runs):.2f}/"
              f"{statistics.mean(row['client_decode_us'] for row in unique_runs):.2f} us,"
              f" live copies {bucket[0]['live_copies_per_send']}")


if __name__ == "__main__":
    main()
