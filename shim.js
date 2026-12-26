// Gives the reader the same helpers on iPhone and iPad that it has on Android.
(() => {
  const ask = (n, ...a) => webkit.messageHandlers.phone.postMessage([n, ...a]);
  const go = n => (...a) => { ask(n, ...a).catch(() => {}); return true; };
  window.LRNative = { ios: true, ready: go('ready'), awake: go('awake'), bars: go('bars'), hush: go('hush'), restart: go('restart'), speak: go('speak'), update() {}, version: () => '__VERSION__',
    fileStart: n => ask('fileStart', n), filePart: b => ask('filePart', b), fileEnd: go('fileEnd'), scan: () => ask('scan'), net: () => true, media: go('media') };
})();
