"""Liquid Cast Windows native desktop sender. No accounts or credentials stored."""
import sys, json, re, socket, threading, mimetypes, secrets, urllib.request, urllib.parse, webbrowser, os, queue, time
from pathlib import Path
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import tkinter as tk
from tkinter import ttk, filedialog, messagebox
VERSION="4.10"
USER_AGENT="LiquidCast-Windows/4.10"
X_HOSTS={"x.com","www.x.com","mobile.x.com","twitter.com","www.twitter.com","mobile.twitter.com"}
def https_url(value):
    try:
        u=urllib.parse.urlsplit(value.strip())
        return u.geturl() if u.scheme=="https" and u.hostname and not u.username and not u.password and u.port in (None,443) else None
    except ValueError: return None
def public_id(value):
    u=urllib.parse.urlsplit(https_url(value) or "")
    if u.hostname not in X_HOSTS: return None
    m=re.fullmatch(r"/(?:[A-Za-z0-9_]+/status|i/web/status)/([0-9]{8,25})(?:/.*)?",u.path)
    return m.group(1) if m else None
def mime(url):
    path=urllib.parse.urlsplit(url).path.lower()
    if path.endswith(".m3u8"): return "application/x-mpegURL"
    if path.endswith(".mpd"): return "application/dash+xml"
    return mimetypes.guess_type(path)[0] or "application/octet-stream"
def is_cdn(value):
    try:
        u=urllib.parse.urlsplit(https_url(value) or "")
        return u.hostname=="video.twimg.com" and u.path.lower().endswith(".mp4")
    except ValueError:return False
class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,*args,**kwargs):return None
def get_json(url,headers=None,post=False):
    req=urllib.request.Request(url,data=b"" if post else None,headers={"User-Agent":USER_AGENT,"Accept":"application/json",**(headers or {})})
    with urllib.request.build_opener(NoRedirect()).open(req,timeout=18) as res:
        data=res.read(2_000_001)
        if len(data)>2_000_000: raise ValueError("Response too large")
        return json.loads(data)
def resolve_x(value):
    pid=public_id(value)
    if not pid:raise ValueError("Paste a public X video post link. Broadcast links may be opened in your browser; direct HLS URLs can be cast.")
    last=None
    for base in ("https://api.fxtwitter.com/status/","https://api.vxtwitter.com/i/status/"):
        try:
            root=get_json(base+pid);t=root.get("tweet",root)
            candidates=[];videos=(t.get("media") or {}).get("videos") or []
            if videos:
                v=videos[0];candidates=[v.get("url")]+[x.get("url") for x in (v.get("variants") or [])+(v.get("formats") or []) if isinstance(x,dict)]
            candidates += [x.get("url") for x in t.get("media_extended",[]) if isinstance(x,dict) and x.get("type")=="video"]
            urls=list(dict.fromkeys(x for x in candidates if isinstance(x,str) and is_cdn(x)))
            if urls:return str(t.get("text") or t.get("full_text") or "X video")[:160],urls
        except Exception as e:last=e
    raise ValueError("No public MP4 returned. Open the post in your browser; restricted media is not supported.")
def byte_range(header,total):
    if total<=0:raise ValueError("Empty file")
    if not header:return 0,total-1,False
    m=re.fullmatch(r"bytes=(\d*)-(\d*)",header)
    if not m or not(m[1] or m[2]):raise ValueError("Invalid range")
    if not m[1]:
        n=int(m[2]); start=max(0,total-n); end=total-1
    else:
        start=int(m[1]);end=min(total-1,int(m[2])) if m[2] else total-1
    if start>=total or end<start:raise ValueError("Range outside file")
    return start,end,True
