// Runs before the reader. Inside the Android app it hands listening and "keep the screen on" to the phone itself.
{
  const N = window.LRNative; window.LR = { app: !!N, v: 10 };
  if (N) {
    document.documentElement.classList.add('app');
    let job = null, n = 0;
    window.LRVoice = { busy: () => !!job, speak: ls => new Promise((ok, no) => { const id = ++n; job = { id, left: ls.length, ok, no }; if (!N.speak(id, JSON.stringify(ls.map(l => l.text)))) { job = null; no(Error('no voice')); } }), stop: () => { const j = job; job = null; N.hush(); j?.no(Object.assign(Error('stopped'), { code: 'stopped' })); } };
    LR.spoke = (id, good) => { if (!job || job.id !== id) return; if (!good) { const j = job; job = null; j.no(Error('voice')); } else if (--job.left < 1) { const j = job; job = null; j.ok(); } };
    try { Object.defineProperty(navigator, 'wakeLock', { configurable: true, value: { request: async () => { N.awake(true); return { release: async () => N.awake(false) }; } } }); } catch {}
  }
}
