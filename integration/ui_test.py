"""Opens Liquid Cast on a virtual phone, goes through the screens a person uses and keeps pictures of them."""
import subprocess, sys, time, os
import uiautomator2 as u2
apk, out = sys.argv[1], sys.argv[2]; os.makedirs(out, exist_ok=True); PKG = "com.liquidcast.app"; bad = []
def sh(*a): return subprocess.run(["adb", "shell", *a], capture_output=True, text=True).stdout
def ck(n, ok): print(("ok   " if ok else "FAIL ") + n, flush=True); ok or bad.append(n)
subprocess.run(["adb", "install", "-r", "-g", apk], check=True); d = u2.connect(); sh("settings", "put", "global", "hide_error_dialogs", "1"); sh("svc", "wifi", "enable"); time.sleep(15); d.press("home"); time.sleep(3); d(text="Wait").exists and d(text="Wait").click(); sh("cmd", "uimode", "night", "no")
n = [0]
def low(s):
    """a button further down the page"""
    o = d(text=s)
    for _ in range(5):
        if o.exists: return o
        w, h = d.window_size(); d.swipe(w / 2, h * .7, w / 2, h * .35, .3); time.sleep(.7)
    return o
def shot(name): n[0] += 1; time.sleep(1.2); d.screenshot(f"{out}/{n[0]:02d}-{name}.png")
def alive(w): ck(w + ": still running", bool(sh("pidof", PKG).strip()) and not d(textContains="keeps stopping").exists and not d(textContains="isn't responding").exists)
def tap(o, w):
    if d(textContains="Launcher isn").exists: d(text="Wait").click(); time.sleep(1)
    if d(text="Got it").exists: d(text="Got it").click(); time.sleep(.8)
    if not o.exists(timeout=6): ck("find " + w, False); return False
    o.click(); time.sleep(1.4); return True
desc = lambda s: d(description=s); txt = lambda s: d(text=s)
def launch(): sh("am", "start", "-W", "-n", PKG + "/.MainActivity"); time.sleep(3)
def top():
    launch()
    for _ in range(7):
        if txt("Put it on the big screen").exists or d(textStartsWith="Ready on").exists: return
        d.press("back"); time.sleep(1.3); launch()
def link(u): sh("am", "start", "-W", "-n", PKG + "/.MainActivity", "-a", "android.intent.action.SEND", "-t", "text/plain", "--es", "android.intent.extra.TEXT", u); time.sleep(4)
launch(); shot("home"); alive("home"); ck("home offers to connect", txt("Put it on the big screen").exists)
for t in ("Home", "Live TV", "Cinema", "X", "Shield"): ck("tab " + t, desc(t).exists)
d.swipe_ext("up", .7); shot("home-lower"); d.swipe_ext("down", .9)
tap(desc("Live TV"), "Live TV"); time.sleep(6); shot("live-tv"); alive("live tv")
if tap(d(descriptionStartsWith="Add to favorites"), "a star"): tap(txt("Favorites"), "Favorites"); shot("favorites"); ck("favorite kept", d(descriptionStartsWith="Remove from favorites").exists)
tap(txt("My lists"), "My lists"); shot("my-lists-empty"); tap(txt("Add a list"), "Add a list"); shot("add-list"); d.press("back"); time.sleep(1)
tap(txt("All"), "All"); time.sleep(1.5); tap(d(descriptionStartsWith="More for "), "channel menu"); ck("channel menu opens", txt("Watch on this phone").exists(timeout=4)); shot("channel-menu"); d.press("back"); time.sleep(1)
for t in ("Cinema", "X", "Shield"): tap(desc(t), t); shot("tab-" + t.lower()); alive(t)
top(); link("https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"); shot("where"); ck("asks where to play", txt("Where should it play?").exists)
tap(txt("This phone"), "This phone"); time.sleep(8); shot("plays-here"); alive("plays here"); d.press("back"); time.sleep(2)
shot("home-continue"); ck("remembers what was played", txt("Continue").exists)
tap(low("Paste a link"), "Paste a link"); shot("paste"); top(); tap(low("A website"), "website"); time.sleep(6); shot("website"); alive("website"); top()
tap(desc("Settings"), "Settings"); shot("settings"); tap(txt("Dark"), "Dark"); time.sleep(3); shot("dark-home"); alive("dark")
for t in ("Live TV", "Cinema", "X", "Shield"): tap(desc(t), t); time.sleep(1.5); shot("dark-" + t.lower().replace(" ", "-"))
top(); tap(desc("Connect my TV"), "connect"); time.sleep(3); shot("connect"); alive("connect"); top()
# hand a real video from the phone to a TV on the network, and check that every byte arrives
import hashlib, json, re
subprocess.run("ffmpeg -v error -y -f lavfi -i testsrc2=s=640x360:r=24 -f lavfi -i sine=440 -t 40 -c:v libx264 -profile:v baseline -pix_fmt yuv420p -c:a aac /tmp/clip.mp4; adb push /tmp/clip.mp4 /sdcard/Download/Family_trip.mp4", shell=True)
sh("content", "call", "--uri", "content://media", "--method", "scan_volume", "--arg", "external_primary"); time.sleep(2)
def fetch(host, path, extra=""):
    q = f"GET {path} HTTP/1.1\\r\\nHost: {host}\\r\\n{extra}\\r\\n"; r = subprocess.run(["adb", "exec-out", f"printf '{q}' | nc -w 8 {host} 18765"], capture_output=True).stdout; a, _, b = r.partition(b"\r\n\r\n"); return a.decode("latin1"), b
