#!/usr/bin/env python3
"""Render with a local FLUX 3 Image Klein. One JSON job per line in, one JSON result per line out.

    ~/Desktop/AI/flux3-test/.venv/bin/python tools/parrot/render.py < jobs.jsonl

A job: prompt, out, width, height, steps, seed and optionally ref (an image to edit). Loads only from
the local Hugging Face snapshot. Licence: FLUX Kommunity, which allows commercial use of the pictures
under US$5M yearly revenue. A person must review every picture before it ships.
"""
import json, os, sys, tempfile, time
os.environ.update(HF_HUB_OFFLINE="1", TRANSFORMERS_OFFLINE="1")
OUT = os.fdopen(os.dup(1), "w", buffering=1); os.dup2(2, 1)
import torch  # noqa: E402
from diffusers import ModularPipeline  # noqa: E402
from huggingface_hub import hf_hub_download  # noqa: E402
from PIL import Image  # noqa: E402
REPO = "black-forest-labs/flux-3-image-klein"

snap = os.path.dirname(hf_hub_download(REPO, "modular_model_index.json", local_files_only=True))
idx = json.load(open(os.path.join(snap, "modular_model_index.json")))
for v in idx.values():
    if isinstance(v, list) and v[-1].get("pretrained_model_name_or_path") == REPO: v[-1]["pretrained_model_name_or_path"] = snap
d = tempfile.mkdtemp(prefix="flux3-"); json.dump(idx, open(os.path.join(d, "modular_model_index.json"), "w"))
blocks = ModularPipeline.from_pretrained(d).blocks; blocks.sub_blocks.pop("prompt_upsampler", None)
print("inputs:", [i.name for i in blocks.inputs], file=sys.stderr)
pipe = blocks.init_pipeline(d); pipe.load_components(dtype={"vae": torch.float32, "default": torch.bfloat16}); pipe.to("mps")
for line in filter(str.strip, sys.stdin):
    try:
        j = json.loads(line); t = time.time()
        extra = {"image": Image.open(j["ref"]).convert("RGB")} if j.get("ref") else {}
        im = pipe(prompt=j["prompt"], height=j["height"], width=j["width"], num_inference_steps=j["steps"], generator=torch.Generator().manual_seed(j["seed"]), output="images", **extra)[0]
        im.convert("RGB").save(j["out"]); r = {"ok": True, "out": j["out"], "dt": round(time.time() - t, 1)}
    except Exception as e:  # one bad job must not end the batch
        r = {"ok": False, "error": f"{type(e).__name__}: {e}"[:300]}
    print(json.dumps(r), file=OUT)
