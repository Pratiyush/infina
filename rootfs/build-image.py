#!/usr/bin/env python3
"""Turn the verified Debian layer into the image bundled in the APK.

Android's SELinux policy denies link() to apps, so hard links become copies.
"""
import gzip, io, sys, tarfile
src, dst = sys.argv[1:3]
FILES = {
    "etc/resolv.conf": "nameserver 1.1.1.1\nnameserver 8.8.8.8\n",
    "etc/hosts": "127.0.0.1 localhost\n::1 localhost\n",
    "etc/hostname": "infina\n",
    "etc/apt/apt.conf.d/99infina": 'APT::Sandbox::User "root";\nAPT::Install-Recommends "false";\n',
}
clean = lambda n: n[2:] if n.startswith("./") else n
with tarfile.open(src) as a, open(dst, "wb") as raw, gzip.GzipFile(fileobj=raw, mode="wb", mtime=0, filename="") as gz, \
        tarfile.open(fileobj=gz, mode="w", format=tarfile.GNU_FORMAT) as b:
    n = links = 0
    for m in a:
        name = clean(m.name)
        if name in FILES or name in (".", ""): continue
        if name.startswith("/") or ".." in name.split("/"): sys.exit("unsafe path: " + name)
        if m.ischr() or m.isblk() or m.isfifo(): continue
        data = None
        if m.islnk():
            data = a.extractfile(m).read(); links += 1
            t = a.getmember(m.linkname); m.type, m.linkname, m.size, m.mode = tarfile.REGTYPE, "", len(data), t.mode
        elif m.isreg(): data = a.extractfile(m).read()
        m.name = name
        if m.isdir(): m.mode |= 0o700
        b.addfile(m, io.BytesIO(data) if data is not None else None); n += 1
    for name, text in FILES.items():
        i = tarfile.TarInfo(name); i.size, i.mode = len(text), 0o644; b.addfile(i, io.BytesIO(text.encode()))
print(f"{n} entries, {links} hard links copied")
