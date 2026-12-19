"""Unpack commentaries.db.xz, the copy kept in git, to commentaries.db. Needs only Python.

After rebuilding the database, pack it again (Linux) and update SHA256 below:
    xz -T0 -6 -k -f database/commentaries.db && sha256sum database/commentaries.db
"""
import hashlib
import lzma
import os
import sys
from pathlib import Path

PACKED = Path(__file__).resolve().parent / "commentaries.db.xz"
SHA256 = "732bf7f534ae4d99f4e1f781082ef61eee5fb9008bc5ff89b0a9cc0f58e02eb4"


def unpack(packed, target):
    """Write target only once it is complete and matches the recorded fingerprint."""
    if target.exists():
        sys.exit(f"{target} already exists. Move it away first to unpack a fresh copy.")
    partial = target.with_name(target.name + ".part")
    digest = hashlib.sha256()
    with lzma.open(packed) as source, open(partial, "wb") as out:
        while block := source.read(1 << 20):
            digest.update(block)
            out.write(block)
    if digest.hexdigest() != SHA256:
        partial.unlink()
        sys.exit("The unpacked database doesn't match its recorded fingerprint, so it was not kept.")
    os.replace(partial, target)
    print(f"Ready: {target}")


if __name__ == "__main__":
    unpack(PACKED, PACKED.with_suffix(""))
