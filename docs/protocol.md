# Message Protocol

Browser and server talk over one WebSocket at `ws://<host>/ws/editor`.
Every message is one JSON object in a text frame. Positions count JavaScript string units (UTF-16), which match Java string indexes.

## Messages

### join (browser to server)
Sent once after the connection opens.

```json
{ "type": "join", "docId": "main" }
```

### init (server to browser)
Reply to `join`. The browser replaces its text box content with `text`.
`strategy` is `lww` or `ot`.

```json
{ "type": "init", "docId": "main", "clientId": "c1", "text": "abc", "revision": 0, "strategy": "ot" }
```

`init` is always the first message the browser receives after `join`. No `op` arrives before it.

### op (browser to server)
One edit. `baseRevision` is the latest revision the browser has seen
(from `init`, `ack` or a remote `op`).

```json
{ "type": "op", "docId": "main", "kind": "insert", "position": 1, "text": "X", "baseRevision": 0 }
{ "type": "op", "docId": "main", "kind": "delete", "position": 1, "length": 2, "baseRevision": 0 }
```

### ack (server to sender)
Sent to the browser that sent the edit. `revision` is the revision after the edit.

```json
{ "type": "ack", "revision": 1 }
```
After the server applies an edit, it sends `ack` to the sender before it sends that sender any edit made later. The browser relies on this to know which remote edits came before its own.

### op (server to other browsers)
The edit as applied by the server (already transformed when the strategy is `ot`).

```json
{ "type": "op", "kind": "insert", "position": 1, "text": "X", "revision": 1, "clientId": "c2" }
```

### error (server to browser)
```json
{ "type": "error", "message": "Position out of range" }
```

## Validation
- `docId` is not empty.
- An insert has non-empty `text`. A delete has `length` of at least 1.
- `position` is a whole number from 0 to the current text length.
- Unknown `type` values are ignored by the browser and answered with `error` by the server.

## Strategies
- `lww`: the server applies each edit as it arrives and ignores `baseRevision`. Browsers apply remote edits without transforming them.
- `ot`: the browser sends one edit at a time and buffers the rest until `ack`. The server transforms each edit against the edits applied after its `baseRevision`.

## Transform rules (OT)
`p` is position, `n` is length. The applied edit was processed first by the server.

| Edit being adjusted | Applied edit | Rule |
| --- | --- | --- |
| Insert at p | Insert at p2, text t2 | If p2 <= p, add length of t2 to p |
| Insert at p | Delete at p2, length n2 | If p2 < p, subtract min(n2, p - p2) from p |
| Delete at p, length n | Insert at p2, text t2 | If p2 <= p, add length of t2 to p. If p2 is inside the deleted range, split into two deletes around the inserted text |
| Delete at p, length n | Delete at p2, length n2 | Remove the overlapping characters from n, then if p2 < p subtract min(n2, p - p2) from p |

Same position tie: the edit the server processed first keeps its position, the other moves right.

## Example
Text `abc`, revision 0. A inserts `X` at 1 and B inserts `Y` at 2, both with `baseRevision` 0.
Server applies A first: `aXbc`, revision 1. B's edit moves to position 3: `aXbYc`, revision 2.
With `lww`, B's edit stays at 2 and the text becomes `aXYbc`.