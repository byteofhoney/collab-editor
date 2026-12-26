'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { diff, applyOp, moveCursor } = require('../../main/resources/static/editor.js');

const roundTrip = (before, after) =>
  assert.equal(diff(before, after).reduce(applyOp, before), after);

test('unchanged text sends nothing', () => assert.deepEqual(diff('abc', 'abc'), []));

test('a replaced selection is a delete, then an insert', () => {
  assert.deepEqual(diff('hello world', 'hello there'), [
    { kind: 'delete', position: 6, length: 5 },
    { kind: 'insert', position: 6, text: 'there' }
  ]);
});

test('operations rebuild the new text', () => {
  [['', 'a'], ['abc', ''], ['aaa', 'aaaa'], ['a😀b', 'a😃b'], ['😀', '']].forEach(([a, b]) => roundTrip(a, b));
});

test('a cursor follows remote edits', () => {
  assert.equal(moveCursor(5, { kind: 'insert', position: 0, text: 'ab' }), 7);
  assert.equal(moveCursor(5, { kind: 'delete', position: 2, length: 10 }), 2);
  assert.equal(moveCursor(1, { kind: 'insert', position: 3, text: 'x' }), 1);
});
