// Runs in the page's own world before its scripts
(() => {
  const tell = (what, detail) => document.dispatchEvent(new CustomEvent('thephonemod-' + what, {detail}));
  const instead = (o, name, f) => {
    const old = o[name];
    o[name] = typeof old === 'function' ? new Proxy(old, {apply: (t, self, args) => f(old.bind(self), ...args)}) : f.bind(null, null);
  };

  instead(window, 'open', (open, url, name) => {
    if (name === '_self' || name === '_top' || name === '_parent') return open(url, name);
    const go = u => {
      const to = new URL(u, document.baseURI).href;
      if (!/^about:blank/.test(to)) open(to, '_blank');
    };
    if (url) go(url);
    const where = {assign: go, replace: go, get href() { return url || 'about:blank'; }, set href(u) { go(u); }};
    return {
      closed: false, close() { this.closed = true; }, focus() {}, blur() {}, postMessage() {}, opener: null,
      document: {write() {}, close() {}, open() {}, body: {}},
      get location() { return where; }, set location(u) { go(u); }
    };
  });

  // Suspend WebAudio while Safari isn't visible
  if (window.AudioContext) {
    const live = new Set();
    let quiet = [];
    window.AudioContext = new Proxy(AudioContext, {construct: (t, a, n) => {
      const c = Reflect.construct(t, a, n);
      live.add(new WeakRef(c));
      return c;
    }});
    if (window.webkitAudioContext) window.webkitAudioContext = window.AudioContext;
    document.addEventListener('thephonemod-quiet', e => {
      if (e.detail) {
        for (const r of live) {
          const c = r.deref();
          if (!c || c.state === 'closed') live.delete(r);
          else if (c.state === 'running' && !(window.__plmic && window.__plmic.ctx === c)) quiet.push(c), c.suspend();
        }
      } else {
        for (const c of quiet) c.resume().catch(() => 0);
        quiet = [];
      }
    });
  }

  const share = {
    share: data => {
      if (!data || !data.url && !data.text && !data.title) return Promise.reject(new TypeError('Nothing to share'));
      tell('share', JSON.stringify({url: data.url === undefined ? '' : new URL(data.url, document.baseURI).href, text: String(data.text || ''), title: String(data.title || '')}));
      return Promise.resolve();
    },
    canShare: data => !!data && !data.files && !!(data.url || data.text || data.title)
  };
  for (const k in share) Object.defineProperty(Navigator.prototype, k, {value: share[k], configurable: true, writable: true});

  const media = navigator.mediaDevices;
  if (!media || window.__plmic) return;
  const M = {asked: [], queue: [], queued: 0, off: 0, live: [], ctx: null, dest: null, started: false};
  Object.defineProperty(window, '__plmic', {value: M});
  const list = media.enumerateDevices ? media.enumerateDevices.bind(media) : () => Promise.resolve([]);
  media.getUserMedia = c => {
    c = c || {};
    if (c.video) return Promise.reject(new DOMException('The phone browser has no camera', 'NotAllowedError'));
    if (!c.audio) return Promise.reject(new TypeError('audio or video is required'));
    return new Promise((yes, no) => {
      M.asked.push([yes, no]);
      tell('mic', 1);
    });
  };
  media.enumerateDevices = () => list().then(l => {
    l = l.filter(d => d.kind !== 'audioinput' && d.kind !== 'videoinput');
    const d = {deviceId: 'default', kind: 'audioinput', label: M.ctx ? 'The Phone Mod microphone' : '', groupId: 'thephonemod'};
    l.push({...d, toJSON: () => d});
    return l;
  });
  const build = () => {
    if (M.ctx) return;
    const x = M.ctx = new AudioContext({sampleRate: 48000}), sp = M.sp = x.createScriptProcessor(2048, 1, 1), z = x.createGain();
    M.dest = x.createMediaStreamDestination();
    sp.onaudioprocess = ev => {
      const o = ev.outputBuffer.getChannelData(0);
      let i = 0;
      if (!M.started && M.queued >= 4800) M.started = true;
      while (M.started && i < o.length && M.queue.length) {
        const a = M.queue[0], n = Math.min(a.length - M.off, o.length - i);
        o.set(a.subarray(M.off, M.off + n), i);
        i += n;
        M.off += n;
        M.queued -= n;
        if (M.off >= a.length) M.queue.shift(), M.off = 0;
      }
      if (i < o.length) o.fill(0, i), M.started = false;
    };
    sp.connect(M.dest);
    z.gain.value = 0;
    sp.connect(z);
    z.connect(x.destination);
    if (x.resume) x.resume();
    setInterval(() => {
      const n = M.live.length;
      M.live = M.live.filter(t => t.readyState === 'live');
      if (n && !M.live.length) tell('mic', 0);
    }, 500);
  };
  M.ok = () => {
    build();
    for (const e of M.asked.splice(0)) {
      const t = M.dest.stream.getAudioTracks()[0].clone();
      M.live.push(t);
      e[0](new MediaStream([t]));
    }
    tell('mic', 2);
  };
  M.no = () => {
    for (const e of M.asked.splice(0)) e[1](new DOMException('Permission denied', 'NotAllowedError'));
    tell('mic', M.live.length ? 2 : 0);
  };
  M.push = b => {
    if (!M.ctx) return;
    const s = atob(b), n = s.length >> 1, f = new Float32Array(n);
    for (let k = 0; k < n; k++) {
      let v = s.charCodeAt(2 * k) | s.charCodeAt(2 * k + 1) << 8;
      if (v > 32767) v -= 65536;
      f[k] = v / 32768;
    }
    M.queue.push(f);
    M.queued += n;
    while (M.queued > 24000 && M.queue.length > 1) M.queued -= M.queue.shift().length - M.off, M.off = 0;
  };
})();
