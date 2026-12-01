"""Verify the producer package receipt, data members, and scene address."""
import hashlib
import json
import re
import subprocess
import zipfile
from collections import Counter
from pathlib import Path

ROOT = Path(__file__).resolve().parent
BASE = ROOT / 'delivery/graphite-d2'
SCENE = 'Sources/Scenes/D2Board.usda'
KEY = 'Scenes/D2Board'


def verify():
    bundle, manifest, provenance = (BASE.with_suffix(s) for s in ('.bundle','.scenes.json','.provenance.json'))
    receipt = json.loads(provenance.read_text(encoding='utf-8'))
    hashes = [hashlib.sha256(p.read_bytes()).hexdigest() for p in (bundle, manifest)]
    assert hashes == [receipt['bundle'][k]['value'] for k in ('digest','scenesDigest')]
    assert receipt['packageGate']['status'] == 'pass'
    data = json.loads(manifest.read_text(encoding='utf-8'))
    assert data['schemaVersion'] == '0.1' and data['activeScenePath'] == SCENE
    scene, = data['scenes']
    assert scene['sourcePath'] == SCENE and scene['runtimeSceneKey'] == KEY
    assert {e['path'] for e in scene['entities'] if e['parentPath']=='Root'} == {
        'Root/WellOrigin', 'Root/SoftKey'}
    with zipfile.ZipFile(bundle) as archive:
        entries = archive.infolist()
    counts = Counter(p.filename.split('.',1)[1] for p in entries)
    assert counts == {'mesh.data':3, 'materialinstance.data':12, 'scene.data':1, 'json':2}
    # Host bsdtar decodes this archive's method 93; Python 3.9 zipfile does not.
    payload = {}
    for f in entries:
        content = subprocess.run(['tar','-xOf',str(bundle),f.filename],capture_output=True,check=True).stdout
        assert len(content) == f.file_size, f.filename
        payload[f.filename] = content
    asset_map = payload['AssetInfo.json']
    aliases = sorted(set(re.findall(
        rb'(Scenes/D2Board/Root/WellOrigin/(?:Looks|Geometry)/[A-Za-z0-9_]+)\x32\x08ProtoBuf', asset_map)))
    assert len(aliases) == 15 and b'/Scenes/D2Board' in asset_map
    warnings = Counter(w['code'] for w in scene['warnings'])
    missing = sorted(set(w['detail']['materialPath'] for w in scene['warnings']
                         if w['code']=='MATERIAL_NOT_IN_BUNDLE'))
    packed_looks = {p.decode().rsplit('/',1)[1] for p in aliases if b'/Looks/' in p}
    assert {p.rsplit('/',1)[1] for p in missing} == packed_looks
    return dict(gate=receipt['packageGate'], runtimeSceneKey=KEY, sourcePath=SCENE,
                sha256={bundle.name:hashes[0],manifest.name:hashes[1]}, members=dict(counts),
                archiveMembersReadable=len(payload), archiveVersion=json.loads(payload['BundleInfo.json']),
                assetIndexPaths=[a.decode() for a in aliases], manifestWarningCounts=dict(warnings),
                manifestWarningAliases=missing, nativeLoadVerified=False)


if __name__ == '__main__':
    out=json.dumps(verify(),indent=2)+'\n'
    (ROOT/'evidence/bundle-check.json').write_text(out,encoding='utf-8')
    print(out,end='')
