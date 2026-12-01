#!/usr/bin/env python3
"""Convert LegStore's positional JSON to an indexed, offline Android database."""
import argparse, hashlib, json, sqlite3
from pathlib import Path
from urllib.parse import quote

def convert(source, output, commit="unknown"):
    rows = json.loads((source / 'data/ipa.json').read_text())
    bases = json.loads((source / 'data/urls.json').read_text())
    output.parent.mkdir(parents=True, exist_ok=True)
    output.unlink(missing_ok=True)
    db = sqlite3.connect(output)
    db.execute('CREATE TABLE apps(id INTEGER PRIMARY KEY, platform INTEGER, min_os INTEGER, title TEXT, bundle TEXT, version TEXT, url TEXT, size_kb INTEGER, icon_id INTEGER, search TEXT)')
    records = []
    for r in rows:
        # Unknown OS entries stay visible; later OSes and TV/Watch-only records do not.
        if not (r[2] == 0 or 20000 <= r[2] < 110000) or (r[1] is not None and not (r[1] & 6)):
            continue
        base = bases.get(str(r[6]), '')
        if not base.startswith(('https://', 'http://')):
            continue
        url = base.rstrip('/') + '/' + quote(r[7], safe='/!$&\'()*+,:;=@-_~')
        title = r[3] or r[4] or r[7]
        records.append((r[0], r[1] or 0, r[2], title, r[4], r[5] or '', url, r[8], r[9] if len(r)>9 and r[9] is not None else r[0], (title+' '+r[4]+' '+(r[5] or '')+' '+r[7]).lower()))
    db.executemany('INSERT OR IGNORE INTO apps VALUES(?,?,?,?,?,?,?,?,?,?)', records)
    db.execute('CREATE INDEX apps_title ON apps(title COLLATE NOCASE)')
    db.execute('CREATE INDEX apps_os ON apps(min_os)')
    db.execute('CREATE TABLE metadata(key TEXT PRIMARY KEY, value TEXT)')
    count = db.execute('SELECT count(*) FROM apps').fetchone()[0]
    db.executemany('INSERT INTO metadata VALUES(?,?)', [('source','https://github.com/BerryPVZ/LegStore'),('commit',commit),('count',str(count)),('source_sha256',hashlib.sha256((source/'data/ipa.json').read_bytes()).hexdigest())])
    db.execute('PRAGMA user_version=1')
    db.commit()
    assert db.execute('PRAGMA integrity_check').fetchone()[0] == 'ok'
    db.close()
    output.with_suffix('.properties').write_text('commit='+commit+'\nsha256='+hashlib.sha256(output.read_bytes()).hexdigest()+'\ncount='+str(count)+'\n')
    print(f'{count:,} entries → {output}')
if __name__ == '__main__':
    p=argparse.ArgumentParser(); p.add_argument('legstore',type=Path); p.add_argument('output',type=Path)
    p.add_argument('--commit',default='unknown')
    a=p.parse_args(); convert(a.legstore,a.output,a.commit)