class LocalRelay:
    def __init__(self,host,file):
        self.token=secrets.token_urlsafe(32);self.file=Path(file).resolve();self.path="/"+self.token+"/"+urllib.parse.quote(self.file.name)
        owner=self
        class Handler(BaseHTTPRequestHandler):
            def log_message(self,*args):pass
            def do_OPTIONS(self):
                if self.path.split("?")[0]!=owner.path:self.send_error(404);return
                self.send_response(204);self.common();self.send_header("Content-Length","0");self.end_headers()
            def common(self):
                self.send_header("Access-Control-Allow-Origin","*");self.send_header("Access-Control-Allow-Headers","Range");self.send_header("Access-Control-Allow-Methods","GET, HEAD, OPTIONS");self.send_header("Access-Control-Expose-Headers","Content-Range, Content-Length, Accept-Ranges");self.send_header("Cache-Control","no-store")
            def do_HEAD(self):self.serve(False)
            def do_GET(self):self.serve(True)
            def serve(self,body):
                if self.path.split("?")[0]!=owner.path:self.send_error(404);return
                try:
                    with owner.file.open("rb") as f:
                        total=os.fstat(f.fileno()).st_size
                        try:start,end,partial=byte_range(self.headers.get("Range"),total)
                        except ValueError:
                            self.send_response(416);self.common();self.send_header("Content-Range",f"bytes */{total}");self.send_header("Content-Length","0");self.end_headers();return
                        self.send_response(206 if partial else 200);self.common();self.send_header("Content-Type",mimetypes.guess_type(owner.file.name)[0] or "application/octet-stream");self.send_header("Accept-Ranges","bytes");self.send_header("Content-Length",str(end-start+1))
                        if partial:self.send_header("Content-Range",f"bytes {start}-{end}/{total}")
                        self.end_headers()
                        if body:
                            f.seek(start);left=end-start+1
                            while left:
                                chunk=f.read(min(left,65536))
                                if not chunk:break
                                self.wfile.write(chunk);left-=len(chunk)
                except (OSError,ConnectionError):pass
        self.server=ThreadingHTTPServer((host,0),Handler);self.server.daemon_threads=True
        self.thread=threading.Thread(target=self.server.serve_forever,daemon=True);self.thread.start()
        self.url=f"http://{host}:{self.server.server_port}{self.path}"
    def close(self):self.server.shutdown();self.server.server_close()
def lan_for(remote):
    with socket.socket(socket.AF_INET,socket.SOCK_DGRAM) as s:
        s.connect((remote,8009));return s.getsockname()[0]
