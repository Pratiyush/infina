#!/usr/bin/env python3
"""Turn the verified Debian layer into the image bundled in the APK.

Android's SELinux policy denies link() to apps, so hard links become copies. Files the
phone hides or restricts get static stand-ins under /.infinna, which PRoot binds over /proc.
"""
import gzip, io, sys, tarfile
src, dst = sys.argv[1:3]
FILES = {
    "etc/resolv.conf": "nameserver 1.1.1.1\nnameserver 8.8.8.8\n",
    "etc/hosts": "127.0.0.1 localhost\n::1 localhost\n",
    "etc/hostname": "infinna\n",
    "etc/apt/apt.conf.d/99infinna": 'APT::Sandbox::User "root";\nAPT::Install-Recommends "false";\n',
    ".infinna/loadavg": "0.10 0.10 0.10 1/100 1000\n",
    ".infinna/uptime": "1000.00 1000.00\n",
    ".infinna/version": "Linux version 6.1.0-infinna (infinna@localhost) #1 SMP PREEMPT\n",
    ".infinna/stat": "cpu  1000 0 1000 100000 0 0 0 0 0 0\ncpu0 1000 0 1000 100000 0 0 0 0 0 0\nintr 0\nctxt 0\nbtime 1700000000\nprocesses 1000\nprocs_running 1\nprocs_blocked 0\n",
    ".infinna/vmstat": "nr_free_pages 100000\npgpgin 0\npgpgout 0\npswpin 0\npswpout 0\n",
    ".infinna/cap_last_cap": "40\n",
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
    d = tarfile.TarInfo(".infinna"); d.type, d.mode = tarfile.DIRTYPE, 0o755; b.addfile(d)
    for name, text in FILES.items():
        i = tarfile.TarInfo(name); i.size, i.mode = len(text), 0o644; b.addfile(i, io.BytesIO(text.encode()))
print(f"{n} entries, {links} hard links copied")
