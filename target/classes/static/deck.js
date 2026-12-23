'use strict';

// The two screens: swipe, drag, arrow keys or buttons. It does not touch the editor or the socket.
(function () {
  const deck = document.getElementById('deck');
  const screens = [...deck.children];
  const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const current = () => Math.round(deck.scrollLeft / deck.clientWidth);
  const go = i => deck.scrollTo({ left: i * deck.clientWidth, behavior: still ? 'auto' : 'smooth' });
  // Keyboard focus stays on the screen you can see.
  const lock = () => screens.forEach((s, i) => { s.inert = i !== current(); });
  let timer;
  deck.addEventListener('scroll', () => { clearTimeout(timer); timer = setTimeout(lock, 120); });
  addEventListener('resize', lock);
  lock();

  document.querySelectorAll('[data-go]').forEach(button => button.addEventListener('click', () => {
    screens[button.dataset.go].inert = false;
    go(Number(button.dataset.go));
  }));
  addEventListener('keydown', e => {
    if (e.target.closest('textarea, input')) return;
    if (e.key === 'ArrowRight') { screens[1].inert = false; go(1); }
    if (e.key === 'ArrowLeft') { screens[0].inert = false; go(0); }
  });

  // Mouse drag on the first screen (touch and trackpads swipe natively)
  const hero = screens[0], art = hero.querySelector('.art img');
  let from = null;
  hero.addEventListener('pointerdown', e => {
    if (e.pointerType === 'mouse' && e.button === 0 && !e.target.closest('button')) from = e.clientX;
  });
  addEventListener('pointermove', e => {
    // 3D tilt that follows the pointer
    art.style.setProperty('--ry', `${(e.clientX / innerWidth - .5) * 10}deg`);
    art.style.setProperty('--rx', `${(.5 - e.clientY / innerHeight) * 8}deg`);
    if (from === null) return;
    deck.classList.add('dragging');
    deck.scrollLeft = Math.max(0, from - e.clientX);
  });
  const release = e => {
    if (from === null) return;
    const next = from - e.clientX > 80 ? 1 : 0;
    from = null;
    screens[next].inert = false;
    go(next);
    setTimeout(() => deck.classList.remove('dragging'), 500);
  };
  addEventListener('pointerup', release);
  addEventListener('pointercancel', release);

  // The first screen shows the real connection status.
  const status = document.getElementById('status'), mirror = hero.querySelector('.mirror');
  const sync = () => {
    const state = status.dataset.state || 'Connecting';
    const on = state === 'Connected';
    mirror.textContent = mirror.dataset.state = state;
    document.getElementById('sync').textContent = on ? '⟳ Real-time sync active' : state;
    document.getElementById('socket').textContent = `⚡ ${state} via WebSocket`;
  };
  new MutationObserver(sync).observe(status, { attributes: true });
  sync();

  const invite = document.getElementById('invite');
  invite.addEventListener('click', async () => {
    try { await navigator.clipboard.writeText(location.href); invite.textContent = 'Link copied'; }
    catch { prompt('Copy this link', location.href); }
    setTimeout(() => { invite.textContent = '+ Invite'; }, 1800);
  });
})();