class HLSRelay:
    """LAN HLS proxy: refresh playlists and buffer/retry each segment before replying."""
    MAX_PLAYLIST=2_000_000
    MAX_SEGMENT=32*1024*1024
    def __init__(self,host,source):
        self.token=secrets.token_urlsafe(32);self.items={};self.lock=threading.RLock()
        self.root=self.register(source)
        owner=self
        class Handler(BaseHTTPRequestHandler):
            def log_message(self,*args):pass
            def common(self):
                self.send_header("Access-Control-Allow-Origin","*")
                self.send_header("Access-Control-Allow-Methods","GET, HEAD, OPTIONS")
                self.send_header("Access-Control-Allow-Headers","Range")
                self.send_header("Access-Control-Expose-Headers","Content-Length, Content-Range, Accept-Ranges")
                self.send_header("Cache-Control","no-store")
                self.send_header("Connection","close")
            def do_OPTIONS(self):
                self.send_response(204);self.common();self.send_header("Content-Length","0");self.end_headers()
            def do_HEAD(self):self.serve(False)
            def do_GET(self):self.serve(True)
            def serve(self,body):
                path=urllib.parse.urlsplit(self.path).path
                prefix="/"+owner.token+"/"
                if not path.startswith(prefix):self.send_error(404);return
                key=path[len(prefix):]
                with owner.lock:source=owner.items.get(key)
                if not source:self.send_error(404);return
                try:
                    data,status,headers=owner.fetch(source,self.headers.get("Range"))
                    if source.lower().split("?",1)[0].endswith(".m3u8") or data.lstrip().startswith(b"#EXTM3U"):
                        if status!=200:raise ValueError("Playlist returned partial response")
                        data=owner.rewrite(source,data).encode("utf-8");status=200
                        headers={"Content-Type":"application/x-mpegURL"}
                    self.send_response(status);self.common()
                    self.send_header("Content-Type",headers.get("Content-Type") or "application/octet-stream")
                    self.send_header("Accept-Ranges","bytes")
                    if headers.get("Content-Range"):self.send_header("Content-Range",headers["Content-Range"])
                    self.send_header("Content-Length",str(len(data)));self.end_headers()
                    if body:self.wfile.write(data)
                except Exception as e:
                    try:
                        payload=("Liquid Cast HLS relay: "+str(e)).encode("utf-8")
                        self.send_response(502);self.common();self.send_header("Content-Type","text/plain");self.send_header("Content-Length",str(len(payload)));self.end_headers()
                        if body:self.wfile.write(payload)
                    except OSError:pass
        self.server=ThreadingHTTPServer((host,0),Handler);self.server.daemon_threads=True
        self.thread=threading.Thread(target=self.server.serve_forever,daemon=True);self.thread.start()
        self.url="http://"+host+":"+str(self.server.server_port)+"/"+self.token+"/"+self.root
    @staticmethod
    def valid(url):
        u=urllib.parse.urlsplit(url)
        return u.scheme=="https" and bool(u.hostname) and not u.username and not u.password and u.port in (None,443)
    def register(self,url,base=None):
        absolute=urllib.parse.urljoin(base or "",url)
        if not self.valid(absolute):raise ValueError("HLS source must use a public HTTPS URL")
        key=secrets.token_urlsafe(18)
        with self.lock:self.items[key]=absolute
        return key
    def rewrite(self,source,raw):
        text=raw.decode("utf-8-sig")
        if not text.lstrip().startswith("#EXTM3U"):raise ValueError("Invalid HLS playlist")
        out=[]
        for line in text.splitlines():
            stripped=line.strip()
            if stripped and not stripped.startswith("#"):
                out.append(self.register(stripped,source))
            elif "URI=" in line:
                def repl(match):return 'URI="'+self.register(match.group(1),source)+'"'
                line=re.sub(r'URI="([^"]+)"',repl,line);out.append(line)
            else:out.append(line)
        return "\n".join(out)+"\n"
    def fetch(self,url,range_header=None):
        last=None
        for attempt in range(3):
            req=urllib.request.Request(url,headers={"User-Agent":USER_AGENT,"Accept-Encoding":"identity",**({"Range":range_header} if range_header else {})})
            try:
                with urllib.request.urlopen(req,timeout=25) as response:
                    status=response.status
                    limit=self.MAX_PLAYLIST if url.lower().split("?",1)[0].endswith(".m3u8") else self.MAX_SEGMENT
                    data=response.read(limit+1)
                    if len(data)>limit:raise ValueError("HLS response exceeds safe buffer limit")
                    length=response.headers.get("Content-Length")
                    if length and len(data)!=int(length):raise IOError("Incomplete HLS response")
                    return data,status,{"Content-Type":response.headers.get("Content-Type","application/octet-stream"),"Content-Range":response.headers.get("Content-Range")}
            except urllib.error.HTTPError as e:
                last=e
                if e.code not in (408,425,429,500,502,503,504):raise
                retry=e.headers.get("Retry-After")
                try:delay=min(2.0,max(.25,float(retry))) if retry else .25*(attempt+1)
                except ValueError:delay=.25*(attempt+1)
            except (OSError,TimeoutError) as e:
                last=e;delay=.25*(attempt+1)
            if attempt<2:time.sleep(delay)
        raise IOError("Upstream HLS failed after three attempts: "+str(last))
    def close(self):
        self.server.shutdown();self.server.server_close()

