# Architecture

## Link, Internet and transport layers

- Phones and laptop join one Wi-Fi network. Each phone opens the laptop's private IPv4 address. On the local broadcast domain, ARP maps the server IPv4 address to a link-layer address.
- Spring Boot binds to 0.0.0.0 and listens on TCP port 8080 by default. Its embedded Tomcat serves the client, REST API and WebSocket upgrade through one listener.
- After the HTTP upgrade each tab has an independent, bidirectional WebSocket over TCP. One application command or event fits in each WebSocket text message. TCP supplies reliable ordered bytes while a connection is open. H2 and replay bridge separate connections.
- The server sends WebSocket control pings every two seconds. After seven seconds without activity, the next check removes the connection. Each socket has one virtual-thread writer and a bounded outbound queue. Slow or closed sockets are removed independently. The browser also uses application-level heartbeats, the browser's online event and a capped retry delay.

## Application layer and data

- JSON and compact-text are negotiated with WebSocket subprotocols. A single handler decodes each frame to a command and encodes outbound events separately for each client.
- The session cookie identifies the user. Spring Security enforces protected routes and CSRF on mutations. WebSocket upgrades check origin and require the authenticated session. A registered user gets a BCrypt password hash. Default session data is process-local.
- User, Conversation, ConversationMember and Message are Spring Data JPA entities. File-backed H2 holds accounts, memberships and one durable row per message. Direct conversations use a canonical user-pair key. Group membership is fixed at creation.
- A SEND derives the sender from the session, checks membership and locks the conversation row. The conversation sequence and message row commit in the same transaction. A retry with that sender, thread and client UUID returns the original row. Reusing the UUID for different text in that thread is rejected.
- After commit, live fan-out targets authenticated sockets attached to member accounts. One stored group message can reach several sockets. A repeated SEND receives its original ACK and does not fan out a second time. An ACK means the server stored the message.
- A history cursor tracks the highest contiguous sequence. On connect, the browser fetches memberships and requests pages of messages beyond each cursor. It then merges those messages with live events. Either event can arrive first without losing gaps or displaying duplicates. On a new device, replay begins from sequence zero. The browser retains unacknowledged outgoing messages in a per-account local outbox through a reload.
- Metrics are aggregate counters. The dashboard polls once per second, and delivery rate and byte rate average the most recent ten one-second buckets. The byte count is application text payload only. ACK, heartbeat and replay frames are outside the live delivery counters.

## Code map

- Socket setup, writer and heartbeat live in `config/WebSocketConfig.java`, `websocket/ConnectionManager.java` and `websocket/SessionRegistry.java`.
- `service/MessageRoutingService.java` sends committed messages and ACKs. `service/SynchronizationService.java` serves each replay page.
- `service/MessagePersistenceService.java` owns the transactional sequence and idempotency. `service/ConversationService.java` manages memberships and access.
- `service/GroupService.java` validates and creates groups using the same conversation storage and message pipeline as direct chat.
- `protocol/` contains both Java wire codecs. Browser counterparts are in `frontend/src/services/protocols/`. Browser reconnect and replay live in `frontend/src/hooks/`.

## Deployment boundaries

The included app targets a small trusted LAN. It uses one server process and one H2 file. The data model keeps history until the database is removed. Groups admit up to 24 registered accounts, include the creator, and have no membership editing. Access is at account level, so two authenticated devices on one account can both receive the same stored message. Browser offline queues belong to that browser profile.
