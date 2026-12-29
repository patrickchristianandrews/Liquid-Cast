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
    sh("logcat", "-c"); launch(); tap(desc("Library"), "Library"); tap(d(text="Choose a folder"), "Choose a folder"); time.sleep(3)
    def folder():
        b = d(textMatches="(?i)use this folder"); b.click() if b.exists(timeout=6) else None; time.sleep(1.5); b = d(textMatches="(?i)allow"); b.click() if b.exists(timeout=5) else None; time.sleep(3)
    for t in ("Music", "Songs"):
        if not d(text=t).exists(timeout=5) and desc("Show roots").exists: desc("Show roots").click(); time.sleep(1); (d(textContains="sdk") if d(textContains="sdk").exists else d(textContains="phone")).click(); time.sleep(1.5)
        if d(text=t).exists(timeout=5): d(text=t).click(); time.sleep(1.5)
    folder(); time.sleep(5); tap(d(text="Songs"), "Songs"); tap(d(text="Copper Sky"), "a song"); time.sleep(4); ck("plays", desc("Pause").exists(timeout=8))
    def turn(on): sh("settings", "put", "system", "accelerometer_rotation", "0"); sh("settings", "put", "system", "user_rotation", "1" if on else "0"); time.sleep(3)
    for mode in ("light", "dark"):
        turn(True); w, h = d.window_size(); ck(f"{mode}: turned sideways {w}x{h}", w > h); shot(mode + "-sideways"); clipped(mode + " sideways")
        art = desc("Album art. Swipe to change songs"); r = art.info["bounds"] if art.exists else dict(left=0, right=0, top=0, bottom=0); ck(f"{mode}: the picture fills the screen {r}", r["right"] - r["left"] > w * .85 and r["bottom"] - r["top"] > h * .75)
        for b in ("Pause", "Next song", "Previous song", "Shuffle, off", "Add to Hearted", "More for this song"): ck(f"{mode}: {b} is there", desc(b).exists)
        tap(desc("Pause"), "Pause"); ck(mode + ": pauses", desc("Play").exists(timeout=3)); tap(desc("Play"), "Play"); tap(desc("More for this song"), "More"); shot(mode + "-song"); (d(text="Everything else").exists or d.swipe(w / 2, h * .85, w / 2, h * .3, .3)); time.sleep(.7); tap(d(text="Everything else"), "Everything else"); shot(mode + "-more")
        for _ in range(4):
            if d(text="Library").exists: break
            d.swipe(w / 2, h * .85, w / 2, h * .4, .3); time.sleep(.7)
        tap(d(text="Library"), "Library"); time.sleep(1); shot(mode + "-library"); ck(mode + ": songs show in the sideways library", any(d(text=x).exists for x in ("Slow Tide", "Low Water", "Copper Sky", "Neon Rooms"))); clipped(mode + " sideways library")
        d.press("back"); time.sleep(1.5); d.press("back") if not desc("More for this song").exists else None; time.sleep(1); turn(False); tap(desc("Home"), "Home"); shot(mode + "-upright-again"); clipped(mode + " upright again"); ck(mode + ": still playing after turning", desc("Pause").exists(timeout=4))
        if mode == "light": tap(desc("More"), "More"); tap(d(text="Dark Mode"), "Dark Mode"); time.sleep(4)
    tap(desc("Visualizer"), "Visualizer"); turn(True); shot("visualizer-sideways"); turn(False); tap(desc("Home"), "Home")
    tap(desc("Find music"), "Find music"); time.sleep(5); shot("soulseek"); tap(d(text="OK"), "OK"); time.sleep(3); folder(); time.sleep(2); shot("soulseek-ready"); ck("Soulseek setup finishes", not d(text="Choose download location").exists)
    for name in ("search", "transfers", "browse"):
        o = d(resourceIdMatches=".*navigation_" + name); ck("Soulseek has " + name, o.exists(timeout=4)); o.exists and o.click(); time.sleep(2); shot("soulseek-" + name)
    d.press("back"); time.sleep(3); ck("Back goes to the player", desc("Album art. Swipe to change songs").exists(timeout=6)); shot("back"); tap(desc("Find music"), "Find music"); time.sleep(3); shot("place-kept"); ck("comes back to the same place", not desc("Album art. Swipe to change songs").exists); tap(d(resourceIdMatches=".*liquid_mini_play"), "mini play"); time.sleep(1.5); tap(d(resourceIdMatches=".*liquid_mini$"), "the strip"); time.sleep(2); ck("the strip pauses the music and opens the player", desc("Play").exists(timeout=5)); shot("end")
except Exception as e:
    import traceback; say(traceback.format_exc()); bad.append("stopped: " + repr(e))
    try: shot("stopped")
    except Exception: pass
c = sh("logcat", "-d", "-b", "crash"); c = c if PKG in c else ""; ck("never crashed", not c); say(c[:6000])
say("ALL FINE" if not bad else f"{len(bad)} PROBLEMS: " + " | ".join(bad)); log.close(); sys.exit(1 if bad else 0)
