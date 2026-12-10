# Test and demo plan

## Acceptance checks

- **Four clients.** Open the LAN URL on all four phones and use distinct accounts. On the laptop confirm four active WebSockets. Close and reopen one tab and confirm the count returns to four. Before the assessment, repeat this on the actual laptop, phones and hotspot. Keep phone auto-lock off for the demo.
- **Concurrent exchange.** Send around the four accounts in a circle. While A is idle, B and C send at the same time. Join from another browser profile while traffic is in progress. Verify each intended recipient sees the correct message once. Check a third account's unrelated conversations.
- **Encapsulation.** Send Arabic, emoji, quotes, braces, pipe, backslash, literal `\n`, literal `\t`, a line break and a real tab. Send three messages quickly and confirm three separate bubbles with exact text.
- **Offline replay and isolation.** Put B in airplane mode and confirm the active count falls within about ten seconds. Send B numbered messages while C and D keep chatting. Restore the network without touching B's page. Check B's log for gaps or repeats. Repeat in compact-text mode.
- **Groups.** Create one group of three or four people and send to it. Repeat while one member is offline. Verify its replay, keeping the direct chat and a nonmember account separate.
- **Presence and unread.** Open a direct chat with another account, then close that account's last RelayChat tab and look for Offline in the header. Reopen it and look for Online. Send with Enter while the recipient views a different thread. Check that the conversation list gains an unread count and clears it when the recipient opens the thread. Shift+Enter should insert a line break.
- **Typing, replies and appearance.** Type from a JSON client and watch a compact client’s typing indicator expire after you pause. Reply to a stored message and use the quote to jump to the original after a reload. On a phone, check the badge pulse, opening and closing slide, and the New messages divider. Toggle Dark mode and refresh to verify the preference persists.
- **Account storage.** Register once, try a wrong password, and sign in on a second browser profile. Verify complete history. The automated backend test inspects the BCrypt hash, and the acceptance runner checks replay after killing and restarting the process.
- **Metrics and repo.** Keep the metrics screen open, send a burst and confirm active count and traffic values update. Check from a fresh checkout that the README run steps work and the three-page report is accessible.

## Five-minute demo

- **0:00–0:30** — Abdelrahman opens server metrics and shows four phones connected.
- **0:30–1:15** — Each phone sends around the circle. Layla demonstrates private logs and sends a multiline message containing special characters.
- **1:15–2:00** — Turn off one phone's Wi-Fi with airplane mode. Send three numbered direct messages. Restore Wi-Fi and watch them appear automatically.
- **2:00–2:45** — Jana creates a group, sends a message and repeats with one member briefly offline. Compare the received group log to the direct log.
- **2:45–3:30** — Switch to compact text from the sidebar. Keep another phone in JSON. Send both directions and do a short reconnect.
- **3:30–4:15** — Omar demonstrates a wrong-password rejection and existing history on a second browser session. Show the laptop metrics respond to a burst.
- **4:15–5:00** — State the benchmark setup and results. Explain payload overhead, one versus three recipients, and what an ACK means.

## Oral defense rehearsal

- **Abdelrahman** traces upgrade, session registry, heartbeat and commit-to-ACK. Explain which metric counts the sender's echo.
- **Omar** opens the entities, access check and sequence/UUID transaction. Explain how a duplicate UUID and a server restart behave.
- **Layla** walks through the socket lifecycle, outbox, contiguous cursor and separate visual logs. Explain why the app uses `crypto.getRandomValues` for HTTP LAN support.
- **Jana** decodes one JSON and one compact frame, traces a group's authorized fan-out, and explains the benchmark variables and limitations. Everyone practices explaining the complete LAN-to-display flow.