top(); tap(low("Roku or another way to connect"), "other ways"); shot("ways"); tap(txt("Roku"), "Roku"); time.sleep(4); shot("roku"); m = d(textMatches=r"http://[0-9.]+:18765/\w+")
if m.exists(timeout=5):
    host, tok = re.match(r"http://([0-9.]+):18765/(\w+)", m.get_text()).groups(); tap(low("Pick a video or photo"), "choose"); time.sleep(3)
    f = d(textContains="Family_trip")
    if not f.exists(timeout=3) and desc("Show roots").exists: desc("Show roots").click(); time.sleep(1.5); tap(txt("Downloads"), "Downloads")
    shot("picker"); tap(d(textContains="Family_trip"), "the video"); time.sleep(4); shot("sent"); alive("sent"); _, j = fetch(host, f"/{tok}/state")
    try:
        u = json.loads(j)["url"]; path = u.split(":18765")[1]; h, whole = fetch(host, path); real = open("/tmp/clip.mp4", "rb").read(); ck(f"the whole video arrives {len(whole)} of {len(real)}", whole == real); h, part = fetch(host, path, "Range: bytes=100000-199999\\r\\n"); ck("jumping to the middle works", " 206 " in h and part == real[100000:200000]); h, _ = fetch(host, path.replace(tok, "x" * 32)); ck("nobody gets it without the address", " 404 " in h)
    except Exception as e: ck(f"the TV can read it {e!r} {j[:200]}", False)
    ck("no copy of the video is left on the phone", "liquid-" not in sh("run-as", PKG, "ls", "cache"))
    top(); shot("on-roku"); launch(); d(description="Pause").exists and shot("mini")
else: ck("Roku address shows", False)
sh("settings", "put", "system", "font_scale", "1.6"); launch(); shot("large-text"); alive("large text"); tap(desc("Live TV"), "Live TV"); shot("large-live"); sh("settings", "put", "system", "font_scale", "1.0"); top()
sh("settings", "put", "system", "accelerometer_rotation", "0"); sh("settings", "put", "system", "user_rotation", "1"); time.sleep(3); shot("sideways"); alive("sideways"); sh("settings", "put", "system", "user_rotation", "0")
log = subprocess.run(["adb", "logcat", "-d", "-b", "crash"], capture_output=True, text=True).stdout; open(out + "/crash.txt", "w").write(log)
ck("no crashes in the log", PKG not in log); ck("never froze", "ANR in " + PKG not in subprocess.run(["adb", "logcat", "-d"], capture_output=True, text=True).stdout); print(len(bad), "problems:", bad); sys.exit(1 if bad else 0)
