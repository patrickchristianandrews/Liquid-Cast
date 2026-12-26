// Page-turn engine: draws the open book with WebGL and bends the moving page around a cylinder.
const Curl = (() => {
  const VS = `attribute vec2 g;uniform vec2 view,org,size;uniform float dir,r,sheet;uniform vec2 A,n;uniform vec3 zoom;
varying vec2 p;varying vec2 at;
void main(){p=vec2(g.x*size.x,g.y*size.y);vec2 q=p;float z=0.,th=0.;
if(sheet>.5){float d=dot(n,p-A);if(d>0.){th=d/r;if(th<3.14159){q=p+n*(r*sin(th)-d);z=r*(1.-cos(th));}else{q=p+n*(-(d-3.14159*r)-d);z=2.*r;}}}
at=q;vec2 s=org+vec2(q.x*dir,q.y);
float D=view.y*2.6+view.x;vec2 c=view*.5;s=c+(s-c)*D/(D-z);
s=c+(s-c)*zoom.x+zoom.yz;
gl_Position=vec4(s.x/view.x*2.-1.,1.-s.y/view.y*2.,.5-z/(view.x+view.y)-sheet*(.0005+min(th,3.2)*.0004),1.);}`;
  const FS = `precision highp float;varying vec2 p;varying vec2 at;
uniform sampler2D front,back;uniform vec2 size;uniform float dir,r,sheet,live,single,picF,picB,hasF,hasB,alpha,shadowOn;uniform vec2 A,n;uniform vec3 paper,ink;uniform float chroma,dim;
vec3 tone(vec3 c,float pic){float l=dot(c,vec3(.3,.59,.11));vec3 t=mix(ink,paper,l)+(c-l)*chroma;return mix(t,c*dim,pic);}
void main(){float th=sheet>.5?max(dot(n,p-A)/r,0.):0.;vec2 uv=p/size;vec3 c;
if(sheet>.5&&th>1.5708){
 if(single>.5){vec3 g=texture2D(front,uv).rgb;c=mix(paper*.97,tone(g,picF),.09);}
 else c=hasB>.5?tone(texture2D(back,vec2(1.-uv.x,uv.y)).rgb,picB):paper;
}else{vec2 u=dir<0.?vec2(1.-uv.x,uv.y):uv;c=hasF>.5?tone(texture2D(front,u).rgb,picF):paper;}
float gut=p.x/size.x;float cover=1.;
c*=1.-(single>.5?.13:.30)*exp(-gut*(single>.5?38.:20.));
if(sheet>.5&&th>0.){float k=cos(min(th,3.14159));float ty=min(th/3.14159,1.);
 c*=mix(.66,1.,pow(abs(k),.8));c+=(.10*paper+.13*ink)*exp(-pow((ty-.72)*7.,2.));}
float fade=sheet>.5?1.-smoothstep(0.,1.5,th):1.;
if(shadowOn>.5&&fade>0.){
 vec2 o=vec2(at.x*dir,at.y);float dp=dot(n,o-A);
 if(sheet<.5&&dir>0.&&dp>0.){c*=1.-.42*live*exp(-max(dp-r,0.)/(r*1.1+6.));}
 float ds=3.14159*r-dp;vec2 q=o+n*(ds-dp);vec2 e=max(max(-q,q-size),0.);float dist=length(e);
 if(dp<r)c*=1.-.34*live*fade*exp(-dist/(r*.55+5.));}
gl_FragColor=vec4(c*alpha,alpha);}`;
  let gl, cv, pr, U = {}, quad, grid, gc, L = null, room, tex = new Map();
  const NX = 90, NY = 26;
  function init(c) {
    cv = c; gl = c.getContext('webgl', { alpha: true, antialias: true, premultipliedAlpha: true, preserveDrawingBuffer: true });
    if (!gl) return false; setup();
    c.addEventListener('webglcontextlost', e => { e.preventDefault(); tex.clear(); });
    c.addEventListener('webglcontextrestored', () => { setup(); size(); Curl.onrestore && Curl.onrestore(); });
    return true;
  }
  function setup() {
    pr = gl.createProgram();
    for (const [t, s] of [[gl.VERTEX_SHADER, VS], [gl.FRAGMENT_SHADER, FS]]) {
      const h = gl.createShader(t);
      gl.shaderSource(h, t === gl.VERTEX_SHADER ? 'precision highp float;' + s : s); gl.compileShader(h);
      if (!gl.getShaderParameter(h, gl.COMPILE_STATUS)) throw Error(gl.getShaderInfoLog(h)); gl.attachShader(pr, h);
    }
    gl.bindAttribLocation(pr, 0, 'g'); gl.linkProgram(pr);
    if (!gl.getProgramParameter(pr, gl.LINK_STATUS)) throw Error(gl.getProgramInfoLog(pr));
    gl.useProgram(pr); U = {};
    for (let i = 0; i < gl.getProgramParameter(pr, gl.ACTIVE_UNIFORMS); i++) { const n = gl.getActiveUniform(pr, i).name; U[n] = gl.getUniformLocation(pr, n); }
    quad = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, quad); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([0, 0, 1, 0, 0, 1, 1, 0, 1, 1, 0, 1]), gl.STATIC_DRAW);
    const a = []; for (let y = 0; y < NY; y++) for (let x = 0; x < NX; x++) { const [l, r, t, b] = [x / NX, (x + 1) / NX, y / NY, (y + 1) / NY]; a.push(l, t, r, t, l, b, r, t, r, b, l, b); }
    gc = a.length / 2; grid = gl.createBuffer(); gl.bindBuffer(gl.ARRAY_BUFFER, grid); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(a), gl.STATIC_DRAW);
    gl.enableVertexAttribArray(0); gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA); gl.depthFunc(gl.LEQUAL);
    gl.uniform1i(U.front, 0); gl.uniform1i(U.back, 1);
  }
  function size() { if (!L) return; cv.width = Math.round(L.vw * L.dpr); cv.height = Math.round(L.vh * L.dpr); gl.viewport(0, 0, cv.width, cv.height); }
  function setTex(k, canvas, pic) {
    let o = tex.get(k); if (!o) tex.set(k, o = { t: gl.createTexture() });
    gl.activeTexture(gl.TEXTURE0); gl.bindTexture(gl.TEXTURE_2D, o.t);
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, canvas);
    for (const [a, b] of [[gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE], [gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE], [gl.TEXTURE_MIN_FILTER, gl.LINEAR], [gl.TEXTURE_MAG_FILTER, gl.LINEAR]]) gl.texParameteri(gl.TEXTURE_2D, a, b);
    o.pic = pic;
  }
  const drop = k => { const o = tex.get(k); if (o) { gl.deleteTexture(o.t); tex.delete(k); } };
  function geom(t, tilt) {
    const w = L.pw, h = L.ph, r = Math.max(.01, Math.min(w * .13, w * t * .6, w * (1 - t) * .6));
    const ax = Math.max(0, w * (1 - t) - Math.PI * r / 2);
    let a = tilt * Math.min(1, t * 5) * Math.min(1, (1 - t) * 2.5); const lim = Math.atan(2 * ax / h) * .96; a = Math.max(-lim, Math.min(lim, a));
    return { r, A: [ax, h / 2], n: [Math.cos(a), Math.sin(a)] };
  }
  // s: {left,right,turn:{front,back,t,tilt}|null,zoom:[z,x,y]}; pages are numbers, null = no page there
  function draw(s) {
    if (!L || !gl || gl.isContextLost()) return;
    gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT | gl.DEPTH_BUFFER_BIT); gl.disable(gl.DEPTH_TEST);
    const T = s.turn, G = T ? geom(T.t, T.tilt) : null;
    gl.uniform2f(U.view, L.vw, L.vh); gl.uniform2f(U.org, L.ox, L.oy); gl.uniform2f(U.size, L.pw, L.ph);
    gl.uniform3fv(U.zoom, s.zoom); gl.uniform3fv(U.paper, room.paper); gl.uniform3fv(U.ink, room.ink); gl.uniform1f(U.chroma, room.chroma); gl.uniform1f(U.dim, room.dim);
    gl.uniform1f(U.single, L.double ? 0 : 1); gl.uniform1f(U.alpha, 1); gl.uniform1f(U.shadowOn, G ? 1 : 0);
    if (G) { gl.uniform1f(U.r, G.r); gl.uniform2fv(U.A, G.A); gl.uniform2fv(U.n, G.n); gl.uniform1f(U.live, Math.min(1, T.t * 6, (1 - T.t) * 6)); }
    else { gl.uniform1f(U.r, 1); gl.uniform2f(U.A, 0, 0); gl.uniform2f(U.n, 1, 0); gl.uniform1f(U.live, 0); }
    const bind = (u, k, has, pic) => { const o = tex.get(k); gl.activeTexture(gl.TEXTURE0 + u); gl.bindTexture(gl.TEXTURE_2D, o ? o.t : null); gl.uniform1f(U[has], o ? 1 : 0); gl.uniform1f(U[pic], o && o.pic ? 1 : 0); };
    const flat = (k, dir) => { if (k == null) return; gl.uniform1f(U.sheet, 0); gl.uniform1f(U.dir, dir); bind(0, k, 'hasF', 'picF'); gl.bindBuffer(gl.ARRAY_BUFFER, quad); gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0); gl.drawArrays(gl.TRIANGLES, 0, 6); };
    if (L.double) flat(s.left, -1); flat(s.right, 1);
    if (T) {
      gl.enable(gl.DEPTH_TEST); gl.uniform1f(U.sheet, 1); gl.uniform1f(U.dir, 1); if (!L.double) gl.uniform1f(U.alpha, Math.min(1, (1 - T.t) * 6));
      bind(0, T.front, 'hasF', 'picF'); if (T.back != null) bind(1, T.back, 'hasB', 'picB'); else gl.uniform1f(U.hasB, 0);
      gl.bindBuffer(gl.ARRAY_BUFFER, grid); gl.vertexAttribPointer(0, 2, gl.FLOAT, false, 0, 0); gl.drawArrays(gl.TRIANGLES, 0, gc);
    }
  }
  return { init, draw, setTex, drop, has: k => tex.has(k), keys: () => [...tex.keys()], clear: () => { for (const k of [...tex.keys()]) drop(k); }, layout: l => { L = l; size(); }, room: r => { room = r; } };
})();

