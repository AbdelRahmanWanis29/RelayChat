# REST contract

All paths below are relative to `/api`. JSON is UTF-8. Clients send `Content-Type: application/json` for POST requests. All mutations require the CSRF header. Use the cookie set by the server for subsequent calls, including the WebSocket upgrade.

## Account routes

- `GET /csrf` returns `{"header":"X-CSRF-TOKEN","token":"..."}`. Use the named header on POST. Fetch a new token after sign-in, registration or logout because the HTTP session is replaced or invalidated.
- `POST /auth/register` accepts `{"username":"layla","displayName":"Layla","password":"example-pass-1"}` and returns 201 with `{"id":3,"username":"layla","displayName":"Layla"}`. The response establishes a session.
- `POST /auth/login` accepts the username and password. It returns the same account shape and establishes a session. Invalid credentials return 401.
- `GET /auth/me` returns the signed-in account. `POST /auth/logout` returns 204 and invalidates the session.
- `GET /users` returns other registered users as account objects.

## Conversation routes

- `GET /conversations` returns all conversations the current user belongs to. Each entry has `id`, `kind` (`DIRECT` or `GROUP`), `name` (null for direct), and an array of `members` in account shape.
- `POST /conversations/direct` accepts `{"userId":3}` and returns the same conversation shape. Both directions resolve to the same private thread.
- `GET /conversations/{id}` returns a conversation for a member. `GET /conversations/{id}/messages?after=0` returns `{"messages":[],"cursor":0,"more":false}` when empty. Use the returned cursor to request the next page if `more` is true. Stored records use the same fields as a JSON MESSAGE body.
- `GET /conversations/{id}/presence` returns the IDs of members with at least one open authenticated chat socket. Only members can request presence. The response is marked `no-store`.
- `POST /groups` accepts `{"name":"Study group","memberIds":[2,3]}` and returns 201 with `id`, `name` and `members`. The server adds the creator and removes duplicate IDs. A group has 3–24 distinct members.
- `GET /metrics` is public and contains aggregate counts only. Fields are `activeConnections`, `deliveriesPerSecond`, `bytesPerSecond`, `acceptedMessages` and `totalDeliveries`.

Request validation errors and conflicts use standard HTTP statuses with a problem detail when available. The API returns 400 for invalid input, 401 for missing or invalid credentials, 403 for forbidden access or a failed CSRF check, 404 for a missing selected account and 409 for an existing username.
