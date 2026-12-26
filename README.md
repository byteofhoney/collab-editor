# Collab Editor

A real time collaborative plain text editor built with Java 17, Spring Boot and MongoDB.
Several people open the same document in a browser and see each other's edits live.
Conflicts are handled by swappable strategies: Last-Write-Wins and Operational Transformation.

## Run it

You need JDK 17 and a local MongoDB server.

```
.\mvnw.cmd spring-boot:run        # Windows
./mvnw spring-boot:run            # macOS or Linux
```

Open `http://localhost:8080`. The default document is `main`; use `?doc=notes` for another one.

## Choose a strategy

In `src/main/resources/application.properties`, set `editor.conflict-strategy` to `lww` or `ot`, then restart.

## Comparison

| | Last-Write-Wins (`lww`) | Operational Transformation (`ot`) |
| --- | --- | --- |
| Server | Applies each edit as it arrives, ignores `baseRevision` | Transforms each edit against the edits made after its `baseRevision` |
| Browser | Sends every edit at once | One edit in flight, the rest buffered until `ack` |
| Remote edits | Applied unchanged | Transformed against local pending edits |
| Simultaneous typing | Edits can land in the wrong place and copies can differ | All copies end with the same text |
| Complexity | Small | Higher |

Example: the text is `abc`. A inserts `X` at 1 while B inserts `Y` at 2.
With `ot` the result is `aXbYc`. With `lww` the server stores `aXYbc`, and the two browsers may show different text.

## Demo steps

1. Start the app with `lww`. Open two browser windows side by side.
2. Type in one window and show the text and revision updating in the other.
3. Type quickly in both at different places. Reload both to compare with what the server saved.
4. Switch to `ot`, restart, and repeat. Both windows should match.
5. Stop the server to show the Disconnected state.

On one computer messages travel very fast, so conflicts are hard to trigger by hand.
The tests reproduce them reliably.

## Tests

```
.\mvnw.cmd test
node --test src/test/js/ot.test.js src/test/js/ot-client.test.js src/test/js/editor.test.js
```
## Join from other devices (same Wi-Fi)

1. On the server computer, run `ipconfig` and note the **IPv4 Address**, for example `192.168.1.5`.
2. Start MongoDB and the app.
3. If Windows asks about the firewall for Java, allow **Private networks**.
4. On the other devices, open `http://192.168.1.5:8080` (use your own address).

## Reliable conflict demo

Two people typing by hand rarely collide on one computer, so this script makes two clients edit at the same moment.
Open `http://localhost:8080`, press F12, open the Console and paste it:

```javascript
const doc = "demo" + Date.now();
const url = "ws://localhost:8080/ws/editor";
const a = new WebSocket(url), b = new WebSocket(url);
a.onmessage = e => console.log("A got", e.data);
b.onmessage = e => console.log("B got", e.data);
const send = (ws, m) => ws.send(JSON.stringify(m));
setTimeout(() => { send(a, {type:"join", docId:doc}); send(b, {type:"join", docId:doc}); }, 500);
setTimeout(() => send(a, {type:"op", docId:doc, kind:"insert", position:0, text:"abc", baseRevision:0}), 1000);
setTimeout(() => {
  send(a, {type:"op", docId:doc, kind:"insert", position:1, text:"X", baseRevision:1});
  send(b, {type:"op", docId:doc, kind:"insert", position:2, text:"Y", baseRevision:1});
}, 1500);
setTimeout(() => { const c = new WebSocket(url); c.onmessage = e => console.log("C sees", e.data); c.onopen = () => send(c, {type:"join", docId:doc}); }, 2500);
```

The last line shows the saved text: `aXYbc` with `lww`, `aXbYc` with `ot`.

## Architecture

Three layers: communication (`EditorWebSocketHandler`, `SessionManager`), service (`DocumentFacade`, strategies, operations) and data (MongoDB repositories).
It is event-driven: every saved edit is published as an event and broadcast to the other editors.

| Pattern | Where |
| --- | --- |
| Strategy | `ConflictResolutionStrategy`, `LastWriteWinsStrategy`, `OperationalTransformStrategy` |
| Command | `EditOperation`, `InsertOperation`, `DeleteOperation` |
| Factory | `OperationFactory` |
| Observer | `DocumentEditedEvent`, `BroadcastListener` |
| Singleton | `SessionManager` (one Spring bean) |
| Repository | `DocumentRepository`, `EditLogRepository` |
| Facade | `DocumentFacade` |

Diagrams are in `docs/diagrams/`. The message format is in `docs/protocol.md`.


## Notes

- A remote edit clears the browser's undo history (known limitation).
- After a lost connection or an out of sync error, copy any unsent text and reload.
- `vendor/` holds local copies of three.js 0.149.0 and GSAP 3 for the decorative scene, so no internet is needed.
