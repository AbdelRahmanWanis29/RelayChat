import base64
import http.cookiejar
import json
import time
import urllib.error
import urllib.request

import websocket


def pack(value):
    return base64.urlsafe_b64encode(value.encode()).decode().rstrip("=")


def unpack(value):
    return base64.urlsafe_b64decode(value + "=" * (-len(value) % 4)).decode()


def encode(mode, command):
    if mode == "json":
        return json.dumps(command, ensure_ascii=False, separators=(",", ":"))
    if command["type"] == "SEND":
        frame = f"S|{command['clientId']}|{command['conversationId']}|{pack(command['content'])}"
        return frame + (f"|{command['replyTo']}" if "replyTo" in command else "")
    if command["type"] == "TYPING":
        return f"T|{command['conversationId']}|{int(command['active'])}"
    if command["type"] == "SYNC":
        return f"Y|{command['conversationId']}|{command['after']}"
    return "P"


def decode(mode, frame):
    if mode == "json":
        return json.loads(frame)
    code, *fields = frame.split("|")
    if code in ("M", "A"):
        id_, thread, sender, client, sequence, at, content, *reply = fields
        message = {
            "id": int(id_), "conversationId": int(thread), "senderId": int(sender),
            "clientId": client, "sequence": int(sequence), "sentAt": int(at), "content": unpack(content)
        }
        if reply:
            message["replyTo"] = int(reply[0])
        return {"type": "MESSAGE" if code == "M" else "ACK", "message": message}
    if code == "T":
        thread, user, active = fields
        return {"type": "TYPING", "conversationId": int(thread), "userId": int(user), "active": active == "1"}
    if code == "Z":
        thread, cursor, more = fields
        return {"type": "SYNCED", "conversationId": int(thread), "cursor": int(cursor), "more": more == "1"}
    if code == "C":
        return {"type": "CONVERSATION", "conversationId": int(fields[0])}
    if code == "E":
        error, client, detail = fields
        return {"type": "ERROR", "code": error, "clientId": client or None, "detail": unpack(detail)}
    if code == "O":
        return {"type": "PONG"}
    raise ValueError(f"Unknown server frame: {frame!r}")


class Client:
    def __init__(self, base):
        self.base = base.rstrip("/")
        self.cookies = http.cookiejar.CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.cookies))
        self.socket = None
        self.mode = "json"
        self.user = None
        self.events = []

    def http(self, path, body=None, expected=200, csrf=True):
        headers = {"Accept": "application/json"}
        method = "GET"
        if body is not None:
            method = "POST"
            headers["Content-Type"] = "application/json"
            if csrf:
                token = self.http("/csrf")
                headers[token["header"]] = token["token"]
        request = urllib.request.Request(self.base + "/api" + path, headers=headers, method=method,
                                         data=json.dumps(body).encode() if body is not None else None)
        try:
            response = self.opener.open(request, timeout=10)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            raw = response.read()
            assert response.status == expected, (path, response.status, expected, raw)
            return json.loads(raw) if raw else None

    def account(self, username, password, register=True):
        self.user = self.http("/auth/register" if register else "/auth/login", {
            "username": username, "password": password, "displayName": username.title()
        }, 201 if register else 200)
        return self.user["id"]

    def open(self, mode="json", protocol=None, origin=None):
        self.mode = mode
        self.events.clear()
        cookie = "; ".join(f"{entry.name}={entry.value}" for entry in self.cookies)
        self.socket = websocket.create_connection(self.base.replace("http", "ws", 1) + "/ws",
            subprotocols=[protocol or "relay-" + mode], cookie=cookie, origin=origin or self.base,
            timeout=6)
        return self

    def close(self, abruptly=False):
        if self.socket is not None:
            if abruptly:
                self.socket.shutdown()
            else:
                self.socket.close(timeout=.4)
            self.socket = None

    def send(self, command):
        frame = encode(self.mode, command)
        self.socket.send(frame)
        return len(frame.encode())

    def receive(self):
        raw = self.socket.recv()
        arrival = time.perf_counter_ns()
        self.last_frame = raw
        frame = decode(self.mode, raw)
        self.events.append(frame)
        return frame, arrival, len(raw.encode())

    def wait(self, predicate):
        while True:
            frame, arrival, size = self.receive()
            if predicate(frame):
                return frame, arrival, size

    def message(self, client_id, kind="MESSAGE"):
        return self.wait(lambda frame: frame["type"] == kind and frame["message"]["clientId"] == client_id)

    def sync(self, conversation_id, after=0):
        messages = []
        while True:
            self.send({"type": "SYNC", "conversationId": conversation_id, "after": after})
            while True:
                frame, _, _ = self.receive()
                if frame["type"] == "SYNCED" and frame["conversationId"] == conversation_id:
                    break
                if frame["type"] == "MESSAGE" and frame["message"]["conversationId"] == conversation_id:
                    messages.append(frame["message"])
            if not frame["more"]:
                return messages
            after = frame["cursor"]
