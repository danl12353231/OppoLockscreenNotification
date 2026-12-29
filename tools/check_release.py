"""Verify the release APK without access to any private signing key."""
import argparse
import hashlib
import json
import re
import subprocess
import struct
import zipfile
from pathlib import Path
from sign import verify

PACKAGE = "app.lockscreennotificationfix"
SIGNER = "e27b9c623d2123e480f302bf2dfee4ad48e44fffe812696727798212dacb2f20"

def manifest_fields(b):
    """Read the binary Android manifest produced by the patcher."""
    strings = []
    p = 8
    assert struct.unpack_from("<I", b, 4)[0] == len(b)
    while p < len(b):
        t, h, n = struct.unpack_from("<HHI", b, p)
        assert n >= 8 and p+n <= len(b)
        if t == 1:
            count, _, flags, start, _ = struct.unpack_from("<5I", b, p+8)
            assert not flags & 256, "Expected UTF-16 manifest"
            for i in range(count):
                o = p+start+struct.unpack_from("<I", b, p+h+i*4)[0]
                size = struct.unpack_from("<H", b, o)[0]
                strings.append(b[o+2:o+2+2*size].decode("utf-16le"))
        elif t == 0x102:
            _, name, astart, asize, acount = struct.unpack_from("<IIHHH", b, p+16)
            if strings[name] == "manifest":
                info = {}
                for j in range(acount):
                    off = p+16+astart+j*asize
                    _, an, _, _, _, typ, val = struct.unpack_from("<IIIHBBI", b, off)
                    info[strings[an]] = strings[val] if typ == 3 else val
                return info
        p += n
    raise ValueError("No manifest root found")

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--unsigned", required=True, type=Path)
    parser.add_argument("--output", type=Path)
    parser.add_argument("--expected-tag")
    parser.add_argument("--aapt2", help="Path to aapt2 (required for source releases)")
    opt = parser.parse_args()
    meta = json.loads(Path("release.json").read_text())
    tag, apk, notes = meta["tag"], Path(meta["apk"]), Path(meta["notes"])
    method = meta.get("build_method", "legacy_patch")
    assert method in {"legacy_patch", "source"}
    assert re.fullmatch(r"v[0-9]+(?:\.[0-9]+){0,2}", tag)
    assert re.fullmatch(r"downloads/lockscreennotificationfix-v[0-9]+(?:\.[0-9]+){0,2}\.apk", apk.as_posix())
    assert notes.as_posix() == f"releases/{tag}.md" and notes.is_file()
    assert opt.expected_tag is None or opt.expected_tag == tag
    assert tag == "v"+meta["version_name"]
    assert verify(apk.read_bytes()) == SIGNER, "Unexpected release signing certificate"
    with zipfile.ZipFile(apk) as signed, zipfile.ZipFile(opt.unsigned) as unsigned:
        assert signed.testzip() is None and unsigned.testzip() is None
        entries = set(unsigned.namelist())
        assert len(entries) == len(unsigned.namelist()) == len(signed.namelist())
        assert set(signed.namelist()) == entries
        assert {"AndroidManifest.xml", "classes.dex"} <= entries
        if method == "legacy_patch":
            assert entries == {"AndroidManifest.xml", "classes.dex"}
        for name in unsigned.namelist():
            assert signed.read(name) == unsigned.read(name), f"Non-reproducible payload: {name}"
        if method == "legacy_patch":
            fields = manifest_fields(signed.read("AndroidManifest.xml"))
            assert fields["package"] == PACKAGE
            assert fields["versionCode"] == meta["version_code"]
            assert fields["versionName"] == meta["version_name"]
        else:
            assert opt.aapt2, "Source releases require aapt2"
            badging = subprocess.check_output([opt.aapt2, "dump", "badging", str(apk)], text=True)
            package = next(line for line in badging.splitlines() if line.startswith("package: "))
            fields = dict(re.findall(r"(\w+)='([^']*)'", package))
            assert fields["name"] == PACKAGE
            assert int(fields["versionCode"]) == meta["version_code"]
            assert fields["versionName"] == meta["version_name"]
    digest = hashlib.sha256(apk.read_bytes()).hexdigest()
    print(f"Verified {tag}: {apk.name} SHA-256 {digest}")
    if opt.output:
        with opt.output.open("a") as out:
            out.write(f"tag={tag}\napk={apk.as_posix()}\nasset={apk.name}\nnotes={notes.as_posix()}\nsha256={digest}\n")

if __name__ == "__main__":
    main()
