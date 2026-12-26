// What the phone and tablet versions add: installing, the back button, books sent from other apps, scanning a square, and updates.
{
const $ = i => document.getElementById(i), el = (t, p = {}, ...k) => { const e = Object.assign(document.createElement(t), p); e.append(...k); return e; }, R = window.reader, N = window.LRNative;
const ios = !N && (/iPhone|iPad|iPod/.test(navigator.userAgent) || navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1), pad = ios && !/iPhone|iPod/.test(navigator.userAgent);
const home = navigator.standalone === true || matchMedia('(display-mode: standalone)').matches;
Object.assign(LR, { ios, home }); if (ios && home) document.documentElement.classList.add('home');

/* ---- installing from the website ---- */
const LS = { get: k => { try { return localStorage.getItem('lr.' + k); } catch { return null; } }, set: (k, v) => { try { localStorage.setItem('lr.' + k, v); } catch {} } };
const some = () => R.books.some(b => b.kind !== 'text'); let offer = null; const card = $('install');
const showCard = () => {
  if (N || home || LS.get('noinstall') || !(ios || offer)) return card.hidden = true;
  const x = el('button', { className: 'x', textContent: 'Not now', onclick: () => { LS.set('noinstall', '1'); card.hidden = true; } });
  if (ios) card.replaceChildren(el('div', {}, el('b', { textContent: `Put Liquid Reader on your ${pad ? 'iPad' : 'iPhone'}` }), el('span', { textContent: 'It opens like any other app, full screen, and works without internet. ' + (some() ? 'Your books can come with you.' : 'Do this before you add books: Safari can erase books kept in the browser after about a week without a visit.') })), el('button', { className: 'main', textContent: 'Show me how', onclick: how }), x);
  else card.replaceChildren(el('div', {}, el('b', { textContent: 'Install Liquid Reader' }), el('span', { textContent: 'It opens like any other app and works without internet.' })), el('button', { className: 'main', textContent: 'Install', onclick: async () => { const o = offer; offer = null; card.hidden = true; try { await o.prompt(); } catch {} } }), x);
  card.hidden = false;
};
const SHARE = '<svg class="i" viewBox="0 0 24 24" aria-hidden="true"><path d="M12 15V3M8 6.500L12 2.500l4 4M7 10H5v11h14V10h-2"/></svg>', PLUS = '<svg class="i" viewBox="0 0 24 24" aria-hidden="true"><rect x="3.500" y="3.500" width="17" height="17" rx="4"/><path d="M12 8v8M8 12h8"/></svg>';
function how() {
  const ua = navigator.userAgent, other = /CriOS|FxiOS|EdgiOS|OPT\/|OPiOS|Brave|DuckDuckGo/.test(ua), v = /iPhone OS (\d+)_(\d+)/.exec(ua), inside = !other && !/Safari\//.test(ua) || /GSA\/|FBAN|FBAV|Instagram|Line\//.test(ua);
  if (inside || other && v && +v[1] + v[2] / 100 < 16.04) { const d = $('dlg'), say = el('p', { className: 'fine' }); say.setAttribute('role', 'status'); d.replaceChildren(el('h2', { textContent: 'Open this page in Safari first' }), el('p', { textContent: 'This browser can’t put apps on your Home Screen. Copy the link, open Safari, paste it into the address bar, then tap “Show me how” again.' }), say, el('div', { className: 'bs' }, el('button', { textContent: 'Close', onclick: () => d.close() }), el('button', { className: 'main', textContent: 'Copy link', onclick: async () => { const u = location.origin + location.pathname; try { await navigator.clipboard.writeText(u); say.textContent = 'Copied.'; } catch { say.textContent = u; } } }))); d.onclose = null; if (!d.open) d.showModal(); return; }
  const d = $('dlg'), step = (icon, t, s) => { const i = el('i', { innerHTML: icon }); return el('li', {}, i, el('div', {}, el('b', { textContent: t }), el('span', { textContent: s }))); };
  d.replaceChildren(el('h2', { textContent: 'Add it to your Home Screen' }), el('ol', { className: 'steps' },
    step(SHARE, 'Tap Share', other ? 'It’s beside the address. If you don’t see it, open the browser’s menu first.' : pad ? 'It’s at the top of the screen, near the address.' : 'Look for this picture at the bottom or top of the screen. If you don’t see it, tap the three dots first.'),
    step(PLUS, 'Tap Add to Home Screen', 'You may need to scroll down, or tap More, to find it.'),
    step('<img src="icon-180.png" alt="">', 'Tap Add', 'If you see “Open as Web App”, leave it on. Then open Liquid Reader from its new icon and add your books there.')),
    el('p', { className: 'fine', textContent: some() ? 'To bring your books: tap “Read on another device”, then “Save a file”. In the new app, tap “Read on another device”, then “Open a file”.' : 'Books added here in the browser stay in the browser. The app on your Home Screen starts with its own empty shelf.' }),
    el('div', { className: 'bs' }, el('button', { className: 'main', textContent: 'Got it', onclick: () => d.close() })));
  d.onclose = null; if (!d.open) d.showModal(); d.querySelector('.main').focus({ preventScroll: true }); d.scrollTop = 0; }
LR.how = how;
addEventListener('beforeinstallprompt', e => { e.preventDefault(); offer = e; showCard(); }); addEventListener('appinstalled', () => { offer = null; card.hidden = true; }); R.booted.then(() => { showCard(); new MutationObserver(showCard).observe($('shelf'), { childList: true }); });

/* ---- scanning a square with this app's own camera ---- */
let lib; const jsqr = () => lib ||= new Promise((ok, no) => { if (window.jsQR) return ok(); const s = el('script', { src: 'jsqr.js', onload: ok, onerror: () => { lib = null; no(Error('jsqr')); } }); document.head.append(s); });
LR.scan = async found => {
  if (N?.scan) { $('dlg').open && $('dlg').close(); const s = await N.scan().catch(() => ''), m = /#at=([\w-]+)$/.exec(s || ''); if (m) found(m[1]); else if (s === 'denied') R.toast('To scan, allow the camera for Liquid Reader in Settings.', null, null, 7000); return; }
  const d = $('dlg'), v = el('video', { muted: true, playsInline: true, className: 'cam' }), say = el('p', { textContent: 'Starting the camera…' }); v.setAttribute('playsinline', ''); say.setAttribute('role', 'status'); let on = true, s = null;
  const stop = () => { on = false; s?.getTracks().forEach(t => t.stop()); s = null; };
  d.replaceChildren(el('h2', { textContent: 'Scan the square' }), v, say, el('div', { className: 'bs' }, el('button', { textContent: 'Cancel', onclick: () => d.close() }))); d.onclose = stop; if (!d.open) d.showModal();
  try { const m = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'environment', width: { ideal: 1280 } }, audio: false }); s = m; await jsqr(); if (!on) { m.getTracks().forEach(t => t.stop()); return; } s = m; v.srcObject = m; await v.play(); }
  catch (e) { stop(); v.hidden = true; say.textContent = e?.name === 'NotAllowedError' ? 'Liquid Reader needs your permission to use the camera. You can allow it in your settings, then try again.' : 'The camera couldn’t start on this device. You can use “Save a file” on the other device instead, then “Open a file” here.'; return; }
  say.textContent = 'Hold the square inside the picture.'; const c = el('canvas'), g = c.getContext('2d', { willReadFrequently: true });
  const look = () => { if (!on) return; const w = v.videoWidth, h = v.videoHeight; if (w && h && v.readyState > 1) { const k = Math.min(1, 640 / Math.max(w, h)); c.width = w * k; c.height = h * k; g.drawImage(v, 0, 0, c.width, c.height); const p = g.getImageData(0, 0, c.width, c.height), q = jsQR(p.data, c.width, c.height, { inversionAttempts: 'dontInvert' }), m = q && /#at=([\w-]+)$/.exec(q.data); if (m) { d.onclose = null; stop(); d.close(); found(m[1]); return; } if (q?.data) say.textContent = 'That isn’t a Liquid Reader square.'; } setTimeout(look, 120); }; look();
};

/* ---- only inside the phone and tablet apps ---- */
if (N) {
  LR.back = () => { const d = $('dlg'); if (d.open) { d.close(); return true; } if (!$('busy').hidden) { if (!$('busyX').hidden) $('busyX').click(); return true; } if (!$('read').hidden) { dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' })); return true; } if (!$('ear').hidden) { Ear.hide(); return true; } if (!$('find').hidden) { Find.back(); return true; } return false; };
  LR.key = k => Ear.key(k); LR.seek = t => Ear.seek(t); LR.unplugged = () => { R.quiet(); Ear.pause(); };
  // a link shared from the browser is shown first, so nothing is fetched until the reader says so
  LR.link = u => line = line.then(async () => { await R.booted; if (!$('read').hidden) R.shut(); if ($('dlg').open) $('dlg').close(); if (!$('ear').hidden) Ear.hide(); Find.show(); Find.paste(u); });
  const sure = () => new Promise(r => { const d = $('dlg'); let y = false; d.replaceChildren(el('h2', { textContent: 'Add this shelf?' }), el('p', { textContent: 'The books, places and highlights in this file will be added to your shelf. Nothing you have is erased.' }), el('div', { className: 'bs' }, el('button', { textContent: 'Not now', onclick: () => d.close() }), el('button', { className: 'main', textContent: 'Add them', onclick: () => { y = true; d.close(); } }))); d.onclose = () => { d.onclose = null; r(y); }; if (!d.open) d.showModal(); });
  // books opened from Files, email or a browser, one batch at a time
  let line = Promise.resolve(); LR.incoming = L => line = line.then(async () => { await R.booted; const fs = []; let zip = null; R.busy('Getting your book', .1);
    for (const f of L) try { const r = await fetch(f.url); if (!r.ok) throw Error(r.status); const b = await r.blob(), h = new TextDecoder('latin1').decode(await b.slice(0, 1024).arrayBuffer()), pk = h.startsWith('PK'), x = !pk && h.includes('%PDF-') ? 'pdf' : pk && (h.slice(30, 58) === 'mimetypeapplication/epub+zip' || /\.epub$/i.test(f.name) || /epub/i.test(f.type)) ? 'epub' : pk ? 'zip' : '', F = new File([b], x && !f.name.toLowerCase().endsWith('.' + x) ? f.name + '.' + x : f.name, { type: { pdf: 'application/pdf', epub: 'application/epub+zip', zip: 'application/zip' }[x] || f.type }); if (x === 'zip') zip = F; else fs.push(F); } catch (e) { console.warn(e); R.toast(`${f.name} couldn’t be read. Try opening it again.`); }
    R.busy(null); const d = $('dlg'); if (d.open) await new Promise(r => { d.addEventListener('close', () => setTimeout(r), { once: true }); d.close(); }); if (!$('read').hidden) R.shut(); if (zip && await sure()) await LR.bring(zip); if (fs.length) await R.addFiles(fs); }).catch(e => { console.warn(e); R.busy(null); });
  // saving or sending the shelf file goes through the phone's own screens
  LR.put = async (f, send) => { R.busy('Saving', .1); try { if (!await N.fileStart(f.name)) throw Error('start'); const S = 768 * 1024; for (let i = 0; i < f.size; i += S) { const u = await new Promise((ok, no) => { const r = new FileReader(); r.onload = () => ok(r.result); r.onerror = no; r.readAsDataURL(f.slice(i, i + S)); }); if (!await N.filePart(u.slice(u.indexOf(',') + 1))) throw Error('part'); R.busy('Saving', .1 + .9 * i / f.size); } R.busy(null); N.fileEnd(send); } catch (e) { console.warn(e); R.busy(null); R.toast('There isn’t enough free space on this device to save that.'); } };
  LR.saved = ok => R.toast(ok ? 'Saved.' : 'That didn’t save. Try again.');
  // the bars around the app take on the colour of the page
  const tint = () => { const r = $('read'), open = !r.hidden, light = open && !r.classList.contains('off') && ['day', 'morning', 'garden'].includes(r.dataset.room), m = { day: ['#cfe6e8', '#9cc8cd'], morning: ['#b2cfde', '#f3a892'], fire: ['#5d2c14', '#2a110a'], night: ['#0c1220', '#04060b'], garden: ['#80a872', '#3f6f4c'] }[r.dataset.room] || ['#0c4650', '#0c4650'], p = { day: '#ffffff', morning: '#fffaf7', fire: '#3a1a10', night: '#141b2b', garden: '#f3f9ea' }[r.dataset.room]; const [a, b] = !open ? ['#0c4650', '#0c4650'] : r.classList.contains('off') ? m : [p, p]; N.bars(a, b, open && ['day', 'morning'].includes(r.dataset.room) || light); };
  new MutationObserver(tint).observe($('read'), { attributes: true, attributeFilter: ['hidden', 'class', 'data-room'] }); tint();
  LR.update = u => { R.toast(`Version ${u.version} is ready.`, 'Update', () => { R.toast('Getting the update…', null, null, 60000); N.update(); }, 15000); };
  LR.fresh = () => { if ($('read').hidden && !$('dlg').open) R.toast('A new version is ready.', 'Use it now', () => N.restart(), 9000); };
  LR.updateSays = t => R.toast(t, null, null, 7000);
  // Android often closes a waiting app, so the open book comes back. The note is cleared first and written late: a book that crashes the page can't do it twice
  const was = LS.get('open'); LS.set('open', ''); let ot; new MutationObserver(() => { clearTimeout(ot); if ($('read').hidden) LS.set('open', ''); else ot = setTimeout(() => LS.set('open', R.s.cur?.id || ''), 8000); }).observe($('read'), { attributes: true, attributeFilter: ['hidden'] });
  // the app is told at once that the page is up; reopening the last book comes after, and books from other apps wait their turn
  line = R.booted.then(() => { N.ready(); const b = was && R.books.find(x => x.id === was); return b ? R.open(b) : null; }).catch(console.warn);
}
}
