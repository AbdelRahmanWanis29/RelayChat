import argparse
import concurrent.futures
import pathlib
import socket
import subprocess
import sys
import tempfile
import time
import urllib.error
import uuid

from websocket import WebSocketBadStatusException

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1] / "support"))
from relay_client import Client

PASSWORD = "relay-demo-123"
SPECIAL = '  مرحبًا "quotes" {a|b} \\ literal \\n and \\t\nnew line\twith tab 🛜  '


def command(thread, content, client_id=None):
    return {"type": "SEND", "conversationId": thread, "content": content,
            "clientId": client_id or str(uuid.uuid4())}


def wait_until(predicate, seconds=8):
    end = time.monotonic() + seconds
    while time.monotonic() < end:
        try:
            if predicate():
                return
        except (OSError, urllib.error.URLError):
            pass
        time.sleep(.15)
    raise AssertionError("Timed out waiting for expected server state")


def blocked(client, status, **options):
    try:
        client.open(**options)
    except WebSocketBadStatusException as error:
        assert error.status_code == status, error
        return
    raise AssertionError("Unexpected WebSocket upgrade")


def direct(sender, peer):
    return sender.http("/conversations/direct", {"userId": peer.user["id"]})["id"]


def scenario(base, mode, prefix):
    a, b, c, d, e = [Client(base) for _ in range(5)]
    for name, client in zip(("alice", "bob", "casey", "dani", "eli"), (a, b, c, d, e)):
        client.account(prefix + name, PASSWORD)
    anonymous = Client(base)
    anonymous.http("/auth/me", expected=401)
    anonymous.http("/auth/login", {"username": a.user["username"], "password": "wrong-password"}, 401)
    anonymous.http("/auth/register", {"username": a.user["username"], "displayName": "Duplicate", "password": PASSWORD}, 409)
    a.http("/conversations/direct", {"userId": b.user["id"]}, 403, csrf=False)
    blocked(anonymous, 401)
    blocked(a, 400, protocol="unknown-relay")
    blocked(a, 403, origin="http://example.invalid")
    for client in (a, b, c, d):
        client.open(mode)
    wait_until(lambda: anonymous.http("/metrics")["activeConnections"] == 4)
    with concurrent.futures.ThreadPoolExecutor() as pool:
        ids = list(pool.map(lambda pair: direct(*pair), [(a, b), (b, a)]))
    assert len(set(ids)) == 1
    ab = ids[0]
    presence = f"/conversations/{ab}/presence"
    assert set(a.http(presence)) == {a.user["id"], b.user["id"]}
    anonymous.http(presence, expected=401)
    c.http(presence, expected=403)
    pairs = [(a, b, ab), (b, c, direct(b, c)), (c, d, direct(c, d)), (d, a, direct(d, a))]
    for sender, receiver, thread in pairs:
        data = command(thread, SPECIAL)
        sender.send(data)
        assert receiver.message(data["clientId"])[0]["message"]["content"] == SPECIAL
        assert sender.message(data["clientId"], "ACK")[0]["message"]["content"] == SPECIAL
    a_to_b = command(ab, "concurrent-left")
    b_to_a = command(ab, "concurrent-right")
    with concurrent.futures.ThreadPoolExecutor() as pool:
        sends = [pool.submit(sender.send, data) for sender, data in ((a, a_to_b), (b, b_to_a))]
        e.open("compact" if mode == "json" else "json")
        for send in sends:
            send.result()
    assert b.message(a_to_b["clientId"])[0]["message"]["content"] == "concurrent-left"
    assert a.message(b_to_a["clientId"])[0]["message"]["content"] == "concurrent-right"
    wait_until(lambda: anonymous.http("/metrics")["activeConnections"] == 5)
    for sender, receiver, thread in ((b, e, direct(b, e)), (e, b, direct(e, b))):
        mixed = command(thread, SPECIAL)
        sender.send(mixed)
        assert receiver.message(mixed["clientId"])[0]["message"]["content"] == SPECIAL
    print(f"PASS {mode}: accounts, origin and CSRF, five clients, concurrent joins/sends, all directions, mixed protocols and framing")

    online = [command(ab, f"online-{index}") for index in range(12)]
    for item in online:
        a.send(item)
    last_online = b.message(online[-1]["clientId"])[0]["message"]
    a.message(online[-1]["clientId"], "ACK")
    assert [frame["message"]["clientId"] for frame in b.events if frame.get("message", {}).get("content", "").startswith("online-")] == [
        item["clientId"] for item in online]
    a.send(online[-1])
    assert a.message(online[-1]["clientId"], "ACK")[0]["message"]["id"] == last_online["id"]
    a.send({**online[-1], "content": "collision"})
    assert a.wait(lambda frame: frame["type"] == "ERROR")[0]["code"] == "ID_CONFLICT"
    b.close(abruptly=True)
    wait_until(lambda: anonymous.http("/metrics")["activeConnections"] == 4)
    assert b.http("/auth/me")["id"] == b.user["id"]
    assert a.http(presence) == [a.user["id"]]
    cd = pairs[2][2]
    live = command(cd, "other sockets survived")
    c.send(live)
    assert d.message(live["clientId"])[0]["message"]["content"] == live["content"]
    offline = [command(ab, f"offline-{index}") for index in range(105)]
    for start in range(0, len(offline), 18):
        batch = offline[start:start + 18]
        for item in batch:
            a.send(item)
        a.message(batch[-1]["clientId"], "ACK")
    b.open(mode)
    wait_until(lambda: set(a.http(presence)) == {a.user["id"], b.user["id"]})
    replay = b.sync(ab, last_online["sequence"])
    assert [message["content"] for message in replay] == [item["content"] for item in offline]
    assert b.sync(ab, replay[-1]["sequence"]) == []
    assert len(a.http(f"/conversations/{ab}/messages")["messages"]) == 100
    c.http(f"/conversations/{ab}/messages", expected=403)
    c.send(command(ab, "unauthorized direct send"))
    assert c.wait(lambda frame: frame["type"] == "ERROR")[0]["code"] == "FORBIDDEN"
    for malformed in ('{"type":"PING","type":"PING"}', '{"type":"PING"} []', '') if mode == "json" else (
            "S|invalid|1|aA", "Y|01|0", "P|", "S|a8d7a041-bc56-4410-ba1b-e0a566812179|1|_w"):
        a.socket.send(malformed)
        assert a.wait(lambda frame: frame["type"] == "ERROR")[0]["code"] == "BAD_FRAME"
    a.send({"type": "PING"})
    a.wait(lambda frame: frame["type"] == "PONG")
    print(f"PASS {mode}: malformed frames, graceful drop, loss/duplicate checks, 105-message paginated replay and private history")

    a.http("/groups", {"name": "Too small", "memberIds": [b.user["id"]]}, 400)
    group = a.http("/groups", {"name": "Studio", "memberIds": [b.user["id"], c.user["id"]]}, 201)["id"]
    d.http(f"/conversations/{group}", expected=403)
    d.send(command(group, "unauthorized group send"))
    assert d.wait(lambda frame: frame["type"] == "ERROR")[0]["code"] == "FORBIDDEN"
    g_online = command(group, SPECIAL + " group")
    a.send(g_online)
    for member in (b, c):
        assert member.message(g_online["clientId"])[0]["message"]["content"] == g_online["content"]
    d.send({"type": "PING"})
    d.wait(lambda frame: frame["type"] == "PONG")
    assert not any(frame.get("message", {}).get("conversationId") == group for frame in d.events)
    c.close(abruptly=True)
    g_offline = [command(group, f"group missed {index}") for index in range(3)]
    for item in g_offline:
        a.send(item)
        assert b.message(item["clientId"])[0]["message"]["content"] == item["content"]
        a.message(item["clientId"], "ACK")
    c.open(mode)
    assert [message["content"] for message in c.sync(group, 1)] == [item["content"] for item in g_offline]
    assert all(message["conversationId"] == ab for message in a.http(f"/conversations/{ab}/messages")["messages"])
    second = Client(base)
    second.account(a.user["username"], PASSWORD, register=False)
    second.open(mode)
    history = second.sync(ab)
    assert len(history) == 120 and history[-1]["content"] == offline[-1]["content"], len(history)
    assert anonymous.http("/metrics")["totalDeliveries"] > 0
    a.http("/auth/logout", {}, 204)
    wait_until(lambda: anonymous.http("/metrics")["activeConnections"] == 5)
    blocked(a, 401)
    assert set(b.http(presence)) == {a.user["id"], b.user["id"]}
    for client in (a, b, c, d, e, second):
        client.close()
    print(f"PASS {mode}: group replay, cross-device history, account presence, logout revocation and live metrics")
    return second.user["username"], ab, history


