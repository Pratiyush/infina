#!/usr/bin/env python3
"""Turn lines.json into 16 kHz sound files. Usage: voices.py LANG WHO OUTDIR (run with an environment that has the voice)"""
import json, pathlib, sys
import numpy as np
lang, who, out = sys.argv[1], sys.argv[2], pathlib.Path(sys.argv[3]) / sys.argv[1]
out.mkdir(parents=True, exist_ok=True)
L = json.load(open(pathlib.Path(__file__).with_name("lines.json"), encoding="utf-8"))[lang]
kind, *opts = L.pop("voice").split(":")
# Spelled the way it sounds, for voices that do not know the name.
if lang == "de" and who == "Pratiyush": who = "Pratjuhsch"
if lang == "hi": who = "प्रत्यूष" if who == "Pratiyush" else who
if kind == "kokoro":
    from kokoro import KPipeline
    p = KPipeline(lang_code=opts[0], repo_id="hexgrad/Kokoro-82M")
    say = lambda t: (np.concatenate([np.asarray(a) for _, _, a in p(t, voice=opts[1], speed=0.95)]), 24000)
else:
    import torch
    from chatterbox.mtl_tts import ChatterboxMultilingualTTS
    m = ChatterboxMultilingualTTS.from_pretrained(device="mps" if torch.backends.mps.is_available() else "cpu")
    say = lambda t: (m.generate(t, language_id=opts[0]).squeeze().cpu().numpy(), m.sr)
import soundfile as sf
for name, text in L.items():
    a, sr = say(text.format(who=who))
    n = int(len(a) * 16000 / sr); a = np.interp(np.linspace(0, len(a) - 1, n), np.arange(len(a)), a)
    sf.write(out / f"{name}.wav", a / max(1e-6, np.abs(a).max()) * 0.7, 16000, subtype="PCM_16"); print(lang, name, round(n / 16000, 1), "s")
