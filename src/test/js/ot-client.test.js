'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { transform, OtClient } = require('../../main/resources/static/ot.js');

const ins = (position, text) => ({ kind: 'insert', position, text });
const del = (position, length) => ({ kind: 'delete', position, length });
const apply = (s, o) => o.kind === 'insert'
  ? s.slice(0, o.position) + o.text + s.slice(o.position)
  : s.slice(0, o.position) + s.slice(o.position + o.length);
const applyAll = (s, ops) => ops.reduce(apply, s);

function otClient(revision = 0) {
  const client = new OtClient();
  client.reset(revision, 'ot');
  return client;
}

test('the first edit is sent at once and carries the known revision', () => {
  const client = otClient(4);
  assert.deepEqual(client.local(ins(0, 'a')), { baseRevision: 4, kind: 'insert', position: 0, text: 'a' });
});

test('edits made while waiting for the ack are buffered, then sent in order', () => {
  const client = otClient(0);
  client.local(ins(0, 'a'));
  assert.equal(client.local(ins(1, 'b')), null);
  assert.equal(client.local(ins(2, 'c')), null);
  assert.deepEqual(client.ack(1), { baseRevision: 1, kind: 'insert', position: 1, text: 'b' });
  assert.deepEqual(client.ack(2), { baseRevision: 2, kind: 'insert', position: 2, text: 'c' });
  assert.equal(client.ack(3), null);
});

test('a remote edit is adjusted for the edit still on its way', () => {
  const client = otClient(0);
  client.local(ins(1, 'X'));             // text was "abc", now "aXbc"
  const ops = client.remote({ kind: 'insert', position: 2, text: 'Y', revision: 1 });
  assert.deepEqual(ops, [ins(3, 'Y')]);  // "aXbc" + Y after b -> "aXbYc"
  assert.equal(client.revision, 1);
});

test('lww mode applies remote edits unchanged and never buffers', () => {
  const client = new OtClient();
  client.reset(0, 'lww');
  assert.equal(client.local(ins(0, 'a')).baseRevision, 0);
  assert.notEqual(client.local(ins(1, 'b')), null);
  assert.deepEqual(client.remote({ kind: 'insert', position: 2, text: 'Y', revision: 1 }), [ins(2, 'Y')]);
});


// A fake server and three browsers with random message delays. After every message
// has been delivered, all texts must be identical.
test('simulation: clients and server end with the same text', () => {
  let seed = 7;
  const random = n => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed % n; };
  const randomOp = text => {
    if (!text.length || random(3)) return ins(random(text.length + 1), String.fromCharCode(65 + random(26)));
    const p = random(text.length);
    return del(p, 1 + random(Math.min(3, text.length - p)));
  };

  for (let round = 0; round < 500; round++) {
    const server = { text: '', log: [] };
    const clients = [0, 1, 2].map(() => {
      const ot = new OtClient();
      ot.reset(0, 'ot');
      return { ot, text: '', inbox: [], outbox: [], edits: 0 };
    });

    // The server handles one message from a browser, like DocumentFacade + OperationalTransformStrategy.
    const serverHandles = (from, m) => {
      const incoming = m.kind === 'insert' ? ins(m.position, m.text) : del(m.position, m.length);
      const applied = server.log.slice(m.baseRevision); // edits after the revision the sender had seen
      for (const op of transform([incoming], applied).later) {
        server.text = apply(server.text, op);
        server.log.push(op);
        for (const other of clients) {
          if (other !== from) other.inbox.push(Object.assign({ type: 'op', revision: server.log.length }, op));
        }
      }
      from.inbox.push({ type: 'ack', revision: server.log.length });
    };
    const clientHandles = (c, m) => {
      if (m.type === 'ack') {
        const next = c.ot.ack(m.revision);
        if (next) c.outbox.push(next);
      } else {
        c.text = applyAll(c.text, c.ot.remote(m));
      }
    };

    for (let step = 0; step < 400; step++) {
      const c = clients[random(clients.length)];
      const choice = random(3);
      if (choice === 0 && c.edits < 8) {            // the user types
        const op = randomOp(c.text);
        c.text = apply(c.text, op);
        c.edits++;
        const out = c.ot.local(op);
        if (out) c.outbox.push(out);
      } else if (choice === 1 && c.inbox.length) {  // a server message reaches the browser
        clientHandles(c, c.inbox.shift());
      } else if (c.outbox.length) {                 // a browser message reaches the server
        serverHandles(c, c.outbox.shift());
      }
    }
    for (let busy = true; busy;) {                  // deliver everything that is left
      busy = false;
      for (const c of clients) {
        if (c.outbox.length) { busy = true; serverHandles(c, c.outbox.shift()); }
        if (c.inbox.length) { busy = true; clientHandles(c, c.inbox.shift()); }
      }
    }
    for (const c of clients) assert.equal(c.text, server.text, 'round ' + round);
  }
});