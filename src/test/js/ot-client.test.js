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