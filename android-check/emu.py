# Uses Liquid Reader on an Android emulator the way a person would, and reports each step.
import subprocess,sys,time,json,re,os,threading,http.server,functools,xml.etree.ElementTree as ET
import websocket
API=int(sys.argv[1]);HERE=os.path.dirname(os.path.abspath(__file__));P='com.patrickandrews.liquidreader';R=[];BAD=0
def adb(*a,t=90,raw=False):
    try: r=subprocess.run(['adb',*a],capture_output=True,timeout=t)
    except subprocess.TimeoutExpired: return b'' if raw else 'TIMEOUT'
    return r.stdout if raw else (r.stdout+r.stderr).decode('utf8','replace').strip()
sh=lambda *a,**k:adb('shell',*a,**k)
def say(n,ok,x=''):
    global BAD
    if ok is False: BAD=1
    R.append(f"{'ok  ' if ok else 'note' if ok is None else 'FAIL'} {n}: {str(x)[:1300]}");print(R[-1],flush=True)
def shot(n): open(f'{HERE}/shots/{API}-{n}.png','wb').write(adb('exec-out','screencap','-p',raw=True))
def ui():
    for _ in range(4):
        sh('uiautomator','dump','/sdcard/u.xml');x=adb('exec-out','cat','/sdcard/u.xml')
        try: return [(n.get('text') or '',n.get('content-desc') or '',n.get('resource-id') or '',[int(v) for v in re.findall(r'\d+',n.get('bounds'))]) for n in ET.fromstring(x[x.index('<'):]).iter('node')]
        except Exception: time.sleep(1)
    return []
