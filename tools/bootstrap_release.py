#!/usr/bin/env python3
"""Restore verified 2.5.1 release payloads into a source checkout."""
from pathlib import Path, PurePosixPath
import hashlib, subprocess, sys, urllib.request, zipfile
ROOT = Path(__file__).resolve().parents[1]
CACHE = ROOT / '.release-cache'
BASE = 'https://github.com/BerryPVZ/PocketArchiveEmulator/releases/download/v2.5.1/'
FILES = {
    'ARMpple-iOS-2.5.1-arm64.apk': 'a06a5bf5d550c53233d99e5b9a0eb479570a268757fc0fcee4a7f1ff9de427ac',
    'ARMpple-iOS-2.5.1-source-update.zip': 'cc8c0b990643e57b035c551a0f9ba598324d6f024eb9af15bf504d74f66600e9',
}
def digest(path):
    with path.open('rb') as stream:
        result = hashlib.sha256()
        for block in iter(lambda: stream.read(1024 * 1024), b''):
            result.update(block)
        return result.hexdigest()
CACHE.mkdir(exist_ok=True)
for name, expected in FILES.items():
    target = CACHE / name
    if not target.exists():
        temp = target.with_suffix(target.suffix + '.part')
        print('Downloading', name, flush=True)
        urllib.request.urlretrieve(BASE + name, temp)
        if digest(temp) != expected:
            raise SystemExit('SHA-256 mismatch: ' + name)
        temp.rename(target)
    if digest(target) != expected:
        raise SystemExit('SHA-256 mismatch: ' + name)
with zipfile.ZipFile(CACHE / 'ARMpple-iOS-2.5.1-source-update.zip') as archive:
    for info in archive.infolist():
        rel = PurePosixPath(info.filename)
        if rel.is_absolute() or '..' in rel.parts:
            raise SystemExit('Unsafe archive path')
        if info.is_dir():
            continue
        target = ROOT.joinpath(*rel.parts)
        if target.exists():
            continue
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(archive.read(info))
        if (info.external_attr >> 16) & 0o111:
            target.chmod(0o755)
subprocess.run([sys.executable, str(ROOT / 'cosma/embedded/restore-host-payload.py'),
    str(CACHE / 'ARMpple-iOS-2.5.1-arm64.apk')], check=True)
print('Release payloads restored.')
