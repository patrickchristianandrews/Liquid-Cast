// Retire the previous incomplete local-only player without deleting music or playlists.
self.addEventListener('install',event=>event.waitUntil(self.skipWaiting()));
self.addEventListener('activate',event=>event.waitUntil((async()=>{for(const k of await caches.keys())if(k.startsWith('lm-pastel-web-current-'))await caches.delete(k);await self.clients.claim();await self.registration.unregister()})()));
