"""Records the buddy's lines into app/src/main/assets/voice (run on a computer, never on the phone).

Uses the open-source Kokoro-82M voice model (Apache 2.0) with the af_heart voice.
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
 # timer: countdown sets
 "Strong start! Find your rhythm.", "Keep breathing. You've got this!", "Halfway there. Stay with it!",
 "Almost there! Don't stop now.", "Final seconds! Push!", "Shake it out and breathe deep.",
 "Get ready… here we go!", "Nice set! How many did you do?", "Bonus time! Every extra rep counts.",
 # timer: time tracking
 "Taking a break. Resume when you're ready.", "Goal reached! Stay as long as you like.",
 "No rush. I'm just keeping count.", "Enjoy this time. It's yours.",
 "Be fully here. I'll remember the minutes.", "Every minute here is well spent.",
 # today
 "Missing one day is fine. Never miss twice!", "Good job! Every goal is done today. I'm so proud of you!",
 "That's a perfect day. Do a little victory dance!", "You're becoming the kind of person who shows up.",
 "Rest up. Tomorrow we go again!", "Still up? One tiny win, then off to bed!",
 "Good morning! Let's grab an easy win first.", "There's still time today. Just one small win?",
 "Hey! Ready for a quick win? I believe in you!", "Two minutes is all it takes to get going.",
 "Every rep is a vote for who you want to be.", "Small steps every day add up to big changes!",
 "Decide now when and where you'll start. Future you will thank you!",
 # generic cheers for lines that include names or numbers
 "You've got this!", "Let's go! I'm right here with you.", "I believe in you!", "Woohoo! Keep it rolling!",
]
def jhash(s):
    h = 0
    for ch in s.encode('utf-16-be').decode('utf-16-be'):
        h = (31 * h + ord(ch)) & 0xffffffff
    return h
k = Kokoro(os.environ.get("KOKORO_MODEL", "kokoro-v1.0.int8.onnx"), os.environ.get("KOKORO_VOICES", "voices-v1.0.bin"))
for line in LINES:
    name = "v%08x" % jhash(line)
    samples, sr = k.create(line.replace("…", "..."), voice="af_heart", speed=1.0, lang="en-us")
    # trim silence edges, short fade
    a = np.abs(samples); idx = np.where(a > 0.01)[0]
    samples = samples[max(0, idx[0]-int(.03*sr)): idx[-1]+int(.12*sr)]
    wav = os.path.join(OUT, "_tmp.wav")
    sf.write(wav, samples, sr)
    subprocess.run(["ffmpeg","-y","-loglevel","error","-i",wav,"-af","loudnorm=I=-16:TP=-1.5","-ac","1","-ar","24000","-c:a","aac","-b:a","48k",os.path.join(OUT, name + ".m4a")], check=True)
    os.remove(wav)
    print(name, round(len(samples)/sr,2), line)