class App:
    def __init__(self,root):
        self.root=root;root.title(f"Liquid Cast • Windows {VERSION}");root.geometry("760x640");root.minsize(640,570);root.configure(bg="#f8f5fc")
        self.casts=[];self.browser=None;self.cast=None;self.relay=None;self.hls_relay=None;self.variants=[];self.file=None;self.busy=False;self.events=queue.Queue()
        style=ttk.Style();style.theme_use("clam");style.configure("TFrame",background="#f8f5fc");style.configure("TLabel",background="#f8f5fc",foreground="#302b48",font=("Segoe UI",10));style.configure("TButton",font=("Segoe UI",10),padding=8);style.configure("TNotebook",background="#f8f5fc");style.configure("TNotebook.Tab",padding=(14,8))
        shell=ttk.Frame(root,padding=18);shell.pack(fill="both",expand=True)
        ttk.Label(shell,text="Liquid Cast",font=("Segoe UI",28,"bold")).pack(anchor="w");ttk.Label(shell,text="Windows • Local media, web video and Google Cast").pack(anchor="w",pady=(0,12))
        box=ttk.Frame(shell);box.pack(fill="x");self.device=ttk.Combobox(box,state="readonly");self.device.pack(side="left",fill="x",expand=True);ttk.Button(box,text="Find TVs",command=self.discover).pack(side="left",padx=4);ttk.Button(box,text="Connect",command=self.connect).pack(side="left")
        tabs=ttk.Notebook(shell);tabs.pack(fill="both",expand=True,pady=12)
        media=ttk.Frame(tabs,padding=15);x=ttk.Frame(tabs,padding=15);help=ttk.Frame(tabs,padding=15);tabs.add(media,text="Media");tabs.add(x,text="X videos");tabs.add(help,text="Browse & help")
        ttk.Label(media,text="Direct HTTPS media URL (MP4, audio, HLS or DASH)").pack(anchor="w");self.url=tk.StringVar();ttk.Entry(media,textvariable=self.url).pack(fill="x",pady=7)
        row=ttk.Frame(media);row.pack(fill="x");ttk.Button(row,text="Cast URL",command=self.cast_url).pack(side="left");ttk.Button(row,text="Open URL in browser",command=self.open_url).pack(side="left",padx=7)
        ttk.Label(media,text="Local file (shared only with a random LAN link while open)").pack(anchor="w",pady=(20,5));self.local=ttk.Label(media,text="No file selected",wraplength=590);self.local.pack(anchor="w");r=ttk.Frame(media);r.pack(fill="x",pady=5);ttk.Button(r,text="Choose local file",command=self.choose_file).pack(side="left");ttk.Button(r,text="Cast local file",command=self.cast_file).pack(side="left",padx=8)
        ttk.Label(x,text="Search X in your signed-in browser").pack(anchor="w");self.query=tk.StringVar();ttk.Entry(x,textvariable=self.query).pack(fill="x",pady=5);self.kind=ttk.Combobox(x,values=["All videos","Recorded videos","Broadcasts"],state="readonly");self.kind.current(0);self.kind.pack(fill="x");ttk.Button(x,text="Search X",command=self.search).pack(anchor="w",pady=6)
        ttk.Label(x,text="Paste a public X video link; public post ID only is shared with lookup provider.").pack(anchor="w",pady=(12,5));self.xurl=tk.StringVar();ttk.Entry(x,textvariable=self.xurl).pack(fill="x");r=ttk.Frame(x);r.pack(fill="x",pady=6);ttk.Button(r,text="Find video",command=self.resolve).pack(side="left");ttk.Button(r,text="Open post / live broadcast",command=lambda:self.web(self.xurl.get())).pack(side="left",padx=6);self.quality=ttk.Combobox(x,state="readonly");self.quality.pack(fill="x",pady=4);ttk.Button(x,text="Cast selected quality",command=self.cast_variant).pack(anchor="w")
        ttk.Label(help,text="For streaming websites or X live broadcasts without a direct link, open the original site in Chrome or Edge and use the browser's Cast media/tab feature when available.",wraplength=620).pack(anchor="w",pady=(0,10))
        for name,address in [("X sign in","https://x.com/i/flow/login"),("Find where a movie or show is streaming","https://www.justwatch.com/us"),("Live TV guide","https://www.famelack.com/tv/us"),("Open-license media","https://archive.org/")]:ttk.Button(help,text=name,command=lambda a=address:self.web(a)).pack(fill="x",pady=3)
        ttk.Label(help,text="Native BitTorrent, Android VPN controls, and direct X broadcast resolution are not implemented in this Windows edition.",wraplength=620).pack(anchor="w",pady=10)
        r=ttk.Frame(shell);r.pack(fill="x");[(ttk.Button(r,text=label,command=lambda action=action:self.control(action)).pack(side="left",padx=3)) for label,action in [("Play","play"),("Pause","pause"),("Stop","stop")]]
        self.status=tk.StringVar(value="Connect this PC and TV to the same network.");ttk.Label(shell,textvariable=self.status,wraplength=650).pack(anchor="w",pady=8);root.after(100,self.drain);root.protocol("WM_DELETE_WINDOW",self.close)
    def say(self,s):self.status.set(s)
    def drain(self):
        while True:
            try:fn=self.events.get_nowait()
            except queue.Empty:break
            fn()
        self.root.after(100,self.drain)
    def async_task(self,fn,done=lambda x:None):
        if self.busy:self.say("Please wait for the current operation.");return
        self.busy=True
        def work():
            try:
                v=fn();self.events.put(lambda:(setattr(self,"busy",False),done(v)))
            except Exception as e:
                message=str(e);self.events.put(lambda:(setattr(self,"busy",False),self.say(message)))
        threading.Thread(target=work,daemon=True).start()
    def discover(self):
        self.say("Discovering Google Cast devices…")
        def work():
            import pychromecast
            if self.browser:self.browser.stop_discovery()
            casts,browser=pychromecast.get_chromecasts(timeout=8);return casts,browser
        def done(v):
            self.casts,self.browser=v;self.device["values"]=[c.name for c in self.casts]
            if self.casts:self.device.current(0)
            self.say(f"{len(self.casts)} devices found." if self.casts else "No TVs found. Check local network and Windows firewall.")
        self.async_task(work,done)
    def connect(self):
        i=self.device.current()
        if i<0:self.say("Find and select a TV first.");return
        target=self.casts[i];self.say("Connecting…")
        self.async_task(lambda:(target.wait(timeout=15),target)[1],lambda c:(setattr(self,"cast",c),self.say("Connected to "+c.name)))
    def web(self,s):
        u=https_url(s)
        if u:webbrowser.open(u)
        else:self.say("Enter a valid HTTPS website URL.")
    def open_url(self):self.web(self.url.get())
    def search(self):
        filters=["filter:videos","filter:native_video -filter:periscope","filter:periscope"];i=max(0,self.kind.current());self.web("https://x.com/search?q="+urllib.parse.quote(self.query.get().strip()+" "+filters[i])+"&f=live")
    def resolve(self):
        link=self.xurl.get();self.say("Finding public video…")
        def done(v):
            self.title,self.variants=v;self.quality["values"]=[(re.search(r"\d{2,5}x\d{2,5}",u).group() if re.search(r"\d{2,5}x\d{2,5}",u) else "MP4")+f" • {i+1}" for i,u in enumerate(self.variants)];self.quality.current(0);self.say("Choose a quality and cast.")
        self.async_task(lambda:resolve_x(link),done)
    def cast_variant(self):
        i=self.quality.current()
        if i>=0:self.cast_media(self.variants[i],"video/mp4",self.title)
        else:self.say("Resolve a video first.")
    def cast_url(self):
        u=https_url(self.url.get())
        if not u:self.say("Enter a direct HTTPS media URL.");return
        self.cast_media(u,mime(u),"Linked media")
    def cast_media(self,u,typ,title):
        if not self.cast:self.say("Connect a TV first.");return
        c=self.cast;self.say("Preparing media for "+c.name+"…")
        def work():
            target=u
            if typ=="application/x-mpegURL":
                if self.hls_relay:self.hls_relay.close()
                self.hls_relay=HLSRelay(lan_for(c.cast_info.host),u)
                target=self.hls_relay.url
            c.media_controller.play_media(target,typ,title=title,stream_type="LIVE" if typ=="application/x-mpegURL" else "BUFFERED")
        self.async_task(work,lambda _:self.say("Media load sent through the HLS relay. Check playback on TV." if typ=="application/x-mpegURL" else "Media load sent. Check playback on TV."))
    def choose_file(self):
        p=filedialog.askopenfilename(filetypes=[("Media","*.mp4 *.mkv *.mov *.mp3 *.wav *.m4a *.webm *.aac *.flac"),("All files","*.*")])
        if p:self.file=p;self.local.config(text=Path(p).name)
    def cast_file(self):
        if not self.cast or not self.file:self.say("Connect a TV and choose a file first.");return
        c=self.cast;p=self.file
        def work():
            if self.relay:self.relay.close()
            self.relay=LocalRelay(lan_for(c.cast_info.host),p)
            c.media_controller.play_media(self.relay.url,mimetypes.guess_type(p)[0] or "application/octet-stream",title=Path(p).name)
        self.async_task(work,lambda _:self.say("Local media sent. Keep Liquid Cast open while playing."))
    def control(self,action):
        if self.cast:self.async_task(lambda:getattr(self.cast.media_controller,action)(),lambda _:self.say("Command sent: "+action))
        else:self.say("Connect a TV first.")
    def close(self):
        if self.browser:
            try:self.browser.stop_discovery()
            except Exception:pass
        if self.relay:self.relay.close()
        if self.hls_relay:self.hls_relay.close()
        if self.cast:
            try:self.cast.disconnect()
            except Exception:pass
        self.root.destroy()
if __name__=="__main__":
    if "--self-test" in sys.argv:
        assert public_id("https://x.com/news/status/1234567890")=="1234567890"
        assert not public_id("https://x.com.evil.test/news/status/1234567890")
        assert byte_range("bytes=-3",10)==(7,9,True)
        assert mime("https://example.org/live.m3u8?q=1")=="application/x-mpegURL"
        import pychromecast
        sys.exit(0)
    root=tk.Tk();App(root);root.mainloop()
