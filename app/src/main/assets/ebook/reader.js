// Droid Sentence Miner ebook reader: lays the whole book out in one document (like ッツ Ebook Reader),
// counts characters, pages or scrolls it, and reports taps on text to the app (`dsm` interface).
'use strict';

const COUNTABLE = /[\p{L}\p{N}]/gu;
const BLOCKS = 'p,li,h1,h2,h3,h4,h5,h6,blockquote,td,th,dd,dt,figcaption,div,section';
const CONTEXT_CHARS = 160;
const QUIET_MS = 400;
const EDGE_ZONE = 0.18;
// Page drag: movement before a touch becomes a drag, share of a page or finger speed (px/ms) that
// turns it, pull past the first/last page, and the settle animation.
const SLOP_PX = 8;
const TURN_SHARE = 0.18;
const FLING_SPEED = 0.35;
const EDGE_PULL = 0.28;
const VELOCITY_WINDOW_MS = 90;
const TURN_MS = 240;
const SETTLE_MIN_MS = 140;
const SETTLE_MAX_MS = 330;
// The settle eases out cubically, so it leaves at 3× its average speed: it lasts long enough to
// start at the finger's speed.
const SETTLE_SLOPE = 3;
const NO_CLICK_MS = 350;

const R = {
  root: null,
  nodes: [],
  starts: [],
  index: new Map(),
  total: 0,
  cfg: null,
  page: 0,
  position: 0,
  tap: null,
  drag: null,
  x: 0,
  pages: 0,
  settleToken: 0,
  animating: false,
  noClickUntil: 0,
  scrollNotified: false,
  scrollTimer: 0,
  ready: false,
};

function countIn(text) {
  const m = text.match(COUNTABLE);
  return m ? m.length : 0;
}

function isRuby(node) {
  const el = node.nodeType === Node.ELEMENT_NODE ? node : node.parentElement;
  return !!(el && el.closest('rt,rp'));
}

function encodePath(path) {
  return path.split('/').map(encodeURIComponent).join('/');
}

// ---- Loading ---------------------------------------------------------------------------------

// Fetches every chapter at once and adds them to the page in one go: appending them one by one
// between fetches let a frame lay out the growing book after each (5.8 s for a 300 k-character novel).
async function loadBook(spine) {
  const paths = new Map(spine.map((p, i) => [p, i]));
  const urls = spine.map((p) => new URL('book/' + encodePath(p), location.origin + '/'));
  const texts = await Promise.all(urls.map((url) => fetch(url).then((r) => r.text()).catch(() => null)));
  const book = document.createDocumentFragment();
  for (let i = 0; i < spine.length; i++) {
    const text = texts[i];
    if (text === null) continue;
    let doc = new DOMParser().parseFromString(text, 'application/xhtml+xml');
    if (doc.querySelector('parsererror') || !doc.body) doc = new DOMParser().parseFromString(text, 'text/html');
    const body = doc.body || doc.documentElement;
    body.querySelectorAll('script,style,link,meta,title').forEach((n) => n.remove());
    rewrite(body, urls[i], i, paths);
    const section = document.createElement('section');
    section.className = 'dsm-chapter';
    section.id = 'dsm-s' + i;
    while (body.firstChild) section.appendChild(document.adoptNode(body.firstChild));
    const hasPicture = !!section.querySelector('img,svg,image');
    if (countIn(section.textContent) === 0) section.classList.add(hasPicture ? 'dsm-picture' : 'dsm-blank');
    book.appendChild(section);
  }
  R.root.appendChild(book);
}

