/* Liquid Cast iOS isolated optional Web Push + TV receiver backend. */
const ORIGINS=new Set(['https://randomcandyland.com','https://www.randomcandyland.com']);
const RELEASE='https://randomcandyland.com/liquid-cast/release.json';
const enc=new TextEncoder();
function base64url(buf){const bytes=buf instanceof ArrayBuffer?new Uint8Array(buf):buf;let s='';for(const n of bytes)s+=String.fromCharCode(n);return btoa(s).replace(/\+/g,'-').replace(/\//g,'_').replace(/=+$/,'')}
function unbase64url(s){const b=s.replace(/-/g,'+').replace(/_/g,'/');return Uint8Array.from(atob(b+'='.repeat((4-b.length%4)%4)),c=>c.charCodeAt(0))}
function concat(...arrays){const length=arrays.reduce((a,x)=>a+x.length,0),out=new Uint8Array(length);let n=0;for(const x of arrays){out.set(x,n);n+=x.length}return out}
async function hmac(key,data){const k=await crypto.subtle.importKey('raw',key,{name:'HMAC',hash:'SHA-256'},false,['sign']);return new Uint8Array(await crypto.subtle.sign('HMAC',k,data))}
async function hkdfExpand(prk,info,length){let result=new Uint8Array(0),previous=new Uint8Array(0),counter=1;while(result.length<length){previous=await hmac(prk,concat(previous,info,Uint8Array.of(counter++)));result=concat(result,previous)}return result.slice(0,length)}
async function idFor(endpoint){const sum=await crypto.subtle.digest('SHA-256',enc.encode(endpoint));return 'sub:'+base64url(sum)}
function endpointOK(url){try{const u=new URL(url);if(u.protocol!=='https:'||u.username||u.password||u.port||u.search||u.hash)return false;const h=u.hostname.toLowerCase();return h==='fcm.googleapis.com'||h==='updates.push.services.mozilla.com'||h==='web.push.apple.com'||h.endsWith('.push.apple.com')||h.endsWith('.push.services.mozilla.com')}catch{return false}}
function validToken(t){return typeof t==='string'&&/^[0-9a-f]{32,64}$/.test(t)}
function validSub(s){try{return !!s&&typeof s==='object'&&typeof s.endpoint==='string'&&s.endpoint.length<1700&&endpointOK(s.endpoint)&&typeof s.keys?.p256dh==='string'&&typeof s.keys?.auth==='string'&&s.keys.p256dh.length<170&&s.keys.auth.length<100&&unbase64url(s.keys.p256dh).length===65&&unbase64url(s.keys.auth).length===16}catch{return false}}
function cors(origin){return {'Access-Control-Allow-Origin':origin,'Access-Control-Allow-Methods':'GET,POST,OPTIONS','Access-Control-Allow-Headers':'Content-Type','Access-Control-Max-Age':'600','Vary':'Origin'}}
function reply(data,status,origin){return new Response(JSON.stringify(data),{status:status||200,headers:{'Content-Type':'application/json; charset=utf-8','Cache-Control':'no-store','X-Content-Type-Options':'nosniff',...(origin?cors(origin):{})}})}
async function vapidJwt(endpoint,env){
 const host=new URL(endpoint).origin;
 const header=base64url(enc.encode(JSON.stringify({typ:'JWT',alg:'ES256'})));
 const payload=base64url(enc.encode(JSON.stringify({aud:host,exp:Math.floor(Date.now()/1000)+11*3600,sub:'https://randomcandyland.com/'})));
 const input=header+'.'+payload;
 const privateBytes=unbase64url(env.VAPID_PRIVATE_KEY);
 const pub=unbase64url(env.VAPID_PUBLIC_KEY);
 if(privateBytes.length!==32||pub.length!==65)throw Error('Invalid VAPID key configuration');
 const key=await crypto.subtle.importKey('jwk',{
  kty:'EC',crv:'P-256',x:base64url(pub.slice(1,33)),y:base64url(pub.slice(33,65)),d:env.VAPID_PRIVATE_KEY,ext:false
 },{name:'ECDSA',namedCurve:'P-256'},false,['sign']);
 const sig=await crypto.subtle.sign({name:'ECDSA',hash:'SHA-256'},key,enc.encode(input));
 return input+'.'+base64url(sig);
}
async function encryptMessage(text,sub){
 const userPublic=unbase64url(sub.keys.p256dh),auth=unbase64url(sub.keys.auth);
 const ephemeral=await crypto.subtle.generateKey({name:'ECDH',namedCurve:'P-256'},true,['deriveBits']);
 const serverPublic=new Uint8Array(await crypto.subtle.exportKey('raw',ephemeral.publicKey));
 const recipientPublic=await crypto.subtle.importKey('raw',userPublic,{name:'ECDH',namedCurve:'P-256'},false,[]);
 const shared=new Uint8Array(await crypto.subtle.deriveBits({name:'ECDH',public:recipientPublic},ephemeral.privateKey,256));
 const prkKey=await hmac(auth,shared);
 const ikm=await hkdfExpand(prkKey,concat(enc.encode('WebPush: info\0'),userPublic,serverPublic),32);
 const salt=crypto.getRandomValues(new Uint8Array(16));
 const prk=await hmac(salt,ikm);
 const cek=await hkdfExpand(prk,enc.encode('Content-Encoding: aes128gcm\0'),16);
 const nonce=await hkdfExpand(prk,enc.encode('Content-Encoding: nonce\0'),12);
 const key=await crypto.subtle.importKey('raw',cek,{name:'AES-GCM'},false,['encrypt']);
 const cipher=new Uint8Array(await crypto.subtle.encrypt({name:'AES-GCM',iv:nonce},key,concat(enc.encode(JSON.stringify(text)),Uint8Array.of(2))));
 // The aes128gcm content coding (RFC 8291) header: salt / rs / idlen / as-public.
 const header=concat(salt,Uint8Array.of(0,0,16,0,65),serverPublic);
 return concat(header,cipher);
}
async function sendPush(record,message,env){
 const jwt=await vapidJwt(record.subscription.endpoint,env);
 const body=await encryptMessage(message,record.subscription);
 const resp=await fetch(record.subscription.endpoint,{
  method:'POST',headers:{
   'Authorization':'vapid t='+jwt+', k='+env.VAPID_PUBLIC_KEY,
   'Content-Encoding':'aes128gcm','Content-Type':'application/octet-stream',
   'TTL':'3600','Urgency':'normal'
  },body
 });
 return {ok:resp.status===201||resp.status===202||resp.status===200,
         gone:resp.status===404||resp.status===410,status:resp.status};
}

const hex=n=>Array.from(crypto.getRandomValues(new Uint8Array(n)),x=>x.toString(16).padStart(2,'0')).join('');
const goodCode=s=>typeof s==='string'&&/^[a-f0-9]{24}$/.test(s);
const goodVersion=s=>typeof s==='string'&&/^ios-[a-zA-Z0-9.-]{1,64}$/.test(s);
async function release(){const r=await fetch(RELEASE,{cache:'no-store'});if(!r.ok)throw Error('Release unavailable');const j=await r.json();if(!goodVersion(j.version))throw Error('Invalid release');return j}
function safeMedia(s){try{const u=new URL(s);if(u.protocol!=='https:'||u.username||u.password||u.port||u.hostname.includes(':')||/^\d+(?:\.\d+){3}$/.test(u.hostname)||!u.hostname.includes('.')||/\.(local|localhost|internal|lan)$/.test(u.hostname)||s.length>3000)return null;return u.href}catch{return null}}
async function publicX(id){for(const url of ['https://api.fxtwitter.com/status/'+id,'https://api.vxtwitter.com/i/status/'+id]){try{let r=await fetch(url,{redirect:'error',headers:{Accept:'application/json'}});if(!r.ok)continue;let j=await r.json(),t=j.tweet||j,v=t.media?.videos?.[0];let variants=[...(v?.variants||[]),...(v?.formats||[]),{url:v?.url}].map(x=>x.url).filter(s=>{try{let u=new URL(s);return u.protocol==='https:'&&u.hostname==='video.twimg.com'&&u.pathname.endsWith('.mp4')&&!u.username&&!u.password&&!u.port}catch{return false}});if(variants.length)return {title:String(t.text||t.full_text||'X video').slice(0,160),variants:[...new Set(variants)].slice(0,12)}}catch{}}throw Error('No public compatible MP4 found')}
async function notify(env){if(!env.LC_DATA||!env.VAPID_PUBLIC_KEY||!env.VAPID_PRIVATE_KEY)return;let j=await release();let cursor=await env.LC_DATA.get('push-cursor')||undefined;let page=await env.LC_DATA.list({prefix:'sub:',limit:25,...cursor?{cursor}:{}});for(let key of page.keys){try{let r=await env.LC_DATA.get(key.name,'json');if(!r||r.lastVersion===j.version)continue;let sent=await sendPush(r,{body:'Liquid Cast '+j.version+' is ready. Open the app for the automatic update.',version:j.version},env);if(sent.gone)await env.LC_DATA.delete(key.name);else if(sent.ok){r.lastVersion=j.version;await env.LC_DATA.put(key.name,JSON.stringify(r),{expirationTtl:31536000})}}catch{}}if(page.list_complete)await env.LC_DATA.delete('push-cursor');else if(page.cursor)await env.LC_DATA.put('push-cursor',page.cursor)}
export default {async fetch(request,env){let origin=request.headers.get('Origin')||'';if(!ORIGINS.has(origin))return reply({error:'Origin not permitted'},403);if(request.method==='OPTIONS')return new Response(null,{status:204,headers:cors(origin)});let u=new URL(request.url),path=u.pathname,ready=!!(env.LC_DATA&&env.VAPID_PUBLIC_KEY&&env.VAPID_PRIVATE_KEY);try{
 if(request.method==='GET'&&path==='/health')return reply({push:ready,receiver:!!env.LC_DATA},200,origin);
 if(request.method==='GET'&&path==='/public-key')return reply(ready?{publicKey:env.VAPID_PUBLIC_KEY}:{error:'Push not configured'},ready?200:503,origin);
 if(request.method==='GET'&&/^\/x\/\d{8,25}$/.test(path))return reply(await publicX(path.split('/').pop()),200,origin);
 if(request.method!=='POST'||!env.LC_DATA)return reply({error:'Service not configured or unsupported method'},503,origin);
 if(path==='/receiver'){let code=hex(12),secret=hex(24);await env.LC_DATA.put('room:'+code,JSON.stringify({secret,command:null}),{expirationTtl:3600});return reply({code,secret},200,origin)}
 let raw=await request.text();if(raw.length>10000)return reply({error:'Request too large'},413,origin);let b=JSON.parse(raw);
 if(path==='/subscribe'||path==='/unsubscribe'){if(!ready||!validToken(b.token)||!validSub(b.subscription))return reply({error:'Invalid or unconfigured subscription'},400,origin);let key=await idFor(b.subscription.endpoint),old=await env.LC_DATA.get(key,'json');if(old&&old.token!==b.token)return reply({error:'Subscription ownership mismatch'},403,origin);if(path==='/unsubscribe'){if(old)await env.LC_DATA.delete(key);return reply({removed:true},200,origin)}let j=await release();await env.LC_DATA.put(key,JSON.stringify({token:b.token,subscription:b.subscription,lastVersion:j.version}),{expirationTtl:31536000});return reply({saved:true},200,origin)}
 if(!['/pair','/cast','/state'].includes(path)||!goodCode(b.code))return reply({error:'Invalid pairing code'},400,origin);let key='room:'+b.code,room=await env.LC_DATA.get(key,'json');if(!room)return reply({error:'Pairing expired or not found'},404,origin);if(path==='/pair')return reply({paired:true},200,origin);if(path==='/state'){if(room.secret!==b.secret)return reply({error:'Invalid receiver credential'},403,origin);return reply({command:room.command},200,origin)}let url=safeMedia(b.url);if(!url)return reply({error:'Public HTTPS media URL required'},400,origin);room.command={id:hex(12),url,title:String(b.title||'Liquid Cast media').slice(0,160)};await env.LC_DATA.put(key,JSON.stringify(room),{expirationTtl:3600});return reply({sent:true},200,origin)
 }catch(e){return reply({error:'Request unavailable: '+String(e.message||e).slice(0,140)},502,origin)}},async scheduled(event,env,ctx){ctx.waitUntil(notify(env))}};
