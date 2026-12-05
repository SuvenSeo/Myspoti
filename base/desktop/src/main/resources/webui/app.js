// Myspoti's window in the phone's Immersive look (ui/immersive): pages built as HTML once per
// load, events by delegation, the player's clock drawn on transforms only.
'use strict';

const $ = (s, root = document) => root.querySelector(s);
const $$ = (s, root = document) => [...root.querySelectorAll(s)];
const esc = (v) => String(v ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
let T = {};
let TPL = {};
const t = (k) => T[k] ?? k;
const LIKED = 'spotify:collection:tracks';

/** A desktop text with its `%s`, `%d`, `%,d`, `%1$s`… filled in. */
function fmt(tpl, ...args) {
  let i = 0;
  return String(tpl ?? '').replace(/%(?:(\d+)\$)?(,)?([sd])/g, (_, n, comma, type) => {
    const v = args[n ? Number(n) - 1 : i++];
    return type === 'd' && comma ? Number(v).toLocaleString(T.language) : String(v);
  });
}
const songCount = (n) => (n === 1 ? fmt(TPL.songCountOne) : fmt(TPL.songCountMany, n));
const lengthText = (min) => (min >= 60 ? fmt(TPL.hours, Math.floor(min / 60), min % 60) : fmt(TPL.minutes, min));
const number = (n) => Number(n).toLocaleString(T.language);
function clock(ms) {
  const s = Math.max(0, Math.floor(ms / 1000));
  return `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;
}

async function api(name, params = {}) {
  try { return await (await fetch(`/api/${name}?${new URLSearchParams(params)}`)).json(); } catch (e) { return { error: String(e.message || e) }; }
}
async function cmd(op, args = {}) {
  try {
    const r = await (await fetch('/api/cmd', { method: 'POST', body: JSON.stringify({ op, ...args }) })).json();
    if (r.error) notice(r.error);
    return r;
  } catch (e) { notice(String(e)); return { error: String(e) }; }
}

// --- Icons, line drawings on a 24 grid -------------------------------------------------------
const G = {
  play: '<path class="f" d="M7 4.5 19.5 12 7 19.5z"/>',
  pause: '<rect class="f" x="6" y="5" width="4" height="14" rx="1"/><rect class="f" x="14" y="5" width="4" height="14" rx="1"/>',
  next: '<path class="f" d="M3.5 5.5 12 12l-8.5 6.5zM12 5.5l8.5 6.5L12 18.5z"/>',
  previous: '<path class="f" d="M20.5 5.5 12 12l8.5 6.5zM12 5.5 3.5 12l8.5 6.5z"/>',
  shuffle: '<path d="M3 7h4.5L16 17h4.5M3 17h4.5L16 7h4.5M18 4.5 20.5 7 18 9.5M18 14.5l2.5 2.5-2.5 2.5"/>',
  repeat: '<path d="M17.5 7H8Q4 7 4 11v1.5M6.5 17H16q4 0 4-4v-1.5M15 4.5 17.5 7 15 9.5M9 14.5 6.5 17 9 19.5"/>',
  repeatOne: '<path d="M17.5 7H8Q4 7 4 11v1.5M6.5 17H16q4 0 4-4v-1.5M15 4.5 17.5 7 15 9.5M9 14.5 6.5 17 9 19.5M11 10.5l1.5-1v5"/>',
  volume: '<path class="f" d="M3 9h4l5-4.5v15L7 15H3z"/><path d="M16.57 8.94a4 4 0 0 1 0 6.12M19.8 5.86a7.5 7.5 0 0 1 0 12.28"/>',
  volumeOff: '<path class="f" d="M3 9h4l5-4.5v15L7 15H3z"/><path d="M15.5 9l6 6M21.5 9l-6 6"/>',
  queue: '<path d="M3 6h13M3 11h13M3 16h7"/><path class="f" d="M14 13l7 3.75-7 3.75z"/>',
  lyrics: '<path d="M4 18.5V7.5a3 3 0 0 1 3-3h10a3 3 0 0 1 3 3v6a3 3 0 0 1-3 3H8z"/><path d="M8.5 9.5h7M8.5 12.5h4.5"/>',
  home: '<path d="M3 11 12 3.5 21 11M5.5 9.5V20h13V9.5M10 20v-5.5h4V20"/>',
  search: '<circle cx="10.5" cy="10.5" r="6.5"/><path d="M15.5 15.5l5 5"/>',
  library: '<path d="M5 4v16M10 4v16M14.5 4.8l5 14.4"/>',
  extensions: '<rect x="3.5" y="3.5" width="7" height="7" rx="1.8"/><rect x="13.5" y="3.5" width="7" height="7" rx="1.8"/><rect x="3.5" y="13.5" width="7" height="7" rx="1.8"/><rect class="f" x="13.5" y="13.5" width="7" height="7" rx="1.8"/>',
  heartFilled: '<path class="f" d="M12 20.5C6 16 2.5 12.5 2.5 8.5 2.5 5.5 4.8 3.5 7.5 3.5c1.9 0 3.5 1.1 4.5 2.7 1-1.6 2.6-2.7 4.5-2.7 2.7 0 5 2 5 5 0 4-3.5 7.5-9.5 12z"/>',
  star: '<path d="M12 3.5l2.6 5.4 5.9.8-4.3 4.1 1 5.8L12 16.8l-5.2 2.8 1-5.8-4.3-4.1 5.9-.8z"/>',
  starFilled: '<path class="f" d="M12 3.5l2.6 5.4 5.9.8-4.3 4.1 1 5.8L12 16.8l-5.2 2.8 1-5.8-4.3-4.1 5.9-.8z"/>',
  back: '<path d="M15 5 8 12l7 7"/>',
  forward: '<path d="M9 5l7 7-7 7"/>',
  sidebar: '<rect x="3.5" y="4.5" width="17" height="15" rx="2.5"/><path d="M9.5 4.5v15"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  close: '<path d="M6 6l12 12M18 6 6 18"/>',
  playing: '<rect class="f" x="4" y="9" width="3.5" height="11" rx="1"/><rect class="f" x="10.25" y="4" width="3.5" height="16" rx="1"/><rect class="f" x="16.5" y="12" width="3.5" height="8" rx="1"/>',
  dots: '<circle class="f" cx="5" cy="12" r="1.8"/><circle class="f" cx="12" cy="12" r="1.8"/><circle class="f" cx="19" cy="12" r="1.8"/>',
  link: '<path d="M10 14a4.5 4.5 0 0 0 6.4 0l3-3a4.5 4.5 0 0 0-6.4-6.4L11.5 6M14 10a4.5 4.5 0 0 0-6.4 0l-3 3a4.5 4.5 0 0 0 6.4 6.4l1.5-1.5"/>',
  album: '<circle cx="12" cy="12" r="8.5"/><circle cx="12" cy="12" r="2"/>',
  folder: '<path d="M3 7a2 2 0 0 1 2-2h5l2 2h7a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/>',
  artist: '<circle cx="12" cy="8" r="4"/><path d="M4.5 20.5c1.2-4 4-6 7.5-6s6.3 2 7.5 6"/>',
  radio: '<circle cx="12" cy="12" r="2"/><path d="M8.5 15.5a5 5 0 0 1 0-7M15.5 8.5a5 5 0 0 1 0 7M5.6 18.4a9 9 0 0 1 0-12.8M18.4 5.6a9 9 0 0 1 0 12.8"/>',
  addList: '<path d="M3 6h13M3 11h13M3 16h7M17 13v8M13 17h8"/>',
  playNext: '<path d="M3 6h11M3 11h11M3 16h6"/><path class="f" d="M13 13l8 4.5-8 4.5z"/>',
  minus: '<path d="M5 12h14"/>',
  computer: '<rect x="3" y="4.5" width="18" height="12" rx="2"/><path d="M8.5 20h7M12 16.5V20"/>',
  speaker: '<rect x="5.5" y="2.5" width="13" height="19" rx="2.5"/><circle cx="12" cy="14" r="3.5"/><circle class="f" cx="12" cy="6.5" r="1.2"/>',
  device: '<rect x="6.5" y="2.5" width="11" height="19" rx="2.5"/><path d="M11 18h2"/>',
};
const icon = (name, cls = '') => `<svg viewBox="0 0 24 24"${cls ? ` class="${cls}"` : ''}>${G[name]}</svg>`;

// --- Covers -----------------------------------------------------------------------------------
const cover = (src, cls = '') => (src ? `<img class="cv ${cls}" src="${esc(src)}" alt="" loading="lazy" decoding="async">` : `<div class="cv ${cls}"></div>`);
const likedCover = (cls = '') => `<div class="cv liked ${cls}">${icon('heartFilled')}</div>`;
const libraryCover = (c) => c.kind === 'folder'
  ? `<div class="cv folder-cover">${icon('folder')}</div>`
  : isLiked(c) && !c.image ? likedCover() : cover(c.image);
const isLiked = (c) => c.kind === 'collection' || c.uri === LIKED;
const artistLinks = (list) => (list || []).map((a) => (a.uri ? `<a data-artist="${esc(a.uri)}" data-title="${esc(a.name)}">${esc(a.name)}</a>` : esc(a.name))).join(', ');

/** The average colour of a cover, a step darker: the heading's background (Immersive's tint). */
function tintFrom(src, el) {
  if (!src || !el) return;
  const im = new Image();
  im.crossOrigin = 'anonymous';
  im.onload = () => {
    try {
      const c = document.createElement('canvas'); c.width = c.height = 24;
      const x = c.getContext('2d', { willReadFrequently: true }); x.drawImage(im, 0, 0, 24, 24);
      const d = x.getImageData(0, 0, 24, 24).data;
      let r = 0, g = 0, b = 0;
      for (let i = 0; i < d.length; i += 4) { r += d[i]; g += d[i + 1]; b += d[i + 2]; }
      const k = 0.7 / (d.length / 4);
      el.style.setProperty('--tint', `rgb(${Math.round(r * k)},${Math.round(g * k)},${Math.round(b * k)})`);
    } catch (e) { /* a cover that cannot be read keeps the plain heading */ }
  };
  im.src = src;
}

// --- Likes: the account's liked songs, as far as the pages have asked --------------------------
/** uri -> liked; read for the songs a page shows (fifty at a time on the server's side). */
const likes = new Map();
const liking = new Set();
async function readLikes(uris) {
  const todo = [...new Set(uris.filter((u) => u && u.startsWith('spotify:track:') && !likes.has(u)))];
  for (let i = 0; i < todo.length; i += 150) {
    const part = todo.slice(i, i + 150);
    const r = await api('saved', { uris: part.join(',') });
    if (!r.uris) continue;
    r.uris.forEach((u, k) => { if (!likes.has(u)) likes.set(u, !!r.saved[k]); });
    showLikes(r.uris);
  }
}
function showLikes(uris) {
  for (const u of uris) {
    const on = likes.get(u) === true;
    $$(`.srow[data-uri="${CSS.escape(u)}"]`).forEach((row) => {
      if (row.classList.contains('starred') === on) return;
      row.classList.toggle('starred', on);
      const b = $('.like', row); if (b) { b.innerHTML = icon(on ? 'starFilled' : 'star'); b.title = on ? t('unlike') : t('like'); }
    });
    if (u === itemUri) showBarLike();
  }
}
async function setLike(uri, on) {
  if (!uri || !uri.startsWith('spotify:track:') || liking.has(uri)) return;
  liking.add(uri);
  const previous = likes.get(uri);
  likes.set(uri, on);
  showLikes([uri]);
  const r = await cmd('like', { uri, on });
  liking.delete(uri);
  if (r.error) {
    if (previous === undefined) likes.delete(uri); else likes.set(uri, previous);
    showLikes([uri]);
  }
}

// --- Navigation -------------------------------------------------------------------------------
const nav = { stack: [], ahead: [] };
const page = $('#page');
let renderToken = 0;
const current = () => nav.stack[nav.stack.length - 1];
const same = (a, b) => a.name === b.name && a.uri === b.uri && a.q === b.q;

function go(route, { root = false, replace = false } = {}) {
  clearTimeout(searchTimer);
  const cur = current();
  if (cur) cur.scroll = page.scrollTop;
  if (!root && !replace && cur && same(cur, route)) return;
  if (root) nav.stack = [];
  if (replace && nav.stack.length) nav.stack.pop();
  nav.stack.push(route);
  nav.ahead = [];
  render();
}
function back() { if (nav.stack.length > 1) { clearTimeout(searchTimer); current().scroll = page.scrollTop; nav.ahead.push(nav.stack.pop()); render(true); } }
function forward() { if (nav.ahead.length) { clearTimeout(searchTimer); current().scroll = page.scrollTop; nav.stack.push(nav.ahead.pop()); render(true); } }

function render(restore = false) {
  const route = current();
  const token = ++renderToken;
  $('#back').disabled = nav.stack.length < 2;
  $('#fwd').disabled = !nav.ahead.length;
  $$('.nav').forEach((b) => b.classList.toggle('on', b.dataset.go === route.name));
  markLibrary();
  $('#q').value = route.name === 'search' ? route.q || '' : '';
  $('#qClear').hidden = !$('#q').value;
  page.innerHTML = '';
  page.scrollTop = 0;
  $('#top').classList.remove('scrolled');
  const live = () => token === renderToken;
  const pages = { home: homePage, search: searchPage, library: libraryPage, folder: folderPage, collection: collectionPage, artist: artistPage, extensions: extensionsPage };
  (pages[route.name] || homePage)(route, live).then(() => {
    if (!live()) return;
    layout();
    if (restore && route.scroll) page.scrollTop = route.scroll;
    markPlaying();
  }, (e) => { if (live()) page.innerHTML = simpleHead(route.title || '') + hint(e.message || t('failed')); });
}

// --- Shared parts of the pages ----------------------------------------------------------------
const hint = (text) => `<div class="hint">${esc(text)}</div>`;
const simpleHead = (title, extra = '') => `<div class="simple-head"><div class="large-title ell">${esc(title)}</div>${extra}</div>`;
const playable = (k) => ['playlist', 'album', 'artist', 'collection'].includes(k);
const playBtn = (c) => (playable(c.kind) ? `<span class="playbtn" data-playcard="${esc(c.uri)}" data-kind="${esc(c.kind)}">${icon('play')}</span>` : '');
const sectionHead = (title, arrows) => `<div class="section"><div class="title ell">${esc(title || '')}</div>${arrows ? `<button class="disc" data-shelf="-1" hidden>${icon('back')}</button><button class="disc" data-shelf="1" hidden>${icon('forward')}</button>` : ''}</div>`;

/** A shelf's card (ImmersiveShelfCard): the cover, a title, a subtitle; the play button under the pointer. */
function card(c) {
  const round = c.kind === 'artist';
  return `<button class="card${round ? ' round' : ''}" data-open="${esc(c.uri)}" data-kind="${esc(c.kind)}" data-title="${esc(c.title)}">
    <div class="img">${libraryCover(c)}${playBtn(c)}</div>
    <div class="t ell">${esc(isLiked(c) ? t('liked') : c.title)}</div>${c.subtitle ? `<div class="s ell">${esc(c.subtitle)}</div>` : ''}</button>`;
}
/** The lead shelf's big card (ImmersiveLargeAlbumCard): the caption over the artwork's scrim. */
function hero(c) {
  return `<button class="hero" data-open="${esc(c.uri)}" data-kind="${esc(c.kind)}" data-title="${esc(c.title)}">${isLiked(c) && !c.image ? likedCover() : cover(c.image)}${playBtn(c)}
    <div class="cap"><div class="t">${esc(isLiked(c) ? t('liked') : c.title)}</div>${c.subtitle ? `<div class="s ell">${esc(c.subtitle)}</div>` : ''}</div></button>`;
}
/** A wide tile of the home page's first shelf: the cover at its left, the title, the play button under the pointer. */
function shortcut(c) {
  return `<button class="shortcut" data-open="${esc(c.uri)}" data-kind="${esc(c.kind)}" data-title="${esc(c.title)}">${isLiked(c) && !c.image ? likedCover() : cover(c.image)}<span class="t">${esc(isLiked(c) ? t('liked') : c.title)}</span>${playBtn(c)}</button>`;
}
const shelf = (title, items) => (items && items.length ? `<section class="shelf" data-count="${items.length}">${sectionHead(title, true)}<div class="shelf-row">${items.map(card).join('')}</div></section>` : '');

/** Sizes the cards so a whole number of them fills the page, and the grids' columns. */
function layout() {
  const width = page.clientWidth;
  const gutter = 28, gap = 14;
  const available = width - gutter * 2;
  const columns = Math.max(2, Math.floor((available + gap) / (176 + gap)));
  const cw = (available - gap * (columns - 1)) / columns;
  page.style.setProperty('--gc', columns);
  page.style.setProperty('--sc', Math.min(4, Math.max(2, Math.floor((available + 12) / 312))));
  for (const s of $$('.shelf', page)) {
    const row = $('.shelf-row', s);
    if (!row) continue;
    const n = Number(s.dataset.count);
    row.style.setProperty('--cw', `${cw}px`);
    const more = n > columns;
    $$('[data-shelf]', s).forEach((b) => { b.hidden = !more; });
    if (more) shelfArrows(s);
  }
  const heroes = Math.max(2, Math.min(5, Math.floor((available + gap) / (320 + gap))));
  $$('.hero-row', page).forEach((r) => {
    r.style.setProperty('--hw', `${(available - gap * (heroes - 1)) / heroes}px`);
    const s = r.closest('.shelf');
    const more = r.children.length > heroes;
    $$('[data-shelf]', s).forEach((b) => { b.hidden = !more; });
    if (more) shelfArrows(s);
  });
}
function shelfArrows(s) {
  const row = $('.shelf-row, .hero-row', s);
  const back = $('[data-shelf="-1"]', s), fwd = $('[data-shelf="1"]', s);
  if (!row || !back) return;
  back.disabled = row.scrollLeft <= 2;
  fwd.disabled = row.scrollLeft + row.clientWidth >= row.scrollWidth - 2;
}
new ResizeObserver(() => layout()).observe(page);
page.addEventListener('scroll', (ev) => {
  if (ev.target === page) {
    const on = page.scrollTop > 20;
    const top = $('#top');
    if (top.classList.contains('scrolled') !== on) top.classList.toggle('scrolled', on);
  }
}, { passive: true });
page.addEventListener('scroll', (ev) => { const s = ev.target.closest && ev.target.closest('.shelf'); if (s) shelfArrows(s); }, { passive: true, capture: true });

/** The sleeve's side: at most 40 % of the page's height and 320 px (Immersive's albumSleeve on a large window). */
const sleeveSize = () => Math.round(Math.max(180, Math.min(page.clientHeight * 0.4, 320)));

/** A list's heading (ContextHeader): the sleeve centred, the name, the owner in the accent, the facts, Play and Shuffle. */
function contextHead({ title, image, liked = false, owner, ownerUri, meta = '', desc, uri }) {
  const sleeve = liked ? likedCover('sleeve') : cover(image, 'sleeve');
  const who = owner ? `<div class="owner ell">${ownerUri && ownerUri.startsWith('spotify:artist:') ? `<a data-artist="${esc(ownerUri)}" data-title="${esc(owner)}">${esc(owner)}</a>` : esc(owner)}</div>` : '';
  return `<div class="head" id="head" style="--sleeve:${sleeveSize()}px${liked ? ';--tint:#5a1f38' : ''}">${sleeve}<div class="name">${esc(title)}</div>${who}
    <div class="meta" id="meta">${meta}</div>${desc ? `<div class="desc">${esc(desc)}</div>` : ''}
    <div class="acts">${actions(uri)}</div></div>`;
}
const actions = (uri) => `<button class="act" data-playall="${esc(uri)}">${icon('play')}${esc(T.playShort || t('play'))}</button><button class="act" data-shuffleall="${esc(uri)}">${icon('shuffle')}${esc(T.shuffleShort || t('shuffle'))}</button>`;

/** A song's row (ImmersiveSongRow): its cover (or number), title over "artist · album", star, queue button, length. */
const songs = new Map();
function srow(tr, i, list, o) {
  songs.set(tr.uri, tr);
  const liked = likes.get(tr.uri) === true;
  const sub = [artistLinks(tr.artists), o.album && tr.album ? `<a data-album="${esc(tr.album.uri)}" data-title="${esc(tr.album.name)}">${esc(tr.album.name)}</a>` : ''].filter(Boolean).join(' · ');
  return `<div class="srow${o.numbered ? ' num' : ''}${tr.playable === false ? ' off' : ''}${liked ? ' starred' : ''}" data-uri="${esc(tr.uri)}" data-uid="${esc(tr.uid || '')}" data-list="${esc(list)}">
    <div class="lead">${o.numbered ? `<span class="n">${i + 1}</span>` : cover(tr.image)}${icon('play', 'pl')}${icon('playing', 'eq')}</div>
    <div class="txt"><div class="tt">${tr.explicit ? '<span class="e">E</span>' : ''}<span class="ell">${esc(tr.name)}</span></div>${sub ? `<div class="st ell">${sub}</div>` : ''}</div>
    ${o.plays && tr.plays != null ? `<span class="pc">${esc(number(tr.plays))}</span>` : ''}
    ${tr.uri.startsWith('spotify:track:') ? `<button class="like" data-like="${esc(tr.uri)}" title="${esc(liked ? t('unlike') : t('like'))}">${icon(liked ? 'starFilled' : 'star')}</button>` : ''}
    <button class="add" data-queue="${esc(tr.uri)}" title="${esc(t('addToQueue'))}">${icon('plus')}</button>
    <div class="d">${tr.ms ? clock(tr.ms) : ''}</div></div>`;
}
const rows = (tracks, list, o) => `<div class="rows">${(tracks || []).map((x, i) => srow(x, i, list, o)).join('')}</div>`;

// --- Pages ------------------------------------------------------------------------------------
async function homePage(route, live) {
  page.innerHTML = simpleHead(t('home')) + hint(t('loading'));
  const f = await api('home');
  if (!live()) return;
  const shelves = (f.shelves || []).filter((s) => s.items.length);
  if (f.error || !shelves.length) { page.innerHTML = simpleHead(f.greeting || t('home')) + hint(f.error || t('empty')); return; }
  const [first, ...rest] = shelves;
  // What is played most, as Spotify lays it out: a grid of wide tiles, up to eight.
  page.innerHTML = simpleHead(f.greeting || t('home')) +
    `<div class="shortcuts">${first.items.slice(0, 8).map(shortcut).join('')}</div>` +
    rest.map((s) => shelf(s.title, s.items)).join('');
}

async function searchPage(route, live) {
  const q = (route.q || '').trim();
  if (!q) { page.innerHTML = simpleHead(t('search')) + hint(t('searchHint')); return; }
  page.innerHTML = simpleHead(q) + hint(t('loading'));
  const r = await api('search', { q });
  if (!live()) return;
  if (r.error) { page.innerHTML = simpleHead(q) + hint(r.error); return; }
  const any = r.tracks.length || r.artists.length || r.albums.length || r.playlists.length;
  page.innerHTML = simpleHead(q) + (!any ? hint(t('empty')) : '') +
    (r.tracks.length ? sectionHead(t('songs')) + rows(r.tracks, r.list, { album: true }) : '') +
    shelf(t('artists'), r.artists) + shelf(t('albums'), r.albums) + shelf(t('playlists'), r.playlists);
  readLikes(r.tracks.map((x) => x.uri));
}

let library = [];
let libraryLoaded = false;
let libraryRequest = 0;
let libraryFilter = 'all';
async function libraryPage(route, live) {
  if (!libraryLoaded) {
    page.innerHTML = simpleHead(t('library')) + hint(t('loading'));
    const r = await loadLibrary();
    if (!live()) return;
    if (r.error) { page.innerHTML = simpleHead(t('library')) + hint(r.error); return; }
  }
  const kinds = { all: () => true, playlists: (c) => SHELVES.playlists.includes(c.kind), artists: (c) => c.kind === 'artist', albums: (c) => c.kind === 'album' };
  const toggles = `<div class="toggles">${Object.keys(kinds).map((k) => `<button class="chip${libraryFilter === k ? ' on' : ''}" data-libfilter="${k}">${esc(t(k))}</button>`).join('')}</div>`;
  const shown = library.filter(kinds[libraryFilter]);
  page.innerHTML = simpleHead(t('library'), toggles) + (shown.length ? `<div class="grid">${shown.map(card).join('')}</div>` : hint(t('empty')));
}

async function folderPage(route, live) {
  const head = simpleHead(route.title || t('kindFolder'));
  page.innerHTML = head + hint(t('loading'));
  const r = await api('library', { folder: route.uri });
  if (!live()) return;
  page.innerHTML = head + (r.items?.length ? `<div class="grid">${r.items.map(card).join('')}</div>` : hint(r.error || t('empty')));
}

async function collectionPage(route, live) {
  const liked = route.uri === LIKED;
  const album = route.uri.startsWith('spotify:album:');
  page.innerHTML = contextHead({ title: liked ? t('liked') : route.title || '', liked, uri: route.uri }) + hint(t('loading'));
  const first = await api('collection', { uri: route.uri, offset: 0 });
  if (!live()) return;
  if (first.error) { page.innerHTML = contextHead({ title: route.title || '', liked, uri: route.uri }) + hint(first.error); return; }
  const h = first.head || {};
  let count = 0, ms = 0, done = false;
  const meta = () => [album ? t('kindAlbum') : '', h.year || '', songCount(Math.max(h.total || 0, count)), done && count ? lengthText(Math.floor(ms / 60000)) : ''].filter(Boolean).map(esc).join(' · ');
  const o = { numbered: album, album: !album };
  const owner = album ? (h.artists || []).map((a) => a.name).join(', ') || h.subtitle : h.subtitle;
  const ownerUri = album ? ((h.artists || [])[0] || {}).uri : h.ownerUri;
  page.innerHTML = contextHead({ title: liked ? t('liked') : h.title || route.title, image: h.image, liked, owner: liked ? '' : owner, ownerUri, desc: h.description ? String(h.description).replace(/<[^>]*>/g, '') : '', uri: route.uri }) +
    rows([], first.list, o) + `<div id="more">${hint(t('loading'))}</div>`;
  if (!liked) tintFrom(h.image, $('#head'));
  const list = $('.rows', page);
  const add = (tracks) => {
    // The liked songs' list is all liked: nothing to ask.
    if (liked) tracks.forEach((x) => likes.set(x.uri, true));
    list.insertAdjacentHTML('beforeend', tracks.map((x, i) => srow(x, count + i, first.list, o)).join(''));
    count += tracks.length; ms += tracks.reduce((a, x) => a + (x.ms || 0), 0);
    $('#meta').innerHTML = meta();
    markPlaying();
    if (!liked) readLikes(tracks.map((x) => x.uri));
  };
  add(first.tracks);
  // The rest page after page, only ever added at the end: the list never starts over while one reads it.
  let next = first.next;
  while (next != null && live()) {
    const p = await api('collection', { uri: route.uri, offset: next });
    if (!live()) return;
    if (p.error) { $('#more').innerHTML = hint(p.error); return; }
    add(p.tracks);
    next = p.next;
  }
  if (!live()) return;
  done = true;
  $('#meta').innerHTML = meta();
  $('#more').innerHTML = count ? '' : hint(t('empty'));
}

async function artistPage(route, live) {
  page.innerHTML = `<div class="artist-hero"><div class="who"><div class="name">${esc(route.title || '')}</div></div></div>` + hint(t('loading'));
  const p = await api('artist', { uri: route.uri });
  if (!live()) return;
  if (p.error) { page.innerHTML = simpleHead(route.title || '') + hint(p.error); return; }
  const a = p.artist;
  const pic = p.header || a.image;
  page.innerHTML = `<div class="artist-hero"${pic ? ` style="background-image:url('${esc(pic)}')"` : ''}><div class="who"><div class="name">${esc(a.title)}</div>${a.listeners ? `<div class="subhead" style="color:rgba(255,255,255,.8)">${esc(fmt(TPL.monthlyListeners, a.listeners))}</div>` : ''}</div></div>
    <div class="artist-acts">${actions(a.uri)}</div>
    ${p.top.length ? sectionHead(t('popular')) + rows(p.top.slice(0, 10), p.list, { album: true, plays: true }) : ''}
    ${shelf(t('releases'), p.releases)}${shelf('', p.appearsOn)}${shelf(t('artists'), p.related)}`;
  readLikes(p.top.map((x) => x.uri));
}

async function extensionsPage(route, live) {
  const setting = (e, s) => {
    const attrs = `data-key="${esc(s.key)}"`;
    const title = `<span>${esc(s.label)}${s.description ? `<br><span class="s">${esc(s.description)}</span>` : ''}</span>`;
    if (s.type === 'button') return `<div class="setting">${title}<button class="pill" ${attrs} data-ext-press="${esc(e.id)}"${e.enabled ? '' : ' disabled'}>${esc(s.label)}</button></div>`;
    if (s.type === 'toggle') {
      const on = s.value === 'true';
      return `<div class="setting">${title}<button class="pill${on ? ' accent' : ''}" ${attrs} data-ext-toggle="${esc(e.id)}" aria-label="${esc(s.label)}" aria-pressed="${on}">${esc(t(on ? 'on' : 'off'))}</button></div>`;
    }
    const input = `data-ext-set="${esc(e.id)}" ${attrs}`;
    const field = s.type === 'choice'
      ? `<select ${input}>${s.options.some((o) => o.value === s.value) ? '' : '<option value="" selected disabled>—</option>'}${s.options.map((o) => `<option value="${esc(o.value)}"${o.value === s.value ? ' selected' : ''}>${esc(o.label)}</option>`).join('')}</select>`
      : `<input ${input} type="${s.type === 'secret' ? 'password' : s.type === 'number' ? 'number' : 'text'}"${s.type === 'number' ? ' step="any"' : ''} value="${esc(s.value)}">`;
    return `<label class="setting">${title}${field}</label>`;
  };
  const drawStore = (x) => {
    const store = x.store ? x.store.map((e) => `<div class="ext"><div><div class="t">${esc(e.name)}</div><div class="s">${esc(e.version)} · ${esc(e.author)}</div>${e.description ? `<div class="s">${esc(e.description)}</div>` : ''}</div>
      <div class="btns">${e.state === 'installed' ? `<span class="s">${esc(t('extInstalled'))}</span>` : `<button class="pill accent" data-ext-install="${esc(e.id)}">${esc(e.state === 'update' ? t('extUpdate') : t('extConfirm'))}</button>`}</div></div>`).join('') : '';
    $('#extensionStore', page).innerHTML = sectionHead(t('extStore')) + hint(x.error || (x.storeError ? fmt(TPL.extStoreFailed, x.storeError) : x.store ? t('extStoreHint') : t('extStoreLoading'))) +
      (x.error || x.storeError ? `<button class="pill ext-retry" data-ext-retry>${esc(t('extStoreRetry'))}</button>` : '') + store;
    const retry = $('[data-ext-retry]', page);
    if (retry) retry.onclick = async () => {
      retry.disabled = true;
      const r = await api('store', { reload: 1 });
      if (live()) drawStore(r);
    };
  };
  const draw = (x) => {
    const installed = x.installed.map((e) => `<div class="ext"><div><div class="t">${esc(e.name)} <span class="s">${esc(e.version)}</span></div>${e.error ? `<div class="s">${esc(fmt(TPL.extFailed, e.error))}</div>` : ''}</div>
      <div class="btns"><button class="pill${e.enabled ? ' accent' : ''}" data-ext-enable="${esc(e.id)}" data-on="${!e.enabled}">${esc(e.enabled ? t('on') : t('off'))}</button>${e.settings.length ? `<button class="pill" data-ext-open="${esc(e.id)}">${esc(t('settings'))}</button>` : ''}<button class="pill" data-ext-remove="${esc(e.id)}">${esc(t('remove'))}</button></div>
      <div class="settings" data-ext-settings="${esc(e.id)}" hidden>${e.settings.map((s) => setting(e, s)).join('')}</div></div>`).join('');
    page.innerHTML = simpleHead(t('extensions')) + (installed || hint(t('extNone'))) + '<div id="extensionStore"></div>';
    drawStore(x);
  };
  page.innerHTML = simpleHead(t('extensions')) + hint(t('loading'));
  const x = await api('extensions');
  if (!live()) return;
  if (x.error) { page.innerHTML = simpleHead(t('extensions')) + hint(x.error); return; }
  draw(x);
  if (!x.store && !x.storeError) { const y = await api('store'); if (live()) drawStore(y); }
}

// --- The side bar: the pages and the library ---------------------------------------------------
let shelfKind = null;
let alphabetical = false;
let libQuery = '';
const SHELVES = { playlists: ['playlist', 'collection', 'folder'], artists: ['artist'], albums: ['album'] };
const kindLabel = (k) => ({ artist: t('kindArtist'), album: t('kindAlbum'), folder: t('kindFolder') }[k] || t('kindPlaylist'));

async function loadLibrary(reload = false) {
  const request = ++libraryRequest;
  const r = await api('library', reload ? { reload: 1 } : {});
  if (!r.error && request === libraryRequest) {
    library = r.items.filter((c) => c.title);
    libraryLoaded = true;
    drawLibrary();
  }
  return r;
}
function drawLibrary() {
  const kinds = Object.keys(SHELVES).filter((k) => library.some((c) => SHELVES[k].includes(c.kind)));
  $('#chips').innerHTML = kinds.length > 1 ? kinds.map((k) => `<button class="chip${shelfKind === k ? ' on' : ''}" data-chip="${k}">${esc(t(k))}</button>`).join('') : '';
  $('#chips').hidden = kinds.length < 2;
  $('#order').textContent = alphabetical ? t('alphabetical') : t('recents');
  const q = libQuery.trim().toLowerCase();
  let shown = library.filter((c) => (!shelfKind || SHELVES[shelfKind].includes(c.kind)) && (!q || c.title.toLowerCase().includes(q)));
  if (alphabetical) shown = [...shown].sort((a, b) => a.title.toLowerCase().localeCompare(b.title.toLowerCase()));
  const extraLiked = !q && (!shelfKind || shelfKind === 'playlists') && !library.some(isLiked);
  const row = (c) => `<button class="lib-row${c.kind === 'artist' ? ' round' : ''}" data-open="${esc(c.uri)}" data-kind="${esc(c.kind)}" data-title="${esc(c.title)}" data-root="1" data-uri="${esc(c.uri)}" title="${esc(c.title)}">
    ${libraryCover(c)}<div class="txt"><div class="t ell">${esc(isLiked(c) ? t('liked') : c.title)}</div><div class="s ell">${esc(c.subtitle || kindLabel(c.kind))}</div></div>${icon('playing', 'eq')}</button>`;
  $('#libList').innerHTML = (extraLiked ? row({ uri: LIKED, kind: 'collection', title: t('liked'), subtitle: t('kindPlaylist') }) : '') + shown.map(row).join('');
  markLibrary();
  markPlaying();
}
function markLibrary() {
  const r = current();
  $$('.lib-row').forEach((el) => el.classList.toggle('on', !!r && el.dataset.uri === r.uri));
}
let folded = null;
function setFolded(on, save = true) {
  folded = on;
  $('#side').classList.toggle('folded', on);
  $('#fold').title = on ? t('expand') : t('collapse');
  if (save) try { localStorage.setItem('myspoti.folded', on ? '1' : '0'); } catch (e) { /* none kept */ }
}
$('#fold').onclick = () => setFolded(!folded);
$('#libTitle').onclick = () => { if (folded) setFolded(false); else go({ name: 'library' }, { root: true }); };
$('#libSearchBtn').onclick = () => {
  const box = $('#libSearch');
  box.hidden = !box.hidden;
  $('#libSearchBtn').classList.toggle('on', !box.hidden);
  if (box.hidden) { libQuery = ''; $('#libQ').value = ''; drawLibrary(); } else $('#libQ').focus();
};
$('#libQ').addEventListener('input', (ev) => { libQuery = ev.target.value; drawLibrary(); });
$('#order').onclick = () => { alphabetical = !alphabetical; drawLibrary(); };

// --- Clicks, by delegation --------------------------------------------------------------------
function routeFor(uri, kind, title) {
  if (kind === 'collection' || uri === LIKED) return { name: 'collection', uri: LIKED, title: t('liked') };
  if (kind === 'playlist' || kind === 'album') return { name: 'collection', uri, title };
  if (kind === 'artist') return { name: 'artist', uri, title };
  if (kind === 'folder') return { name: 'folder', uri, title };
  return null;
}
document.addEventListener('click', (ev) => {
  const el = ev.target.closest('[data-devices],[data-playcard],[data-playall],[data-shuffleall],[data-like],[data-queue],[data-artist],[data-album],[data-open],[data-go],[data-panel],[data-chip],[data-libfilter],[data-shelf],[data-ext-enable],[data-ext-remove],[data-ext-install],[data-ext-open],[data-ext-toggle],[data-ext-press],.srow,.qrow,.lyrics p');
  if (!el) return;
  const d = el.dataset;
  if (d.playcard) { ev.stopPropagation(); return cmd('playAll', { uri: d.kind === 'collection' ? LIKED : d.playcard }); }
  if (d.playall) return cmd('playAll', { uri: d.playall });
  if (d.shuffleall) return cmd('playShuffled', { uri: d.shuffleall });
  if (d.like) { ev.stopPropagation(); return setLike(d.like, likes.get(d.like) !== true); }
  if (d.queue) { ev.stopPropagation(); return cmd('queue', { uri: d.queue }); }
  if (d.devices !== undefined) { ev.stopPropagation(); return devicesMenu(el); }
  if (d.artist) { ev.stopPropagation(); return go({ name: 'artist', uri: d.artist, title: d.title }); }
  if (d.album) { ev.stopPropagation(); return go({ name: 'collection', uri: d.album, title: d.title }); }
  if (d.open) {
    const r = routeFor(d.open, d.kind, d.title);
    if (r) return go(r, { root: d.root === '1' });
    return cmd('play', { uri: d.open });
  }
  if (d.go) { go({ name: d.go }, { root: true }); if (d.go === 'search') $('#q').focus(); return; }
  if (d.panel) return setPanel(d.panel);
  if (d.chip) { shelfKind = shelfKind === d.chip ? null : d.chip; return drawLibrary(); }
  if (d.libfilter) { libraryFilter = d.libfilter; return render(); }
  if (d.shelf) {
    const s = el.closest('.shelf'); const row = $('.shelf-row, .hero-row', s);
    row.scrollBy({ left: Number(d.shelf) * (row.clientWidth - 56) });
    return;
  }
  if (d.extEnable) return cmd('ext.enable', { id: d.extEnable, on: d.on === 'true' }).then(() => render());
  if (d.extRemove) return cmd('ext.remove', { id: d.extRemove }).then(() => render());
  if (d.extOpen) { const s = $(`[data-ext-settings="${CSS.escape(d.extOpen)}"]`); if (s) s.hidden = !s.hidden; return; }
  if (d.extToggle) {
    const on = el.getAttribute('aria-pressed') !== 'true';
    el.disabled = true;
    return cmd('ext.setting', { id: d.extToggle, key: d.key, value: String(on) }).then((r) => {
      el.disabled = false;
      if (r.error) return;
      el.setAttribute('aria-pressed', String(on));
      el.classList.toggle('accent', on);
      el.textContent = t(on ? 'on' : 'off');
    });
  }
  if (d.extPress) return cmd('ext.press', { id: d.extPress, key: d.key });
  if (d.extInstall) return installExtension(d.extInstall);
  if (el.classList.contains('srow')) { if (!el.classList.contains('off')) cmd('playList', { list: d.list, uri: d.uri, uid: d.uid }); return; }
  if (el.classList.contains('qrow')) {
    if (ev.target.closest('.x')) return cmd('removeFromQueue', { uri: d.uri, uid: d.uid });
    if (!el.classList.contains('now')) cmd('skipTo', { uri: d.uri, uid: d.uid });
    return;
  }
  if (el.matches('.lyrics p') && el.dataset.t && state?.canSeek && elsewhere === null) cmd('seek', { ms: Number(el.dataset.t) });
});
document.addEventListener('change', (ev) => {
  const el = ev.target.closest('[data-ext-set]');
  if (el) cmd('ext.setting', { id: el.dataset.extSet, key: el.dataset.key, value: el.value });
});
$('#back').onclick = back;
$('#fwd').onclick = forward;

async function installExtension(id) {
  const r = await cmd('ext.install', { id });
  if (r.error || !r.asks) return;
  dialog(`<h3>${esc(r.name)}</h3><p>${esc(t('extAsks'))}</p>${r.asks.map((a) => `<p>${esc(a)}</p>`).join('')}`, [
    [t('cancel'), false, () => {}],
    [t('extConfirm'), true, async () => { await cmd('ext.install', { id, confirm: true }); render(); }],
  ]);
}

// --- Search: typing searches from any page ----------------------------------------------------
let searchTimer = 0;
$('#q').addEventListener('input', (ev) => {
  clearTimeout(searchTimer);
  $('#qClear').hidden = !ev.target.value;
  const q = ev.target.value;
  searchTimer = setTimeout(() => {
    const cur = current();
    if (!q.trim() && cur && cur.name !== 'search') return;
    go({ name: 'search', q }, { replace: cur && cur.name === 'search' });
  }, 300);
});
$('#qClear').onclick = (ev) => { ev.preventDefault(); clearTimeout(searchTimer); $('#q').value = ''; $('#qClear').hidden = true; const cur = current(); if (cur && cur.name === 'search') go({ name: 'search', q: '' }, { replace: true }); $('#q').focus(); };
document.addEventListener('keydown', (ev) => {
  const typing = ev.target.matches('input, textarea, select, [contenteditable]');
  if ((ev.key === 'f' && (ev.ctrlKey || ev.metaKey)) || (ev.key === '/' && !typing)) { ev.preventDefault(); $('#q').focus(); return; }
  if (typing) { if (ev.key === 'Escape') ev.target.blur(); return; }
  if (ev.key === ' ' && ready && !ev.target.closest('button, a, [role="slider"]') && $('#overlay').hidden) { ev.preventDefault(); cmd('toggle'); }
  else if (ev.altKey && ev.key === 'ArrowLeft') back();
  else if (ev.altKey && ev.key === 'ArrowRight') forward();
  else if (ev.ctrlKey && ev.key === 'ArrowRight') cmd('next');
  else if (ev.ctrlKey && ev.key === 'ArrowLeft') cmd('previous');
});
document.addEventListener('mouseup', (ev) => { if (ev.button === 3) back(); if (ev.button === 4) forward(); });

// --- The player -------------------------------------------------------------------------------
let state = null;
let stateAt = 0;
let itemUri = null;
let elsewhere = null;
function position() {
  if (!state || !state.item) return 0;
  if (state.paused || state.buffering) return state.position;
  return Math.min(state.item.ms, state.position + (performance.now() - stateAt) * (state.speed || 1));
}

function onState(s) {
  state = s; stateAt = performance.now();
  const item = s && s.item;
  const paused = !s || s.paused;
  if ($('#toggleIcon').dataset.p !== String(paused)) { $('#toggleIcon').innerHTML = paused ? G.play : G.pause; $('#toggleIcon').dataset.p = String(paused); $('#toggle').title = paused ? t('play') : t('pause'); }
  $('#shuffle').classList.toggle('on', !!(s && s.shuffle));
  $('#shuffle').disabled = !s;
  const rep = (s && s.repeat) || 'OFF';
  $('#repeat').classList.toggle('on', rep !== 'OFF');
  $('#repeat').disabled = !s;
  if ($('#repeatIcon').dataset.r !== rep) { $('#repeatIcon').innerHTML = rep === 'TRACK' ? G.repeatOne : G.repeat; $('#repeatIcon').dataset.r = rep; $('#repeat').title = rep === 'TRACK' ? t('repeatOne') : t('repeat'); }
  $('#prev').disabled = $('#next').disabled = !item;
  const uri = item ? item.uri : null;
  if (uri !== itemUri) {
    itemUri = uri;
    const im = $('#npImg');
    if (item && item.image) { im.src = item.image; im.hidden = false; $('#npPh').hidden = true; } else { im.removeAttribute('src'); im.hidden = true; $('#npPh').hidden = false; }
    $('#npTitle').textContent = item ? item.name : t('nothingPlaying');
    $('#npTitle').classList.toggle('none', !item);
    $('#npArtists').innerHTML = item ? artistLinks(item.artists) : '';
    $('#dur').textContent = item && item.ms ? clock(item.ms) : '';
    document.title = item ? `${item.name} · ${item.artists.map((a) => a.name).join(', ')}` : 'Myspoti';
    if (uri && uri.startsWith('spotify:track:') && !likes.has(uri)) readLikes([uri]);
    showBarLike();
    markPlaying();
    if (panelOpen === 'lyrics') loadLyrics();
  }
  if (s && s.context !== lastContext) { lastContext = s.context; markPlaying(); }
}
let lastContext = null;

/** The song playing marked wherever it shows, and the list it plays from in the side bar. */
function markPlaying() {
  $$('.srow.playing, .lib-row.playing').forEach((r) => r.classList.remove('playing'));
  if (itemUri) $$(`.srow[data-uri="${CSS.escape(itemUri)}"]`).forEach((r) => r.classList.add('playing'));
  const ctx = state && state.context;
  if (ctx) {
    const uri = ctx.includes(':collection') ? LIKED : ctx;
    $$(`.lib-row[data-uri="${CSS.escape(uri)}"]`).forEach((r) => r.classList.add('playing'));
  }
}

function showBarLike() {
  const b = $('#like');
  if (!itemUri || !itemUri.startsWith('spotify:track:')) { b.hidden = true; return; }
  b.hidden = false;
  const on = likes.get(itemUri) === true;
  b.classList.toggle('on', on); b.innerHTML = icon(on ? 'starFilled' : 'star'); b.title = on ? t('unlike') : t('like');
}
$('#like').onclick = () => setLike(itemUri, likes.get(itemUri) !== true);
$('#toggle').onclick = () => cmd('toggle');
$('#next').onclick = () => cmd('next');
$('#prev').onclick = () => cmd('previous');
$('#shuffle').onclick = () => cmd('shuffle', { on: !(state && state.shuffle) });
$('#repeat').onclick = () => cmd('repeat', { mode: { OFF: 'CONTEXT', CONTEXT: 'TRACK', TRACK: 'OFF' }[(state && state.repeat) || 'OFF'] });
$('#npCover').onclick = () => { if (itemUri) setPanel(panelOpen ? null : 'lyrics'); };
$('#lyricsBtn').onclick = () => setPanel(panelOpen === 'lyrics' ? null : 'lyrics');
$('#queueBtn').onclick = () => setPanel(panelOpen === 'queue' ? null : 'queue');
$('#panelClose').onclick = () => setPanel(null);

/** A bar the pointer sets (the song's place, the volume): a click or a drag. */
function slider(el, onDone, onMove = () => {}) {
  const fill = $('.fill', el), knob = $('.knob', el);
  let dragging = false;
  const at = (ev) => { const r = el.getBoundingClientRect(); return Math.min(1, Math.max(0, (ev.clientX - r.left) / r.width)); };
  const show = (f) => { fill.style.transform = `scaleX(${f})`; knob.style.transform = `translateX(${f * el.clientWidth}px)`; };
  el.addEventListener('pointerdown', (ev) => { dragging = true; el.classList.add('drag'); el.setPointerCapture(ev.pointerId); const f = at(ev); show(f); onMove(f); });
  el.addEventListener('pointermove', (ev) => { if (!dragging) return; const f = at(ev); show(f); onMove(f); });
  const end = (ev) => { if (!dragging) return; dragging = false; el.classList.remove('drag'); onDone(at(ev)); };
  el.addEventListener('pointerup', end);
  el.addEventListener('pointercancel', () => { dragging = false; el.classList.remove('drag'); });
  return { dragging: () => dragging, show };
}
let seekingTo = null;
const seekBar = slider($('#seek'), (f) => {
  if (state && state.item) { const ms = Math.round(f * state.item.ms); cmd('seek', { ms }); state.position = ms; stateAt = performance.now(); }
  seekingTo = null;
}, (f) => { seekingTo = f; });
let volume = null, unmuted = null;
const volBar = slider($('#vol'), (f) => { unmuted = null; setVolume(f); cmd('volume', { level: f }); });
function setVolume(f) { volume = f; volBar.show(f); const off = f === 0; const i = $('#volIcon'); if (i.dataset.off !== String(off)) { i.innerHTML = off ? G.volumeOff : G.volume; i.dataset.off = String(off); } }
$('#muteBtn').onclick = () => {
  if (volume == null) return;
  if (unmuted == null) { unmuted = volume; setVolume(0); cmd('volume', { level: 0 }); } else { const v = unmuted; unmuted = null; setVolume(v); cmd('volume', { level: v }); }
};

// The clock: transforms only; the time's text when its second changes; the lyrics' line when it changes.
let shownSecond = -1;
function frame() {
  const item = state && state.item;
  if (item && item.ms && !seekBar.dragging()) {
    const p = position();
    seekBar.show(p / item.ms);
    const sec = Math.floor(p / 1000);
    if (sec !== shownSecond) { shownSecond = sec; $('#pos').textContent = clock(p); }
    if (lyricTimes) followLyrics(p);
  } else if (seekBar.dragging() && item && seekingTo != null) {
    $('#pos').textContent = clock(seekingTo * item.ms); shownSecond = -1;
  } else if (!item) { seekBar.show(0); if (shownSecond !== -2) { $('#pos').textContent = ''; shownSecond = -2; } }
  requestAnimationFrame(frame);
}

// --- The panel at the right: the queue or the lyrics ------------------------------------------
let panelOpen = null;
let queueJson = '';
let liveQueue = null;
function setPanel(which) {
  ++lyricRequest;
  panelOpen = which;
  $('#panel').hidden = !which;
  $('#lyricsBtn').classList.toggle('on', which === 'lyrics');
  $('#queueBtn').classList.toggle('on', which === 'queue');
  $$('[data-panel]').forEach((b) => b.classList.toggle('on', b.dataset.panel === which));
  queueJson = '';
  lyricTimes = null;
  if (which === 'queue') drawQueue(liveQueue);
  if (which === 'lyrics') loadLyrics();
}
function qrow(n, now, removable) {
  return `<button class="qrow${now ? ' now' : ''}" data-uri="${esc(n.uri)}" data-uid="${esc(n.uid || '')}">${cover(n.image)}<div class="txt"><div class="t ell">${esc(n.name)}</div><div class="s ell">${esc(n.artists.map((a) => a.name).join(', '))}</div></div>${removable ? `<span class="x" title="${esc(t('remove'))}">${icon('close')}</span>` : ''}${n.ms ? `<span class="d">${clock(n.ms)}</span>` : ''}</button>`;
}
function drawQueue(q) {
  if (panelOpen !== 'queue') return;
  const json = JSON.stringify([q, state && state.contextName]);
  if (json === queueJson) return;
  queueJson = json;
  const body = $('#panelBody');
  const top = body.scrollTop;
  const queued = q ? q.queued : [], next = q ? q.next : [];
  const from = state && state.contextName;
  body.innerHTML = (from ? `<div class="from"><span class="muted">${esc(t('playingFrom'))}</span><b class="ell">${esc(from)}</b></div>` : '') +
    (q && q.current ? `<div class="qlabel">${esc(t('nowPlaying'))}</div>${qrow(q.current, true, false)}` : '') +
    (queued.length ? `<div class="qlabel">${esc(t('nextInQueue'))}</div>${queued.map((n) => qrow(n, false, true)).join('')}` : '') +
    (next.length ? `<div class="qlabel">${esc(t('nextUp'))}</div>${next.map((n) => qrow(n, false, false)).join('')}` : '') +
    (!queued.length && !next.length ? `<div class="hint" style="padding:12px 18px">${esc(t('queueEmpty'))}</div>` : '');
  body.scrollTop = top;
}

let lyricTimes = null, lyricRows = [], lyricWords = [];
let lyricShown = -1, lyricRequest = 0;
async function loadLyrics() {
  const body = $('#panelBody');
  const request = ++lyricRequest;
  lyricTimes = null; lyricRows = []; lyricWords = []; lyricShown = -1;
  const item = state && state.item;
  if (!item) { body.innerHTML = hint(t('nothingPlaying')); return; }
  const song = `<div class="lyr-song">${cover(item.image)}<div class="txt"><div class="t ell">${esc(item.name)}</div><div class="s ell">${artistLinks(item.artists)}</div></div></div>`;
  body.innerHTML = song + hint(t('loading'));
  const asked = item.uri;
  const l = await api('lyrics', { uri: asked });
  if (request !== lyricRequest || asked !== itemUri || panelOpen !== 'lyrics') return;
  if (!l.lines?.length) { body.innerHTML = song + hint(l.error || t('noLyrics')); return; }
  const lines = l.synced ? [...l.lines].sort((a, b) => a.t - b.t) : l.lines;
  body.innerHTML = song + `<div class="lyrics${l.synced ? '' : ' plain'}">${lines.map((x) => {
    const words = l.synced && x.words?.length ? x.words.map((w) => `<span data-word="${esc(w.t)}">${esc(w.text)}</span>`).join('') : '';
    return `<p${l.synced ? ` data-t="${esc(x.t)}"` : ''}>${words || esc(x.text) || '♪'}</p>`;
  }).join('')}${l.provider ? `<div class="by">${esc(l.provider)}</div>` : ''}</div>`;
  body.scrollTop = 0;
  if (l.synced) {
    lyricTimes = lines.map((x) => x.t);
    lyricRows = $$('.lyrics p', body);
  }
}
function followLyrics(p) {
  let lo = 0, hi = lyricTimes.length - 1, at = -1;
  while (lo <= hi) { const mid = (lo + hi) >> 1; if (lyricTimes[mid] <= p) { at = mid; lo = mid + 1; } else hi = mid - 1; }
  if (at !== lyricShown) {
    lyricWords.forEach(({ el }) => el.classList.remove('sung'));
    lyricRows.forEach((el, i) => { el.classList.toggle('now', i === at); el.classList.toggle('past', i < at); });
    lyricShown = at;
    lyricWords = at < 0 ? [] : $$('[data-word]', lyricRows[at]).map((el) => ({ el, time: Number(el.dataset.word), sung: false }));
    const target = lyricRows[Math.max(0, at - 2)];
    if (target) $('#panelBody').scrollTo({ top: target.offsetTop - 8, behavior: 'smooth' });
  }
  for (const word of lyricWords) {
    const sung = word.time <= p;
    if (sung !== word.sung) {
      word.sung = sung;
      word.el.classList.toggle('sung', sung);
    }
  }
}


// --- The menus: a right click on a song, a list, an artist; the devices ---------------------------
const SPOTIFY_WEB = 'https://open.spotify.com/';
const linkOf = (uri) => {
  if (uri === LIKED || /:collection$/.test(uri)) return SPOTIFY_WEB + 'collection/tracks';
  const [, kind, id] = String(uri).split(':');
  return id ? `${SPOTIFY_WEB}${kind}/${id}` : '';
};
async function copyLink(uri) {
  const link = linkOf(uri);
  if (!link) return;
  try { await navigator.clipboard.writeText(link); }
  catch (e) {
    const box = document.createElement('textarea');
    box.value = link; document.body.append(box); box.select();
    try { document.execCommand('copy'); } catch (e2) { /* nothing more to try */ }
    box.remove();
  }
  notice(t('linkCopied'));
}

let menuEl = null;
function closeMenu() { if (menuEl) { menuEl.remove(); menuEl = null; } }
/**
 * A menu at [x, y] (kept inside the window): [items] are [icon, label, action] or '-' between groups;
 * [anchor]: an element the menu opens above (the player bar's buttons) instead of the pointer.
 */
function openMenu(x, y, items, anchor = null) {
  closeMenu();
  const m = document.createElement('div');
  m.className = 'menu';
  m.setAttribute('role', 'menu');
  const shown = items.filter(Boolean).filter((it, i, all) => it !== '-' || (i > 0 && i < all.length - 1 && all[i - 1] !== '-'));
  m.innerHTML = shown.map((it, i) => (it === '-' ? '<div class="sep"></div>'
    : `<button class="mi${it[3] ? ' ' + it[3] : ''}" data-mi="${i}" role="menuitem">${it[0] ? icon(it[0]) : '<span class="noi"></span>'}<span class="ell">${esc(it[1])}</span></button>`)).join('');
  document.body.append(m);
  // Its own size, not the opening animation's (scaled down at its first frame).
  const r = { width: m.offsetWidth, height: m.offsetHeight };
  if (anchor) {
    const a = anchor.getBoundingClientRect();
    x = Math.min(a.left + a.width / 2 - r.width / 2, innerWidth - r.width - 8);
    y = a.top - r.height - 10;
  } else {
    if (x + r.width > innerWidth - 8) x = Math.max(8, x - r.width);
    if (y + r.height > innerHeight - 8) y = Math.max(8, innerHeight - r.height - 8);
  }
  m.style.left = `${Math.max(8, x)}px`;
  m.style.top = `${Math.max(8, y)}px`;
  m.onclick = (ev) => {
    const b = ev.target.closest('[data-mi]');
    if (!b) return;
    closeMenu();
    const fn = shown[Number(b.dataset.mi)][2];
    if (fn) fn();
  };
  menuEl = m;
}
document.addEventListener('pointerdown', (ev) => { if (menuEl && !ev.target.closest('.menu')) closeMenu(); }, true);
document.addEventListener('keydown', (ev) => { if (ev.key === 'Escape') closeMenu(); }, true);
window.addEventListener('blur', closeMenu);
window.addEventListener('resize', closeMenu);
page.addEventListener('scroll', closeMenu, { passive: true });

// The playlists a song can go to, read once (and again after one is made).
let editable = null;
async function editablePlaylists(reload = false) {
  if (!editable || reload) {
    const r = await api('editable');
    if (r.error) { notice(r.error); return []; }
    editable = r.playlists;
  }
  return editable;
}

/** The menu of a song: [song] has its uri, name, artists, album; [list] the list it shows in, [uid] its row there. */
function songMenu(x, y, song, { list = null, uid = null, queued = false } = {}) {
  const uri = song.uri;
  const track = uri.startsWith('spotify:track:');
  const liked = likes.get(uri) === true;
  const artists = (song.artists || []).filter((a) => a.uri);
  const inPlaylist = list && list.startsWith('spotify:playlist:');
  openMenu(x, y, [
    ['queue', t('addToQueue'), () => cmd('queue', { uri })],
    ['playNext', t('playNext'), () => cmd('playNext', { uri })],
    queued ? ['minus', t('remove'), () => cmd('removeFromQueue', { uri, uid: song.uid })] : null,
    '-',
    track ? ['addList', t('addToPlaylist'), () => addToPlaylist([uri], song.name)] : null,
    inPlaylist && editable && editable.some((p) => p.uri === list) ? ['minus', t('removeFromPlaylist'), () => removeFromPlaylist(list, uri, uid)] : null,
    track ? [liked ? 'starFilled' : 'star', liked ? t('unlike') : t('like'), () => setLike(uri, !liked)] : null,
    '-',
    track ? ['radio', t('songRadio'), () => songRadio(uri)] : null,
    ...artists.slice(0, 4).map((a) => ['artist', artists.length > 1 ? `${t('goToArtist')} · ${a.name}` : t('goToArtist'), () => go({ name: 'artist', uri: a.uri, title: a.name })]),
    song.album && song.album.uri ? ['album', t('goToAlbum'), () => go({ name: 'collection', uri: song.album.uri, title: song.album.name })] : null,
    '-',
    ['link', t('copyLink'), () => copyLink(uri)],
  ]);
  // Whether the list is the account's own (it can lose a song) is known once its playlists are read.
  if (inPlaylist && !editable) editablePlaylists();
}

/** The menu of a list or an artist (a card, a row of the library, a page's heading). */
function cardMenu(x, y, c) {
  const uri = c.kind === 'collection' ? LIKED : c.uri;
  const kept = uri === LIKED || library.some((l) => l.uri === uri);
  const own = editable && editable.some((p) => p.uri === uri);
  openMenu(x, y, [
    ['play', T.playShort || t('play'), () => cmd('playAll', { uri })],
    ['shuffle', T.shuffleShort || t('shuffle'), () => cmd('playShuffled', { uri })],
    '-',
    uri !== LIKED && !own ? [kept ? 'minus' : 'plus', kept ? t('removeFromLibrary') : t('addToLibrary'), () => keepInLibrary(uri, !kept)] : null,
    '-',
    ['link', t('copyLink'), () => copyLink(uri)],
  ]);
}

async function keepInLibrary(uri, on) {
  const r = await cmd('library', { uri, on });
  if (!r.error) { await loadLibrary(); notice(on ? fmt(T.addedTo, t('library')) : t('removeFromLibrary')); }
}

async function songRadio(uri) {
  const r = await cmd('radio', { uri });
  if (r.uri) go({ name: 'collection', uri: r.uri, title: '' });
}

async function removeFromPlaylist(list, uri, uid) {
  const r = await cmd('removeFromPlaylist', { playlist: list, uri, uid: uid || undefined });
  if (r.error) return;
  const sel = uid ? `.srow[data-uid="${CSS.escape(uid)}"]` : `.srow[data-uri="${CSS.escape(uri)}"][data-list="${CSS.escape(list)}"]`;
  const row = $(sel, page);
  if (row) row.remove();
}

/** The playlists [uris] can go to, found by name, or a new one made with them. */
async function addToPlaylist(uris, name) {
  const o = $('#overlay');
  o.className = 'overlay'; o.hidden = false;
  o.innerHTML = `<div class="dialog pick"><h3>${esc(t('addToPlaylist'))}</h3><div class="s ell">${esc(name || '')}</div>
    <label class="find">${icon('search')}<input id="pickQ" autocomplete="off" spellcheck="false" placeholder="${esc(t('findPlaylist'))}"></label>
    <button class="prow new" id="pickNew">${'<span class="cv plus">' + icon('plus') + '</span>'}<span class="t">${esc(t('newPlaylist'))}</span></button>
    <div class="plist" id="pickList">${hint(t('loading'))}</div>
    <div class="btns"><button class="pill" id="pickCancel">${esc(t('cancel'))}</button></div></div>`;
  const close = () => { o.hidden = true; o.innerHTML = ''; o.onclick = null; };
  o.onclick = (ev) => { if (ev.target === o) close(); };
  $('#pickCancel').onclick = close;
  $('#pickNew').onclick = () => {
    $('.dialog.pick').innerHTML = `<h3>${esc(t('newPlaylist'))}</h3><input class="field" id="newName" placeholder="${esc(t('playlistName'))}" autocomplete="off">
      <div class="btns"><button class="pill" id="newCancel">${esc(t('cancel'))}</button><button class="pill accent" id="newMake">${esc(t('create'))}</button></div>`;
    const field = $('#newName');
    field.value = name || ''; field.focus(); field.select();
    $('#newCancel').onclick = close;
    const make = async () => {
      const title = field.value.trim();
      if (!title) return field.focus();
      close();
      const r = await cmd('createPlaylist', { name: title, uris });
      if (r.error) return;
      notice(fmt(T.addedTo, title));
      editablePlaylists(true);
      loadLibrary(true);
    };
    $('#newMake').onclick = make;
    field.onkeydown = (ev) => { if (ev.key === 'Enter') make(); };
  };
  const all = await editablePlaylists();
  if (o.hidden || !$('#pickList')) return;
  const draw = () => {
    const q = $('#pickQ').value.trim().toLowerCase();
    const shown = all.filter((p) => !q || p.title.toLowerCase().includes(q));
    $('#pickList').innerHTML = shown.length ? shown.map((p) => `<button class="prow" data-pick="${esc(p.uri)}" data-title="${esc(p.title)}">${cover(p.image)}<span class="t ell">${esc(p.title)}</span></button>`).join('') : hint(t('empty'));
  };
  draw();
  $('#pickQ').oninput = draw;
  $('#pickQ').focus();
  $('#pickList').onclick = async (ev) => {
    const b = ev.target.closest('[data-pick]');
    if (!b) return;
    close();
    const r = await cmd('addToPlaylist', { playlist: b.dataset.pick, uris });
    if (!r.error) notice(fmt(T.addedTo, b.dataset.title));
  };
}

/** Spotify Connect's devices: where the account plays, and a click moves playback there. */
async function devicesMenu(anchor) {
  openMenu(0, 0, [[null, t('loading'), null, 'muted']], anchor);
  const r = await api('devices');
  if (!menuEl) return;
  if (r.error) { closeMenu(); notice(r.error); return; }
  const kind = (d) => (d.local ? 'computer' : /smartphone|phone|tablet/i.test(d.type) ? 'device' : /computer|desktop|laptop/i.test(d.type) ? 'computer' : 'speaker');
  const here = r.devices.find((d) => d.local);
  const items = [[null, t('devices'), null, 'head']];
  // While the extensions play here, this computer plays whatever the account says.
  for (const d of r.devices) {
    const on = r.here ? d.local : d.active;
    items.push([kind(d), d.local ? `${d.name}` : d.name, on ? null : () => cmd('transfer', { id: d.id }), on ? 'on' : '']);
  }
  if (!here && r.here) items.push(['computer', 'Myspoti', null, 'on']);
  if (r.devices.length === 0 && !r.here) items.push([null, t('empty'), null, 'muted']);
  openMenu(0, 0, items, anchor);
}

document.addEventListener('contextmenu', (ev) => {
  // Text fields keep the browser's own (copy, paste).
  if (ev.target.closest('input, textarea')) return;
  ev.preventDefault();
  const x = ev.clientX, y = ev.clientY;
  const row = ev.target.closest('.srow');
  if (row) {
    const song = songs.get(row.dataset.uri) || { uri: row.dataset.uri };
    return songMenu(x, y, song, { list: row.dataset.list, uid: row.dataset.uid || null });
  }
  const q = ev.target.closest('.qrow');
  if (q && liveQueue) {
    const queued = Boolean($('.x', q));
    const section = q.classList.contains('now') ? [liveQueue.current] : queued ? liveQueue.queued : liveQueue.next;
    const song = section.find((n) => n?.uri === q.dataset.uri && (n.uid || '') === q.dataset.uid);
    if (song) return songMenu(x, y, song, { queued });
  }
  if (ev.target.closest('.np') && state && state.item) return songMenu(x, y, state.item);
  const c = ev.target.closest('[data-open][data-kind], [data-playcard]');
  if (c) {
    const kind = c.dataset.kind;
    if (['playlist', 'album', 'artist', 'collection'].includes(kind)) return cardMenu(x, y, { uri: c.dataset.open || c.dataset.playcard, kind, title: c.dataset.title });
    if (kind === 'track') return songMenu(x, y, { uri: c.dataset.open, name: c.dataset.title });
  }
  const head = ev.target.closest('.head, .artist-hero, .artist-acts');
  const r = current();
  if (head && r && r.uri) return cardMenu(x, y, { uri: r.uri, kind: r.name === 'artist' ? 'artist' : r.uri === LIKED ? 'collection' : 'playlist', title: r.title });
});
// The queue panel's songs: "remove" takes them out, by their own row.

// --- Notices and questions --------------------------------------------------------------------
let noticeTimer = 0;
function notice(text) {
  const el = $('#notice');
  el.textContent = text; el.hidden = false;
  clearTimeout(noticeTimer);
  noticeTimer = setTimeout(() => { el.hidden = true; }, 3500);
}
function dialog(html, buttons) {
  const o = $('#overlay');
  o.className = 'overlay';
  o.innerHTML = `<div class="dialog">${html}<div class="btns">${buttons.map(([label, main], i) => `<button class="pill${main ? ' accent' : ''}" data-i="${i}">${esc(label)}</button>`).join('')}</div></div>`;
  o.hidden = false;
  o.onclick = (ev) => { const b = ev.target.closest('[data-i]'); if (!b) return; o.hidden = true; o.innerHTML = ''; buttons[Number(b.dataset.i)][2](); };
}
let questionShown = null;

// --- The live state: the session, then the player ---------------------------------------------
let ready = false;
let shownStatus = '';
let libraryVersion = null;
function onLive(l) {
  if (l.status !== 'ready') {
    if (ready) { ready = false; $('#app').hidden = true; }
    drawStatus(l);
    return;
  }
  if (!ready) {
    ready = true; shownStatus = '';
    $('#boot').hidden = true; $('#overlay').hidden = true;
    $('#app').hidden = false;
    loadLibrary();
    editablePlaylists();
    api('volume').then((v) => { if (v.volume != null) setVolume(v.volume); });
    if (!nav.stack.length) go({ name: 'home' }, { root: true }); else layout();
  }
  elsewhere = l.elsewhere ?? null;
  // A browser's player (the phone's own page, another computer's) says nothing by its name.
  if (elsewhere && /web player/i.test(elsewhere)) elsewhere = '';
  $('#elsewhere').hidden = elsewhere === null;
  $('#progress').hidden = elsewhere !== null;
  if (elsewhere !== null) $('#elsewhere').innerHTML = icon('device') + esc(elsewhere ? fmt(TPL.playingOn, elsewhere) : t('playingElsewhere'));
  $('#devicesBtn').classList.toggle('on', elsewhere !== null);
  onState(l.state);
  liveQueue = l.queue;
  drawQueue(l.queue);
  if (l.notice) { notice(l.notice); cmd('dismissNotice'); }
  const q = l.question ? JSON.stringify(l.question) : null;
  if (q && q !== questionShown) {
    questionShown = q;
    dialog(`<h3>${esc(l.question.extension)}</h3><p>${esc(l.question.text)}</p>`, [[t('refuse'), false, () => cmd('answer', { yes: false })], [t('allow'), true, () => cmd('answer', { yes: true })]]);
  } else if (!q) questionShown = null;
  if (libraryVersion !== null && l.libraryVersion !== libraryVersion) loadLibrary();
  libraryVersion = l.libraryVersion;
}

function drawStatus(l) {
  const key = JSON.stringify([l.status, l.failure, l.pass]);
  if (key === shownStatus) return;
  shownStatus = key;
  const boot = $('#boot');
  const o = $('#overlay');
  const passPanel = () => (l.pass ? `<div class="choice"><h3>${esc(t('passTitle'))}</h3>${l.pass.done ? `<p>${esc(fmt(TPL.passReceived, l.pass.done))}</p>` : l.pass.failed ? `<p>${esc(t('passNoNetwork'))}</p>` : l.pass.qr ? `${l.pass.lost ? `<p>${esc(t('passNotKept'))}</p>` : ''}<div class="qr">${l.pass.qr}</div><p>${esc(t('passHint'))}</p>` : ''}</div>` : '');
  if (l.status === 'welcome' || l.status === 'signIn') {
    boot.hidden = true;
    o.className = 'overlay solid'; o.hidden = false; o.onclick = null;
    o.innerHTML = l.status === 'welcome'
      ? `<div class="welcome"><img src="/myspoti.png" alt=""><div><h1 class="large-title">${esc(t('welcomeTitle'))}</h1><p class="muted">${esc(t('welcomeText'))}</p></div>
        <div class="choices"><div style="display:grid;gap:16px"><div class="choice"><h3>${esc(t('welcomeSpotify'))}</h3><p>${esc(t('welcomeSpotifyHint'))}</p><button class="pill accent" id="signIn">${esc(t('welcomeSpotify'))}</button></div>
        <div class="choice"><h3>${esc(t('welcomeOthers'))}</h3><p>${esc(t('welcomeOthersHint'))}</p><button class="pill" disabled>${esc(t('soon'))}</button></div></div>${passPanel()}</div></div>`
      : `<div class="welcome"><img src="/myspoti.png" alt=""><p class="muted">${esc(t('signIn'))}</p><button class="pill" id="cancelSignIn">${esc(t('signInCancel'))}</button><div class="choices">${passPanel()}</div></div>`;
    const s = $('#signIn'); if (s) s.onclick = () => cmd('signIn');
    const c = $('#cancelSignIn'); if (c) c.onclick = () => cmd('cancelSignIn');
  } else {
    o.hidden = true;
    boot.hidden = false;
    $('#bootText').textContent = l.status === 'noBrowser' ? t('noBrowser') : l.status === 'failed' ? fmt(TPL.startFailed, l.failure || '') : t('starting');
  }
}

function connect() {
  const es = new EventSource('/api/events');
  es.onmessage = (ev) => { try { onLive(JSON.parse(ev.data)); } catch (e) { console.error(e); } };
  es.onerror = () => { es.close(); setTimeout(connect, 1000); };
}

(async function start() {
  const s = await api('strings');
  T = s; TPL = s.templates || {};
  document.documentElement.lang = s.language || 'en';
  $$('i[data-icon]').forEach((el) => { const id = el.id; el.outerHTML = icon(el.dataset.icon).replace('<svg ', `<svg${id ? ` id="${id}"` : ''} `); });
  $$('[data-t]').forEach((el) => { el.textContent = t(el.dataset.t); });
  $$('[data-tip]').forEach((el) => { el.title = t(el.dataset.tip); });
  $('#q').placeholder = t('searchHint');
  $('#libQ').placeholder = t('searchLibrary');
  $('#bootText').textContent = t('starting');
  let f = null;
  try { f = localStorage.getItem('myspoti.folded'); } catch (e) { /* none kept */ }
  setFolded(f === null ? window.innerWidth < 1100 : f === '1', false);
  requestAnimationFrame(frame);
  connect();
})();
