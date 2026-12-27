#!/usr/bin/env python3
"""Beta test: an AI asks one question on a normal SIM call and reports the answer.

It says at once that it is an AI and for whom it calls. Until the other person agrees, what they say is kept
in memory only, to understand yes or no. Without a clear yes nothing is saved. The number is never written down.

    caller.py --lang en --lines DIR --out DIR --number NUMBER --confirmed
    caller.py --lang en --lines DIR --out DIR --simulate yes.wav answer.wav     (calls nobody)

Needs numpy and mlx_whisper, and a phone on adb with tools/call/build.sh run.
"""
import argparse, datetime, pathlib, queue, re, subprocess, sys, threading, time, wave
import numpy as np

RATE, FRAME = 16000, 640  # bytes in 20 ms
MODEL = "mlx-community/whisper-large-v3-turbo"
YES = r"\b(yes|yeah|yep|yup|sure|okay|ok|of course|go ahead|no problem|ja|jo|jap|klar|gerne|natürlich|kein problem|passt|haan|han|haa|ji|theek|thik)\b|हाँ|हां|जी|ठीक|बिल्कुल|कर सकत|कोई बात नहीं"
NO = r"\b(no|nope|not|don'?t|nein|nee|nicht|kein|keine|nahi|nahin|mat)\b|नहीं|मत|ना\b"


def consent(text):
    """True, False, or None when unclear. Any real no wins over a yes."""
    t = text.lower()
    t_no = re.sub(r"no problem|kein problem|कोई बात नहीं", " ", t)
    if re.search(NO, t_no): return False
    # "Okay, who is this?" is a question back, not a permission. A plain yes with a question still counts.
    if re.search(r"\?|\b(who|what|why|wer|was|warum|kaun|kya)\b|कौन|क्यों", t) and not re.search(r"\b(yes|yeah|ja|haan|ji)\b|हाँ|हां|जी", t): return None
    return True if re.search(YES, t) else None


def read_wav(path):
    with wave.open(str(path)) as w:
        assert (w.getframerate(), w.getnchannels(), w.getsampwidth()) == (RATE, 1, 2), path
        return w.readframes(w.getnframes())


def level(frame):
    a = np.frombuffer(frame, np.int16).astype(np.float32)
    return float(np.sqrt((a * a).mean())) if len(a) else 0.0


