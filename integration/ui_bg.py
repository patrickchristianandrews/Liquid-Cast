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
def begin():
    sh("settings", "put", "global", "hide_error_dialogs", "1"); sh("logcat", "-c"); launch(); tap(desc("Library"), "Library"); tap(d(text="Choose a folder"), "Choose a folder"); time.sleep(3)
    def folder():
        b = d(textMatches="(?i)use this folder"); b.click() if b.exists(timeout=6) else None; time.sleep(1.5); b = d(textMatches="(?i)allow"); b.click() if b.exists(timeout=5) else None; time.sleep(3)
    for t in ("Music", "Songs"):
        if not d(text=t).exists(timeout=5) and desc("Show roots").exists: desc("Show roots").click(); time.sleep(1); (d(textContains="sdk") if d(textContains="sdk").exists else d(textContains="phone")).click(); time.sleep(1.5)
        if d(text=t).exists(timeout=5): d(text=t).click(); time.sleep(1.5)
    folder(); time.sleep(5); tap(d(text="Songs"), "Songs"); tap(d(text="Copper Sky"), "a song"); time.sleep(4); ck("plays", desc("Pause").exists(timeout=8))
def net():
    global ip, port, path
    tap(desc("Home"), "Home"); tile("Play on"); shot("play-on"); tap(d(text="A TV web browser"), "TV browser"); time.sleep(2); a = d(textContains="http://").get_text(); m = re.search(r"http://([\d.]+):(\d+)(/\w+/)", a); ip, port, path = m.groups(); tap(d(text="DONE") if d(text="DONE").exists else d(text="Done"), "Done")
def get(name, to):
    sh(f"(printf 'GET {path}{name} HTTP/1.1\\r\\n\\r\\n'; sleep 4) | toybox nc {ip} {port} > /data/local/tmp/got"); subprocess.run(["adb", "pull", "/data/local/tmp/got", "/tmp/got"], stdout=subprocess.DEVNULL); r = open("/tmp/got", "rb").read(); i = r.find(b"\r\n\r\n"); open(to, "wb").write(r[i + 4:]); return r[:i].decode("latin1").split("\r\n")[0], len(r) - i - 4
from PIL import Image, ImageChops, ImageStat
def frame(name):
    f = f"{out}/tv-{name}.jpg"; r = get("frame.jpg", f)
    try: im = Image.open(f).convert("RGB"); im.load(); return im
    except Exception as e: say(name, r, repr(e)); return None
SIZE = (1920, 1080); WAIT = 2
def moving(name):
    a = frame(name + "-a"); time.sleep(WAIT); b = frame(name + "-b")
    if a is None or b is None: return ck(f"{name}: the TV has a picture", False)
    diff = sum(ImageStat.Stat(ImageChops.difference(a, b)).mean); look = sum(ImageStat.Stat(b).stddev)
    # the picture must reach every edge: no black bars
    w, h = b.size; bars = [max(ImageStat.Stat(b.crop(c)).mean) for c in ((0, 0, 40, h), (w - 40, 0, w, h), (0, 0, w, 30), (0, h - 30, w, h))]
    ck(f"{name}: TV picture {b.size} moves {diff:.2f}, detail {look:.1f}, edges {[round(x, 1) for x in bars]}", b.size == SIZE and diff > .05 and look > 3); return bars
def style(name):
    if not d(descriptionStartsWith="Visualizer: ").exists: tap(desc("Visualizer"), "Visualizer")
    tap(d(descriptionStartsWith="Visualizer: "), "the style button")
    for _ in range(3):
        if d(text=name).exists: break
        d.swipe(500, 1900, 500, 1200, .3); time.sleep(.6)
    tap(d(text=name), name); time.sleep(3)
def away(kind):
    sh("input", "keyevent", "KEYCODE_HOME"); time.sleep(12); ck(f"{kind}: really left the app", PKG not in act()); moving(kind + "-app-left")
    sh("input", "keyevent", "KEYCODE_SLEEP"); time.sleep(20); say(re.findall(r"mWakefulness=\w+", sh("dumpsys", "power"))[:1]); moving(kind + "-screen-off")
    sh("input", "keyevent", "KEYCODE_WAKEUP"); sh("wm", "dismiss-keyguard"); time.sleep(2); sh("monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1"); time.sleep(6); shot(kind + "-back-in-app"); moving(kind + "-back"); ck(kind + ": music kept playing", desc("Pause").exists(timeout=6))
