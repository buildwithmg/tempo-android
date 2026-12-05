"""Makes assets/music/nature.m4a: a calm, seamlessly looping forest ambience (run on a computer).

Layers: a very faint wind that fades out and in at the loop point (so no loop is heard), several
birds that chirp and trill at random, and a few distant crickets. Everything is synthesised here, so there is nothing to license.
  python tools/generate_ambient.py app/src/main/assets/music/nature.m4a   (needs numpy and ffmpeg)
"""
import sys, subprocess, wave, numpy as np
SR = 32000
DUR = 75
WIND = 0.10   # how faint the wind is (the earlier mix used 0.7)
N = SR * DUR
rng = np.random.default_rng(7)
t = np.arange(N) / SR

def lowpass(x, fc):
    a = np.exp(-2 * np.pi * fc / SR); y = np.empty_like(x); s = 0.0
    for i in range(len(x)):
        s = (1 - a) * x[i] + a * s; y[i] = s
    return y
def fast_lp(x, fc, passes=2):
    # FFT filter (zero phase), wraps around so loops stay seamless
    X = np.fft.rfft(x); f = np.fft.rfftfreq(len(x), 1 / SR)
    return np.fft.irfft(X / (1 + (f / fc) ** (2 * passes)), len(x))
def fast_bp(x, lo, hi):
    X = np.fft.rfft(x); f = np.fft.rfftfreq(len(x), 1 / SR)
    m = 1 / (1 + (f / hi) ** 4) / (1 + (lo / np.maximum(f, 1)) ** 4)
    return np.fft.irfft(X * m, len(x))
def add(buf, ev, start, pan):
    # mix a mono event into the stereo buffer at `start` seconds, wrapping around the loop end
    idx = (int(start * SR) + np.arange(len(ev))) % N
    buf[0][idx] += ev * np.cos(pan * np.pi / 2); buf[1][idx] += ev * np.sin(pan * np.pi / 2)

out = [np.zeros(N), np.zeros(N)]
# wind: very faint slow swells of low-passed noise; it fades to silence at the loop seam
FADE = 7.0
seam = np.minimum(np.minimum(t, DUR - t) / FADE, 1.0)
seam = seam * seam * (3 - 2 * seam)
for ch in range(2):
    w = fast_lp(rng.standard_normal(N), 380, 2)
    swell = 0.55 + 0.45 * np.sin(2 * np.pi * (t / 19.0 + ch * 0.17) + 1.3 * np.sin(2 * np.pi * t / 41.0))
    out[ch] += w * swell * seam * WIND
# (the stream and leaf-rustle layers were removed; their random draws are kept so the birds stay the same)
for ch in range(2):
    rng.standard_normal(N); rng.standard_normal(N); rng.standard_normal(N)

def chirp(f0, f1, dur, harm=0.25, wob=0.0, wobf=30.0):
    n = int(dur * SR); k = np.arange(n) / SR; p = k / dur
    f = f0 + (f1 - f0) * (p ** 0.8) + wob * np.sin(2 * np.pi * wobf * k)
    ph = 2 * np.pi * np.cumsum(f) / SR
    env = np.sin(np.pi * np.clip(p, 0, 1)) ** 1.5
    return env * (np.sin(ph) + harm * np.sin(2 * ph))
def song(kind):
    parts = []; gap = lambda d: np.zeros(int(d * SR))
    if kind == 0:  # robin-like: a few falling-rising phrases
        for _ in range(rng.integers(3, 6)):
            a = rng.uniform(2800, 4200)
            parts += [chirp(a, a * rng.uniform(1.2, 1.5), rng.uniform(.07, .14)), gap(rng.uniform(.04, .1))]
    elif kind == 1:  # chickadee-like: two clear whistled notes
        a = rng.uniform(3200, 3800)
        parts += [chirp(a * 1.1, a * 1.08, .32, .05), gap(.09), chirp(a * .88, a * .86, .38, .05)]
    elif kind == 2:  # warbler-like trill
        a = rng.uniform(4200, 5200)
        for _ in range(rng.integers(8, 15)):
            parts += [chirp(a, a * 1.12, .045, .15), gap(.035)]
    else:  # finch-like descending run
        a = rng.uniform(5000, 6000)
        for i in range(rng.integers(5, 9)):
            parts += [chirp(a * (1 - i * .06), a * (.9 - i * .06), .06, .2, wob=60), gap(.025)]
    return np.concatenate(parts)
cursor = 2.0
while cursor < DUR - 3:
    ev = song(rng.integers(0, 4)) * rng.uniform(.4, .9)
    # a touch of echo gives distance
    ev = np.concatenate([ev, np.zeros(int(.5 * SR))]); echo = np.zeros_like(ev)
    for d, g in ((.11, .35), (.23, .2), (.41, .1)):
        k = int(d * SR); echo[k:] += ev[:-k] * g
    add(out, ev + echo, cursor, rng.uniform(.1, .9))
    cursor += rng.uniform(2.5, 8.0)
# crickets: soft pulse trains, far away
for ch in range(2):
    car = np.sin(2 * np.pi * 4300 * t)
    pulse = (np.sin(2 * np.pi * 28 * t) > .2) * (np.sin(2 * np.pi * t / 5.5 + ch) > .1)
    out[ch] += fast_lp(car * pulse, 6000, 2) * 0.018
# soft fade at the loop seam is unnecessary (all layers wrap), just level and write
m = np.stack(out)
# level: set the birds' loudness (90th-percentile 0.5 s RMS of the 3-6.5 kHz band) to -28.5 dBFS
mono = m.mean(0); X = np.fft.rfft(mono); f = np.fft.rfftfreq(N, 1 / SR)
band = np.fft.irfft(X * ((f >= 3000) & (f < 6500)), N); win = SR // 2
rms = np.array([np.sqrt(np.mean(band[i:i + win] ** 2)) for i in range(0, N - win, win)])
m *= 10 ** (-28.5 / 20) / np.percentile(rms, 90)
m = np.clip(m, -0.98, 0.98)
pcm = (m.T * 32767).astype("<i2")
w = wave.open("_amb.wav", "wb"); w.setnchannels(2); w.setsampwidth(2); w.setframerate(SR); w.writeframes(pcm.tobytes()); w.close()
subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", "_amb.wav", "-ar", "32000", "-c:a", "aac", "-b:a", "96k", sys.argv[1]], check=True)
import os; os.remove("_amb.wav")
print("wrote", sys.argv[1])