// Resolves pictures against their document, prefixes ids per chapter and turns book links into jumps.
function rewrite(body, url, chapter, paths) {
  body.querySelectorAll('[id]').forEach((el) => { el.id = 'dsm-s' + chapter + '-' + el.id; });
  body.querySelectorAll('img[src],source[src]').forEach((el) => { el.setAttribute('src', new URL(el.getAttribute('src'), url).href); });
  body.querySelectorAll('image').forEach((el) => {
    const href = el.getAttributeNS('http://www.w3.org/1999/xlink', 'href') || el.getAttribute('href');
    if (href) el.setAttributeNS('http://www.w3.org/1999/xlink', 'href', new URL(href, url).href);
  });
  body.querySelectorAll('a[href]').forEach((a) => {
    const target = new URL(a.getAttribute('href'), url);
    a.removeAttribute('href');
    if (target.origin !== location.origin) return;
    const path = decodeURIComponent(target.pathname.replace(/^\/book\//, ''));
    const j = paths.get(path);
    if (j === undefined) return;
    const frag = decodeURIComponent(target.hash.slice(1));
    a.dataset.target = frag ? 'dsm-s' + j + '-' + frag : 'dsm-s' + j;
    a.classList.add('dsm-link');
  });
}

function buildIndex() {
  R.nodes = [];
  R.starts = [];
  R.index = new Map();
  let count = 0;
  const walker = document.createTreeWalker(R.root, NodeFilter.SHOW_TEXT, {
    acceptNode: (t) => (isRuby(t) ? NodeFilter.FILTER_REJECT : NodeFilter.FILTER_ACCEPT),
  });
  for (let t = walker.nextNode(); t; t = walker.nextNode()) {
    R.index.set(t, R.nodes.length);
    R.nodes.push(t);
    R.starts.push(count);
    count += countIn(t.data);
  }
  R.total = count;
}

// ---- Character positions -----------------------------------------------------------------------

// The first indexed text node at or after [node] in document order.
function nodeIndexFrom(node) {
  let lo = 0;
  let hi = R.nodes.length;
  while (lo < hi) {
    const mid = (lo + hi) >> 1;
    const t = R.nodes[mid];
    const rel = node.compareDocumentPosition(t);
    if (t === node || rel & Node.DOCUMENT_POSITION_FOLLOWING) hi = mid;
    else lo = mid + 1;
  }
  return lo;
}

function charsAt(node, offset) {
  if (node.nodeType !== Node.TEXT_NODE) {
    const child = node.childNodes[offset] || node;
    const i = nodeIndexFrom(child);
    return i < R.nodes.length ? R.starts[i] : R.total;
  }
  const i = R.index.has(node) ? R.index.get(node) : nodeIndexFrom(node);
  if (i >= R.nodes.length) return R.total;
  return R.starts[i] + (R.nodes[i] === node ? countIn(node.data.slice(0, offset)) : 0);
}

// Text node and offset of the [chars]-th counted character.
function locate(chars) {
  if (!R.nodes.length) return null;
  let lo = 0;
  let hi = R.nodes.length - 1;
  while (lo < hi) {
    const mid = (lo + hi + 1) >> 1;
    if (R.starts[mid] <= chars) lo = mid;
    else hi = mid - 1;
  }
  const node = R.nodes[lo];
  let need = chars - R.starts[lo];
  let offset = 0;
  for (const ch of node.data) {
    const isCounted = countIn(ch) > 0;
    if (isCounted && need === 0) break;
    if (isCounted) need--;
    offset += ch.length;
  }
  return { node, offset: Math.min(offset, node.data.length) };
}

function rectOf(node, offset) {
  const range = document.createRange();
  const end = Math.min(node.data.length, offset + 1);
  range.setStart(node, Math.min(offset, Math.max(0, end - 1)));
  range.setEnd(node, end);
  const rects = range.getClientRects();
  return rects.length ? rects[0] : range.getBoundingClientRect();
}

// ---- Layout & paging -----------------------------------------------------------------------------

function isVertical() { return R.cfg.vertical; }
function isPaged() { return R.cfg.paged; }
function margin() { return R.cfg.margin; }

// Pages lie side by side in one strip that moves under a fixed screen: leftwards for horizontal
// text (columns), rightwards for tategaki (column rows wrapping right to left). [forward] is the
// direction the strip moves to bring the next page in; x is how far it has moved (the negated
// scrollLeft, which tategaki counts from 0 down).
function step() { return window.innerWidth; }
function forward() { return isVertical() ? 1 : -1; }
function restX(page) { return forward() * page * step(); }

function pageCount() {
  if (!R.pages) R.pages = Math.max(1, Math.ceil((R.root.scrollWidth - 2) / step()));
  return R.pages;
}

function invalidatePages() { R.pages = 0; }

// Viewport units are 0 in a WebView that was laid out before it had a size: measure instead.
function measureViewport() {
  const s = document.documentElement.style;
  s.setProperty('--vw', window.innerWidth + 'px');
  s.setProperty('--vh', window.innerHeight + 'px');
  invalidatePages();
}

function applyConfig(cfg) {
  R.cfg = cfg;
  measureViewport();
  const html = document.documentElement;
  html.classList.toggle('vertical', cfg.vertical);
  html.classList.toggle('horizontal', !cfg.vertical);
  html.classList.toggle('paged', cfg.paged);
  html.classList.toggle('scrolled', !cfg.paged);
  html.classList.remove('furi-show', 'furi-faint', 'furi-hide');
  html.classList.add('furi-' + cfg.furigana);
  const s = html.style;
  s.setProperty('--bg', cfg.background);
  s.setProperty('--fg', cfg.foreground);
  s.setProperty('--muted', cfg.muted);
  s.setProperty('--hl', cfg.highlight);
  s.setProperty('--sel', cfg.selection);
  s.setProperty('--fs', cfg.fontSize + 'px');
  s.setProperty('--lh', String(cfg.lineHeight));
  s.setProperty('--m', cfg.margin + 'px');
  s.setProperty('--font', cfg.font);
  R.settleToken++;
  R.animating = false;
  if (cfg.paged) R.root.scrollTop = 0;
  setPull(0);
}

// Moves the strip by its scroll offset. A transform on the book would be cheaper in theory, but a
// layer the size of the whole book stalled the compositor for seconds; scrolling is tiled.
function setX(x) {
  R.x = x;
  R.root.scrollLeft = -x;
}

// A pull past the first or last page moves the whole page (the scroll offset stops at its ends).
function setPull(px) {
  const st = document.body.style;
  st.transform = px ? 'translateX(' + px + 'px)' : '';
}

// Eases the strip to [x] over [ms] (cubic ease-out, one scroll write per frame), then reports.
function settle(x, ms, report) {
  const token = ++R.settleToken;
  const from = R.x;
  const pull = R.pull || 0;
  const t0 = performance.now();
  const done = () => {
    R.animating = false;
    R.pull = 0;
    setPull(0);
    setX(x);
    if (report) reportPosition();
  };
  if (!(ms > 0) || (from === x && !pull)) {
    done();
    return;
  }
  R.animating = true;
  const frame = (now) => {
    if (token !== R.settleToken) return;
    const p = Math.min(1, (now - t0) / ms);
    const k = 1 - Math.pow(1 - p, 3);
    if (p >= 1) {
      done();
      return;
    }
    setX(from + (x - from) * k);
    R.pull = pull * (1 - k);
    setPull(R.pull);
    requestAnimationFrame(frame);
  };
  requestAnimationFrame(frame);
}

function setPage(page, report, ms) {
  R.page = Math.max(0, Math.min(page, pageCount() - 1));
  settle(restX(R.page), ms || 0, report);
}

// Where x lies between the first and last page.
function stripBounds() {
  const a = restX(0);
  const b = restX(pageCount() - 1);
  return [Math.min(a, b), Math.max(a, b)];
}

function goTo(chars, report) {
  const loc = locate(Math.max(0, Math.min(chars, R.total)));
  if (!loc) return;
  const rect = rectOf(loc.node, loc.offset);
  if (isPaged()) {
    // The character's place in the strip, as if it stood still. A relayout moves the scroll
    // offset itself (it is clamped to the new width), so read it rather than trust R.x.
    R.x = -R.root.scrollLeft;
    const x0 = rect.left + rect.width / 2 - R.x;
    const along = isVertical() ? step() - x0 : x0;
    setPage(Math.floor(along / step()), false, 0);
  } else if (isVertical()) {
    R.root.scrollLeft += rect.right - (window.innerWidth - margin());
  } else {
    R.root.scrollTop += rect.top - margin();
  }
  // The saved character stays the anchor: re-reading the first one on screen would move it back to
  // the start of its page on every open, rotation or settings change.
  R.position = chars;
  R.quietUntil = performance.now() + QUIET_MS;
  if (report) announce();
}

function goToElement(el) {
  if (!el) return;
  const i = nodeIndexFrom(el);
  goTo(i < R.nodes.length ? R.starts[i] : R.total, true);
}

// Text-range geometry, not caretRangeFromPoint: inside the scrolled multicol container Chrome's
// caret hit test answers the section element instead of the text under the point.
function nodeRects(node) {
  const range = document.createRange();
  range.selectNodeContents(node);
  return range.getClientRects();
}

// Whether a box lies wholly before / after the screen in reading order. Tategaki reads right to
// left in both layouts; horizontal pages lie left to right, a horizontal scroll top to bottom.
function isBefore(r) {
  if (isVertical()) return r.left >= window.innerWidth;
  return isPaged() ? r.right <= 0 : r.bottom <= 0;
}

function isAfter(r) {
  if (isVertical()) return r.right <= 0;
  return isPaged() ? r.left >= window.innerWidth : r.top >= window.innerHeight;
}

// Index of the first text node that is not wholly before the screen (binary search: nodes are in
// order). Nodes with no box (collapsed whitespace, hidden chapters) take the next drawn node's.
function firstVisibleNode() {
  let lo = 0;
  let hi = R.nodes.length;
  while (lo < hi) {
    const mid = (lo + hi) >> 1;
    let j = mid;
    let rects = nodeRects(R.nodes[j]);
    while (!rects.length && j + 1 < hi) rects = nodeRects(R.nodes[++j]);
    if (!rects.length) hi = mid;
    else if (isBefore(rects[rects.length - 1])) lo = j + 1;
    else hi = mid;
  }
  return lo;
}

// The first character on screen.
function firstVisibleChars() {
  for (let i = firstVisibleNode(); i < R.nodes.length; i++) {
    const node = R.nodes[i];
    const rects = nodeRects(node);
    if (rects.length && isAfter(rects[0])) break;
    for (let o = 0; o < node.data.length; o++) {
      if (/\s/.test(node.data[o])) continue;
      const r = rectOf(node, o);
      if (r.width + r.height > 0 && !isBefore(r)) return charsAt(node, o);
    }
  }
  return R.position;
}

// The reader moved (page turn, scroll): the position becomes the first character on screen.
function reportPosition() {
  R.position = firstVisibleChars();
  announce();
}

function announce() {
  dsm.position(R.position, R.page, isPaged() ? pageCount() : 0);
}

function relayout() {
  // A WebView being detached or resized can pass through 0×0; there is nothing to lay out then.
  if (!window.innerWidth || !window.innerHeight) return;
  measureViewport();
  const keep = R.position;
  requestAnimationFrame(() => requestAnimationFrame(() => goTo(keep, true)));
}

// ---- Taps ----------------------------------------------------------------------------------------

// The text node and offset of the character under (x, y), or null on empty space.
function hitChar(x, y) {
  const slack = 3;
  const inside = (r) => x >= r.left - slack && x <= r.right + slack && y >= r.top - slack && y <= r.bottom + slack;
  for (let i = firstVisibleNode(); i < R.nodes.length; i++) {
    const node = R.nodes[i];
    const rects = nodeRects(node);
    if (rects.length && isAfter(rects[0])) break;
    if (!Array.from(rects).some(inside)) continue;
    for (let o = 0; o < node.data.length; o++) {
      if (inside(rectOf(node, o))) return /\s/.test(node.data[o]) ? null : { node, offset: o };
    }
  }
  return null;
}

// The tapped line of text (between line breaks inside its block), furigana left out, with a map
// from each character back to its text node.
function contextOf(hit) {
  const block = hit.node.parentElement.closest(BLOCKS) || R.root;
  const pieces = [];
  const walker = document.createTreeWalker(block, NodeFilter.SHOW_TEXT | NodeFilter.SHOW_ELEMENT, {
    acceptNode: (n) => {
      if (n.nodeType === Node.ELEMENT_NODE) {
        if (n.matches('rt,rp')) return NodeFilter.FILTER_REJECT;
        return n.tagName === 'BR' || (n !== block && n.matches(BLOCKS)) ? NodeFilter.FILTER_ACCEPT : NodeFilter.FILTER_SKIP;
      }
      return NodeFilter.FILTER_ACCEPT;
    },
  });
  for (let n = walker.nextNode(); n; n = walker.nextNode()) pieces.push(n);
  let at = pieces.indexOf(hit.node);
  let from = at;
  while (from > 0 && pieces[from - 1].nodeType === Node.TEXT_NODE) from--;
  let to = at;
  while (to < pieces.length - 1 && pieces[to + 1].nodeType === Node.TEXT_NODE) to++;
  let text = '';
  const map = [];
  let index = 0;
  for (let i = from; i <= to; i++) {
    const node = pieces[i];
    if (node === hit.node) index = text.length + hit.offset;
    for (let o = 0; o < node.data.length; o++) map.push([node, o]);
    text += node.data;
  }
  const start = Math.max(0, index - CONTEXT_CHARS);
  const end = Math.min(text.length, index + CONTEXT_CHARS);
  return { text: text.slice(start, end).replace(/\n/g, ' '), index: index - start, map: map.slice(start, end) };
}

function onClick(e) {
  if (!R.ready || performance.now() < R.noClickUntil) return;
  const link = e.target.closest && e.target.closest('.dsm-link');
  if (link) {
    e.preventDefault();
    goToElement(document.getElementById(link.dataset.target));
    return;
  }
  const hit = hitChar(e.clientX, e.clientY);
  if (!hit) {
    clearHighlight();
    const edge = e.clientX / window.innerWidth;
    if (isPaged() && edge < EDGE_ZONE) turn(isVertical() ? 1 : -1);
    else if (isPaged() && edge > 1 - EDGE_ZONE) turn(isVertical() ? -1 : 1);
    else dsm.blank();
    return;
  }
  const ruby = hit.node.parentElement.closest('ruby');
  if (ruby && R.cfg.furigana === 'hide') ruby.classList.add('dsm-shown');
  const context = contextOf(hit);
  R.tap = context;
  const r = rectOf(hit.node, hit.offset);
  dsm.tap(context.text, context.index, r.left, r.top, r.width, r.height);
}

// Highlights [start, end) of the last tapped context; returns its rect as JSON for the popup anchor.
function dsmHighlight(start, end) {
  const t = R.tap;
  if (!t || start < 0 || end > t.map.length || start >= end) return null;
  const range = document.createRange();
  range.setStart(t.map[start][0], t.map[start][1]);
  const last = t.map[end - 1];
  range.setEnd(last[0], last[1] + 1);
  if (window.CSS && CSS.highlights) CSS.highlights.set('dsm', new Highlight(range));
  const r = range.getBoundingClientRect();
  return JSON.stringify({ left: r.left, top: r.top, right: r.right, bottom: r.bottom });
}

function clearHighlight() {
  if (window.CSS && CSS.highlights) CSS.highlights.delete('dsm');
}

function turn(delta) {
  clearHighlight();
  dsm.scrolled();
  setPage(R.page + delta, true, TURN_MS);
}

// ---- Page drag ---------------------------------------------------------------------------------

// The strip follows the finger; a pull past the first or last page gives way less.
function dragTo(dx) {
  const x = R.drag.startX + dx;
  const [lo, hi] = stripBounds();
  const inside = Math.max(lo, Math.min(x, hi));
  R.pull = (x - inside) * EDGE_PULL;
  setX(inside);
  setPull(R.pull);
}

// The word under a landing finger is looked up at once: by the time it lifts (a tap), the app has
// most of the dictionary scan done. A press that becomes a drag only cost a scan.
function onPressLookup(e) {
  if (!R.ready || !e.isPrimary || R.animating) return;
  const hit = hitChar(e.clientX, e.clientY);
  if (!hit) return;
  const context = contextOf(hit);
  dsm.press(context.text, context.index);
}

function onPointerDown(e) {
  if (!R.ready || !isPaged() || !e.isPrimary) return;
  const isCaught = R.animating;
  if (isCaught) {
    // A touch on a moving page holds it where it is.
    R.settleToken++;
    R.animating = false;
    R.noClickUntil = performance.now() + NO_CLICK_MS;
  } else {
    R.x = -R.root.scrollLeft;
  }
  const startX = R.x + (R.pull || 0) / EDGE_PULL;
  R.drag = { id: e.pointerId, x0: e.clientX, y0: e.clientY, startX, isActive: false, isCaught, samples: [] };
}

function onPointerMove(e) {
  const d = R.drag;
  if (!d || e.pointerId !== d.id) return;
  const dx = e.clientX - d.x0;
  const dy = e.clientY - d.y0;
  if (!d.isActive) {
    if (Math.abs(dx) < SLOP_PX || Math.abs(dx) < Math.abs(dy)) return;
    d.isActive = true;
    // Start from the finger, not from where the slop was crossed.
    d.x0 = e.clientX - Math.sign(dx) * SLOP_PX * 0.5;
    clearHighlight();
    dsm.scrolled();
  }
  const events = e.getCoalescedEvents ? e.getCoalescedEvents() : [];
  for (const c of events.length ? events : [e]) d.samples.push([c.timeStamp, c.clientX]);
  const cut = e.timeStamp - VELOCITY_WINDOW_MS;
  while (d.samples.length > 2 && d.samples[0][0] < cut) d.samples.shift();
  dragTo(e.clientX - d.x0);
}

// Finger speed along x in px/ms over the last few samples.
function velocity(d) {
  const s = d.samples;
  if (s.length < 2) return 0;
  const first = s[0];
  const last = s[s.length - 1];
  const dt = last[0] - first[0];
  return dt > 0 ? (last[1] - first[1]) / dt : 0;
}

// The page a release lands on: a flick turns whatever the distance, a slow drag past a share of the
// page turns, anything shorter springs back.
function releasePage(d) {
  const at = R.page + (R.x - restX(R.page)) / (forward() * step());
  const speed = velocity(d) * forward();
  let page;
  if (speed > FLING_SPEED) page = Math.floor(at) + 1;
  else if (speed < -FLING_SPEED) page = Math.ceil(at) - 1;
  else if (at - R.page > TURN_SHARE) page = Math.ceil(at - TURN_SHARE);
  else if (R.page - at > TURN_SHARE) page = Math.floor(at + TURN_SHARE);
  else page = R.page;
  return Math.max(0, Math.min(page, pageCount() - 1));
}

function settleMs(d, page) {
  const distance = Math.abs(restX(page) - R.x - (R.pull || 0));
  const speed = Math.abs(velocity(d));
  const byDistance = SETTLE_MIN_MS + (SETTLE_MAX_MS - SETTLE_MIN_MS) * Math.min(1, distance / step());
  const bySpeed = speed > 0 ? (SETTLE_SLOPE * distance) / speed : byDistance;
  return Math.max(SETTLE_MIN_MS, Math.min(byDistance, bySpeed, SETTLE_MAX_MS));
}

function onPointerUp(e) {
  const d = R.drag;
  if (!d || e.pointerId !== d.id) return;
  R.drag = null;
  if (!d.isActive && !d.isCaught) return;
  R.noClickUntil = performance.now() + NO_CLICK_MS;
  const page = releasePage(d);
  const hasMoved = page !== R.page;
  R.page = page;
  settle(restX(page), settleMs(d, page), hasMoved || d.isCaught);
}

// The system took the touch (a pinch, a back gesture): the page goes back where it was.
function onPointerCancel(e) {
  const d = R.drag;
  if (!d || e.pointerId !== d.id) return;
  R.drag = null;
  if (d.isActive || d.isCaught) settle(restX(R.page), SETTLE_MIN_MS, d.isCaught);
}

function onScroll() {
  // Scrolls that goTo makes itself are not reading.
  if (isPaged() || performance.now() < R.quietUntil) return;
  // Once per scroll, not per frame: each call crosses to the app.
  if (!R.scrollNotified) {
    R.scrollNotified = true;
    clearHighlight();
    dsm.scrolled();
  }
  clearTimeout(R.scrollTimer);
  R.scrollTimer = setTimeout(() => {
    R.scrollNotified = false;
    reportPosition();
  }, 250);
}

// ---- App interface -----------------------------------------------------------------------------

// Called once by the app: loads the book, counts it, opens it at the saved position.
async function dsmInit(cfg) {
  R.root = document.getElementById('book');
  if (cfg.lang) document.documentElement.lang = cfg.lang;
  applyConfig(cfg);
  // How long each step of opening took, in ms (read over DevTools: R.timings).
  const lap = (() => { let t = performance.now(); R.timings = {}; return (k) => { const n = performance.now(); R.timings[k] = Math.round(n - t); t = n; }; })();
  await loadBook(cfg.spine);
  lap('load');
  buildIndex();
  lap('index');
  const toc = cfg.toc.map((href) => {
    const el = document.getElementById(href);
    if (!el) return -1;
    const i = nodeIndexFrom(el);
    return i < R.nodes.length ? R.starts[i] : R.total;
  });
  lap('toc');
  await document.fonts.ready;
  lap('fonts');
  // Lay out only once the WebView has a size (a 0×0 page reads every position as 0).
  while (!window.innerWidth || !window.innerHeight) await new Promise((done) => requestAnimationFrame(done));
  measureViewport();
  R.ready = true;
  R.root.addEventListener('scroll', onScroll, { passive: true });
  // Pictures that finish loading can add pages.
  R.root.addEventListener('load', invalidatePages, true);
  document.addEventListener('click', onClick);
  document.addEventListener('pointerdown', onPressLookup, { passive: true });
  document.addEventListener('pointerdown', onPointerDown, { passive: true });
  document.addEventListener('pointermove', onPointerMove, { passive: true });
  document.addEventListener('pointerup', onPointerUp, { passive: true });
  document.addEventListener('pointercancel', onPointerCancel, { passive: true });
  // A long press neither selects text nor opens a menu: holding and then dragging turns the page.
  document.addEventListener('contextmenu', (e) => e.preventDefault());
  document.addEventListener('selectstart', (e) => e.preventDefault());
  window.addEventListener('resize', relayout);
  goTo(cfg.position, false);
  lap('layout');
  dsm.loaded(R.total, JSON.stringify(toc));
  announce();
}

// Lays the book out again at once (reading a box forces the layout) and tells the app: it may be
// covering the page, and a covered WebView gets no animation frames to wait for.
function dsmApply(cfg) {
  const keep = R.position;
  applyConfig(Object.assign({}, R.cfg, cfg));
  goTo(keep, true);
  dsm.relaid();
}

function dsmGoTo(chars) { clearHighlight(); goTo(chars, true); }
function dsmTurn(delta) { if (isPaged()) turn(delta); else dsmScrollBy(delta); }
function dsmScrollBy(delta) {
  const amount = (isVertical() ? -window.innerWidth : window.innerHeight) * 0.85 * delta;
  if (isVertical()) R.root.scrollLeft += amount; else R.root.scrollTop += amount;
}
function dsmClearHighlight() { clearHighlight(); }
