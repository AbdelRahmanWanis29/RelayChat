# WebSocket protocols

## Connection and framing

Connect to `/ws` with the signed-in session cookie. Offer either `relay-json` or `relay-compact` in `Sec-WebSocket-Protocol`. The selected subprotocol remains fixed for the life of the socket. The server rejects unauthorized upgrades, cross-origin browser requests and upgrades without a supported protocol.

A complete WebSocket **text message** contains one command or event. UTF-8 is the wire encoding. There is no line splitting. Commands are limited to 32 KiB at the WebSocket layer. `content` is limited to 4,000 UTF-16 code units and must contain at least one non-whitespace character. The server preserves the submitted string exactly. IDs and cursors are integers within the JavaScript safe range. User and conversation IDs start at 1. A cursor can be 0. The browser generates a UUID for each new SEND. The server derives the sender from the session.

## JSON

A frame is a JSON object with a case-sensitive `type`. Client commands require precisely the documented fields. The server rejects duplicate keys and trailing JSON values.

```json
{"type":"SEND","clientId":"70248d4e-7e80-4ced-9dbe-b89600d288fc","conversationId":12,"content":"Hello"}
{"type":"SYNC","conversationId":12,"after":0}
{"type":"TYPING","conversationId":12,"active":true}
{"type":"PING"}
```

`MESSAGE` and `ACK` both carry a `message` object. `id` is the server row ID. `conversationId` identifies the direct thread or group. `senderId` is the account. `clientId` correlates retries. `sequence` is the order inside that conversation. `sentAt` is server epoch time in milliseconds. `content` is the original text. A reply adds `replyTo`, the original message's sequence in the same conversation, to both SEND and the corresponding `message` objects.

```json
{"type":"MESSAGE","message":{"id":17,"conversationId":12,"senderId":2,"clientId":"70248d4e-7e80-4ced-9dbe-b89600d288fc","sequence":1,"sentAt":1796835600000,"content":"Hello"}}
{"type":"SYNCED","conversationId":12,"cursor":1,"more":false}
{"type":"CONVERSATION","conversationId":12}
{"type":"TYPING","conversationId":12,"userId":2,"active":true}
{"type":"PONG"}
{"type":"ERROR","code":"BAD_FRAME","clientId":null,"detail":"Malformed JSON."}
```

## Compact text

A case-sensitive opcode and position-dependent fields are delimited by literal `|` characters. Decimal fields omit signs and leading zeros, except zero itself. `b64text` and `b64detail` are original UTF-8 strings encoded as canonical Base64URL with no padding. The encoded fields can contain letters, digits, underscore and hyphen. There is no quoting or delimiter escaping. `more` is `0` or `1`.

- Client SEND is `S|clientId|conversationId|b64text`.
- For a reply, append `|replyTo` to SEND, MESSAGE and ACK.
- Client SYNC is `Y|conversationId|after`. Client PING is exactly `P`.
- Client TYPING is `T|conversationId|active`. Server TYPING is `T|conversationId|userId|active`. The active flag is `0` or `1`.
- Server MESSAGE is `M|id|conversationId|senderId|clientId|sequence|sentAt|b64text`.
- Server ACK is the same field layout with `A`.
- Server SYNCED is `Z|conversationId|cursor|more`.
- Server CONVERSATION is `C|conversationId`. Server PONG is exactly `O`.
- Server ERROR is `E|code|clientId|b64detail`. A missing client ID is an empty middle field.

```text
S|70248d4e-7e80-4ced-9dbe-b89600d288fc|12|SGVsbG8
M|17|12|2|70248d4e-7e80-4ced-9dbe-b89600d288fc|1|1796835600000|SGVsbG8
Z|12|1|0
```

## Behavior common to both

- SEND commits first, then receives ACK. An already accepted UUID with identical text and reply reference returns the same canonical message. A conflicting UUID in that sender/thread pair returns ID_CONFLICT. A reply must reference a stored message in that conversation.
- MESSAGE is sent to every connected member account, including the sender's sockets. Each replay command also emits MESSAGE events in sequence order for that thread, followed by SYNCED. `cursor` is the last sequence in the page, or the input cursor when there are no rows. Each page holds at most 100 messages. Live events may interleave with replay. A client merges by thread and sequence and advances only across contiguous messages.
- CONVERSATION asks the browser to load a newly created thread's metadata. It carries no message or member list. PONG is an application response to PING. Separate WebSocket control pings keep track of peer availability.
- TYPING sends the server-verified sender ID to the other connected members. It contains only an activity flag, and is excluded from storage, replay and delivery metrics. The browser expires a typing signal after 3.5 seconds.
- ERROR codes include BAD_FRAME, BAD_REQUEST, FORBIDDEN, ID_CONFLICT and RETRY. A recoverable parsing error does not close the socket. A permanent rejection does not create a message. RETRY indicates an operation can be retried after reconnect. A SEND rejection can carry its UUID.
- JSON's named fields and string escaping make it self-describing. Compact text needs both sides to know the ordered field layout and does Base64URL conversion. Compact reduces metadata bytes, while Base64URL can expand long or non-ASCII bodies. Both can chat end to end or interoperate on the same server.
