#!/usr/bin/env python3
"""Translate the app's text with a local model in LM Studio. Nothing leaves this computer.

    lms load qwen/qwen3.6-35b-a3b && python3 tools/i18n/translate.py [LANG ...]

Only new or changed text is sent (see manifest.json). A translation is accepted only if it keeps every
placeholder, so a bad one falls back to English instead of crashing the app."""
import hashlib, json, re, sys, time, urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path
from xml.sax.saxutils import escape
ROOT = Path(__file__).resolve().parents[2]; RES = ROOT / "app/src/main/res"; MANIFEST = Path(__file__).with_name("manifest.json")
LANGS = {"ar": "Arabic", "bn": "Bengali", "cs": "Czech", "de": "German", "es": "Spanish", "fa": "Persian", "fr": "French", "gu": "Gujarati", "he": "Hebrew", "hi": "Hindi", "id": "Indonesian", "it": "Italian", "ja": "Japanese", "ko": "Korean", "mr": "Marathi", "nl": "Dutch", "pl": "Polish", "pt-rBR": "Brazilian Portuguese", "pt-rPT": "European Portuguese", "ro": "Romanian", "ru": "Russian", "sv": "Swedish", "ta": "Tamil", "te": "Telugu", "th": "Thai", "tr": "Turkish", "uk": "Ukrainian", "ur": "Urdu", "vi": "Vietnamese", "zh-rCN": "Simplified Chinese", "zh-rTW": "Traditional Chinese (Taiwan)"}
FOLDER = {"he": "iw", "id": "in"}  # the names Android still expects
SKIP = {"app_name"}
MODEL = "qwen/qwen3.6-35b-a3b"
SYSTEM = """You translate the interface of Infina, a Linux terminal and home screen app for Android phones, from English to {lang}.
Reply with one JSON object that has exactly the same keys, and the translations as values. Rules:
- Natural, short, friendly wording, as a native speaker would write in a phone app. Buttons stay very short.
- Keep every placeholder such as %1$s and %2$d exactly as it is, and %% as it is.
- Do not translate: Infina, Linux, Debian, Git, tmux, Android, Claude Code, Codex, Mithu, SSH, commands (such as: infina theme next, git status, npm install), file names, key names such as Ctrl+Shift+P or Alt+Enter.
- In values that contain |, translate only the part after | and keep the part before it. A value that starts with # keeps the #.
- "pane", "tab", "worktree" and "dock" are software terms: use the usual word in {lang}."""
PLACE = re.compile(r"%(?:\d+\$)?[sd]|%%")


def source():
    out = {}
    for e in ET.parse(RES / "values/values.xml").getroot():
        n, text = e.get("name"), lambda x: "".join(x.itertext()).replace("\\'", "'").replace("\\n", "\n")
        if e.tag == "string" and n not in SKIP: out[n] = text(e)
        elif e.tag == "plurals":
            for i in e: out[f"{n}#{i.get('quantity')}"] = text(i)
        elif e.tag == "string-array":
            for k, i in enumerate(e): out[f"{n}@{k:02}"] = text(i)
    return out


def ok(en, tr):
    if not isinstance(tr, str) or not tr.strip() or sorted(PLACE.findall(en)) != sorted(PLACE.findall(tr)): return False
    if en.startswith("#") != tr.startswith("#") or len(tr) > 3 * len(en) + 40: return False
    return "|" not in en or tr.split("|")[0] == en.split("|")[0]


def ask(lang, chunk):
    body = {"model": MODEL, "temperature": 0.2, "max_tokens": 6000, "reasoning_effort": "none", "messages": [{"role": "system", "content": SYSTEM.format(lang=lang)}, {"role": "user", "content": json.dumps(chunk, ensure_ascii=False)}],
            "response_format": {"type": "json_schema", "json_schema": {"name": "t", "strict": True, "schema": {"type": "object", "properties": {k: {"type": "string"} for k in chunk}, "required": list(chunk), "additionalProperties": False}}}}
    r = urllib.request.Request("http://127.0.0.1:1234/v1/chat/completions", json.dumps(body).encode(), {"Content-Type": "application/json"})
    return json.loads(json.load(urllib.request.urlopen(r, timeout=300))["choices"][0]["message"]["content"])


def write(code, tr, en):
    esc = lambda s: escape(s).replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"').replace("\n", "\\n").replace("@", "\\@", 1 if s.startswith("@") else 0)
    get = lambda k: tr.get(k, en[k]); rows, groups = [], {}
    for k in en:
        if "#" in k: groups.setdefault(("plurals", k.split("#")[0]), []).append((k.split("#")[1], get(k)))
        elif "@" in k: groups.setdefault(("string-array", k.split("@")[0]), []).append((None, get(k)))
        elif k in tr: rows.append(f'    <string name="{k}">{esc(tr[k])}</string>')
    for (tag, name), items in groups.items():
        # Languages without a singular form only use "other", and Android falls back to it.
        rows.append(f'    <{tag} name="{name}">\n' + "".join(f"        <item{f' quantity={chr(34)}{q}{chr(34)}' if q else ''}>{esc(v)}</item>\n" for q, v in items) + f"    </{tag}>")
    d = RES / f"values-{FOLDER.get(code, code)}"; d.mkdir(exist_ok=True)
    (d / "strings.xml").write_text('<?xml version="1.0" encoding="utf-8"?>\n<!-- Machine translated by tools/i18n/translate.py. Corrections from native speakers are welcome. -->\n<resources>\n' + "\n".join(rows) + "\n</resources>\n", encoding="utf-8")


en = source(); done = json.loads(MANIFEST.read_text()) if MANIFEST.exists() else {}
sig = lambda s: hashlib.sha256(s.encode()).hexdigest()[:10]
# The six shipped languages. Hindi is written by hand in hi.py. Others can be asked for by name.
SHIPPED = ["de", "es", "fr", "pt-rBR", "zh-rCN"]
for code in sys.argv[1:] or SHIPPED:
    t = time.time(); have = {k: v[1] for k, v in done.get(code, {}).items() if k in en and v[0] == sig(en[k])}
    todo = [k for k in en if k not in have]
    for attempt in range(3):
        for i in range(0, len(todo), 30):
            chunk = {k: en[k] for k in todo[i:i + 30]}
            try: got = ask(LANGS[code], chunk)
            except Exception as e: print(code, "error", type(e).__name__, str(e)[:80], flush=True); continue
            have.update({k: got[k].strip() for k in chunk if ok(en[k], got.get(k))})
        todo = [k for k in en if k not in have]
        if not todo: break
    done[code] = {k: [sig(en[k]), have[k]] for k in en if k in have}
    MANIFEST.write_text(json.dumps(done, ensure_ascii=False, indent=0, sort_keys=True)); write(code, have, en)
    print(f"{code}: {len(have)}/{len(en)} in {time.time() - t:.0f}s", "missing " + ", ".join(todo[:5]) if todo else "", flush=True)