def silent_socket(base):
    observer = Client(base)
    observer.account("silent_socket", PASSWORD)
    wait_until(lambda: observer.http("/metrics")["activeConnections"] == 0)
    observer.open("json")
    try:
        wait_until(lambda: observer.http("/metrics")["activeConnections"] == 1)
        wait_until(lambda: observer.http("/metrics")["activeConnections"] == 0, 10)
    finally:
        observer.close(abruptly=True)
    print("PASS heartbeat: a socket without pongs was removed from active metrics within ten seconds")


def replies_and_typing(base):
    a, b, outsider = [Client(base) for _ in range(3)]
    for name, client, mode in (("reply_alex", a, "json"), ("reply_blair", b, "compact"), ("reply_casey", outsider, "json")):
        client.account(name, PASSWORD)
        client.open(mode)
    try:
        thread = direct(a, b)
        for sender, recipient in ((a, b), (b, a)):
            for active in (True, False):
                pulse = {"type": "TYPING", "conversationId": thread, "active": active}
                sender.send(pulse)
                assert recipient.wait(lambda frame: frame["type"] == "TYPING")[0] == {**pulse, "userId": sender.user["id"]}
        outsider.send({"type": "TYPING", "conversationId": thread, "active": True})
        outsider.wait(lambda frame: frame["type"] == "ERROR" and frame["code"] == "FORBIDDEN")
        outsider.send({"type": "PING"})
        outsider.wait(lambda frame: frame["type"] == "PONG")
        assert not any(frame["type"] == "TYPING" for frame in outsider.events)

        original = command(thread, SPECIAL)
        a.send(original)
        first = b.message(original["clientId"])[0]["message"]
        parent = first["sequence"]
        reply = {**command(thread, "Reply through compact"), "replyTo": parent}
        b.send(reply)
        second = a.message(reply["clientId"])[0]["message"]
        assert second["replyTo"] == parent
        assert b.message(reply["clientId"], "ACK")[0]["message"] == second
        chained = {**command(thread, "Reply through JSON"), "replyTo": second["sequence"]}
        a.send(chained)
        third = b.message(chained["clientId"])[0]["message"]
        assert third["replyTo"] == second["sequence"]
        b.send({**reply, "replyTo": second["sequence"]})
        b.wait(lambda frame: frame["type"] == "ERROR" and frame["code"] == "ID_CONFLICT")
        a.send({**command(direct(a, outsider), "Wrong conversation"), "replyTo": parent})
        a.wait(lambda frame: frame["type"] == "ERROR" and frame["code"] == "BAD_REQUEST")
        saved = [first, second, third]
        assert a.http(f"/conversations/{thread}/messages")["messages"] == saved
        assert b.sync(thread) == saved
        print("PASS extras: mixed-protocol typing, private fan-out, linked replies, retry conflicts and replay")
        return b.user["username"], thread, saved
    finally:
        for client in (a, b, outsider):
            client.close()