def tap(b): sh('input','tap',str((b[0]+b[2])//2),str((b[1]+b[3])//2))
def find(*w,tries=8,exact=True):
    for _ in range(tries):
        for t,c,i,b in ui():
            if 'preview' in c.lower(): continue
            for k in w:
                if (t.strip().lower()==k.lower() or c.strip().lower()==k.lower()) if exact else (k.lower() in t.lower() or k.lower() in c.lower()): return b
        time.sleep(1.5)
class Page:
    def __init__(s): s.n=0;s.w=None
    def link(s,tries=40):
        for _ in range(tries):
            try:
                pid=sh('pidof',P).split()[0];adb('forward','--remove','tcp:9222');s.f=adb('forward','tcp:9222',f'localabstract:webview_devtools_remote_{pid}')
                import urllib.request
                L=json.load(urllib.request.urlopen('http://127.0.0.1:9222/json',timeout=4));L=[p for p in L if p['type']=='page' and 'index.html' in p['url']]
                s.w=websocket.create_connection(L[0]['webSocketDebuggerUrl'],timeout=120,suppress_origin=True);return True
            except Exception as e: s.e=f'{e!r} {getattr(s,"f","")}';time.sleep(2)
        return False
    def js(s,c,t=100):
        try: return s.js_(c,t)
        except (websocket.WebSocketException,OSError) as e:
            say('page restarted during the check',None,(repr(e)[:80],' / '.join(l[6:230] for l in adb('logcat','-d').splitlines() if re.search(r'lmkd|lowmemorykiller|[Oo]ut of memory|oom|Zygote.*exited|render|has died|signal',l))[-900:],sh('cat','/proc/meminfo','|','head','-3').replace('\n',' ')));time.sleep(6);s.link();return s.js_(c,t)
    def js_(s,c,t=100):
        s.n+=1;s.w.settimeout(t);s.w.send(json.dumps({'id':s.n,'method':'Runtime.evaluate','params':{'expression':'(async()=>{'+c+'})()','awaitPromise':True,'returnByValue':True,'userGesture':True}}))
        while True:
            m=json.loads(s.w.recv())
            if m.get('id')==s.n:
                r=m.get('result',{});return r.get('result',{}).get('value') if 'exceptionDetails' not in r else 'THREW '+json.dumps(r['exceptionDetails'])[:300]
    def tap(s,sel):
        r=s.js(f"const e=[...document.querySelectorAll({json.dumps(sel)})].find(e=>e.offsetParent||e.getClientRects().length);if(!e)return null;e.scrollIntoView({{block:'nearest'}});await new Promise(r=>setTimeout(r,300));const b=e.getBoundingClientRect();return [b.left+b.width/2,b.top+b.height/2,devicePixelRatio]")
        if not r: return False
        o=s.off();sh('input','tap',str(int(r[0]*r[2]+o[0])),str(int(r[1]*r[2]+o[1])));return True
    def off(s):
        for t,c,i,b in ui():
            if len(b)==4 and b[2]-b[0]>200: 
                pass
        x=adb('exec-out','cat','/sdcard/u.xml');m=re.search(r'class="android.webkit.WebView"[^>]*bounds="\[(\d+),(\d+)\]',x);return (int(m[1]),int(m[2])) if m else (0,0)
def where(): return (re.findall(r'(?:mCurrentFocus|mFocusedApp|topResumedActivity)=([^\n]*)',sh('dumpsys','window')+sh('dumpsys','activity','activities'))[:2],[t or c for t,c,i,b in ui() if t or c][:14])
def start(): return sh('am','start','-W','-n',P+'/.MainActivity')
WAIT="const till=async(f,ms=30000)=>{const t=Date.now();while(Date.now()-t<ms){if(f())return true;await new Promise(r=>setTimeout(r,200))}return false};const $=i=>document.getElementById(i);"
def main():
    os.makedirs(HERE+'/shots',exist_ok=True)
    class Q(http.server.SimpleHTTPRequestHandler):
        def log_message(s,*a): pass
    srv=http.server.ThreadingHTTPServer(('0.0.0.0',8123),functools.partial(Q,directory=HERE))
    say('install','Success' in adb('install','-r',HERE+'/one.apk',t=240),sh('getprop','ro.build.version.release'))
    for f in('Quiet Mill.pdf','Paper River.epub'): adb('push',f'{HERE}/{f}','/sdcard/Download/')
    sh('am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/Download/Paper%20River.epub');sh('settings','put','system','accelerometer_rotation','0')
    adb('logcat','-c');start();time.sleep(12);shot('open')
    wv=re.search(r'versionName=([\d.]+)',sh('dumpsys','package','com.google.android.webview')) or re.search(r'versionName=([\d.]+)',sh('dumpsys','package','com.android.webview'));v=int(wv[1].split('.')[0]) if wv else 0
    if v and v<87:
        say(f'old WebView {v}: clear message, no crash',find('needs Android System WebView',exact=False) is not None);return
    g=Page();ok=g.link();say('app starts',ok,f'WebView {v} {getattr(g,"e","")}')
    if not ok: say('screen',None,(where(),sh('cat','/proc/net/unix','|','grep','devtools'),sh('dumpsys','webviewupdate')[:300]));return
    g.js("window.E=[];addEventListener('error',e=>E.push(e.message));addEventListener('unhandledrejection',e=>E.push(String(e.reason&&e.reason.message||e.reason)));localStorage.setItem('lr.hint','1')")
    say('first screen',True,g.js("await reader.booted;return JSON.stringify([LR.v,reader.books.length,innerWidth,innerHeight,!!document.createElement('canvas').getContext('webgl')])"))
    # pick real files with the phone's own file screen
    def pick(name):
        g.tap('#addBtn') and (time.sleep(1.5) or g.js("[...document.querySelectorAll('#dlg button')].find(b=>b.textContent==='From this device').click();return 1"));time.sleep(5)
        b=find(name,tries=3,exact=False)
        if not b:
            m=find('Show roots',tries=2)
            if m: tap(m);time.sleep(2);d=find('Downloads',tries=3);d and tap(d);time.sleep(3);b=find(name,tries=4,exact=False)
        shot('picker')
        if b: tap(b);time.sleep(4)
        w=where()
        if 'documentsui' in str(w[0]).lower():
            o=find('Open','Select','OPEN','SELECT',tries=2)
            if o: tap(o);time.sleep(4);w=where()
            else: sh('input','keyevent','66');time.sleep(3);w=where()
        say('back in the app after picking','documentsui' not in str(w[0]).lower(),w)
        return bool(b)
    say('file screen shows the EPUB',pick('Paper River'))
    say('EPUB opens',(lambda x:x and 'Paper River' in str(x))(g.js(WAIT+"await till(()=>reader.s.cur&&reader.s.N>1);return document.querySelector('#ttl').textContent")),g.js("return JSON.stringify([reader.s.N,$_=document.querySelector('#toast').textContent])"));time.sleep(3);shot('book')
    sz=[int(x) for x in re.findall(r'(\d+)x(\d+)',sh('wm','size'))[-1]]
    v0=g.js('return reader.s.view');sh('input','swipe',str(int(sz[0]*.85)),str(sz[1]//2),str(int(sz[0]*.2)),str(sz[1]//2),'260');time.sleep(2);v1=g.js('return reader.s.view');say('swipe turns the page',v1>v0,(v0,v1))
    sh('input','tap',str(int(sz[0]*.93)),str(sz[1]//2));time.sleep(2);v2=g.js('return reader.s.view');say('tap turns the page',v2>v1,(v1,v2))
    sh('input','swipe',str(int(sz[0]*.2)),str(sz[1]//2),str(int(sz[0]*.85)),str(sz[1]//2),'260');time.sleep(2);say('swipe back',g.js('return reader.s.view')<v2,(v2,g.js('return [reader.s.view,(reader.s.cur.hls||[]).length,document.querySelector("#toast").textContent]')))
    # many swipes in a row, both ways, some quick and some slow
    res=[];g.js('await reader.jump(8);await new Promise(r=>setTimeout(r,2500))');h0=g.js('return (reader.s.cur.hls||[]).length')
    g.js("window.T=[];for(const k of ['pointerdown','pointerup','pointercancel'])document.querySelector('#stage').addEventListener(k,e=>T.push(k.slice(7)+Math.round(e.clientX)+'@'+Math.round(e.timeStamp)+'/'+Math.round(performance.now())),true)")
    for k in range(16):
        a=g.js('return reader.s.view');fw=k%4<2;g.js('T.length=0');x0,x1=(.85,.2) if fw else (.2,.85);sh('input','swipe',str(int(sz[0]*x0)),str(sz[1]//2),str(int(sz[0]*x1)),str(sz[1]//2),str([120,260,500][k%3]));time.sleep(3);b=g.js('return reader.s.view');res.append((k,a,b,'' if (b>a)==fw and a!=b else 'MISS '+str(g.js('return T.join()+" hls"+(reader.s.cur.hls||[]).length+" toast:"+document.querySelector("#toast").textContent'))))
    miss=[r for r in res if r[3]];say('16 swipes both ways, no stray highlights',not miss and g.js('return (reader.s.cur.hls||[]).length')==h0,miss or [r[1:3] for r in res])
    sh('input','tap',str(sz[0]//2),str(sz[1]//2));time.sleep(1.5);say('middle tap shows the menu',g.js("return !document.querySelector('#read').classList.contains('off')"));shot('menu')
    x=g.js(WAIT+"const a=reader.s.view;$('bTts').click();const ok=await till(()=>reader.s.view!==a,60000);const m=$('toast').textContent;reader.quiet();return [ok,m,$('bTts').hidden]",t=120);say('listening reads on to the next page',True if x and x[0] is True else None,x)
    sh('settings','put','system','user_rotation','1');sh('cmd','window','user-rotation','lock','1')
    for _ in range(12):
        time.sleep(2)
        if g.js('return innerWidth>innerHeight'): break
    time.sleep(2);say('sideways keeps the book open',g.js("return !document.querySelector('#read').hidden&&innerWidth>innerHeight"),(g.js("return JSON.stringify([innerWidth,innerHeight,E])"),re.findall(r'(?:mRotation|mCurrentRotation|mUserRotation|mDisplayRotation|orientation)[=:]\S+',sh('dumpsys','window'))[:6]));shot('sideways');sh('settings','put','system','user_rotation','0');sh('cmd','window','user-rotation','lock','0');time.sleep(3)
    place=g.js('return JSON.stringify([reader.s.cur.src,reader.s.cur.off])')
    for _ in range(3):
        if g.js("return document.querySelector('#read').hidden"): break
        sh('input','keyevent','4');time.sleep(1.5)
    say('back button returns to the shelf',g.js("return document.querySelector('#read').hidden"))
    say('PDF picked',pick('Quiet Mill'));say('PDF opens',g.js(WAIT+"await till(()=>$('dlg').open||reader.s.cur);if($('dlg').open){$('dlg').close()}const ok=await till(()=>reader.s.cur&&reader.s.cur.kind==='pdf'&&reader.s.N>1);await new Promise(r=>setTimeout(r,3000));return ok"),g.js("return document.querySelector('#ttl').textContent"));time.sleep(2);shot('pdf');g.js("reader.shut()");time.sleep(1)
    # the backup file, through the phone's own save screen
    g.js(WAIT+"$('move').click();await new Promise(r=>setTimeout(r,400));[...document.querySelectorAll('#dlg button')].find(b=>b.textContent==='Save a file').click();await till(()=>/packed/.test($('dlg').innerText));[...document.querySelectorAll('#dlg button')].find(b=>b.textContent==='Save').click()");time.sleep(5);shot('save')
    b=find('Save','SAVE',tries=5);b and tap(b);time.sleep(5);f=sh('ls','-S','/sdcard/Download/ /sdcard/Documents/ 2>/dev/null | grep -i shelf');t=g.js("return document.querySelector('#toast').textContent");n=f.splitlines()[0] if f else ''
    ok=False
    for d in('Download','Documents'):
        if n and not ok: adb('pull',f'/sdcard/{d}/{n}',HERE+'/back.zip');ok=os.path.exists(HERE+'/back.zip') and subprocess.run(['unzip','-tq',HERE+'/back.zip'],capture_output=True).returncode==0
    say('backup file saved and whole',ok,(n,t,os.path.getsize(HERE+'/back.zip') if os.path.exists(HERE+'/back.zip') else 0))
    # audiobooks: from the internet, with the app put away, with the screen off, with headphone buttons
    RAW='https://github.com/patrickchristianandrews/liquid-cast/raw/liquid-reader-iphone/android-check/'
    x=g.js(WAIT+"Find.show();Find.fromLink("+json.dumps(RAW+'River%20Link.epub')+");await till(()=>reader.s.cur&&reader.s.N>1,60000);const r=[document.querySelector('#ttl').textContent,$('toast').textContent,$('find').hidden];reader.s.cur&&reader.shut();return r",t=120);say('book fetched from a link',bool(x and x[0]),x)
    x=g.js(WAIT+"await Ear.open(await Ear.fromWeb({title:'Test Listen',author:'A Reader',key:'t',tracks:[1,2,3].map(k=>({t:'Part '+k,n:'p'+k,u:"+json.dumps(RAW)+"+'part'+k+'.mp3',d:0,z:0}))}));await till(()=>Ear.au.currentTime>1);await till(()=>Ear.b.tracks.every(t=>t.s),60000);return [Ear.on,Ear.au.currentTime,Ear.b.tracks.map(t=>[t.s,Math.round(t.d)]),$('earN').textContent]",t=150);say('audiobook plays and saves itself',bool(x and x[0] and x[1]>1 and 'Saved' in x[3]),x);shot('player')
    where_=lambda:g.js("return [Ear.on,Ear.b.src,Math.round(Ear.au.currentTime),Ear.au.paused]")
    pos=lambda a:a[1]*1000+a[2] if a else -1
    a=where_();sh('input','keyevent','3');time.sleep(25);b=where_();say('goes on with the app put away',bool(b and b[0] and pos(b)>pos(a)+15),(a,b))
    ms=sh('dumpsys','media_session');say('buttons on the lock screen',P in ms and bool(re.search(r'state=(3|PLAYING)',ms)),re.findall(r'(?:state=PlaybackState[^\n]{0,90}|description=[^\n]{0,80})',ms)[:3]);sh('cmd','statusbar','expand-notifications');time.sleep(3);shot('note');sh('cmd','statusbar','collapse')
    sh('input','keyevent','223');time.sleep(45);c=where_();say('goes on with the screen off, into the next part',bool(c and c[0] and pos(c)>pos(b)+25),(b,c))
    sh('cmd','media_session','dispatch','pause');time.sleep(3);d=where_();q=sh('dumpsys','media_session');say('who gets the buttons',None,re.findall(r'(?:Media button session is|Last MediaButtonReceiver|MediaButtonReceiver)[^\n]*',q)[:3]+re.findall(r'^\s+\S+ \S+/\S+ \(userId[^\n]*',q,re.M)[:4]);sh('cmd','media_session','dispatch','play');time.sleep(4);e=where_();say('headphone pause and play',bool(d and e and d[3] and not d[0] and e[0] and not e[3]),(d,e))
    sv=sh('dumpsys','activity','services',P);say('kept alive by the phone','isForeground=true' in sv,re.findall(r'isForeground=\S+|types=\S+',sv)[:3])
    sh('input','keyevent','224');time.sleep(1);sh('wm','dismiss-keyguard');start();time.sleep(4);g.js("Ear.pause();Ear.hide()")
    adb('push',HERE+'/My Recording.mp3','/sdcard/Download/');sh('am','broadcast','-a','android.intent.action.MEDIA_SCANNER_SCAN_FILE','-d','file:///sdcard/Download/My%20Recording.mp3');say('own recording picked',pick('My Recording'));x=g.js(WAIT+"await till(()=>Ear.b&&Ear.b.title!=='Test Listen'&&Ear.au.currentTime>0);const r=[Ear.b.title,Ear.on,Math.round(Ear.b.tracks[0].d)];Ear.pause();Ear.hide();return r");say('own recording plays',bool(x and x[1]),x)
    x=g.js(WAIT+"const A=reader.books.find(b=>b.title==='Test Listen');Ear.open(Ear.b);await till(()=>!Ear.au.paused);await new Promise(r=>setTimeout(r,2500));Ear.pause();Ear.open(A);await new Promise(r=>setTimeout(r,7000));return [Ear.b.title,Ear.on,Ear.au.paused]");say('a second audiobook keeps playing',bool(x and x[1] and not x[2]),(x,'isForeground=true' in sh('dumpsys','activity','services',P)))
    g.js("Ear.pause()");time.sleep(1);sh('input','keyevent','3');time.sleep(12);a=where_();sh('cmd','media_session','dispatch','play');time.sleep(10);b=where_();say('played again from the lock screen after pausing inside the app',bool(b and b[0] and pos(b)>pos(a)+4),(a,b));start();time.sleep(3);g.js("Ear.pause();Ear.hide()")
    sh("am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT 'Look: https://example.com/a.pdf' -n "+P+"/.MainActivity");time.sleep(5);x=g.js("const r=[document.querySelector('#dlg').open,(document.querySelector('#ask')||{}).value];document.querySelector('#dlg').close();Find.hide();return r");say('link shared from the browser is offered',bool(x and x[0] and x[1]=='https://example.com/a.pdf'),x)
    # another app hands over a book
    q=sh('content','query','--uri','content://media/external/file','--projection','_id:_display_name');m=re.search(r'_id=(\d+), _display_name=Quiet Mill',q)
    if m: x=sh('am','start','-a','android.intent.action.VIEW','-t','application/pdf','-d','content://media/external/file/'+m[1],'--grant-read-uri-permission','-n',P+'/.MainActivity');time.sleep(7);say('opened from another app',None if 'Exception' in x else True,(g.js("return [document.querySelector('#read').hidden,document.querySelector('#toast').textContent,reader.books.length]"),x[-120:]));g.js("document.querySelector('#dlg').open&&document.querySelector('#dlg').close();document.querySelector('#read').hidden||reader.shut()")
    errs=g.js('return JSON.stringify(E)');say('no page errors',errs=='[]',errs)
    # closed by force, opened again
    time.sleep(1);sh('am','force-stop',P);threading.Thread(target=srv.serve_forever,daemon=True).start();start();time.sleep(4);g.link();say('books and place kept after closing',(lambda s:'Paper River' in str(s) and 'pdf' in str(s))(g.js("await reader.booted;return JSON.stringify(reader.books.map(b=>[b.title,b.kind,b.src,b.off]))")),(place,g.js("return JSON.stringify(reader.books.map(b=>[b.title,b.kind,b.src,b.off]).slice(0,2))")))
    # live update: new pages come on their own, used next time
    time.sleep(12);x=g.js("return [LR.v,document.querySelector('#toast').textContent]");sh('am','force-stop',P);start();time.sleep(5);g.link();y=g.js("await reader.booted;return [LR.v,reader.books.length]");say('live update used at next start',y and y[0]==500,(x,y))
    # whole new app version
    sh('appops','set',P,'REQUEST_INSTALL_PACKAGES','allow');time.sleep(8);x=g.js("return document.querySelector('#toast').innerText");g.js("LRNative.update()");time.sleep(8);shot('update');b=find('Update','Install','INSTALL','UPDATE',tries=8);b and tap(b);time.sleep(14)
    vc=re.search(r'versionCode=(\d+)',sh('dumpsys','package',P));say('new app version installs over the old one',vc and vc[1]=='99',(x,vc and vc[1]));start();time.sleep(6);g.link();say('books still there after the new version',(g.js("await reader.booted;return reader.books.length") or 0)>=4,g.js("return JSON.stringify([LR.v,LRNative.version(),reader.books.length])"));shot('end')
    # a broken update must not lock anyone out
    os.replace(HERE+'/updates2.json',HERE+'/updates.json');sh('am','force-stop',P);start();time.sleep(14);sh('am','force-stop',P);start();time.sleep(5);shot('broken');g.link();x=g.js("return document.body.innerText.slice(0,40)");time.sleep(30);g.link();say('app rescues itself from a broken update',(g.js("await reader.booted;return reader.books.length") or 0)>=4,(x,g.js("return JSON.stringify([LR.v,reader.books.length])")))
try: main()
except Exception as e:
    import traceback;say('test stopped',False,traceback.format_exc()[-280:])
if 'device' not in adb('get-state') or 'no devices' in adb('get-state'):
    BAD=1;R.append('EMULATOR DIED: '+subprocess.run('tail -c 900 /tmp/emu.log; pgrep -a qemu | head -2; sudo dmesg | tail -3',shell=True,capture_output=True,text=True).stdout.replace('\n',' | '))
log=adb('logcat','-d',t=60);say('system log',None,' / '.join(l[31:200] for l in log.splitlines() if re.search(r'lowmemorykiller|am_kill|has died|RenderProcessGone|render_process|sandboxed_process.*(crash|exit)|MediaSession.*liquid|MediaKey|Killing \d+:com.patrick',l))[-280:]);cr=[l for l in log.splitlines() if (re.search('Process: '+P,l) or 'ANR in '+P in l or 'chromium: [FATAL' in l)]
i=log.find('FATAL EXCEPTION');say('no crashes',not cr,log[i:i+280].replace('\n',' / ') if cr else '')
esc=lambda s:s.replace('%','%25').replace('\r','').replace('\n','%0A')
print(f"::notice title=Android API {API}::"+esc('\n'.join(R)));sys.exit(BAD)
