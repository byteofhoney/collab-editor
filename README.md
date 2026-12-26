# Collab Editor

A real time collaborative plain text editor built with Java 17, Spring Boot and MongoDB. Several people open the same document in a browser and see each other's edits live. Conflicts are handled by swappable strategies: Last-Write-Wins and Operational Transformation. Built for our Software Design and Architecture course.

![Java](https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F?logo=springboot&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-build-C71A36?logo=apachemaven&logoColor=white)
![MongoDB](https://img.shields.io/badge/MongoDB-storage-47A248?logo=mongodb&logoColor=white)
![WebSocket](https://img.shields.io/badge/WebSocket-live%20updates-010101)
![JavaScript](https://img.shields.io/badge/JavaScript-no%20framework-F7DF1E?logo=javascript&logoColor=black)
![HTML5](https://img.shields.io/badge/HTML5-E34F26?logo=html5&logoColor=white)
![CSS3](https://img.shields.io/badge/CSS3-1572B2?logo=css3&logoColor=white)
![JUnit](https://img.shields.io/badge/tests-JUnit%20%2B%20Mockito-25A162?logo=junit5&logoColor=white)
![Node](https://img.shields.io/badge/tests-Node%20test%20runner-339933?logo=nodedotjs&logoColor=white)

## What it does

You open a page, type in a text box and everyone else with the page open sees your changes within a fraction of a second. Only plain text is supported: no formatting, images or comments. The project is about the architecture behind the editor not the editor's features.

The hard part is two people typing at the same moment. Each edit says "insert this at position 5", but by the time it arrives, the other person's edit may have moved position 5. We built two ways of dealing with that and made them swappable:

- **Last-Write-Wins (`lww`)** applies every edit exactly as it arrives. It is simple and can put text in the wrong place.
- **Operational Transformation (`ot`)** adjusts each edit for the edits that happened before it. It is more work, and all browsers end up with the same text.

## How it fits together

```mermaid
flowchart LR
  A[Browser A] <-->|WebSocket| S[Spring Boot server]
  B[Browser B] <-->|WebSocket| S
  S <--> M[(MongoDB)]
```

Every edit travels as a small JSON message over a WebSocket. The server applies it, saves the document and an edit log in MongoDB and sends the edit to everyone else. The messages are described in [docs/protocol.md](docs/protocol.md).

| Part | Technology |
| --- | --- |
| Server | Java 17, Spring Boot 4.2, Maven |
| Live connection | Spring WebSocket at `/ws/editor` |
| Storage | MongoDB (the documents and a log of every edit) |
| Page | One HTML page with plain JavaScript and CSS, no framework |
| Server tests | JUnit and Mockito |
| Page tests | Node's built-in test runner |

## Run it

You need JDK 17 and a MongoDB server running on `localhost:27017`.

```
.\mvnw.cmd spring-boot:run        # Windows
./mvnw spring-boot:run            # macOS or Linux
```

Open `http://localhost:8080`, click **Enter workspace** and start typing. The default document is `main`. Add `?doc=notes` to the address to open another one.

### Let other devices join (same Wi-Fi)

1. On the server computer, run `ipconfig` and note the **IPv4 Address**, for example `192.168.1.5`.
2. Start MongoDB and the app.
3. If Windows asks about the firewall for Java, allow **Private networks**.
4. On the other devices, open `http://192.168.1.5:8080` (use your own IP address).

### Choose the strategy

In `src/main/resources/application.properties`, set `editor.conflict-strategy` to `lww` or `ot`, then restart the server. The page shows which one is active.

## Last-Write-Wins and Operational Transformation compared

| | Last-Write-Wins (`lww`) | Operational Transformation (`ot`) |
| --- | --- | --- |
| Server | Applies each edit as it arrives and ignores `baseRevision` | Adjusts each edit for the edits made after its `baseRevision` |
| Browser | Sends every edit at once | Sends one edit at a time and holds the rest until the server confirms |
| Edits from others | Applied unchanged | Adjusted for the edits the browser has not had confirmed yet |
| Two people typing at once | Text can land in the wrong place, and browsers can show different text | All browsers end with the same text |
| Code | Small | Larger, and it needs careful testing |

An example: the text is `abc`. A inserts `X` at position 1 while B inserts `Y` at position 2, both without seeing the other's edit.

- With `ot` the server moves B's position from 2 to 3, and the result is `aXbYc`.
- With `lww` B's position stays 2, and the result is `aXYbc`, which is not what B meant.

## Showing the difference

Two people typing by hand on one computer rarely collide, because messages travel too fast. This script makes two clients send their edits at the same moment.

<details>
<summary>Console script</summary>

Open `http://localhost:8080`, press F12, open the Console and paste this:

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

The last line shows the text the server saved.

</details>

Steps for the demo:

1. Start with `lww`, run the script, and read the saved text: `aXYbc`.
2. Switch to `ot`, restart the server, reload the page, run the script again: `aXbYc`.
3. Open two browser windows side by side on the same document and type in both to show the live updates. With `ot`, both windows keep the same text.
4. Stop the server to show the Disconnected state.

## Project layout

```
src/main/java/com/collab/editor/
  config/       WebSocket and strategy setup
  websocket/    message handler, sessions, message classes
  service/      DocumentFacade
  operation/    insert and delete edits, and the factory that builds them
  conflict/     the two strategies and the transform rules
  event/        the "document edited" event and the broadcast listener
  model/        TextDocument, EditLogEntry
  repository/   MongoDB repositories
src/main/resources/static/   the page (index.html, style.css, editor.js, ot.js)
src/test/                    Java tests, and Node tests in src/test/js
docs/                        protocol.md and the diagrams
```

## Design patterns

The server has three layers: communication (WebSocket), service (document logic and conflict resolution) and data (MongoDB). It is also event-driven: every saved edit is published as an event and sent to the other editors.

| Pattern | Where |
| --- | --- |
| Strategy | `ConflictResolutionStrategy`, `LastWriteWinsStrategy`, `OperationalTransformStrategy` |
| Command | `EditOperation`, `InsertOperation`, `DeleteOperation` |
| Factory | `OperationFactory` |
| Observer | `DocumentEditedEvent`, `BroadcastListener` |
| Singleton | `SessionManager` (one shared Spring bean) |
| Repository | `DocumentRepository`, `EditLogRepository` |
| Facade | `DocumentFacade` |

The class, sequence, activity, use case and other diagrams are in [docs/diagrams](docs/diagrams).

## Tests

```
.\mvnw.cmd test
node --test src/test/js/ot.test.js src/test/js/ot-client.test.js src/test/js/editor.test.js
```

The Java tests need MongoDB running, because the repository tests use a separate `collab_editor_test` database. Two of the tests are worth reading: one checks that 20,000 random pairs of simultaneous edits give the same text in both orders and one simulates a server with three browsers and random message delays.

## Limitations

- There is no login. Anyone who can reach the server can edit any document.
- It is meant for a local network, with one server process.
- A remote edit clears the browser's undo history.
- After a lost connection, or an "out of sync" message, copy any unsent text and reload the page.


The first screen and the penguin scene are decoration made with [three.js](https://threejs.org) (MIT licence) and [GSAP](https://gsap.com) (GreenSock standard licence). Local copies are in `src/main/resources/static/vendor`, so no internet is needed. The editor works without them.