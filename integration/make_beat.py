import numpy as np, wave
sr=44100;T=24;t=np.arange(sr*T)/sr;rng=np.random.default_rng(4);out=np.zeros_like(t);bpm=112;b=60/bpm
def add(at,x):
    i=int(at*sr);n=min(len(x),len(out)-i)
    if n>0: out[i:i+n]+=x[:n]
def env(n,d): return np.exp(-np.arange(int(n*sr))/sr/d)
kick=np.sin(2*np.pi*np.cumsum(45+110*np.exp(-np.arange(int(.4*sr))/sr/.04))/sr)*env(.4,.13)*.75
nz=lambda n:rng.standard_normal(int(n*sr))
hp=lambda x:np.diff(x,prepend=0)
snare=(nz(.25)*.16+np.sin(2*np.pi*190*np.arange(int(.25*sr))/sr)*.25)*env(.25,.07);hat=hp(hp(nz(.09)))*.035*env(.09,.025);oh=hp(hp(nz(.3)))*.03*env(.3,.1)
ch=[[220,261.6,329.6,440],[174.6,220,261.6,349.2],[261.6,329.6,392,523.3],[196,246.9,293.7,392]];bs=[55,43.65,65.4,49]
k=0
while k*b<T:
    at=k*b;bar=k//4;add(at,kick)
    if k%2: add(at,snare)
    for h in range(4): add(at+h*b/4,hat*(1 if h%2==0 else .55))
    add(at+b/2,oh)
    f=bs[bar%4]
    for h in (0,.5,.75):
        n=int(.22*sr);tt=np.arange(n)/sr;add(at+h*b,sum(np.sin(2*np.pi*f*m*tt)/m for m in range(1,9))*.16*np.exp(-tt/.14))
    if k%4==0:
        n=int(4*b*sr);tt=np.arange(n)/sr
        add(at,sum(sum(np.sin(2*np.pi*q*m*tt+m)/m**1.3 for m in range(1,14)) for q in ch[bar%4])*.028*np.minimum(1,tt/.05)*np.exp(-tt/1.8))
    m=ch[bar%4][(k*3)%4]*2
    for h in (0,.5):
        n=int(.4*sr);tt=np.arange(n)/sr;add(at+h*b,sum(np.sin(2*np.pi*m*(1.5 if h else 1)*j*tt)/j for j in range(1,10))*.07*np.exp(-tt/.12))
    k+=1
out/=np.abs(out).max()*1.05
w=wave.open('/tmp/beat.wav','wb');w.setnchannels(1);w.setsampwidth(2);w.setframerate(sr);w.writeframes((out*32767).astype('<i2').tobytes())
