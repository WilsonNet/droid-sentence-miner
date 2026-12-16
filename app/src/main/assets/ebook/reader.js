// Droid Sentence Miner ebook reader: lays the whole book out in one document (like ッツ Ebook Reader),
// counts characters, pages or scrolls it, and reports taps on text to the app (`dsm` interface).
'use strict';

const COUNTABLE = /[\p{L}\p{N}]/gu;
const BLOCKS = 'p,li,h1,h2,h3,h4,h5,h6,blockquote,td,th,dd,dt,figcaption,div,section';
const CONTEXT_CHARS = 160;
const QUIET_MS = 400;
const SWIPE_PX = 40;
const EDGE_ZONE = 0.18;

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
  touch: null,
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

async function loadBook(spine) {
  const paths = new Map(spine.map((p, i) => [p, i]));
  for (let i = 0; i < spine.length; i++) {
    const url = new URL('book/' + encodePath(spine[i]), location.origin + '/');
    let text = '';
    try {
      text = await (await fetch(url)).text();
    } catch (e) {
      continue;
    }
    let doc = new DOMParser().parseFromString(text, 'application/xhtml+xml');
    if (doc.querySelector('parsererror') || !doc.body) doc = new DOMParser().parseFromString(text, 'text/html');
    const body = doc.body || doc.documentElement;
    body.querySelectorAll('script,style,link,meta,title').forEach((n) => n.remove());
    rewrite(body, url, i, paths);
    const section = document.createElement('section');
    section.className = 'dsm-chapter';
    section.id = 'dsm-s' + i;
    while (body.firstChild) section.appendChild(document.adoptNode(body.firstChild));
    const hasPicture = !!section.querySelector('img,svg,image');
    if (countIn(section.textContent) === 0) section.classList.add(hasPicture ? 'dsm-picture' : 'dsm-blank');
    R.root.appendChild(section);
  }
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
function step() { return isVertical() ? window.innerHeight : window.innerWidth; }

function pageCount() {
  const extent = isVertical() ? R.root.scrollHeight : R.root.scrollWidth;
  return Math.max(1, Math.ceil((extent - 2) / step()));
}

// Viewport units are 0 in a WebView that was laid out before it had a size: measure instead.
function measureViewport() {
  const s = document.documentElement.style;
  s.setProperty('--vw', window.innerWidth + 'px');
  s.setProperty('--vh', window.innerHeight + 'px');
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
}

function setPage(page, report) {
  R.page = Math.max(0, Math.min(page, pageCount() - 1));
  if (isVertical()) R.root.scrollTop = R.page * step();
  else R.root.scrollLeft = R.page * step();
  if (report) reportPosition();
}

function goTo(chars, report) {
  const loc = locate(Math.max(0, Math.min(chars, R.total)));
  if (!loc) return;
  const rect = rectOf(loc.node, loc.offset);
  if (isPaged()) {
    const along = isVertical() ? rect.top + rect.height / 2 + R.root.scrollTop : rect.left + rect.width / 2 + R.root.scrollLeft;
    setPage(Math.floor(along / step()), false);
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

// Whether a box lies wholly before / after the screen in reading order.
function isBefore(r) {
  if (isPaged()) return isVertical() ? r.bottom <= 0 : r.right <= 0;
  return isVertical() ? r.left >= window.innerWidth : r.bottom <= 0;
}

function isAfter(r) {
  if (isPaged()) return isVertical() ? r.top >= window.innerHeight : r.left >= window.innerWidth;
  return isVertical() ? r.right <= 0 : r.top >= window.innerHeight;
}

// Index of the first text node that is not wholly before the screen (binary search: nodes are in order).
function firstVisibleNode() {
  let lo = 0;
  let hi = R.nodes.length;
  while (lo < hi) {
    const mid = (lo + hi) >> 1;
    const rects = nodeRects(R.nodes[mid]);
    const last = rects.length ? rects[rects.length - 1] : null;
    if (!last || isBefore(last)) lo = mid + 1;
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
  if (!R.ready) return;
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
  setPage(R.page + delta, true);
}

function onTouchStart(e) {
  const t = e.touches[0];
  R.touch = t ? { x: t.clientX, y: t.clientY } : null;
}

function onTouchEnd(e) {
  const start = R.touch;
  const t = e.changedTouches[0];
  R.touch = null;
  if (!start || !t || !isPaged()) return;
  const dx = t.clientX - start.x;
  const dy = t.clientY - start.y;
  if (Math.abs(dx) < SWIPE_PX || Math.abs(dx) < Math.abs(dy) * 1.2) return;
  // Tategaki pages advance leftwards: a swipe to the right turns forward.
  const forward = isVertical() ? dx > 0 : dx < 0;
  turn(forward ? 1 : -1);
}

function onScroll() {
  // Scrolls that goTo makes itself are not reading.
  if (isPaged() || performance.now() < R.quietUntil) return;
  clearHighlight();
  dsm.scrolled();
  clearTimeout(R.scrollTimer);
  R.scrollTimer = setTimeout(reportPosition, 250);
}

// ---- App interface -----------------------------------------------------------------------------

// Called once by the app: loads the book, counts it, opens it at the saved position.
async function dsmInit(cfg) {
  R.root = document.getElementById('book');
  if (cfg.lang) document.documentElement.lang = cfg.lang;
  applyConfig(cfg);
  await loadBook(cfg.spine);
  buildIndex();
  const toc = cfg.toc.map((href) => {
    const el = document.getElementById(href);
    if (!el) return -1;
    const i = nodeIndexFrom(el);
    return i < R.nodes.length ? R.starts[i] : R.total;
  });
  await document.fonts.ready;
  // Lay out only once the WebView has a size (a 0×0 page reads every position as 0).
  while (!window.innerWidth || !window.innerHeight) await new Promise((done) => requestAnimationFrame(done));
  measureViewport();
  R.ready = true;
  R.root.addEventListener('scroll', onScroll, { passive: true });
  document.addEventListener('click', onClick);
  document.addEventListener('touchstart', onTouchStart, { passive: true });
  document.addEventListener('touchend', onTouchEnd, { passive: true });
  window.addEventListener('resize', relayout);
  goTo(cfg.position, false);
  dsm.loaded(R.total, JSON.stringify(toc));
  announce();
}

function dsmApply(cfg) {
  const keep = R.position;
  applyConfig(Object.assign({}, R.cfg, cfg));
  requestAnimationFrame(() => requestAnimationFrame(() => goTo(keep, true)));
}

function dsmGoTo(chars) { clearHighlight(); goTo(chars, true); }
function dsmTurn(delta) { if (isPaged()) turn(delta); else dsmScrollBy(delta); }
function dsmScrollBy(delta) {
  const amount = (isVertical() ? -window.innerWidth : window.innerHeight) * 0.85 * delta;
  if (isVertical()) R.root.scrollLeft += amount; else R.root.scrollTop += amount;
}
function dsmClearHighlight() { clearHighlight(); }
