# RelayChat

RelayChat is a local-network messenger for CSEN 503. A Java 21 and Spring Boot server hosts the React web app. Phones on the same Wi-Fi use their browsers to exchange direct and group messages. Each browser can select JSON or compact text independently.

## Run from a fresh checkout

Install JDK 21, Maven 3.9+, and Node.js 22.12+ with npm. Run these commands from the repository root.

```sh
npm ci --prefix frontend
npm run build --prefix frontend
mvn -f backend/pom.xml clean package
```

On Windows, `./scripts/build.ps1` runs the build and tests using the tools on PATH. The first build needs internet access to fetch dependencies. The finished JAR serves the client and runs without internet access.

On Windows, run `.\scripts\start.cmd --init` once to set up a new database. For every restart, use `.\scripts\start.cmd`. On macOS or Linux, run `java -jar backend/target/relaychat-1.0.0.jar` from the root of the same checkout each time.

- Open `http://localhost:8080` on the server laptop to check startup.
- Find the laptop's IPv4 address on the shared Wi-Fi using `ipconfig` on Windows or `ipconfig getifaddr en0` on macOS. On Linux use `ip -4 addr`. On each phone, open `http://<laptop-wifi-ip>:8080` and create an account.
- A Wi-Fi network or hotspot must allow clients to reach the laptop. Where prompted, allow Java through the firewall on the private demo network.
- Open `http://localhost:8080/?view=metrics` on the laptop to see live WebSocket counts and delivery rates. This page does not open a chat socket.
- Use **New chat** to choose a registered account, or **New group** to create a group with at least two other people. Open the conversation again from the list whenever needed.
- In a direct chat, the header shows whether the other account has RelayChat open. The conversation list shows an unread count for incoming messages, which clears when you open the chat. Read status is saved in that browser.
- Opening an unread conversation takes you to its **New messages** divider. The badge pulses once when it first appears. The chat slides open and closed and respects the browser’s reduced-motion preference.
- In direct and group chats, a typing indicator appears while another member types and expires after a pause. Use **Reply** beneath a message to quote it. Select the quote to jump to the original.
- Switch between light and dark themes in the sidebar or on the sign-in page. The theme choice is saved in that browser.
- Press **Enter** to send. Use **Shift+Enter** for a new line.
- Use the **Protocol** menu to switch one phone to compact text. Switching reconnects the socket and synchronizes history automatically.
- Keep the phone screens awake and exercise airplane mode on the Wi-Fi that will be used for assessment.

The Windows launcher always uses `data/relaychat.mv.db` in this checkout, even when called from another folder. A regular launch reports a missing database and stops. If you already store your data elsewhere, set `RELAY_DB` to the same H2 JDBC URL on each run. Add `IFEXISTS=TRUE` to a file URL to require that the database already exists. `PORT` changes the listening port. The demo uses HTTP on the shared local network. Message bodies are visible to the server and require a trusted network or a TLS deployment.

## Verify

```sh
npm test --prefix frontend
mvn -f backend/pom.xml test
python -m pip install -r tests/requirements.txt
python tests/integration/acceptance.py
```

The integration script starts and restarts the packaged JAR in a temporary directory. It tests both protocols and file-backed persistence. Run the benchmark against an idle instance with a separate H2 file.

```sh
python tests/performance/benchmark.py --base http://127.0.0.1:8080 --out benchmark-results.csv
```

Use `npm run dev --prefix frontend` for frontend development with the backend running on localhost port 8080. Use the JAR build to test a phone on the LAN.

## Project guide

- [Architecture](docs/architecture.md) covers the IP stack, message path and persistence choices.
- [REST contract](docs/api-contract.md) lists requests, responses and authorization behavior.
- [WebSocket protocols](docs/protocol-specification.md) defines both wire grammars and replay behavior.
- [Test and demo plan](docs/test-plan.md) contains the rubric checklist and five-minute run of show.
- [Technical report (PDF)](docs/final-report.pdf) summarizes the design and measured experiments.
- [Benchmark samples](tests/performance/results.csv) contains the raw observations behind the report.

The project plan assigns WebSockets, routing and metrics to Abdelrahman, accounts and data to Omar, the browser app to Layla, and the protocol codecs, group creation and benchmarks to Jana.
