// EPUB books: unzip, follow the book's own order, and turn its pages into paragraphs and pictures.
const Epub = (() => {
  const dec = b => { const s = new TextDecoder().decode(b); const m = /^[^>]*encoding=["']([\w-]+)["']/.exec(s.slice(0, 120)); if (m && !/utf-?8/i.test(m[1])) try { return new TextDecoder(m[1]).decode(b); } catch {} return s; };
  const join = (base, href) => { const o = []; for (const p of (href.startsWith('/') ? href : base.replace(/[^/]*$/, '') + href).split('/')) p === '..' ? o.pop() : p && p !== '.' && o.push(p); return o.join('/'); };
  const uri = s => { try { return decodeURIComponent(s); } catch { return s; } };
  const xml = s => { let d = new DOMParser().parseFromString(s, 'application/xml'); if (d.getElementsByTagName('parsererror').length) d = null; return d; };
  function page(s) { const d = new DOMParser().parseFromString(s, 'application/xhtml+xml'); if (!d.getElementsByTagName('parsererror').length) return d; return new DOMParser().parseFromString(s.replace(/<(?!(?:br|hr|img|image|link|meta|input|col|area|wbr)\b)([a-z][\w:]*)((?:\s[^<>]*?)?)\/>/gi, '<$1$2></$1>'), 'text/html'); }
  const all = (d, n) => [...d.getElementsByTagName('*')].filter(e => e.localName === n), one = (d, n) => all(d, n)[0];
  const MIME = { jpg: 'image/jpeg', jpeg: 'image/jpeg', png: 'image/png', gif: 'image/gif', webp: 'image/webp', svg: 'image/svg+xml' };
  const BLOCK = new Set('p div section article header footer main aside blockquote ul ol li dl dt dd table tbody thead tr figure figcaption h1 h2 h3 h4 h5 h6 pre address center hr body'.split(' '));
  async function size(blob) { const u = URL.createObjectURL(blob); try { const i = new Image(); i.src = u; await i.decode(); return [i.naturalWidth || 600, i.naturalHeight || 800]; } catch { return null; } finally { URL.revokeObjectURL(u); } }
  async function parse(buf, onp = () => {}) {
    const Z = fflate.unzipSync(new Uint8Array(buf), { filter: f => !/\.(ttf|otf|woff2?|mp3|m4a|mp4|ogg|css|js)$/i.test(f.name) && f.originalSize < 6e7 }), low = {}; for (const k in Z) low[k.toLowerCase()] = k;
    const get = p => Z[p] || Z[low[p.toLowerCase()]], txt = p => { const b = get(p); return b ? dec(b) : ''; };
    const lock = txt('META-INF/encryption.xml'); if (lock && /EncryptionMethod/.test(lock) && [...lock.matchAll(/Algorithm=["']([^"']+)/g)].some(m => !/embedding|RC$|obfuscation/i.test(m[1]))) throw Object.assign(Error('locked'), { locked: true });
    const con = xml(txt('META-INF/container.xml')), root = con && one(con, 'rootfile')?.getAttribute('full-path') || Object.keys(Z).find(k => /\.opf$/i.test(k)); if (!root) throw Error('no book inside');
    const opf = xml(txt(root)) || page(txt(root)), man = {}; for (const i of all(opf, 'item')) man[i.getAttribute('id')] = { path: join(root, uri(i.getAttribute('href') || '')), type: i.getAttribute('media-type') || '', prop: i.getAttribute('properties') || '' };
    const items = Object.values(man), title = (one(opf, 'title')?.textContent || '').trim(), author = all(opf, 'creator').map(c => c.textContent.trim()).filter(Boolean).slice(0, 2).join(' and ');
    const blob = p => { const b = get(p), t = MIME[p.split('.').pop().toLowerCase()]; return b && t ? new Blob([b], { type: t }) : null; };
    const cid = all(opf, 'meta').find(m => m.getAttribute('name') === 'cover')?.getAttribute('content'); let cp = items.find(i => /cover-image/.test(i.prop))?.path || man[cid]?.path || items.find(i => /^image/.test(i.type) && /cover/i.test(i.path))?.path; if (cp && !blob(cp)) cp = null;
    const nav = items.find(i => /\bnav\b/.test(i.prop))?.path, ncx = (man[one(opf, 'spine')?.getAttribute('toc')] || items.find(i => /ncx/.test(i.type)))?.path;
    const spine = all(opf, 'itemref').filter(r => r.getAttribute('linear') !== 'no').map(r => man[r.getAttribute('idref')]?.path).filter(p => p && get(p));
    const P = [], at = {}, pics = {};
    for (let s = 0; s < spine.length; s++) {
      const path = spine[s]; if (path === nav && spine.length > 1) continue; const d = page(txt(path)), body = one(d, 'body') || d.documentElement; if (!body) continue; const n0 = P.length; at[path] = n0; let T = '', S = [], brk = false, seenText = false;
      const flush = o => { const t = T.trimEnd(); if (t) { const q = { t, h: o.h || 0, p: s + 1 }; if (S.length) q.s = S.filter(x => x[0] < t.length).map(x => [x[0], Math.min(x[1], t.length), x[2]]); if (o.c) q.c = 1; if (o.q) q.q = 1; if (brk) q.n = 1; if (P.length === n0) q.b = 1; if (!q.h) seenText = true; P.push(q); } T = ''; S = []; brk = false; };
      const add = (t, st) => { t = t.replace(/[\s\u00a0]+/g, ' '); if (!T || /\s$/.test(T)) t = t.trimStart(); if (!t) return; const a = T.length; T += t; if (st) { const l = S[S.length - 1]; l && l[1] === a && l[2] === st ? l[1] = T.length : S.push([a, T.length, st]); } };
      const pic = (href, o) => { const p = join(path, uri(href)); if (/^data:/.test(href) || !get(p)) return; if (P.length === 0 && p === cp) return; flush(o); pics[p] = 1; const q = { t: '', h: 0, p: s + 1, im: p }; if (P.length === n0) q.b = 1; P.push(q); };
      const walk = (e, o) => { for (const c of e.childNodes) { if (c.nodeType === 3 || c.nodeType === 4) { add(c.nodeValue, o.st); continue; } if (c.nodeType !== 1) continue; const n = c.localName.toLowerCase(); if (/^(script|style|head|title|template|audio|video|math)$/.test(n) || c.hasAttribute('hidden')) continue; const id = c.getAttribute('id') || (n === 'a' && c.getAttribute('name')); const B = BLOCK.has(n); if (B) flush(o); if (id) at[path + '#' + id] = P.length;
        if (n === 'br') { flush(o); brk = true; continue; } if (n === 'hr') { P.push({ t: '* * *', h: 0, p: s + 1, c: 1 }); continue; } if (n === 'img') { pic(c.getAttribute('src') || '', o); continue; } if (n === 'image') { pic(c.getAttribute('href') || c.getAttributeNS('http://www.w3.org/1999/xlink', 'href') || c.getAttribute('xlink:href') || '', o); continue; }
        const css = c.getAttribute('style') || '', k = { ...o }; if (/^(i|em|cite|dfn|var)$/.test(n) || /italic/.test(css)) k.st = (o.st || 0) | 1; if (/^(b|strong)$/.test(n)) k.st = (o.st || 0) | 2; if (n === 'center' || /text-align:\s*center/.test(css)) k.c = 1; if (n === 'blockquote') k.q = 1;
        const H = /^h([1-6])$/.exec(n); if (H) { k.h = !seenText || H[1] < 3 ? 1 : 2; k.st = 0; } if (n === 'li') add(e.localName === 'ol' ? [...e.children].indexOf(c) + 1 + '. ' : '• ', 0); if ((n === 'td' || n === 'th') && T) add('   ·   ', 0);
        walk(c, k); if (B) { if (H && P.length > n0 && T && /\n/.test(T)) T = T.replace(/\s+/g, ' '); flush(k); } } };
      walk(body, {}); flush({}); onp((s + 1) / spine.length); if (s % 12 === 0) await new Promise(r => setTimeout(r));
    }
    // contents list
    const ch = [], go = (href, base) => { const [f, h] = href.split('#'), p = f ? join(base, uri(f)) : base; return at[p + (h ? '#' + uri(h) : '')] ?? at[p]; }, put = (t, i, d) => { t = t.replace(/\s+/g, ' ').trim(); if (t && i !== undefined && P.length) ch.push({ title: t, i: Math.min(i, P.length - 1), d }); };
    if (nav) { const d = page(txt(nav)), N = all(d, 'nav'), t = N.find(x => /toc/.test(x.getAttribute('epub:type') || x.getAttributeNS('http://www.idpf.org/2007/ops', 'type') || '')) || N[0]; const run = (ol, k) => { for (const li of ol?.children || []) { const a = [...li.children].find(x => x.localName === 'a'); if (a) put(a.textContent, go(a.getAttribute('href') || '', nav), k); const sub = [...li.children].find(x => x.localName === 'ol'); if (sub && k < 2) run(sub, k + 1); } }; if (t) run([...t.children].find(x => x.localName === 'ol'), 0); }
    if (!ch.length && ncx) { const d = xml(txt(ncx)); const run = (e, k) => { for (const n of e.children) if (n.localName === 'navPoint') { const c = [...n.children].find(x => x.localName === 'content'); put(one(n, 'text')?.textContent || '', c ? go(c.getAttribute('src') || '', ncx) : undefined, k); if (k < 2) run(n, k + 1); } }; const m = d && one(d, 'navMap'); if (m) run(m, 0); }
    ch.sort((a, b) => a.i - b.i); const imgs = {}; for (const p in pics) { const b = blob(p), z = b && await size(b); if (z) imgs[p] = { blob: b, w: z[0], h: z[1] }; }
    const paras = P.filter(q => !q.im || imgs[q.im]); if (paras.length !== P.length) { const map = new Map(paras.map((q, i) => [q, i])); for (const c of ch) { let k = c.i; while (k < P.length - 1 && !map.has(P[k])) k++; c.i = map.get(P[k]) ?? 0; } }
    if (!paras.length) throw Error('empty book'); return { title, author, cover: cp ? blob(cp) : null, data: { v: 1, paras, chapters: ch, imgs } };
  }
  return { parse };
})();
