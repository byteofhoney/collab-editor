'use strict';

// Operational Transformation for the browser. Same rules as
// OperationTransformer.java and docs/protocol.md. No DOM code here, so it can be tested in Node.
// An operation looks like { kind: 'insert', position, text } or { kind: 'delete', position, length }.
(function () {
  const insert = (position, text) => ({ kind: 'insert', position, text });
  const remove = (position, length) => ({ kind: 'delete', position, length });

  // Keeps only the fields that describe the edit (drops type, docId, revision, clientId...).
  const clean = op => op.kind === 'insert' ? insert(op.position, op.text) : remove(op.position, op.length);

  // Adjusts one edit for one edit that was applied before it.
  // appliedFirstOnTie: at the same insert position the applied edit stays on the left.
  function transformOne(op, applied, appliedFirstOnTie) {
    const p = op.position;
    const p2 = applied.position;
    if (op.kind === 'insert' && applied.kind === 'insert') {
      const moveRight = p2 < p || (p2 === p && appliedFirstOnTie);
      return [insert(moveRight ? p + applied.text.length : p, op.text)];
    }
    if (op.kind === 'insert') { // applied is a delete
      return [insert(p2 < p ? p - Math.min(applied.length, p - p2) : p, op.text)];
    }
    if (applied.kind === 'insert') { // op is a delete
      const added = applied.text.length;
      if (p2 <= p) return [remove(p + added, op.length)];
      if (p2 < p + op.length) { // someone typed inside the range: delete the part before it and the part after it
        const before = p2 - p;
        return [remove(p, before), remove(p + added, op.length - before)];
      }
      return [remove(p, op.length)];
    }
    // both are deletes
    const overlap = Math.max(0, Math.min(p + op.length, p2 + applied.length) - Math.max(p, p2));
    const remaining = op.length - overlap;
    if (remaining === 0) return []; // everything was already deleted
    return [remove(p2 < p ? p - Math.min(applied.length, p - p2) : p, remaining)];
  }

  // `later` and `earlier` are lists of edits made at the same moment on the same text.
  // Returns { later, earlier }: each list adjusted to run after the other, so that
  // earlier-then-later and later-then-earlier give the same text.
  function transform(later, earlier) {
    if (!later.length || !earlier.length) return { later, earlier };
    if (later.length === 1 && earlier.length === 1) {
      return {
        later: transformOne(later[0], earlier[0], true),
        earlier: transformOne(earlier[0], later[0], false)
      };
    }
    if (later.length > 1) {
      const first = transform([later[0]], earlier);
      const rest = transform(later.slice(1), first.earlier);
      return { later: first.later.concat(rest.later), earlier: rest.earlier };
    }
    const first = transform(later, [earlier[0]]);
    const rest = transform(first.later, earlier.slice(1));
    return { later: rest.later, earlier: first.earlier.concat(rest.earlier) };
  }

    // The browser side of one document. It never touches the DOM: editor.js asks it
    // what to send and what to apply.
    //   strategy 'ot':  one edit is sent at a time; later edits wait in a buffer until the ack.
    //   strategy 'lww': edits are sent at once and remote edits are applied unchanged.
  class OtClient {
    constructor() { this.reset(0, 'lww'); }

    // Call this when `init` arrives.
    reset(revision, strategy) {
      this.revision = revision;     // latest revision from the server
      this.strategy = strategy;
      this.awaitingAck = false;     // an edit is on its way to the server
      this.inflight = [];           // that edit, adjusted for remote edits that arrived since
      this.buffer = [];             // edits made after it, in order
    }

    // The user made an edit. Returns the edit to send now (with baseRevision), or null to wait.
    local(op) {
      const edit = clean(op);
      if (this.strategy !== 'ot') return Object.assign({ baseRevision: this.revision }, edit);
      if (this.awaitingAck) { this.buffer.push(edit); return null; }
      this.awaitingAck = true;
      this.inflight = [edit];
      return Object.assign({ baseRevision: this.revision }, edit);
    }

    // The server confirmed our edit. Returns the next buffered edit to send, or null.
    ack(revision) {
      this.revision = revision;
      if (this.strategy !== 'ot') return null;
      this.awaitingAck = false;
      this.inflight = [];
      if (!this.buffer.length) return null;
      const next = this.buffer.shift();
      this.awaitingAck = true;
      this.inflight = [next];
      return Object.assign({ baseRevision: revision }, next);
    }

    // Another user's edit arrived (a message of type "op"). Returns the list of edits to apply
    // to the text box, in order. It can be empty or contain two edits.
    remote(op) {
      this.revision = op.revision;
      let ops = [clean(op)];
      if (this.strategy !== 'ot') return ops;
      if (this.awaitingAck) {
        const result = transform(this.inflight, ops);
        this.inflight = result.later;
        ops = result.earlier;
      }
      if (this.buffer.length) {
        const result = transform(this.buffer, ops);
        this.buffer = result.later;
        ops = result.earlier;
      }
      return ops;
    }
  }

  const api = { transform, transformOne, clean, OtClient };

  if (typeof module !== 'undefined') module.exports = api;
  else window.Ot = api;
})();