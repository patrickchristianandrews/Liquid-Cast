"""Opens Liquid Cast on a virtual phone, goes through the screens a person uses and keeps pictures of them."""
import subprocess, sys, time, os
import uiautomator2 as u2
apk, out = sys.argv[1], sys.argv[2]; os.makedirs(out, exist_ok=True); PKG = "com.liquidcast.app"; bad = []
def sh(*a): return subprocess.run(["adb", "shell", *a], capture_output=True, text=True).stdout
def ck(n, ok): print(("ok   " if ok else "FAIL ") + n, flush=True); ok or bad.append(n)
subprocess.run(["adb", "install", "-r", "-g", apk], check=True); d = u2.connect(); sh("cmd", "uimode", "night", "no")
n = [0]
def shot(name): n[0] += 1; time.sleep(1.2); d.screenshot(f"{out}/{n[0]:02d}-{name}.png")
def alive(w): ck(w + ": still running", bool(sh("pidof", PKG).strip()) and not d(textContains="keeps stopping").exists and not d(textContains="isn't responding").exists)
def tap(o, w):
    if d(text="Got it").exists: d(text="Got it").click(); time.sleep(.8)
    if not o.exists(timeout=6): ck("find " + w, False); return False
    o.click(); time.sleep(1.4); return True
desc = lambda s: d(description=s); txt = lambda s: d(text=s)
def launch(): sh("am", "start", "-W", "-n", PKG + "/.MainActivity"); time.sleep(3)
def top():
    launch()
    for _ in range(7):
        if txt("Put it on the big screen").exists: return
        d.press("back"); time.sleep(1.3); launch()
def link(u): sh("am", "start", "-W", "-n", PKG + "/.MainActivity", "-a", "android.intent.action.SEND", "-t", "text/plain", "--es", "android.intent.extra.TEXT", u); time.sleep(4)
launch(); shot("home"); alive("home"); ck("home offers to connect", txt("Put it on the big screen").exists)
for t in ("Home", "Live TV", "Cinema", "X", "Shield"): ck("tab " + t, desc(t).exists)
d.swipe_ext("up", .7); shot("home-lower"); d.swipe_ext("down", .9)
tap(desc("Live TV"), "Live TV"); time.sleep(6); shot("live-tv"); alive("live tv")
if tap(d(descriptionStartsWith="Add to favorites"), "a star"): tap(txt("Favorites"), "Favorites"); shot("favorites"); ck("favorite kept", d(descriptionStartsWith="Remove from favorites").exists)
tap(txt("My lists"), "My lists"); shot("my-lists-empty"); tap(txt("Add a list"), "Add a list"); shot("add-list"); d.press("back"); time.sleep(1)
tap(txt("All"), "All"); tap(d(descriptionStartsWith="More for "), "channel menu"); shot("channel-menu"); d.press("back"); time.sleep(1)
for t in ("Cinema", "X", "Shield"): tap(desc(t), t); shot("tab-" + t.lower()); alive(t)
top(); link("https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"); shot("where"); ck("asks where to play", txt("Where should it play?").exists)
tap(txt("This phone"), "This phone"); time.sleep(8); shot("plays-here"); alive("plays here"); d.press("back"); time.sleep(2)
shot("home-continue"); ck("remembers what was played", txt("Continue").exists)
tap(txt("Paste a link"), "Paste a link"); shot("paste"); top(); tap(txt("A website"), "website"); time.sleep(6); shot("website"); alive("website"); top()
tap(desc("Settings"), "Settings"); shot("settings"); tap(txt("Dark"), "Dark"); time.sleep(3); shot("dark-home"); alive("dark")
for t in ("Live TV", "Cinema", "X", "Shield"): tap(desc(t), t); time.sleep(1.5); shot("dark-" + t.lower().replace(" ", "-"))
top(); tap(txt("Connect my TV"), "connect"); time.sleep(3); shot("connect"); alive("connect"); top()
sh("settings", "put", "system", "font_scale", "1.6"); launch(); shot("large-text"); alive("large text"); tap(desc("Live TV"), "Live TV"); shot("large-live"); sh("settings", "put", "system", "font_scale", "1.0"); top()
sh("settings", "put", "system", "accelerometer_rotation", "0"); sh("settings", "put", "system", "user_rotation", "1"); time.sleep(3); shot("sideways"); alive("sideways"); sh("settings", "put", "system", "user_rotation", "0")
log = subprocess.run(["adb", "logcat", "-d", "-b", "crash"], capture_output=True, text=True).stdout; open(out + "/crash.txt", "w").write(log)
ck("no crashes in the log", PKG not in log); print(len(bad), "problems:", bad); sys.exit(1 if bad else 0)
