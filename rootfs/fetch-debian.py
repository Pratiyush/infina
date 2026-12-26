#!/usr/bin/env python3
"""Fetch the official Debian arm64 slim root filesystem by digest and verify it."""
import hashlib, json, sys, urllib.request as u
out, tag = sys.argv[1], (sys.argv[2] if len(sys.argv) > 2 else "trixie-slim")
R = "https://registry-1.docker.io/v2/library/debian/"
tok = json.load(u.urlopen("https://auth.docker.io/token?service=registry.docker.io&scope=repository:library/debian:pull"))["token"]
def get(path, accept="*/*"):
    q = u.Request(R + path, headers={"Accept": accept}); q.add_unredirected_header("Authorization", "Bearer " + tok)
    return u.urlopen(q, timeout=60).read()
def check(data, digest):
    got = "sha256:" + hashlib.sha256(data).hexdigest()
    if got != digest: sys.exit(f"digest mismatch: {got} != {digest}")
    return data
idx = json.loads(get("manifests/" + tag, "application/vnd.oci.image.index.v1+json"))
m = next(x for x in idx["manifests"] if x["platform"]["architecture"] == "arm64" and x["platform"]["os"] == "linux")
man = json.loads(check(get("manifests/" + m["digest"], "application/vnd.oci.image.manifest.v1+json"), m["digest"]))
assert len(man["layers"]) == 1, "expected a single layer"
layer = man["layers"][0]
data = check(get("blobs/" + layer["digest"]), layer["digest"])
open(out, "wb").write(data)
print(json.dumps({"tag": tag, "manifest": m["digest"], "layer": layer["digest"], "bytes": len(data)}))
