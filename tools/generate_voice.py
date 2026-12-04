"""Records the buddy's lines into app/src/main/assets/voice (run on a computer, never on the phone).

Uses the open-source Kokoro-82M voice model (Apache 2.0): a 60/40 blend of the af_heart and
af_jessica voices at a quick pace, then a slight pitch lift, presence boost and compression so the
buddy sounds bright and energetic.
  pip install kokoro-onnx soundfile   (plus ffmpeg on PATH)
  download kokoro-v1.0.int8.onnx and voices-v1.0.bin from the kokoro-onnx releases
  python tools/generate_voice.py app/src/main/assets/voice
Each file is named after the line's Java String.hashCode(), which Voice.java uses to find it.
When you add or change a line in NativeTimer.pep or TodayScreen.pep, add it here and re-run.
"""
import sys, subprocess, os, soundfile as sf, numpy as np
from kokoro_onnx import Kokoro
OUT = sys.argv[1]
LINES = [
 # get-ready countdown
 "Get ready! Starting in ten seconds!", "Get ready! Starting in five seconds!", "Three!", "Two!", "One!",
 "Go! Let's do this!", "Let's begin! I'll keep count for you!",
 # timer: countdown sets
 "Let's go! Strong start, find your rhythm!", "Yes! Keep breathing, you've totally got this!",
 "Halfway there! Stay with it, you're doing amazing!", "Almost there! Don't you dare stop now!",
 "Final seconds! Push, push, push!", "Great work! Shake it out and breathe deep.",
 "Get ready! Here we go again!", "Woohoo! Nice set! How many did you do?",
 "Bonus time! Every extra rep counts!",
 # timer: time tracking
 "Taking a little break. Jump back in when you're ready!", "Yes! Goal reached! Stay as long as you like!",
 "Love this! This time is all yours.", "You're in the zone! I'm keeping count.",
 "Stay with it! I'll remember every minute.", "Every minute here is a win!",
 # today
 "Missing one day is totally fine! Just never miss twice!",
 "Amazing! Every goal is done today! I'm so proud of you!",
 "That's a perfect day! Time for a victory dance!", "Look at you! You're becoming someone who shows up!",
 "Rest up. Tomorrow we go again!", "Still up? One tiny win, then off to bed!",
 "Good morning, superstar! Let's grab an easy win first!", "There's still time today! How about one quick win?",
 "Hey! Ready for a quick win? I believe in you!", "Just two minutes! That's all it takes to get going!",
 "Every rep is a vote for who you want to be!", "Small steps every day add up to big changes!",
 "Decide now when and where you'll start. Future you will thank you!",
 # generic cheers for lines that include names or numbers
 "You've got this!", "Let's go! I'm right here with you!", "I believe in you!", "Woohoo! Keep it rolling!",
 "Yes! You're on fire!",
]
def jhash(s):
    h = 0
    for ch in s.encode('utf-16-be').decode('utf-16-be'):
        h = (31 * h + ord(ch)) & 0xffffffff
    return h
k = Kokoro(os.environ.get("KOKORO_MODEL", "kokoro-v1.0.int8.onnx"), os.environ.get("KOKORO_VOICES", "voices-v1.0.bin"))
VOICE = .6 * k.get_voice_style("af_heart") + .4 * k.get_voice_style("af_jessica")
for line in LINES:
    name = "v%08x" % jhash(line)
    samples, sr = k.create(line, voice=VOICE, speed=1.15, lang="en-us")
    # trim silence edges, short fade
    a = np.abs(samples); idx = np.where(a > 0.01)[0]
    samples = samples[max(0, idx[0]-int(.03*sr)): idx[-1]+int(.12*sr)]
    wav = os.path.join(OUT, "_tmp.wav")
    sf.write(wav, samples, sr)
    subprocess.run(["ffmpeg","-y","-loglevel","error","-i",wav,"-af","asetrate=24000*1.06,aresample=24000,atempo=1/1.06,equalizer=f=3200:t=q:w=1:g=3,acompressor=threshold=0.1:ratio=3:attack=5:release=80,loudnorm=I=-15:TP=-1.5","-ac","1","-ar","24000","-c:a","aac","-b:a","48k",os.path.join(OUT, name + ".m4a")], check=True)
    os.remove(wav)
    print(name, round(len(samples)/sr,2), line)
