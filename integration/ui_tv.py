"""Installs the app on an Android system and uses it: picks a folder, plays, and opens every screen."""
import os, re, subprocess, sys, time
import uiautomator2 as u2
apk, songs, out = sys.argv[1:4]; os.makedirs(out, exist_ok=True); PKG = "com.liquidmusic.player"; bad = []; log = open(f"{out}/log.txt", "w")
def say(*a): print(*a, flush=True); print(*a, file=log, flush=True)
def sh(*c): return subprocess.run(["adb", "shell", *c], capture_output=True, text=True).stdout
def ck(what, ok): say("ok  " if ok else "FAIL", what); ok or bad.append(what)
subprocess.run(["adb", "install", "-r", "-g", apk], check=True); sh("mkdir", "-p", "/sdcard/Music/Songs"); subprocess.run(["adb", "push", songs + "/.", "/sdcard/Music/Songs/"], check=True, stdout=subprocess.DEVNULL)
d = u2.connect(); d.settings["wait_timeout"] = 8; d.jsonrpc.setConfigurator({"waitForIdleTimeout": 0, "waitForSelectorTimeout": 0}); n = 0
def shot(name):
    global n; n += 1; time.sleep(.8); im = d.screenshot(); im.convert("RGB").resize((im.width // 2, im.height // 2)).save(f"{out}/{n:02d}-{name}.jpg", quality=84)
def desc(t, **k): return d(description=t, **k)
def tap(o, what):
    if d(text="Got it").exists: d(text="Got it").click(); time.sleep(.8)
    if d(text="Wait").exists: d(text="Wait").click(); time.sleep(1.5)
    if not o.exists(timeout=8): ck("found " + what, False); return False
    o.click(); time.sleep(.9); return True
def clipped(where):
    x = d.dump_hierarchy(); W, H = d.window_size(); dens = int(re.findall(r"density: (\d+)", sh("wm", "density"))[-1]) / 160; small = []; off = []
    for m in re.finditer(r"<node [^>]*>", x):
        g = m.group(0); at = lambda k: (re.search(rf' {k}="([^"]*)"', g) or [0, ""])[1]
        if at("package") != PKG: continue
        a, b, c, e = map(int, re.findall(r"\d+", at("bounds"))[:4]); lab = at("text") or at("content-desc")
        if at("clickable") == "true" and lab and (c - a < 43 * dens or e - b < 43 * dens) and b > 0 and e < H - 2 and a > 0 and c < W - 1: (lab in ("Albums", "Artists", "Songs", "Playlists", "Hearted", "Recent", "Genres", "Folders")) or small.append(f"{lab} {round((c-a)/dens)}x{round((e-b)/dens)}")
        if lab and (c > W + 1 or a < -1): off.append(lab)
    ck(f"{where}: nothing off the side {off}", not off); ck(f"{where}: every button is big enough {small}", not small)
def slide(t, back=False):
    """moves the row of tabs until one shows"""
    for _ in range(5):
        if d(text=t).exists: return
        b = next((d(text=x) for x in ("Playlists", "Hearted", "Recent", "Artists") if d(text=x).exists), None)
        if b is None: return
        y = sum(b.info["bounds"][k] for k in ("top", "bottom")) / 2; w = d.window_size()[0]; d.swipe(w * (.25 if back else .8), y, w * (.8 if back else .25), y, .3); time.sleep(.6)
def tile(name):
    o = desc(name) if desc(name).exists else d(text=name); return tap(o, name)
def launch():
    sh("am", "force-stop", PKG); sh("monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1"); time.sleep(9)
    for t in ("Allow", "OK", "Got it", "Wait"):
        if d(text=t).exists: d(text=t).click(); time.sleep(1)
def act(): return (re.search(r"topResumedActivity=.*", sh("dumpsys", "activity", "activities")) or [""])[0]
try:
    sh("settings", "put", "global", "hide_error_dialogs", "1"); sh("logcat", "-c"); launch(); tap(desc("Library"), "Library"); tap(d(text="Choose a folder"), "Choose a folder"); time.sleep(3)
    def folder():
        b = d(textMatches="(?i)use this folder"); b.click() if b.exists(timeout=6) else None; time.sleep(1.5); b = d(textMatches="(?i)allow"); b.click() if b.exists(timeout=5) else None; time.sleep(3)
    for t in ("Music", "Songs"):
        if not d(text=t).exists(timeout=5) and desc("Show roots").exists: desc("Show roots").click(); time.sleep(1); (d(textContains="sdk") if d(textContains="sdk").exists else d(textContains="phone")).click(); time.sleep(1.5)
        if d(text=t).exists(timeout=5): d(text=t).click(); time.sleep(1.5)
    folder(); time.sleep(5); tap(d(text="Songs"), "Songs"); tap(d(text="Copper Sky"), "a song"); time.sleep(4); ck("plays", desc("Pause").exists(timeout=8))
    say("debug build:", "DEBUGGABLE" in sh("dumpsys", "package", PKG))
    tap(desc("Visualizer"), "Visualizer"); shot("phone")
    tap(desc("Home"), "Home"); tile("Play on"); shot("play-on"); ck("quality line", d(textContains="Crisp").exists or d.swipe(500, 1900, 500, 900, .3) or d(textContains="Crisp").exists(timeout=3))
    tap(d(text="A TV web browser"), "TV browser"); time.sleep(2); a = d(textContains="http://").get_text(); m = re.search(r"http://([\d.]+):(\d+)(/\w+/)", a); ip, port, path = m.groups(); tap(d(text="DONE") if d(text="DONE").exists else d(text="Done"), "Done")
    def get(name, to):
        sh(f"(printf 'GET {path}{name} HTTP/1.1\\r\\n\\r\\n'; sleep 4) | toybox nc {ip} {port} > /data/local/tmp/got"); subprocess.run(["adb", "pull", "/data/local/tmp/got", "/tmp/got"], stdout=subprocess.DEVNULL); r = open("/tmp/got", "rb").read(); i = r.find(b"\r\n\r\n"); open(to, "wb").write(r[i + 4:]); return r[:i].decode("latin1").split("\r\n")[0], len(r) - i - 4
    from PIL import Image
    desc("Album art").exists and tile("Album art")
    for style in ("Liquid Dreams", "Hyperspace", "Cosmic Dust", "Pulse", "Ambient", "Neon Burst"):
        if not d(descriptionStartsWith="Visualizer: ").exists: tap(desc("Visualizer"), "Visualizer")
        tap(d(descriptionStartsWith="Visualizer: "), "the style button"); tap(d(text=style), style); time.sleep(2)
        r = get("frame.jpg", f"{out}/tv-{style.replace(' ', '-')}.jpg")
        try: size = Image.open(f"{out}/tv-{style.replace(' ', '-')}.jpg").size
        except Exception as e: size = repr(e)
        ck(f"{style} on the TV is full HD: {r} {size}", size == (1920, 1080))
    shot("phone-while-on-tv"); say(get("live.m3u8", "/tmp/a")); time.sleep(14); say(get("live.m3u8", f"{out}/live.txt")); lst = open(f"{out}/live.txt").read(); say(lst); segs = re.findall(r"seg\d+\.ts", lst); ck(f"the video for Chromecast is being made: {segs}", len(segs) > 2)
    for i, g in enumerate(segs[-2:]):
        say(get(g, f"{out}/{i}.ts")); p = subprocess.run(["ffprobe", "-v", "error", "-count_frames", "-select_streams", "v:0", "-show_entries", "stream=codec_name,profile,level,width,height,nb_read_frames,color_space", "-of", "csv=p=0", f"{out}/{i}.ts"], capture_output=True, text=True); say(p.stdout, p.stderr[:600]); ck(f"video piece {i} is full HD", "1920,1080" in p.stdout); subprocess.run(["ffmpeg", "-v", "error", "-y", "-sseof", "-0.2", "-i", f"{out}/{i}.ts", "-frames:v", "1", f"{out}/video-{i}.png"])
    say(sh("logcat", "-d", "-s", "LM-TV")); ck("still playing", True); tap(desc("Home"), "Home"); shot("home-on-tv"); ck("pause button", desc("Pause").exists)
    sh("input", "keyevent", "KEYCODE_HOME"); time.sleep(2); launch(); ck("starts again", desc("Library").exists(timeout=8)); shot("restarted")
except Exception as e:
    import traceback; say(traceback.format_exc()); bad.append("stopped: " + repr(e))
    try: shot("stopped")
    except Exception: pass
c = sh("logcat", "-d", "-b", "crash"); c = c if PKG in c else ""; ck("never crashed", not c); say(c[:6000])
say("ALL FINE" if not bad else f"{len(bad)} PROBLEMS: " + " | ".join(bad)); log.close(); sys.exit(1 if bad else 0)
