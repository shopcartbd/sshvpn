#!/usr/bin/env python3
"""Remove the gomobile runtime (go/* classes) from libv2ray.aar.

dnstt.aar already ships the same gomobile runtime. Keeping both copies makes
D8 fail with duplicate classes, so libv2ray keeps only its own libv2ray/* classes.
Usage: strip_gomobile_runtime.py <input.aar> <output.aar>
"""
import io, sys, zipfile

src, dst = sys.argv[1], sys.argv[2]
with zipfile.ZipFile(src) as zin:
    inner = zipfile.ZipFile(io.BytesIO(zin.read("classes.jar")))
    jar_buf = io.BytesIO()
    with zipfile.ZipFile(jar_buf, "w", zipfile.ZIP_DEFLATED) as jout:
        for item in inner.infolist():
            if item.filename.startswith("go/"):
                continue
            jout.writestr(item, inner.read(item.filename))
    with zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED) as zout:
        for item in zin.infolist():
            data = jar_buf.getvalue() if item.filename == "classes.jar" else zin.read(item.filename)
            zout.writestr(item, data)
print("stripped go/* from", src, "->", dst)
