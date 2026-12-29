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
    sh("logcat", "-c"); launch(); ck("opens on the player", desc("Play").exists(timeout=20) and "MainActivity" in act()); shot("first"); clipped("first screen")
    tap(desc("Library"), "Library"); shot("library-empty"); clipped("empty library"); tap(d(text="Choose a folder"), "Choose a folder"); time.sleep(3)
    for t in ("Music", "Songs"):
        if not d(text=t).exists(timeout=5):
            if desc("Show roots").exists: desc("Show roots").click(); time.sleep(1); (d(textContains="sdk") if d(textContains="sdk").exists else d(textContains="phone")).click(); time.sleep(1.5)
        if d(text=t).exists(timeout=5): d(text=t).click(); time.sleep(1.5)
    shot("picker"); b = d(textMatches="(?i)use this folder"); b.click() if b.exists(timeout=5) else None; time.sleep(1.5); b = d(textMatches="(?i)allow"); b.click() if b.exists(timeout=5) else None; time.sleep(7)
    ck("finds the artists", d(textContains="The Velvet Hours").exists(timeout=20) and d(textContains="June Marlow").exists); shot("artists"); clipped("artists")
    for t, w in (("Albums", "Neon Rooms"), ("Songs", "Paper Lanterns"), ("Folders", "Songs")): slide(t); tap(d(text=t), t); ck(t + " lists them", d(text=w).exists(timeout=4)); shot(t.lower())
    clipped("folders"); slide("Artists", True); tap(d(text="Artists"), "Artists"); tap(d(text="The Velvet Hours"), "an artist"); ck("shows the albums of one artist", d(text="Neon Rooms").exists(timeout=4) and not d(text="Low Water").exists); tap(d(text="Neon Rooms"), "an album"); shot("album"); clipped("album")
    tap(d(text="Midnight City Lights"), "a song"); time.sleep(4); ck("plays", desc("Pause").exists(timeout=8)); ck("shows the artist", d(text="The Velvet Hours").exists); shot("playing"); clipped("player")
    t1 = d(textMatches=r"0:\d\d").get_text(); time.sleep(4); t2 = d(textMatches=r"0:\d\d").get_text(); ck(f"time moves {t1} {t2}", t1 != t2)
    tap(desc("Add to Hearted"), "heart"); ck("hearted", desc("Remove from Hearted").exists(timeout=3)); tap(desc("Shuffle, off"), "shuffle"); ck("shuffle on", desc("Shuffle, on").exists(timeout=3)); tap(desc("Shuffle, on"), "shuffle"); tap(desc("Repeat, off"), "repeat"); ck("repeat one", desc("Repeat this song").exists(timeout=3)); tap(desc("Repeat this song"), "repeat"); tap(desc("Repeat the queue"), "repeat")
    tap(d(text="Lyrics"), "Lyrics"); time.sleep(1.5); ck("reads the words beside the song", d(textContains="made up words").exists(timeout=6)); shot("lyrics"); clipped("lyrics"); tap(d(text="Last line"), "a line"); time.sleep(1.5); shot("lyrics-jump"); d.press("back"); time.sleep(1); ck("jumped to that line", d(textMatches=r"0:4\d").exists(timeout=4))
    tap(desc("Next song"), "next"); time.sleep(3); ck("next song", d(text="Paper Lanterns").exists(timeout=5)); tap(d(text="Lyrics"), "Lyrics"); ck("reads the words inside the song", d(textContains="kept inside the song").exists(timeout=10)); shot("lyrics-plain"); tap(d(text="Find online"), "Find online"); time.sleep(5); shot("lyrics-online"); ck("online search comes back", d(text="Find online").exists(timeout=20)); d.press("back"); time.sleep(.8); d.press("back"); time.sleep(1); ck("back closes the panel", d(text="Queue").exists(timeout=3))
    tap(d(text="Queue"), "Queue"); shot("queue"); clipped("queue"); d.press("back"); time.sleep(.8)
    tap(d(text="Equalizer"), "Equalizer"); tap(d(text="Party"), "Party"); shot("equalizer"); clipped("equalizer"); r = d(descriptionContains="Middle").info["bounds"]; d.swipe((r["left"] + r["right"]) / 2, (r["top"] + r["bottom"]) / 2, (r["left"] + r["right"]) / 2, r["top"] + (r["bottom"] - r["top"]) * .25, .3); time.sleep(.6); ck("a slider makes it your own mix", d(text="Your own mix").exists(timeout=3)); shot("equalizer-own"); d.press("back"); time.sleep(1.5); ck("still plays with the equalizer on", desc("Pause").exists(timeout=4))
    tile("Sleep"); tap(d(text="15 min"), "15 min"); ck("counts down", d(textMatches=r"14:\d\d|15:00").exists(timeout=3)); shot("sleep"); clipped("sleep"); d.press("back"); time.sleep(.8); shot("tiles-on")
    tap(d(text="Play on"), "Play on"); shot("output"); clipped("output"); d.press("back"); time.sleep(.8)
    tap(d(text="Visualizer"), "Visualizer"); time.sleep(2); shot("visualizer"); clipped("visualizer"); tap(d(descriptionContains="Change it"), "style"); shot("styles"); clipped("styles"); tap(d(text="Hyperspace"), "Hyperspace"); time.sleep(1.5); shot("hyperspace"); tap(desc("Full screen"), "full screen"); time.sleep(2.5); d(text="Got it").exists and d(text="Got it").click(); time.sleep(1); shot("full"); d.orientation = "l"; time.sleep(2); ck("full screen fills the screen sideways", (lambda b: b["right"] - b["left"] > d.window_size()[0] * .9)(d(descriptionContains="Full screen visualizer").info["bounds"])); shot("full-sideways"); d.orientation = "n"; time.sleep(2); d.press("back"); time.sleep(1); ck("back leaves full screen", d(text="Queue").exists(timeout=4))
    tap(d(descriptionContains="Change it"), "style"); tap(d(text="MilkDrop Classics"), "MilkDrop"); time.sleep(7); shot("milkdrop"); say("note: MilkDrop needs a real phone chip"); d.press("back"); time.sleep(1.2); ck("back goes to the album art", desc("Album art. Swipe to change songs").exists(timeout=4))
    tap(desc("Shuffle, off"), "shuffle"); tap(desc("Next song"), "next"); time.sleep(3); one = sh("run-as", PKG, "cat", f"shared_prefs/liquid_music.xml"); tap(desc("Next song"), "next"); time.sleep(3); tap(desc("Previous song"), "previous"); time.sleep(3); two = sh("run-as", PKG, "cat", f"shared_prefs/liquid_music.xml"); g = lambda x: (re.search(r'name="track">([^<]*)', x) or ["", "?"])[1]; ck(f"Previous goes back while shuffling: {g(one)} / {g(two)}", g(one) == g(two) != "?"); tap(desc("Shuffle, on"), "shuffle")
    tap(desc("Pause"), "pause"); p1 = d(textMatches=r"\d:\d\d").get_text(); tap(d(text="Lyrics"), "Lyrics"); d.press("back"); ck("pausing holds the place", d(textMatches=r"\d:\d\d").get_text() == p1); tap(desc("Play"), "play")
    r = desc("Album art. Swipe to change songs").info["bounds"]; y = (r["top"] + r["bottom"]) / 2; d.swipe(r["right"] * .85, y, r["right"] * .2, y, .15); time.sleep(4); ck("swiping changes the song", not d(text="Paper Lanterns").exists)
    tap(desc("More"), "More"); shot("menu"); clipped("menu"); tap(d(text="Hearted"), "Hearted"); ck("hearted songs", d(text="Midnight City Lights").exists(timeout=5)); shot("hearted"); ck("small player in the library", d(descriptionContains="Open the player").exists); d.press("back"); time.sleep(1)
    tap(desc("Library"), "Library"); tap(d(text="Songs"), "Songs"); tap(d(text="Copper Sky"), "Copper Sky"); time.sleep(4); shot("own-picture"); tap(desc("Library"), "Library"); tap(d(textContains="Glass Garden"), "long name"); time.sleep(3); shot("long-name")
    tap(desc("More"), "More"); tap(d(text="Dark Mode"), "Dark Mode"); time.sleep(4); ck("music goes on through the change", desc("Pause").exists(timeout=8)); shot("dark-player"); clipped("dark player")
    for t in ("Queue", "Lyrics", "Play on"): tap(d(text=t), t); shot("dark-" + t.lower()); d.press("back"); time.sleep(.8)
    e = d(text="My mix") if d(text="My mix").exists else d(text="Equalizer"); tap(e, "Equalizer"); shot("dark-equalizer"); d.press("back"); time.sleep(.8); tap(d(text="Visualizer"), "Visualizer"); time.sleep(1); shot("dark-visualizer"); tap(desc("More"), "More"); shot("dark-menu"); d.press("back"); time.sleep(.8); tap(desc("Library"), "Library"); shot("dark-library"); tap(desc("Library options"), "options"); shot("dark-dialog"); d.press("back"); time.sleep(.8); tap(desc("Home"), "Home")
    for name, size, den, font, turn in (("small", "720x1280", 320, "1.0", 0), ("small-big-text", "720x1280", 320, "1.3", 0), ("tiny", "640x1136", 320, "1.0", 0), ("tablet", "1600x2560", 320, "1.0", 0), ("sideways", None, None, "1.0", 1)):
        if size: sh("wm", "size", size); sh("wm", "density", str(den))
        else: sh("wm", "size", "reset"); sh("wm", "density", "reset")
        sh("settings", "put", "system", "font_scale", font); sh("settings", "put", "system", "accelerometer_rotation", "0"); sh("settings", "put", "system", "user_rotation", str(turn)); setattr(d, "orientation", "l" if turn else "n"); launch(); shot(name); clipped(name); ck(name + ": everything can be reached", desc("More for this song").exists if turn else desc("Queue").exists and desc("Lyrics").exists and (desc("Play on").exists or d(description="More").count >= 2))
        if turn: tap(desc("More for this song"), "More"); shot(name + "-song"); tap(d(text="Everything else"), "Everything else"); shot(name + "-more"); tap(d(text="Library"), "Library"); shot(name + "-library"); d.press("back"); time.sleep(1); continue
        (d(descriptionContains="Equalizer") if d(descriptionContains="Equalizer").exists else d(description="More")[0]).click(); time.sleep(1); shot(name + "-equalizer"); d.press("back"); time.sleep(.8); tap(desc("Library"), "Library"); shot(name + "-library"); clipped(name + " library"); tap(desc("Home"), "Home")
    d.orientation = "n"; sh("settings", "put", "system", "user_rotation", "0"); sh("settings", "put", "system", "font_scale", "1.0"); launch(); ck("remembers the song", d(textContains="Glass Garden").exists(timeout=6)); shot("again")
    tap(desc("Play"), "Play"); time.sleep(3); ck("plays again after a restart", desc("Pause").exists(timeout=6)); tap(desc("Find music"), "Find music"); time.sleep(5); shot("soulseek"); ck("Soulseek opens on its sign in when nobody is signed in", not desc("Album art. Swipe to change songs").exists and not desc("Library options").exists)
    d.press("home"); time.sleep(2); sh("monkey", "-p", PKG, "-c", "android.intent.category.LAUNCHER", "1"); time.sleep(4); ck("Soulseek stays after leaving and coming back", not desc("Album art. Swipe to change songs").exists); d.screen_off(); time.sleep(2); d.screen_on(); time.sleep(1); d.press("menu"); time.sleep(2); ck("Soulseek stays after the screen was off", not desc("Album art. Swipe to change songs").exists); shot("soulseek-again")
    ck("setup speaks of LM Pastel", not d(textContains="Seeker will").exists)
    if d(text="OK").exists: d(text="OK").click(); time.sleep(3); d.press("back"); time.sleep(2)
    if d(text="OK").exists: d.press("back"); time.sleep(1.5)
    for i, name in ((1, "search"), (2, "transfers"), (3, "browse")):
        o = d(resourceIdMatches=".*navigation_" + name); ck("Soulseek has " + name, o.exists(timeout=4)); o.exists and o.click(); time.sleep(1.5); shot("soulseek-" + name)
    d.press("back"); time.sleep(3); ck("Back goes to the player", desc("Album art. Swipe to change songs").exists(timeout=6)); m = sh("dumpsys", "media_session"); ck("the lock screen knows the song and artist", "Harbor Kids" in m); d.press("home"); time.sleep(2); ck("keeps playing in the background", re.search(r"state=(PLAYING|3)|PlaybackState \{state=3", sh("dumpsys", "media_session")) is not None); shot("home")
except Exception as e:
    import traceback; say(traceback.format_exc()); bad.append("stopped: " + repr(e))
    try: shot("stopped")
    except Exception: pass
c = sh("logcat", "-d", "-b", "crash"); c = c if PKG in c else ""; ck("never crashed", not c); say(c[:6000])
say("ALL FINE" if not bad else f"{len(bad)} PROBLEMS: " + " | ".join(bad)); log.close(); sys.exit(1 if bad else 0)