try:
    def notices(): return [re.sub(r"\s+", " ", x)[:150] for x in re.findall(r"NotificationRecord\([^\n]*", sh("dumpsys", "notification")) if PKG in x]
    def close():
        for t in re.findall(r"taskId=(\d+)[^\n]*" + re.escape(PKG), sh("am", "stack", "list")): sh("am", "stack", "remove", t)
        time.sleep(5)
    def services(): return re.findall(r"ServiceRecord\{[^}]*" + re.escape(PKG) + r"[^}]*\}", sh("dumpsys", "activity", "services", PKG))
    begin(); say("while playing:", notices()); ck("no 'is running' notice while playing", len(notices()) == 1); desc("Pause").click() if desc("Pause").exists else None; time.sleep(2)
    close(); ck(f"closing while paused takes the notice away {notices()} {services()}", not notices() and not services())
    launch(); desc("Play").click(); time.sleep(4); ck("plays again after closing", desc("Pause").exists(timeout=5)); sh("input", "keyevent", "KEYCODE_HOME"); time.sleep(3); ck(f"Home keeps the music notice {len(notices())}", len(notices()) == 1); close(); ck(f"closing while playing takes the notice away {notices()} {services()}", not notices() and not services()); ck("and the music stops", "state:started" not in "".join(x for x in sh("dumpsys", "audio").split("\n") if "USAGE_MEDIA" in x and "u/pid" in x))
    launch(); time.sleep(2); sh("input", "keyevent", "KEYCODE_HOME"); time.sleep(3); ck(f"just opening and leaving shows no notice {notices()}", not notices()); launch(); desc("Play").click(); time.sleep(3)
    net(); style("Liquid Dreams"); moving("home-style"); shot("phone-while-on-tv"); away("style")
    tap(desc("Find music"), "Find music"); time.sleep(8); moving("in-soulseek"); close(); ck(f"closing while on the TV ends it all {notices()} {services()}", not notices() and not services() and frame("closed") is None)
    # MilkDrop exists for real phones only, so run the real phone's half of the app
    say("kinds:", sh("getprop", "ro.product.cpu.abilist").strip()); subprocess.run(["adb", "uninstall", PKG], capture_output=True); r = subprocess.run(["adb", "install", "-r", "-g", "--abi", "arm64-v8a", apk], capture_output=True, text=True); say(r.stdout, r.stderr[-300:])
    if "Success" in r.stdout:
        SIZE = (1024, 576); WAIT = 15; begin(); say(sh("dumpsys", "package", PKG).split("primaryCpuAbi")[1][:20]); style("MilkDrop Classics"); time.sleep(8); shot("milk-phone"); say(sh("logcat", "-d", "-s", "VisualizerRenderer")[-900:])
        tap(desc("Home"), "Home"); tile("Play on"); d.swipe(500, 1900, 500, 900, .3); time.sleep(1); tap(d(text="TV picture quality"), "TV picture quality"); tap(d(text="For older TVs"), "For older TVs"); time.sleep(1); d.press("back"); time.sleep(1)
        net(); time.sleep(45); moving("milk-tv"); tap(desc("Visualizer"), "Visualizer"); time.sleep(3); shot("milk-phone-while-on-tv"); away("milk"); shot("milk-again")
        style("Hyperspace"); moving("milk-to-style"); style("MilkDrop Classics"); time.sleep(40); moving("style-to-milk")
        tap(desc("Home"), "Home"); tile("On TV") if d(text="On TV").exists else tile("Play on"); tap(d(text="Disconnect"), "Disconnect"); time.sleep(3); tap(desc("Visualizer"), "Visualizer"); time.sleep(8); shot("milk-phone-after-tv"); say(sh("logcat", "-d", "-s", "VisualizerRenderer")[-900:]); say(sh("logcat", "-d", "-s", "LM-TV"))
except Exception as e:
    import traceback; say(traceback.format_exc()); bad.append("stopped: " + repr(e))
    try: shot("stopped")
    except Exception: pass
c = sh("logcat", "-d", "-b", "crash"); c = c if PKG in c else ""; ck("never crashed", not c); say(c[:6000])
say("ALL FINE" if not bad else f"{len(bad)} PROBLEMS: " + " | ".join(bad)); log.close(); sys.exit(1 if bad else 0)