// Text engine: turns PDF text into paragraphs, then sets them as large-type pages.
const Flow = (() => {
  const HEAD = /^(chapter|part|book|prologue|epilogue|introduction|preface|foreword|afterword|conclusion|appendix|acknowledg)/i;
  function lines(tc, vp) {
    const out = []; let L = null;
    for (const it of tc.items) {
      if (!it.str && !it.hasEOL) continue;
      const [a, b, , , x, y] = it.transform, sz = Math.hypot(a, b) || it.height || 10;
      if (it.str.trim()) {
        if (!L || Math.abs(L.y - y) > sz * .55 || x < L.x1 - sz * 3) { L = { x, y, sz, x1: x, t: '', n: 0 }; out.push(L); }
        else if (x - L.x1 > sz * .18 && !/\s$/.test(L.t)) L.t += ' ';
        L.t += it.str; L.x1 = x + it.width; if (sz > L.sz && it.str.trim().length > 2) L.sz = sz;
      } else if (L && it.str && !/\s$/.test(L.t)) L.t += ' ';
    }
    return out.map(l => ({ ...l, t: l.t.replace(/\s+/g, ' ').trim() })).filter(l => l.t);
  }
  // two-column pages: find the empty gutter, then read down the left side before the right
  function columns(items) { const I = items.filter(i => i.str && i.str.trim()); if (I.length < 24) return items; const B = I.map(i => ({ i, a: i.transform[4], b: i.transform[4] + i.width, y: i.transform[5] })), lo = Math.min(...B.map(b => b.a)), hi = Math.max(...B.map(b => b.b)), rows = new Set(B.map(b => Math.round(b.y / 3))).size; if (rows < 12) return items; let best = null;
    for (let k = .35; k <= .65; k += .01) { const x = lo + (hi - lo) * k, cross = new Set(B.filter(b => b.a < x - 1 && b.b > x + 1).map(b => Math.round(b.y / 3))).size; if (!best || cross < best.c) best = { x, c: cross }; } if (best.c > rows * .2) return items;
    const x = best.x, L = B.filter(b => b.b <= x + 1), Rr = B.filter(b => b.a >= x - 1), X = B.filter(b => b.a < x - 1 && b.b > x + 1), nr = z => new Set(z.map(b => Math.round(b.y / 3))).size; if (nr(L) < rows * .35 || nr(Rr) < rows * .35) return items; const wide = z => z.reduce((n, b) => n + b.b - b.a, 0) / nr(z); if (wide(L) < (x - lo) * .5 || wide(Rr) < (hi - x) * .5) return items;
    const low = z => Math.min(...z.map(b => b.a)), sh = low(Rr) - low(L), by = (p, q) => Math.abs(p.y - q.y) > 2 ? q.y - p.y : p.a - q.a, top = Math.max(...L.map(b => b.y), ...Rr.map(b => b.y)), up = X.filter(b => b.y >= top - (top - Math.min(...B.map(b => b.y))) / 2), dn = X.filter(b => !up.includes(b));
    const mv = b => ({ ...b.i, transform: [...b.i.transform.slice(0, 4), b.i.transform[4] - sh, b.i.transform[5]] }); return [...up.sort(by).map(b => b.i), ...L.sort(by).map(b => b.i), ...Rr.sort(by).map(mv), ...dn.sort(by).map(b => b.i)]; }
  const key = s => s.replace(/[\divxlc]+/gi, '#').toLowerCase();
  async function extract(doc, onp, dead) {
    const pages = [];
    for (let i = 1; i <= doc.numPages; i++) {
      if (dead()) return null;
      try { const pg = await doc.getPage(i), tc = await pg.getTextContent(); pages.push(lines({ items: columns(tc.items) })); } catch (e) { pages.push([]); } onp(i / doc.numPages);
      if (i % 8 === 0) await new Promise(r => setTimeout(r));
    }
    const cnt = {}, exact = {}; for (const p of pages) for (const l of p) { const k = Math.round(l.sz * 2) / 2; cnt[k] = (cnt[k] || 0) + l.t.length; exact[l.t] = (exact[l.t] || 0) + 1; }
    const body = +(Object.entries(cnt).sort((a, b) => b[1] - a[1])[0] || [10])[0];
    // a big printed first letter belongs to the word after it
    for (const p of pages) for (let i = 0; i < p.length - 1; i++) if (p[i].t.length === 1 && /[A-Z]/.test(p[i].t) && p[i].sz > body * 1.8) { const k = /^[a-z’']/.test(p[i + 1].t) ? i + 1 : i > 0 && /^[a-z]/.test(p[i - 1].t) ? i - 1 : -1; if (k >= 0) { p[k] = { ...p[k], t: p[i].t + p[k].t, sz: body }; p.splice(i, 1); } }
    const seen = {}; for (const p of pages) for (const l of new Set([p[0], p[p.length - 1]])) if (l) seen[key(l.t)] = (seen[key(l.t)] || 0) + 1;
    const junk = l => l && !(l.sz > body * 1.22) && !(HEAD.test(l.t) && exact[l.t] <= 2) && (/^[\s\divxlc.\-–—|]+$/i.test(l.t) && l.t.length < 9 || seen[key(l.t)] > 2 && l.t.length < 90);
    const P = []; let cur = null;
    pages.forEach((p, pi) => {
      while (p.length && junk(p[p.length - 1])) p.pop(); while (p.length && junk(p[0])) p.shift(); if (!p.length) return;
      const xs = p.map(l => l.x).sort((a, b) => a - b), left = xs[Math.floor(xs.length * .3)], right = p.map(l => l.x1).sort((a, b) => a - b)[Math.floor((p.length - 1) * .88)];
      const gaps = []; for (let i = 1; i < p.length; i++) { const g = p[i - 1].y - p[i].y; if (g > 0) gaps.push(g); } gaps.sort((a, b) => a - b); const lead = gaps[gaps.length >> 1] || body * 1.3;
      p.forEach((l, i) => {
        const pv = p[i - 1], big = l.sz > body * 1.22, h = l.t.length < 110 && (big || HEAD.test(l.t) && l.t.length < 60 && l.x1 - l.x < (right - left) * .85) ? 1 : 0;
        const ended = !cur || /[.!?:;"”’)\]]$/.test(cur.t); let nw = !cur;
        if (cur) {
          if (h !== cur.h) nw = true;
          else if (h) nw = !pv || pv.y - l.y > lead * 2.4 || i === 0;
          else if (i === 0) nw = ended && (l.x > left + body * .7 || /^["“A-Z]/.test(l.t) && cur.short);
          else nw = pv.y - l.y > lead * 1.45 || l.x > left + body * .8 && pv.x <= left + body * .8 && ended || pv.x1 < right - (right - left) * .22 && ended || /^[•●▪◦]/.test(l.t);
        }
        if (nw) P.push(cur = { t: l.t, h, p: pi });
        else if (/[a-z]-$/.test(cur.t) && /^[a-z]/.test(l.t)) cur.t = cur.t.slice(0, -1) + l.t; else cur.t += ' ' + l.t;
        cur.short = l.x1 < right - (right - left) * .15;
      });
    });
    return P.map(({ t, h, p }) => ({ t, h, p }));
  }
  const mc = document.createElement('canvas').getContext('2d');
  // styles: 1 italic, 2 bold. h: 1 chapter title, 2 smaller heading
  const face = (F, h, st) => { const o = F.o; return h === 1 ? `600 ${Math.round(o.fs * 1.45)}px ${o.font}` : h === 2 ? `600 ${Math.round(o.fs * 1.14)}px ${o.font}` : `${st & 1 ? 'italic ' : ''}${st & 2 ? 700 : 400} ${o.fs}px ${o.font}`; };
  // split part of a line into runs that share one style
  function runs(l, a, b) { if (!l.s) return [[l.t.slice(a, b), 0]]; const o = []; let k = a; for (const [x, y, st] of l.s) { if (y <= k || x >= b) continue; if (x > k) o.push([l.t.slice(k, x), 0]); o.push([l.t.slice(Math.max(k, x), Math.min(b, y)), st]); k = Math.min(b, y); } if (k < b) o.push([l.t.slice(k, b), 0]); return o; }
  function paginate(P, o, imgs = {}) { // o: w,h,fs,font,lh
    const F = { o, imgs }, m = F.m = Math.max(20, Math.min(o.w * .1, 64)), W = o.w - 2 * m, top = Math.max(40, o.h * .065), bot = o.h - Math.max(38, o.h * .055), LH = o.fs * o.lh;
    const cache = {}; const meas = (w, h, st) => { const k = h * 4 + st, c = cache[k] ||= {}; let v = c[w]; if (v === undefined) { const f = face(F, h, st); if (meas.f !== f) mc.font = meas.f = f; v = c[w] = mc.measureText(w).width; } return v; };
    const pages = F.pages = []; let pg = null, y = 0, off = 0, title = '';
    const fresh = (q, of) => { pg = { L: [], off: of, src: q.p, title }; pages.push(pg); y = top; };
    P.forEach((q, qi) => {
      const h = q.h, pv = P[qi - 1];
      if (q.im) { const I = imgs[q.im]; if (I) { const H = bot - top, k = Math.min(W / I.w, H * .92 / I.h, I.w < 160 ? 1 : 9), w = I.w * k, hh = I.h * k; if (pg && y > top) y += LH * .35; if (!pg || q.b || y + hh > bot) fresh(q, off); pg.L.push({ im: q.im, x: (W - w) / 2, y: y + hh, w, ih: hh, t: '', h: 0, off }); y += hh + LH * .5; } else if (!pg) fresh(q, off); off += 1; return; }
      const lh = h === 1 ? o.fs * 1.45 * 1.22 : h ? o.fs * 1.14 * 1.3 : LH;
      if (h === 1) { title = q.t; if (!pg || q.b || pv?.h !== 1 || y + lh * 2 > bot) { fresh(q, off); y = top + o.h * .1; } } else if (!pg || q.b) fresh(q, off); else if (h) { y += LH * .7; if (y + lh + LH * 2 > bot) fresh(q, off); }
      const first = !h && qi && pv.h === 1, bx = q.q ? o.fs * 1.4 : 0, WW = W - bx, ind = h || first || q.c || q.n || pv?.h ? 0 : o.fs * 1.3; if (first) y += LH * .8; if (q.q && !pv?.q) y += LH * .4; if (!q.q && pv?.q) y += LH * .4;
      let ws = q.t.split(' '), line = [], x = ind, so = off, pos = off, cap = 0, capL = 0;
      const sty = p => { if (q.s) for (const [a, b, st] of q.s) if (p >= a && p < b) return st; return 0; };
      if (first && q.t.length > 170 && !q.c && !q.q && /^[A-Z]/.test(q.t) && y + LH * 3 < bot) { mc.font = meas.f = `600 ${Math.round(LH * 3.4)}px ${o.font}`; const cw = mc.measureText(q.t[0]).width; pg.L.push({ x: 0, y: y + LH * 2.74, t: q.t[0], h: 0, cap: Math.round(LH * 3.4), off }); cap = cw + o.fs * .32; capL = 3; ws[0] = ws[0].slice(1); pos = so = off + 1; if (!ws[0]) { ws.shift(); pos = so = off + 2; } x = cap; }
      const flush = () => { if (!line.length) return; if (y + lh > bot) fresh(q, so); const t = line.map(a => a.w).join(' '), l = { x: bx + line[0].x0, y: y + lh * .74, t, h, off: so }, a0 = so - off; if (q.s && !h) { const s = q.s.filter(z => z[1] > a0 && z[0] < a0 + t.length).map(z => [Math.max(0, z[0] - a0), Math.min(t.length, z[1] - a0), z[2]]); if (s.length) l.s = s; } if (q.c) l.x = Math.max(0, (W - wid(F, l, t)) / 2); meas.f = ''; pg.L.push(l); y += lh; line = []; if (capL) capL--; x = capL ? cap : 0; };
      for (let w of ws) {
        const st = h ? 0 : sty(pos - off), sp = meas(' ', h, st); let ww = meas(w, h, st);
        while (ww > WW) { let k = w.length - 1; while (k > 1 && meas(w.slice(0, k), h, st) > WW - x) k--; if (!line.length) so = pos; line.push({ w: w.slice(0, k), x0: line.length ? 0 : x }); flush(); pos += k; w = w.slice(k); ww = meas(w, h, st); }
        if (line.length && x + ww > WW) flush(); if (!line.length) so = pos;
        line.push({ w, x0: x }); x += ww + sp; pos += w.length + 1;
      }
      flush(); off += q.t.length + 1; if (h === 2) y += LH * .25;
    });
    return F;
  }
  // highlighted ranges are [start,end] offsets into the whole text; s is always the start of l.t up to some point
  const span = (F, l, a, b) => { if (l.cap) { mc.font = `600 ${l.cap}px ${F.o.font}`; return mc.measureText(l.t.slice(a, b)).width; } let w = 0; for (const [t, st] of runs(l, a, b)) { mc.font = face(F, l.h, st); w += mc.measureText(t).width; } return w; };
  const wid = (F, l, s) => span(F, l, 0, s.length);
  function hit(F, i, x, y) { const pg = F.pages[i]; let b = null, bd = 1e9; for (const l of pg.L) { if (l.cap || l.im) continue; const d = Math.abs(l.y - F.o.fs * .35 - y); if (d < bd) { bd = d; b = l; } } if (!b || bd > F.o.fs * 1.6) return null; let k = 0; while (k < b.t.length && F.m + b.x + span(F, b, 0, k + 1) < x) k++; return b.off + Math.min(k, b.t.length - 1); }
  // pictures are decoded just before their page is drawn; at night they are flipped so the dark page flips them back
  async function ready(F, i, night) { const out = {}; for (const l of F.pages[i].L) if (l.im) { const u = URL.createObjectURL(F.imgs[l.im].blob); try { const im = new Image(); im.src = u; await im.decode(); const k = Math.min(1, 1600 / Math.max(F.imgs[l.im].w, F.imgs[l.im].h)), c = document.createElement('canvas'); c.width = Math.max(1, Math.round(F.imgs[l.im].w * k)); c.height = Math.max(1, Math.round(F.imgs[l.im].h * k)); const g = c.getContext('2d'); g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height); g.drawImage(im, 0, 0, c.width, c.height);
      if (night) { const D = g.getImageData(0, 0, c.width, c.height), d = D.data; for (let p = 0; p < d.length; p += 4) { const L = d[p] * .3 + d[p + 1] * .59 + d[p + 2] * .11, n = 255 - 2 * L; d[p] += n; d[p + 1] += n; d[p + 2] += n; } g.putImageData(D, 0, 0); } out[l.im] = c; } catch {} finally { URL.revokeObjectURL(u); } } return out; }
  function paint(F, i, n, scale, hl, marks = [], pics = {}) {
    const { o, m } = F, pg = F.pages[i], c = document.createElement('canvas'); c.width = Math.round(o.w * scale); c.height = Math.round(o.h * scale);
    const g = c.getContext('2d'); g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height); g.scale(c.width / o.w, c.height / o.h); g.textBaseline = 'alphabetic'; const back = (l, a, b, col, h) => { g.fillStyle = col; g.fillRect(m + l.x + span(F, l, 0, a) - 2, l.y - h * .77, span(F, l, a, b) + 4, h); };
    for (const l of pg.L) {
      if (l.im) { if (pics[l.im]) g.drawImage(pics[l.im], m + l.x, l.y - l.ih, l.w, l.ih); continue; }
      const H = l.cap ? l.cap * .8 : o.fs * (l.h === 1 ? 1.8 : 1.35);
      for (const [a, b, ink] of marks) { const s = Math.max(0, a - l.off), e = Math.min(l.t.length, b - l.off); if (e > s) back(l, s, e, ink, H); }
      if (hl) { const s = l.t.toLowerCase().replace(/[‘’]/g, "'").replace(/[“”]/g, '"'); let k = -1; while ((k = s.indexOf(hl, k + 1)) >= 0) back(l, k, k + hl.length, '#ffc2b8', H); }
      g.fillStyle = '#141414'; if (l.cap) { g.font = `600 ${l.cap}px ${o.font}`; g.fillText(l.t, m + l.x, l.y); continue; }
      let x = m + l.x; for (const [t, st] of runs(l, 0, l.t.length)) { g.font = face(F, l.h, st); g.fillText(t, x, l.y); x += g.measureText(t).width; }
    }
    g.fillStyle = '#4a4a4a'; g.font = '500 13px Figtree,sans-serif'; g.textAlign = 'center'; g.fillText(n, o.w / 2, o.h - 16);
    return c;
  }
  const rects = (F, i, a, b) => F.pages[i].L.filter(l => !l.cap && !l.im && b > l.off && a < l.off + l.t.length).map(l => { const s = Math.max(0, a - l.off), e = Math.min(l.t.length, b - l.off), h = F.o.fs * (l.h === 1 ? 1.8 : 1.35); return [F.m + l.x + span(F, l, 0, s) - 2, l.y - h * .77, span(F, l, s, e) + 4, h]; });
  return { extract, paginate, paint, hit, rects, ready };
})();
