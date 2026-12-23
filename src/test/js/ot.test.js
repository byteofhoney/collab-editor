'use strict';
const test = require('node:test');
const assert = require('node:assert/strict');
const { transform } = require('../../main/resources/static/ot.js');

const ins = (position, text) => ({ kind: 'insert', position, text });
const del = (position, length) => ({ kind: 'delete', position, length });
const apply = (s, o) => o.kind === 'insert'
  ? s.slice(0, o.position) + o.text + s.slice(o.position)
  : s.slice(0, o.position) + s.slice(o.position + o.length);
const applyAll = (s, ops) => ops.reduce(apply, s);
// "earlier" was applied first by the server. Returns the later edit adjusted for it.
const later = (op, earlier) => transform([op], [earlier]).later;

test('insert moves right when an earlier insert is before it', () => {
  assert.deepEqual(later(ins(2, 'Y'), ins(1, 'X')), [ins(3, 'Y')]);
});
test('insert stays when the earlier insert is after it', () => {
  assert.deepEqual(later(ins(1, 'Y'), ins(2, 'X')), [ins(1, 'Y')]);
});
test('earlier insert stays on the left at the same position', () => {
  assert.deepEqual(later(ins(1, 'Y'), ins(1, 'X')), [ins(2, 'Y')]);
});
test('insert moves left after an earlier delete before it', () => {
  assert.deepEqual(later(ins(4, 'Y'), del(1, 2)), [ins(2, 'Y')]);
});
test('insert inside a deleted range goes to the start of the delete', () => {
  assert.deepEqual(later(ins(2, 'Y'), del(1, 3)), [ins(1, 'Y')]);
});
test('delete moves right after an earlier insert before it', () => {
  assert.deepEqual(later(del(3, 2), ins(1, 'XY')), [del(5, 2)]);
});
test('delete stays when the earlier insert is after it', () => {
  assert.deepEqual(later(del(1, 2), ins(5, 'X')), [del(1, 2)]);
});
test('delete is split around an earlier insert inside its range', () => {
  assert.deepEqual(later(del(1, 4), ins(3, 'XY')), [del(1, 2), del(3, 2)]);
});
test('delete after an earlier delete moves left', () => {
  assert.deepEqual(later(del(5, 1), del(1, 2)), [del(3, 1)]);
});
test('partly overlapping deletes remove only what is left', () => {
  assert.deepEqual(later(del(3, 2), del(1, 3)), [del(1, 1)]);
});
test('a delete that was already deleted becomes empty', () => {
  assert.deepEqual(later(del(1, 1), del(0, 3)), []);
});
test('abc example: X at 1 and Y at 2 give aXbYc', () => {
  const a = ins(1, 'X');
  const b = ins(2, 'Y');
  assert.equal(applyAll(apply('abc', a), later(b, a)), 'aXbYc');
});

// Same check as ConvergenceTest.java: both orders must give the same text.
test('random simultaneous edits converge', () => {
  let seed = 42;
  const random = n => { seed = (seed * 1103515245 + 12345) & 0x7fffffff; return seed % n; };
  const randomOp = s => {
    if (!s.length || random(2)) {
      let text = '';
      for (let i = 0, n = 1 + random(3); i < n; i++) text += String.fromCharCode(65 + random(6));
      return ins(random(s.length + 1), text);
    }
    const p = random(s.length);
    return del(p, 1 + random(s.length - p));
  };
  const randomSequence = (s, max) => {
    const ops = [];
    for (let i = 0, n = 1 + random(max); i < n; i++) { const o = randomOp(s); ops.push(o); s = apply(s, o); }
    return ops;
  };
  for (let i = 0; i < 20000; i++) {
    let base = '';
    for (let j = 0, n = random(8); j < n; j++) base += String.fromCharCode(97 + random(6));
    const l = randomSequence(base, i % 2 ? 1 : 3);
    const e = randomSequence(base, i % 3 ? 1 : 3);
    const result = transform(l, e);
    assert.equal(applyAll(applyAll(base, e), result.later), applyAll(applyAll(base, l), result.earlier),
      JSON.stringify({ base, l, e }));
  }
});