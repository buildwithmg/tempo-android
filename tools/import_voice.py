"""Turns the recorded takes into assets/voice clips (run on a computer, needs ffmpeg).

Takes are cut from the screen recordings at the pauses, then trimmed only at the start and end,
levelled and compressed to AAC. A clip is named after the Java hash of its line; extra takes get
_2, _3 ... so the app can shuffle between them. Usage: python tools/import_voice.py <takes-root> <out>
where <takes-root> holds the t_* take folders produced when the recordings were cut.
"""
import subprocess, os, glob, sys
R, V = sys.argv[1], sys.argv[2]
def jhash(s):
    h = 0
    for ch in s: h = (31 * h + ord(ch)) & 0xffffffff
    return h
F = "full"; A = "t_20261205122039"; B = "t_20261205130001"
def T(d, i): return f"{R}/{d}/t{i:03d}.wav" if d != F else f"{R}/takes/t{i:02d}.wav"
sil = f"{R}/gap.wav"
subprocess.run(["ffmpeg","-y","-loglevel","error","-f","lavfi","-i","anullsrc=r=16000:cl=mono","-t","0.22",sil], check=True)
def joined(parts, name):
    seq = []
    for p in parts: seq += [p, sil]
    seq = seq[:-1]; out = f"{R}/{name}.wav"
    cmd = ["ffmpeg","-y","-loglevel","error"]
    for p in seq: cmd += ["-i", p]
    cmd += ["-filter_complex", "".join(f"[{i}:a]" for i in range(len(seq))) + f"concat=n={len(seq)}:v=0:a=1[o]", "-map", "[o]", out]
    subprocess.run(cmd, check=True); return out
L = {
"Get ready! Starting in ten seconds!": [T(F,0)],
"Get ready! Starting in five seconds!": [T(F,1),T(F,2),T(F,3)],
"Three!": [T(F,4)], "Two!": [T(F,5),T(F,6)], "One!": [T(F,7),T(F,8)],
"Go! Let's do this!": [T(F,i) for i in range(9,14)],
"Let's begin! I'll keep count for you!": [T(F,14),T(F,15),T(F,16)],
"Let's go! Strong start, find your rhythm!": [T(F,19),T(F,20),T(F,21)],
"Yes! Keep breathing, you've totally got this!": [T(F,i) for i in range(22,26)],
"Halfway there! Stay with it, you're doing amazing!": [T(F,i) for i in range(26,30)],
"Almost there! Don't you dare stop now!": [T(A,0),T(A,1)],
"Final seconds! Push, push, push!": [T(A,3),T(A,4),T(A,5)],
"Great work! Shake it out and breathe deep.": [T(A,6),T(A,7)],
"Get ready! Here we go again!": [T(A,8),T(A,9),T(A,10)],
"Woohoo! Nice set! How many did you do?": [T(A,14),T(A,15)],
"Bonus time! Every extra rep counts!": [T(A,16),T(A,17)],
"Taking a little break. Jump back in when you're ready!": [T(A,18)],
"Yes! Goal reached! Stay as long as you like!": [T(A,21),T(A,22)],
"Love this! This time is all yours.": [T(A,23)],
"You're in the zone! I'm keeping count.": [T(A,26)],
"Stay with it! I'll remember every minute.": [T(A,29),T(A,30)],
"Every minute here is a win!": [T(A,31),T(A,32)],
"Missing one day is totally fine! Just never miss twice!": [T(A,33),T(A,34)],
"Amazing! Every goal is done today! I'm so proud of you!": [T(A,35),T(A,36)],
"That's a perfect day! Time for a victory dance!": [T(A,38)],
"Look at you! You're becoming someone who shows up!": [T(A,41),T(A,42)],
"Rest up. Tomorrow we go again!": [joined([T(A,45),T(A,46),T(A,47)],"restA")],
"Still up? One tiny win, then off to bed!": [T(A,56),joined([T(A,53),T(A,54)],"stillB")],
"Good morning, superstar! Let's grab an easy win first!": [T(A,57),T(A,58)],
"There's still time today! How about one quick win?": [T(A,59),T(A,60)],
"Hey! Ready for a quick win? I believe in you!": [T(A,61),T(A,62)],
"Just two minutes! That's all it takes to get going!": [T(A,65)],
"Every rep is a vote for who you want to be!": [T(A,67),T(A,69)],
"Small steps every day add up to big changes!": [T(A,70),T(A,71)],
"Decide now when and where you'll start. Future you will thank you!": [T(B,0),joined([T(B,1),T(B,2)],"decideB")],
"You've got this!": [T(B,3),T(B,4)], "Let's go! I'm right here with you!": [T(B,5),T(B,6)],
"I believe in you!": [T(B,7),T(B,8),T(B,9)], "Woohoo! Keep it rolling!": [T(B,10),T(B,12),T(B,13)],
"Yes! You're on fire!": [T(B,14),T(B,15),T(B,16),T(B,17)],
}
# Trim silence at the very start and very end only (never in the middle), then level.
trim = "silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.04,areverse,silenceremove=start_periods=1:start_threshold=-45dB:start_silence=0.12,areverse"
af = trim + ",equalizer=f=3200:t=q:w=1:g=2,acompressor=threshold=0.1:ratio=3:attack=5:release=80,loudnorm=I=-15:TP=-1.5"
for line, takes in L.items():
    base = "v%08x" % jhash(line)
    for f in glob.glob(f"{V}/{base}*.m4a"): os.remove(f)
    for i, t in enumerate(takes):
        name = base + ("" if i == 0 else "_%d" % (i + 1)) + ".m4a"
        subprocess.run(["ffmpeg","-y","-loglevel","error","-i",t,"-af",af,"-ac","1","-ar","24000","-c:a","aac","-b:a","64k",f"{V}/{name}"], check=True)
print(len(L), "lines")
