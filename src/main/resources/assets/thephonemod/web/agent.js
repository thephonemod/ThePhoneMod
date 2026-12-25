// Runs in an isolated world next to the page's scripts
(() => {
  if (window.P) return;
  const KEY = '%KEY%', main = window === window.top, P = window.P = {k: '%KEY%'};
  const say = (kind, what) => console.log('thephonemod:' + KEY + kind + '|' + (what === undefined ? '' : JSON.stringify(what).replace(/[^ -~]/g, c => '\\u' + c.charCodeAt(0).toString(16).padStart(4, '0'))));
  const on = (t, f, how) => addEventListener(t, f, how || {capture: true, passive: true});
  const scroller = () => reader ? reader.box : document.scrollingElement || document.documentElement;
  const real = e => e.composedPath ? e.composedPath()[0] : e.target;
  const up = n => n.parentElement || (n.getRootNode && n.getRootNode().host) || null;
  let reader = null;

  let brush = null;
  const colour = css => {
    if (!css || css === 'transparent') return null;
    if (!brush) {
      const c = document.createElement('canvas');
      c.width = c.height = 1;
      brush = c.getContext('2d', {willReadFrequently: true});
    }
    brush.clearRect(0, 0, 1, 1);
    brush.fillStyle = '#0000';
    brush.fillStyle = css;
    brush.fillRect(0, 0, 1, 1);
    const d = brush.getImageData(0, 0, 1, 1).data;
    return d[3] < 200 ? null : d[0] << 16 | d[1] << 8 | d[2];
  };
  const back = e => e ? colour(getComputedStyle(e).backgroundColor) : null;
  const paper = () => {
    let c = back(document.body);
    if (c === null) c = back(document.documentElement);
    if (c !== null) return c;
    return /dark/.test(getComputedStyle(document.documentElement).colorScheme) && matchMedia('(prefers-color-scheme: dark)').matches ? 0x121212 : 0xffffff;
  };
  const top = () => {
    if (reader) return reader.paper;
    for (const m of document.querySelectorAll('meta[name="theme-color" i]')) {
      if (!m.media || matchMedia(m.media).matches) {
        const c = colour(m.content);
        if (c !== null) return c;
      }
    }
    for (let n = document.elementFromPoint(innerWidth / 2, 2); n && n !== document.body && n !== document.documentElement; n = up(n)) {
      if (/fixed|sticky/.test(getComputedStyle(n).position)) {
        const c = back(n);
        if (c !== null) return c;
      }
    }
    return paper();
  };
  const icon = () => {
    let best = null, size = -1;
    for (const l of document.querySelectorAll('link[rel]')) {
      const r = l.rel.toLowerCase();
      if (!l.href || !/icon/.test(r) || /mask/.test(r) || /svg/.test(l.type) || /\.svg($|\?)/.test(l.href)) continue;
      const s = (parseInt(l.sizes && l.sizes.value) || 16) + (/apple/.test(r) ? 1000 : 0);
      if (s > size) size = s, best = l.href;
    }
    return best || (/^http/.test(location.protocol) ? location.origin + '/favicon.ico' : '');
  };
  const editing = () => {
    let a = document.activeElement;
    while (a && a.shadowRoot && a.shadowRoot.activeElement) a = a.shadowRoot.activeElement;
    if (!a || a === document.body) return 0;
    if (a.isContentEditable || a.tagName === 'TEXTAREA') return 2;
    if (a.tagName === 'IFRAME') return 3;
    return a.tagName === 'INPUT' && !/^(button|submit|checkbox|radio|range|color|file|image|reset|hidden)$/i.test(a.type) && !a.readOnly ? 1 : 0;
  };
  const place = () => {
    const s = scroller(), v = window.visualViewport;
    return {y: Math.round(s.scrollTop), m: Math.max(0, s.scrollHeight - s.clientHeight), z: v ? Math.round(v.scale * 100) / 100 : 1};
  };
  let queued = 0, last = '';
  const state = () => {
    queued = 0;
    if (!main || !document.documentElement) return;
    const o = place();
    o.r = document.readyState;
    o.t = document.title;
    o.u = location.href;
    o.k = window.navigation && navigation.currentEntry ? navigation.currentEntry.key : '';
    o.n = history.length;
    o.e = editing();
    o.c = reader ? reader.paper : top();
    o.b = reader ? reader.paper : paper();
    o.i = icon();
    o.d = reader ? 2 : readable() ? 1 : 0;
    const s = JSON.stringify(o);
    if (s !== last) {
      last = s;
      say('state', o);
    }
  };
  const soon = ms => {
    if (main && !queued) queued = setTimeout(state, ms === undefined ? 60 : ms);
  };
  P.state = () => {
    last = '';
    state();
  };

  if (main) {
    let ticking = 0, recolour = 0;
    const scrolled = () => {
      ticking = 0;
      say('y', place());
      if (!recolour) recolour = setTimeout(() => (recolour = 0, state()), 250);
    };
    P.scrolled = () => {
      if (!ticking) ticking = requestAnimationFrame(scrolled);
    };
    on('scroll', e => {
      if (e.target === document || e.target === window) P.scrolled();
      touch.moved = 1;
      told();
    });
    if (window.visualViewport) visualViewport.addEventListener('resize', P.scrolled, {passive: true});
    for (const t of ['readystatechange', 'DOMContentLoaded', 'load', 'pageshow', 'popstate', 'hashchange', 'resize']) on(t, () => soon());
    document.addEventListener('readystatechange', () => soon(0));
    if (window.navigation) navigation.addEventListener('currententrychange', () => soon(0));
    matchMedia('(prefers-color-scheme: dark)').addEventListener('change', () => soon(150));
    const look = new MutationObserver(() => soon());
    const watch = () => {
      look.disconnect();
      if (document.head) look.observe(document.head, {childList: true, subtree: true, characterData: true, attributes: true, attributeFilter: ['content', 'href']});
      for (const n of [document.documentElement, document.body]) if (n) look.observe(n, {attributes: true, attributeFilter: ['class', 'style', 'data-theme']});
    };
    on('DOMContentLoaded', watch);
    if (document.readyState !== 'loading') watch();
    setInterval(state, 1500);
  }
  on('focusin', () => main ? soon(0) : say('focus', editing()));
  on('focusout', () => main ? soon(30) : say('focus', 0));

  const touch = {moved: 0, own: 0, sent: 0};
  const told = () => {
    if (touch.on && touch.sent !== (touch.moved | touch.own << 1)) {
      touch.sent = touch.moved | touch.own << 1;
      say('drag', [touch.moved, touch.own]);
    }
  };
  on('touchstart', e => {
    if (e.touches.length !== 1) return;
    touch.on = 1;
    touch.moved = touch.own = touch.sent = 0;
    let pull = main, push = main;
    for (let n = real(e); n && n.nodeType === 1; n = up(n)) {
      const c = getComputedStyle(n);
      if (n !== document.body && n !== document.documentElement && /auto|scroll/.test(c.overflowY) && n.scrollTop > 0) pull = false;
      if (n !== document.body && n !== document.documentElement && /auto|scroll/.test(c.overflowY) && n.scrollTop < n.scrollHeight - n.clientHeight - 1) push = false;
      if (c.touchAction === 'none' || c.touchAction === 'pan-x') pull = push = false;
    }
    if (pull && (scroller().scrollTop > 0 || /none|contain/.test(getComputedStyle(document.documentElement).overscrollBehaviorY + getComputedStyle(document.body || document.documentElement).overscrollBehaviorY))) pull = false;
    say('touch', [pull ? 1 : 0, push ? 1 : 0]);
    setTimeout(() => {
      if (e.defaultPrevented) {
        touch.own = 1;
        told();
      }
    });
  });
  addEventListener('touchmove', e => {
    if (e.defaultPrevented) {
      touch.own = 1;
      told();
    }
  }, {passive: true});
  on('touchend', () => setTimeout(() => touch.on = 0, 40));

  let list = null;
  addEventListener('mousedown', e => {
    const s = real(e);
    const l = s && s.closest && s.closest('select');
    if (!l || l.disabled || l.multiple || l.size > 1) return;
    e.preventDefault();
    list = l;
    if (!main) l.focus({preventScroll: true});
    const r = l.getBoundingClientRect(), v = window.visualViewport || {scale: 1, offsetLeft: 0, offsetTop: 0};
    say('pick', {
      x: (r.x - v.offsetLeft) * v.scale, y: (r.y - v.offsetTop) * v.scale, w: r.width * v.scale, h: r.height * v.scale, at: l.selectedIndex, main,
      o: [...l.options].slice(0, 400).map(o => ({t: (o.label || o.text).trim(), g: o.parentElement.tagName === 'OPTGROUP' ? o.parentElement.label : '', d: o.disabled || o.parentElement.disabled === true, h: o.hidden || getComputedStyle(o).display === 'none'}))
    });
  }, {capture: true, passive: false});
  P.choose = i => {
    if (!list || list.selectedIndex === i) return;
    list.focus({preventScroll: true});
    list.selectedIndex = i;
    list.dispatchEvent(new Event('input', {bubbles: true, composed: true}));
    list.dispatchEvent(new Event('change', {bubbles: true}));
    list.blur();
  };

  const deep = (x, y) => {
    let n = document.elementFromPoint(x, y);
    while (n && n.shadowRoot) {
      const i = n.shadowRoot.elementFromPoint(x, y);
      if (!i || i === n) break;
      n = i;
    }
    return n;
  };
  const at = (x, y) => {
    const v = window.visualViewport;
    return v ? [x / v.scale + v.offsetLeft, y / v.scale + v.offsetTop] : [x, y];
  };
  const box = r => {
    const v = window.visualViewport || {scale: 1, offsetLeft: 0, offsetTop: 0};
    return [(r.left - v.offsetLeft) * v.scale, (r.top - v.offsetTop) * v.scale, (r.right - v.offsetLeft) * v.scale, (r.bottom - v.offsetTop) * v.scale].map(Math.round);
  };
  P.under = (x, y) => {
    [x, y] = at(x, y);
    const o = {};
    let e = deep(x, y);
    const linked = n => {
      while (n && n.tagName !== 'A') n = up(n);
      return n;
    };
    // A finger isn't that precise: a link right beside it counts
    if (e && !linked(e) && !/^(IMG|INPUT|TEXTAREA|BUTTON|SELECT|VIDEO)$/.test(e.tagName)) {
      for (const [dx, dy] of [[0, 7], [0, -7], [6, 0], [-6, 0]]) {
        const n = deep(x + dx, y + dy);
        if (n && linked(n)) {
          e = n;
          break;
        }
      }
    }
    for (let n = e; n; n = up(n)) {
      if (!o.link && n.tagName === 'A' && n.href) {
        o.link = String(n.href.baseVal || n.href);
        o.text = (n.innerText || n.title || '').trim().slice(0, 200);
        o.box = box(n.getBoundingClientRect());
      }
      if (n.isContentEditable || /^(INPUT|TEXTAREA)$/.test(n.tagName)) o.field = 1;
    }
    let i = e && (e.tagName === 'IMG' ? e : e.querySelector && e.children.length < 6 ? e.querySelector('img') : null);
    if (!i && document.elementsFromPoint) i = document.elementsFromPoint(x, y).slice(0, 4).find(n => n.tagName === 'IMG');
    if (i && i.getBoundingClientRect().width > 24) {
      o.image = i.currentSrc || i.src;
      o.alt = i.alt || '';
      if (!o.box) o.box = box(i.getBoundingClientRect());
    }
    if (e && (e.tagName === 'VIDEO' || e.tagName === 'CANVAS')) o.other = 1;
    return JSON.stringify(o);
  };

  P.block = (x, y) => {
    const v = window.visualViewport, all = Math.min(1, innerWidth / Math.max(innerWidth, document.documentElement.scrollWidth)) * (v.width * v.scale / innerWidth);
    if (v.scale > all * 1.15) return JSON.stringify([all]);
    const p = at(x, y);
    let n = deep(p[0], p[1]);
    while (n && /^inline/.test(getComputedStyle(n).display)) n = up(n);
    const w = n ? n.getBoundingClientRect().width + 16 : innerWidth;
    return JSON.stringify([Math.max(all * 1.6, Math.min(all * 4, v.width * v.scale / w))]);
  };

  const chosen = () => {
    const a = document.activeElement;
    if (a && /^(INPUT|TEXTAREA)$/.test(a.tagName) && a.selectionStart !== null && a.selectionEnd > a.selectionStart) {
      return {t: a.value.slice(a.selectionStart, a.selectionEnd), f: 1, b: box(a.getBoundingClientRect())};
    }
    const s = getSelection();
    if (!s || s.isCollapsed || !s.rangeCount) return {t: ''};
    const r = s.getRangeAt(0), l = r.getClientRects(), all = r.getBoundingClientRect();
    if (!l.length) return {t: ''};
    return {t: s.toString(), b: box(all), s: box(l[0]), e: box(l[l.length - 1])};
  };
  P.chosen = () => JSON.stringify(chosen());
  let anchor = null;
  P.word = (x, y) => {
    [x, y] = at(x, y);
    const f = deep(x, y);
    if (f && /^(INPUT|TEXTAREA)$/.test(f.tagName)) {
      f.focus();
      if (f.value) f.select();
      return P.chosen();
    }
    const r = document.caretRangeFromPoint(x, y), s = getSelection();
    s.removeAllRanges();
    if (!r || r.startContainer.nodeType !== 3) return P.chosen();
    s.addRange(r);
    s.modify('move', 'backward', 'word');
    s.modify('extend', 'forward', 'word');
    let w = s.getRangeAt(0);
    if (w.endContainer.nodeType === 3) while (w.endOffset > w.startOffset + 1 && /\s/.test(w.endContainer.data[w.endOffset - 1])) w.setEnd(w.endContainer, w.endOffset - 1);
    const near = [...w.getClientRects()].some(b => x > b.left - 12 && x < b.right + 12 && y > b.top - 12 && y < b.bottom + 12);
    if (!near || !w.toString().trim()) s.removeAllRanges();
    else anchor = {n: w.startContainer, o: w.startOffset, n2: w.endContainer, o2: w.endOffset};
    return P.chosen();
  };
  P.hold = end => {
    const s = getSelection();
    if (!s.rangeCount) return;
    const r = s.getRangeAt(0);
    anchor = end ? {n: r.startContainer, o: r.startOffset, n2: r.startContainer, o2: r.startOffset} : {n: r.endContainer, o: r.endOffset, n2: r.endContainer, o2: r.endOffset};
  };
  P.stretch = (x, y) => {
    [x, y] = at(x, y);
    const r = document.caretRangeFromPoint(x, y);
    if (!r || !anchor) return P.chosen();
    const s = getSelection(), a = document.createRange();
    a.setStart(anchor.n, anchor.o);
    a.collapse(true);
    if (r.compareBoundaryPoints(Range.START_TO_START, a) < 0) s.setBaseAndExtent(anchor.n2, anchor.o2, r.startContainer, r.startOffset);
    else s.setBaseAndExtent(anchor.n, anchor.o, r.startContainer, r.startOffset);
    return P.chosen();
  };
  P.all = () => {
    const a = document.activeElement;
    if (a && a.select) a.select();
    else if (a && a.isContentEditable) document.execCommand('selectAll');
    else getSelection().selectAllChildren(reader ? reader.text : document.body);
    return P.chosen();
  };
  P.none = () => getSelection().removeAllRanges();
  let choosing = 0;
  document.addEventListener('selectionchange', () => {
    if (main && !choosing) choosing = setTimeout(() => (choosing = 0, say('chosen')), 60);
  });

  let found = [], foundAt = -1;
  const paint = () => {
    if (!CSS.highlights) return;
    CSS.highlights.delete('pl-found');
    CSS.highlights.delete('pl-here');
    if (!found.length) return;
    if (!document.getElementById('pl-found')) {
      const s = document.createElement('style');
      s.id = 'pl-found';
      s.textContent = '::highlight(pl-found){background:#ffe58a;color:#000}::highlight(pl-here){background:#ffb700;color:#000}';
      document.documentElement.appendChild(s);
    }
    const h = new Highlight(...found.filter((r, i) => i !== foundAt)), c = new Highlight(found[foundAt]);
    c.priority = 2;
    CSS.highlights.set('pl-found', h);
    CSS.highlights.set('pl-here', c);
  };
  P.find = what => {
    found = [];
    foundAt = -1;
    what = what.toLowerCase();
    if (what) {
      const root = reader ? reader.text : document.body, seen = new Map(), nodes = [], begins = [];
      const visible = p => {
        if (!seen.has(p)) seen.set(p, !/^(SCRIPT|STYLE|NOSCRIPT|TEMPLATE|OPTION)$/.test(p.tagName) && (!p.checkVisibility || p.checkVisibility({checkVisibilityCSS: true})));
        return seen.get(p);
      };
      const block = n => {
        let p = n.parentElement;
        while (p && /^inline/.test(getComputedStyle(p).display)) p = p.parentElement;
        return p;
      };
      const w = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
      let all = '', before = null;
      for (let n = w.nextNode(); n && nodes.length < 60000; n = w.nextNode()) {
        if (!n.data.trim() && !before || !n.parentElement || !visible(n.parentElement)) continue;
        const b = block(n);
        if (b !== before) all += '\u0001', before = b;
        begins.push(all.length);
        nodes.push(n);
        const low = n.data.toLowerCase();
        all += low.length === n.data.length ? low : n.data;
      }
      let k = 0;
      const spot = (i, end) => {
        while (k + 1 < begins.length && begins[k + 1] <= i - (end ? 1 : 0)) k++;
        return [nodes[k], Math.min(nodes[k].data.length, i - begins[k])];
      };
      for (let i = all.indexOf(what); i >= 0 && found.length < 1000; i = all.indexOf(what, i + what.length)) {
        const r = document.createRange();
        r.setStart(...spot(i));
        r.setEnd(...spot(i + what.length, true));
        if (r.getClientRects().length) found.push(r);
      }
      if (found.length) {
        foundAt = found.findIndex(r => r.getBoundingClientRect().bottom > 0);
        if (foundAt < 0) foundAt = 0;
      }
    }
    return P.findMove(0);
  };
  P.findMove = by => {
    if (found.length) {
      foundAt = (foundAt + by + found.length) % found.length;
      const r = found[foundAt], b = r.getBoundingClientRect();
      if (b.top < 60 || b.bottom > innerHeight - 90) (r.startContainer.parentElement || document.body).scrollIntoView({block: 'center', inline: 'nearest'});
      const c = r.getBoundingClientRect();
      if (c.top < 0 || c.bottom > innerHeight) scroller().scrollBy(0, c.top - innerHeight / 3);
    }
    paint();
    return JSON.stringify([found.length ? foundAt + 1 : 0, found.length]);
  };

  const playing = new Set();
  let muted = false, wasPlaying = false;
  const sounds = () => {
    for (const m of playing) if (m.paused || m.ended || !m.isConnected && !m.duration) playing.delete(m);
    const now = [...playing].some(m => muted || !m.muted && m.volume > 0);
    if (now !== wasPlaying) say('sound', wasPlaying = now);
  };
  for (const t of ['play', 'playing', 'volumechange']) on(t, e => {
    const m = real(e);
    if (m && m.pause) {
      if (!m.paused) playing.add(m);
      if (muted && !m.muted) m.muted = true;
      sounds();
    }
  });
  for (const t of ['pause', 'ended', 'emptied']) on(t, sounds);
  P.mute = m => {
    muted = m;
    for (const v of document.querySelectorAll('video,audio')) if (v.muted !== m && (!m || playing.has(v))) v.muted = m;
    sounds();
  };
  P.pause = () => {
    for (const m of document.querySelectorAll('video,audio')) if (!m.paused) m.pause();
    document.dispatchEvent(new CustomEvent('thephonemod-quiet', {detail: 1}));
  };
  P.again = () => {
    document.dispatchEvent(new CustomEvent('thephonemod-quiet', {detail: 0}));
  };

  document.addEventListener('thephonemod-share', e => typeof e.detail === 'string' && say('share', e.detail.slice(0, 4000)));
  document.addEventListener('thephonemod-mic', e => say('mic', e.detail | 0));

  const words = n => (n.textContent || '').replace(/\s+/g, ' ').trim().length;
  let judged = null, judgedFor = '';
  const JUNK = /(^|[\s_-])(ad|ads|advert\w*|banner|breadcrumb\w*|comment\w*|cookie\w*|footer|hidden|menu|meta|modal|nav\w*|newsletter|noprint|popup|promo\w*|related|share\w*|sidebar|social|sponsor\w*|subscribe|toc|toolbar|mw-editsection|infobox|navbox|hatnote|reference|references|reflist)($|[\s_-])/i;
  const junk = n => /^(NAV|ASIDE|FOOTER|FORM|DIALOG)$/.test(n.tagName) || JUNK.test(typeof n.className === 'string' ? n.className : '') || JUNK.test(n.id);
  const article = () => {
    const body = document.body;
    if (!body) return null;
    const known = new Map(), held = new Map();
    const bad = n => {
      if (!n || n === body) return false;
      if (!known.has(n)) known.set(n, n.tagName === 'A' || junk(n) || bad(n.parentElement));
      return known.get(n);
    };
    let all = 0, count = 0;
    for (const p of body.querySelectorAll('p')) {
      const l = words(p);
      if (l < 50 || bad(p)) continue;
      all += l;
      count++;
      for (let n = p.parentElement; n && n !== body; n = n.parentElement) held.set(n, (held.get(n) || 0) + l);
    }
    if (all < 700 || count < 3) return null;
    let best = body;
    for (;;) {
      const next = [...best.children].find(n => held.get(n) > all * .66);
      if (!next) break;
      best = next;
    }
    return best;
  };
  const readable = () => {
    if (document.readyState === 'loading') return false;
    const k = location.href + document.readyState;
    if (judgedFor !== k) {
      judgedFor = k;
      judged = location.pathname.length > 1 && article();
    }
    return !!judged;
  };
  const KEEP = {P: 'p', H1: 'h2', H2: 'h2', H3: 'h3', H4: 'h3', H5: 'h3', H6: 'h3', UL: 'ul', OL: 'ol', LI: 'li', BLOCKQUOTE: 'blockquote', PRE: 'pre', CODE: 'code', EM: 'em', I: 'em', STRONG: 'strong', B: 'strong', A: 'a', BR: 'br', FIGURE: 'figure', FIGCAPTION: 'figcaption', SUP: 'sup', SUB: 'sub', TABLE: 'table', TR: 'tr', TD: 'td', TH: 'th', TBODY: 'tbody', THEAD: 'thead', DL: 'dl', DT: 'dt', DD: 'dd'};
  const copy = (from, to, folded) => {
    for (const n of from.childNodes) {
      if (n.nodeType === 3) {
        to.append(n.data);
      } else if (n.nodeType === 1) {
        if (/^(SCRIPT|STYLE|NOSCRIPT|IFRAME|FORM|BUTTON|INPUT|SELECT|NAV|ASIDE|FOOTER|TEMPLATE|SVG|svg|CANVAS|OBJECT|DIALOG)$/.test(n.tagName)) continue;
        if (junk(n) || n.getAttribute('aria-hidden') === 'true') continue;
        const fold = folded || n.getAttribute('hidden') === 'until-found' || getComputedStyle(n).contentVisibility === 'hidden';
        if (fold ? getComputedStyle(n).display === 'none' : n.checkVisibility && !n.checkVisibility()) continue;
        if (n.tagName === 'IMG') {
          const src = n.currentSrc || n.src || n.dataset.src;
          if (src && (n.naturalWidth || n.width) > 90) {
            const i = document.createElement('img');
            i.src = src;
            i.alt = n.alt;
            to.append(i);
          }
          continue;
        }
        const tag = KEEP[n.tagName];
        const block = !tag && !/^inline/.test(getComputedStyle(n).display);
        const c = tag || block ? document.createElement(tag || 'div') : to;
        if (tag === 'a') c.href = n.href;
        copy(n, c, fold);
        if (c !== to && (c.textContent.trim() || c.querySelector('img') || tag === 'br')) to.append(c);
      }
    }
  };
  const PAPERS = [[0xffffff, '#fff', '#1c1c1e', '#0a66c2'], [0xf8f1e3, '#f8f1e3', '#4f321c', '#a0522d'], [0x4a4a4d, '#4a4a4d', '#e0e0e0', '#7ab8ff'], [0x121212, '#121212', '#cfcfcf', '#64a8ff']];
  P.read = (paper, size, serif) => {
    const src = reader ? null : article();
    if (!reader && !src) return false;
    if (!reader) {
      const host = document.createElement('div');
      host.style.cssText = 'all:initial;position:fixed;inset:0;z-index:2147483647;display:block';
      const root = host.attachShadow({mode: 'closed'}), style = document.createElement('style'), box = document.createElement('div'), text = document.createElement('div');
      style.textContent = ':host{all:initial}.b{position:absolute;inset:0;overflow-y:auto;overflow-x:hidden;background:var(--p);color:var(--t);font:var(--s)/1.55 var(--f);overscroll-behavior:contain}.t{padding:22px 20px 60px;max-width:680px;margin:0 auto;overflow-wrap:break-word}h1{font:700 1.65em/1.2 var(--f);margin:0 0 .3em}.by{opacity:.6;font-size:.8em;margin-bottom:1.2em;padding-bottom:1em;border-bottom:1px solid color-mix(in srgb,currentColor 25%,transparent)}h2{font-size:1.3em;line-height:1.3;margin:1.4em 0 .4em}h3{font-size:1.1em;margin:1.3em 0 .3em}p{margin:0 0 1em}img{max-width:100%;height:auto;border-radius:4px;display:block;margin:.8em auto}a{color:var(--a);text-decoration:none}blockquote{margin:1em 0;padding-left:1em;border-left:3px solid color-mix(in srgb,currentColor 30%,transparent);opacity:.85}pre,code{font:.85em ui-monospace,Consolas,monospace;white-space:pre-wrap}figure{margin:1em 0}figcaption{font-size:.78em;opacity:.65;text-align:center}ul,ol{padding-left:1.4em;margin:0 0 1em}li{margin:.25em 0}table{border-collapse:collapse;display:block;overflow-x:auto;font-size:.85em;margin:1em 0}td,th{border:1px solid color-mix(in srgb,currentColor 25%,transparent);padding:4px 8px}sup,sub{font-size:.7em}';
      box.className = 'b';
      text.className = 't';
      const h = document.createElement('h1'), by = document.createElement('div');
      const heading = document.querySelector('h1');
      h.textContent = (heading && heading.innerText.trim()) || document.title;
      const who = document.querySelector('meta[name=author]');
      by.className = 'by';
      by.textContent = location.host.replace(/^www\./, '') + (who && who.content && !/^http/.test(who.content) ? ' · ' + who.content : '');
      text.append(h, by);
      copy(src, text);
      for (const x of text.querySelectorAll('h2')) if (x.textContent.trim() === h.textContent) x.remove();
      box.append(text);
      root.append(style, box);
      document.documentElement.append(host);
      reader = {host, box, text, hold: document.documentElement.style.overflow};
      document.documentElement.style.overflow = 'hidden';
      box.addEventListener('scroll', () => P.scrolled(), {passive: true});
    }
    const c = PAPERS[paper] || PAPERS[0], s = reader.box.style;
    reader.paper = c[0];
    s.setProperty('--p', c[1]);
    s.setProperty('--t', c[2]);
    s.setProperty('--a', c[3]);
    s.setProperty('--s', size + 'px');
    s.setProperty('--f', serif ? 'Georgia,serif' : '-apple-system,"Segoe UI",Roboto,sans-serif');
    P.state();
    return true;
  };
  P.unread = () => {
    if (!reader) return;
    document.documentElement.style.overflow = reader.hold;
    reader.host.remove();
    reader = null;
    P.state();
  };

  P.top = () => scroller().scrollTo({top: 0, behavior: 'smooth'});
  P.hop = by => scroller().scrollBy({top: by, behavior: 'smooth'});
  say('here', main ? location.href : null);
  soon(0);
})();