class Phone:
    """The live call, through adb."""
    def __init__(self, number, mode="run"):
        self.mode = mode
        self.number, self.p, self.heard, self.ended = number, None, queue.Queue(), threading.Event()

    def sh(self, *a): return subprocess.run(["adb", "shell", *a], capture_output=True, text=True, timeout=20).stdout

    def state(self):
        s = re.findall(r"mForegroundCallState=(\d+)", self.sh("dumpsys telephony.registry"))
        return max((int(x) for x in s), default=0)  # 0 idle, 1 active, 3 dialing, 4 ringing there

    def connect(self):
        """Dials, and makes sure the sound works while it is still ringing. If not, hangs up before anyone answers."""
        if self.state(): raise SystemExit("The phone is already in a call")
        self.sh("am", "start", "-a", "android.intent.action.CALL", "-d", self.number if self.number == "voicemail:" else "tel:" + self.number)
        start = time.time()
        while not self.state():
            if time.time() - start > 12: return "the phone did not start the call"
            time.sleep(0.15)
        self.p = subprocess.Popen(["adb", "shell", "-T", "CLASSPATH=/data/local/tmp/infina-call.jar app_process / CallAudio " + self.mode], stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
        ready, wifi = threading.Event(), threading.Event()
        def logs():
            for l in self.p.stderr:
                print("  phone:", l.decode(errors="replace").strip())
                if b"READY" in l: ready.set()
                if b"WIFI-CALL" in l: wifi.set()
        def sound():
            while (b := self.p.stdout.read(FRAME)): self.heard.put(b)
            self.ended.set()
        threading.Thread(target=logs, daemon=True).start(); threading.Thread(target=sound, daemon=True).start()
        while not ready.is_set():
            if wifi.is_set(): return "stopped before anyone could answer: this was a Wi-Fi call. Turn off Wi-Fi calling and try again"
            if self.p.poll() is not None or time.time() - start > 20: return "stopped before anyone could answer: the phone did not open the call sound"
            time.sleep(0.1)
        while (st := self.state()) != 1:
            if st == 0: return "nobody answered, or the call was declined"
            if time.time() - start > 50: return "nobody answered in 50 seconds"
            time.sleep(0.3)
        while not self.heard.empty(): self.heard.get_nowait()
        return None

    def say(self, pcm):
        for i in range(0, len(pcm), FRAME * 10):
            if self.ended.is_set(): return
            self.p.stdin.write(pcm[i:i + FRAME * 10].ljust(FRAME * 10 if i + FRAME * 10 < len(pcm) else (len(pcm) - i + FRAME - 1) // FRAME * FRAME, b"\0")); self.p.stdin.flush()
            time.sleep(0.19)
        time.sleep(0.6)
        while not self.heard.empty(): self.heard.get_nowait()

    def frame(self):
        try: return self.heard.get(timeout=0.5)
        except queue.Empty: return None

    def hang_up(self):
        self.sh("input", "keyevent", "KEYCODE_ENDCALL")
        time.sleep(1)
        if self.state(): self.sh("input", "keyevent", "KEYCODE_ENDCALL")
        if self.p: self.p.kill()


class Simulated:
    """Nobody is called. The given sounds are what the other side says, one per turn."""
    def __init__(self, files): self.turns, self.now, self.ended = [read_wav(f) for f in files], b"", threading.Event()
    def connect(self): self.now = b"\0" * FRAME * 10; return None
    def say(self, pcm): print(f"  (speaks {len(pcm) / 2 / RATE:.1f} s)"); self.now = b"\0" * FRAME * 20 + (self.turns.pop(0) if self.turns else b"") + b"\0" * FRAME * 100
    def frame(self):
        f, self.now = self.now[:FRAME], self.now[FRAME:]
        return f if len(f) == FRAME else None
    def hang_up(self): print("  (hangs up)")


def listen(line, longest, patience):
    """Everything until the other person stops speaking. Empty when they say nothing."""
    out, spoken, quiet, waited = [], 0, 0, 0
    while waited < longest * 50:
        f = line.frame(); waited += 1
        if f is None:
            waited += 24
            if line.ended.is_set(): break
            continue
        out.append(f)
        if level(f) > 300: spoken += 1; quiet = 0
        else: quiet += 1
        if spoken >= 10 and quiet >= patience * 50: break
        if spoken < 10 and waited > 7 * 50: break
    return b"".join(out) if spoken >= 10 else b""


def check_speaking(o):
    """Calls the user's own mailbox and records, in memory, what the phone sends into the call while the AI speaks."""
    import mlx_whisper
    line = Phone("voicemail:", "sent")
    try:
        problem = line.connect()
        if problem: print("RESULT:", problem); return
        time.sleep(2)
        while not line.heard.empty(): line.heard.get_nowait()
        pcm = read_wav(o.lines / o.lang / "hello.wav"); got = []
        stop = threading.Event()
        def collect():
            while not stop.is_set():
                f = line.frame()
                if f: got.append(f)
        t = threading.Thread(target=collect, daemon=True); t.start()
        for i in range(0, len(pcm), FRAME * 10): line.p.stdin.write(pcm[i:i + FRAME * 10].ljust(FRAME * 10, b"\0")); line.p.stdin.flush(); time.sleep(0.19)
        time.sleep(1.2); stop.set(); t.join(1)
        x = np.frombuffer(b"".join(got), np.int16).astype(np.float32) / 32768
        said = mlx_whisper.transcribe(x, path_or_hf_repo=MODEL, condition_on_previous_text=False, language=o.lang)["text"].strip() if len(x) else ""
        print(f"sent into the call: {len(x) / RATE:.1f} s, loudest {max((level(f) for f in got), default=0):.0f}"); print("RESULT: understood from it:", said or "nothing")
    finally: line.hang_up()


def check_voicemail(o):
    """No person involved: hears the greeting of the user's own mailbox and leaves one line there."""
    import mlx_whisper
    line = Phone("voicemail:")
    try:
        problem = line.connect()
        if problem: print("RESULT:", problem); return
        pcm = listen(line, 9, 1.2); loud = max((level(pcm[i:i + FRAME]) for i in range(0, len(pcm), FRAME)), default=0)
        said = mlx_whisper.transcribe(np.frombuffer(pcm, np.int16).astype(np.float32) / 32768, path_or_hf_repo=MODEL, condition_on_previous_text=False)["text"].strip() if pcm else ""
        print(f"hearing: {'works' if said else 'nothing heard'} (loudest {loud:.0f})", said[:120])
        line.say(read_wav(o.lines / o.lang / "hello.wav")); time.sleep(1)
        print("RESULT: one line was spoken. Listen to your voicemail: if the voice is there, speaking works")
    finally: line.hang_up()


def main():
    a = argparse.ArgumentParser(); a.add_argument("--lang", required=True); a.add_argument("--lines", type=pathlib.Path, required=True); a.add_argument("--out", type=pathlib.Path, required=True)
    a.add_argument("--number"); a.add_argument("--confirmed", action="store_true"); a.add_argument("--simulate", nargs="+"); a.add_argument("--check-speaking", action="store_true"); a.add_argument("--check-voicemail", action="store_true", help="call your own voicemail to test the sound both ways"); o = a.parse_args()
    if o.check_voicemail: return check_voicemail(o)
    if o.check_speaking: return check_speaking(o)
    if not o.simulate and not (o.number and o.confirmed): sys.exit("A real call needs --number, and --confirmed after the user has approved the number and the words")
    if o.number and not re.fullmatch(r"\+[1-9]\d{6,14}", o.number.replace(" ", "")): sys.exit("Write the number with its country code, such as +49...")
    lines = {n: read_wav(o.lines / o.lang / f"{n}.wav") for n in ("hello", "again", "ask", "no", "bye")}
    import mlx_whisper
    def text(pcm, lang=None):
        if not pcm: return ""
        x = np.frombuffer(pcm, np.int16).astype(np.float32) / 32768
        return mlx_whisper.transcribe(x, path_or_hf_repo=MODEL, condition_on_previous_text=False, no_speech_threshold=0.5, language=lang)["text"].strip()
    def permission(pcm):
        # Short words are often taken for another language, so the language of the call is tried first, then any.
        a = consent(text(pcm, o.lang)); b = consent(text(pcm))
        return False if False in (a, b) else True if True in (a, b) else None
    text(b"\0" * RATE)  # loads the model before anyone waits for it
    line = Simulated(o.simulate) if o.simulate else Phone(o.number.replace(" ", ""))
    began = time.time()
    try:
        problem = line.connect()
        if problem: print("RESULT:", problem); return
        print("connected"); listen(line, 4, 0.5)  # their "Hello?"
        line.say(lines["hello"]); ok = permission(listen(line, 9, 0.9))
        print("heard an answer to the first question:", {True: "yes", False: "no", None: "unclear"}[ok])
        if ok is None and not line.ended.is_set(): line.say(lines["again"]); ok = permission(listen(line, 9, 0.9)); print("second try:", {True: "yes", False: "no", None: "unclear"}[ok])
        if line.ended.is_set(): print("RESULT: the other side hung up before answering"); return
        if not ok: line.say(lines["no"]); print("RESULT: no permission to record, so nothing was asked or saved"); return
        line.say(lines["ask"]); answer = listen(line, 20, 1.6); said = text(answer)
        if not line.ended.is_set(): line.say(lines["bye"])
        if not said: print("RESULT: permission given, but no answer was heard"); return
        d = o.out / datetime.datetime.now().strftime("%Y-%m-%d-%H%M%S"); d.mkdir(parents=True)
        with wave.open(str(d / "answer.wav"), "wb") as w: w.setnchannels(1); w.setsampwidth(2); w.setframerate(RATE); w.writeframes(answer)
        (d / "answer.txt").write_text(said + "\n", encoding="utf-8")
        print("RESULT: answer:", said); print("saved in", d)
    finally:
        line.hang_up(); print(f"call lasted {time.time() - began:.0f} s")


if __name__ == "__main__": main()