def start(java, jar, port, folder, log):
    return subprocess.Popen([java, "-jar", str(jar), f"--server.port={port}",
        f"--spring.datasource.url=jdbc:h2:file:{folder}/relay;WRITE_DELAY=0"], stdout=log, stderr=subprocess.STDOUT)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--jar", type=pathlib.Path, default=pathlib.Path("backend/target/relaychat-1.0.0.jar"))
    parser.add_argument("--java", default="java")
    parser.add_argument("--work-dir", type=pathlib.Path)
    args = parser.parse_args()
    with socket.socket() as listener:
        listener.bind(("127.0.0.1", 0))
        port = listener.getsockname()[1]
    base = f"http://127.0.0.1:{port}"
    jar = args.jar.resolve(strict=True)
    with tempfile.TemporaryDirectory(dir=args.work_dir) as folder, open(pathlib.Path(folder) / "server.log", "w+", encoding="utf-8") as log:
        original = start(args.java, jar, port, pathlib.Path(folder).as_posix(), log)
        saved = []
        try:
            wait_until(lambda: Client(base).http("/metrics") is not None, 45)
            for mode, prefix in (("json", "j_"), ("compact", "c_")):
                saved.append(scenario(base, mode, prefix))
            silent_socket(base)
            saved.append(replies_and_typing(base))
        except Exception:
            log.seek(0)
            print(log.read()[-4500:], file=sys.stderr)
            raise
        finally:
            original.kill()
            original.wait()
        restarted = start(args.java, jar, port, pathlib.Path(folder).as_posix(), log)
        try:
            wait_until(lambda: Client(base).http("/metrics") is not None, 45)
            for (username, thread, history), mode in zip(saved, ("json", "compact", "compact")):
                client = Client(base)
                client.account(username, PASSWORD, register=False)
                client.open(mode)
                assert client.sync(thread) == history
                client.close()
            print("PASS both modes: fresh server process reopened H2 and replayed all acknowledged messages")
        finally:
            restarted.kill()
            restarted.wait()


if __name__ == "__main__":
    main()
