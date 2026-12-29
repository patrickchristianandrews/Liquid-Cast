"""Six short made-up songs with tags, some with pictures and words, for trying the app."""
import subprocess, sys, os, io
from PIL import Image, ImageDraw
from mutagen.id3 import ID3, APIC, USLT
out = sys.argv[1]; os.makedirs(out, exist_ok=True)
S = [("Midnight City Lights", "The Velvet Hours", "Neon Rooms", 1, 220), ("Paper Lanterns", "The Velvet Hours", "Neon Rooms", 2, 262), ("Slow Tide", "Harbor Kids", "Low Water", 1, 196),
     ("Glass Garden and the Very Long Name That Keeps Going", "Harbor Kids", "Low Water", 2, 330), ("Copper Sky", "June Marlow", "Copper Sky", 1, 247), ("Untagged_song", "", "", 0, 294)]
for n, (t, a, al, no, hz) in enumerate(S):
    f = f"{out}/{n+1:02d} {t[:24].strip()}.mp3" if a else f"{out}/{t}.mp3"
    src = f"aevalsrc='0.25*sin(2*PI*{hz}*t)*(0.6+0.4*sin(2*PI*2*t))+0.18*sin(2*PI*{hz*1.5}*t)+0.3*sin(2*PI*55*t)*pow(max(0\\,sin(2*PI*1*t))\\,6)+0.08*sin(2*PI*{hz*8}*t)*pow(max(0\\,sin(2*PI*4*t))\\,8)':s=44100:d=240"
    tags = [x for k, v in (("title", t), ("artist", a), ("album", al), ("track", str(no)), ("genre", "Dream Pop")) if a for x in ("-metadata", f"{k}={v}")]
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "lavfi", "-i", src, *tags, "-b:a", "128k", f], check=True)
    if n in (2, 4):
        im = Image.new("RGB", (1000, 1000)); d = ImageDraw.Draw(im)
        for y in range(1000): d.line([(0, y), (1000, y)], fill=(40 + y // 6, 60 + y // 12, 160 - y // 10) if n == 2 else (240 - y // 8, 120 + y // 20, 70 + y // 10))
        d.ellipse([260, 260, 740, 740], fill=(250, 240, 220)); b = io.BytesIO(); im.save(b, "JPEG"); i = ID3(f); i.add(APIC(3, "image/jpeg", 3, "cover", b.getvalue())); i.save(f)
    if n == 1: i = ID3(f); i.add(USLT(3, "eng", "", "These are made up words\nkept inside the song\n\nso there is something to read")); i.save(f)
    if n == 0: open(f[:-4] + ".lrc", "w").write("[ti:Midnight City Lights]\n" + "\n".join(f"[00:{s:02d}.00]{w}" for s, w in ((0, "First line of made up words"), (4, "A second line comes along"), (8, "This one is a little longer so that it has to wrap"), (12, "Then a short one"), (16, "And another"), (20, "Halfway through"), (26, "Nearly there"), (32, "One more"), (40, "Last line"))))
