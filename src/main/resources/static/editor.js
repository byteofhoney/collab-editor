'use strict';

// Turns one textarea change into protocol operations: delete first, then insert.
// Returns [] when nothing changed.
function diff(before, after) {
  if (before === after) return [];
  let start = 0;
  while (start < before.length && before[start] === after[start]) start++;
  let end = 0;
  while (end < before.length - start && end < after.length - start &&
         before[before.length - 1 - end] === after[after.length - 1 - end]) end++;
  // Never split a surrogate pair (emoji).
  if (start && /[\uD800-\uDBFF]/.test(before[start - 1])) start--;
  if (end && /[\uDC00-\uDFFF]/.test(before[before.length - end])) end--;

  const ops = [];
  const length = before.length - start - end;
  const text = after.slice(start, after.length - end);
  if (length) ops.push({ kind: 'delete', position: start, length });
  if (text) ops.push({ kind: 'insert', position: start, text });
  return ops;
}

const applyOp = (value, op) => op.kind === 'insert'
  ? value.slice(0, op.position) + op.text + value.slice(op.position)
  : value.slice(0, op.position) + value.slice(op.position + op.length);

// Where a cursor ends up after a remote operation.
function moveCursor(cursor, op) {
  if (cursor <= op.position) return cursor;
  if (op.kind === 'insert') return cursor + op.text.length;
  return Math.max(op.position, cursor - op.length); // clamp to the delete start
}

function start() {
  const $ = id => document.getElementById(id);
  const editor = $('editor');
  const docId = new URLSearchParams(location.search).get('doc') || 'main';
  const ot = new Ot.OtClient();
  let ready = false; // true between `init` and a lost or broken connection
  let last = '';

  const setStatus = state => { $('status').textContent = state; $('status').dataset.state = state; };
  // Tells the decorative stage (if it is loaded) that an edit happened.
  const announce = remote => dispatchEvent(new CustomEvent('collab:edit', { detail: { remote } }));
  const flash = el => { el.classList.remove('bump'); void el.offsetWidth; el.classList.add('bump'); };
  const setRevision = value => { $('revision').textContent = value; flash($('revision')); };
  const showCount = () => { $('count').textContent = editor.value.length; };
  const showError = message => { $('error').textContent = message; $('error').hidden = false; };

  $('docId').textContent = docId;
  setStatus('Connecting');
  const scheme = location.protocol === 'https:' ? 'wss' : 'ws';
  const socket = new WebSocket(`${scheme}://${location.host}/ws/editor`);
  const send = message => socket.send(JSON.stringify(message));

  // Field names below must match docs/protocol.md.
  const handlers = {
    init(m) {
      editor.value = m.text;
      last = editor.value;
      ot.reset(m.revision, m.strategy);
      ready = true;
      setRevision(m.revision);
      $('strategy').textContent = m.strategy;
      showCount();
      editor.disabled = false;
    },
    ack(m) {
      if (!ready) return;
      const next = ot.ack(m.revision);
      setRevision(m.revision);
      if (next) send({ type: 'op', docId, ...next });
    },
    op(m) {
      if (!ready) return;
      const ops = ot.remote(m); // can be empty, or two edits
      let from = editor.selectionStart, to = editor.selectionEnd;
      const scroll = editor.scrollTop;
      for (const op of ops) {
        from = moveCursor(from, op);
        to = moveCursor(to, op);
        editor.value = applyOp(editor.value, op);
      }
      editor.setSelectionRange(from, to);
      editor.scrollTop = scroll;
      last = editor.value;
      setRevision(ot.revision);
      showCount();
      if (ops.length) announce(true);
    },
    error(m) {
      const message = m.message || 'The server rejected a request.';
      if (ot.strategy !== 'ot') return showError(message);
      // With OT, an error means this page and the server no longer hold the same text.
      ready = false;
      editor.readOnly = true; // still selectable, so unsent text can be copied
      setStatus('Out of sync');
      showError(`${message}. This page is out of sync with the server. Copy any unsent text, then reload.`);
    }
  };

  socket.onopen = () => { setStatus('Connected'); send({ type: 'join', docId }); };
  socket.onclose = () => {
    ready = false;
    setStatus('Disconnected');
    editor.readOnly = true;
    showError('Connection lost. Copy any unsent text, then reload the page.');
  };
  socket.onmessage = event => {
    try {
      const message = JSON.parse(event.data);
      handlers[message.type]?.(message);
    } catch {
      showError('Received a message the page could not read.');
    }
  };

  editor.addEventListener('input', () => {
    const ops = diff(last, editor.value);
    last = editor.value;
    showCount();
    if (!ready || socket.readyState !== WebSocket.OPEN) return;
    for (const op of ops) {
      const out = ot.local(op);
      if (out) send({ type: 'op', docId, ...out });
    }
    if (ops.length) announce(false);
  });
}

if (typeof document !== 'undefined') start();
if (typeof module !== 'undefined') module.exports = { diff, applyOp, moveCursor };
