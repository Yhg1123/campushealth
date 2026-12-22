#!/usr/bin/env python3
# 【服务部署】发布成功后保留当前版与上一版，清理旧版本目录。
"""Only prune our verified release directories; preserve live/previous releases and all DB backups."""
import json, re, shutil, sys
from pathlib import Path

root = Path('/opt/campus-health/releases')
incoming = Path('/opt/campus-health/incoming')
current = Path('/opt/campus-health/current').resolve(strict=True)
if root.resolve() != root or current.parent != root:
    raise SystemExit('Unexpected release root; nothing was deleted.')
owned = []
for directory in root.iterdir():
    if directory.is_symlink() or not directory.is_dir() or not re.fullmatch(r'[0-9TZ-]+_[a-f0-9]+', directory.name): continue
    if directory.resolve() != directory or directory.parent != root: continue
    try:
        manifest = json.loads((directory/'release.json').read_text())
        if manifest.get('release') != directory.name or not (directory/'server.jar').is_file(): continue
    except (OSError, ValueError): continue
    owned.append(directory)
owned.sort(key=lambda p:p.name, reverse=True)
keep = {current}
previous = next((directory for directory in owned if directory != current), None)
if previous is not None: keep.add(previous)
remove = [directory for directory in owned if directory not in keep]
archives = [incoming/(directory.name+'.tar.gz') for directory in owned if (incoming/(directory.name+'.tar.gz')).is_file() and not (incoming/(directory.name+'.tar.gz')).is_symlink()]
print(json.dumps({'kept':[p.name for p in keep],'oldReleases':[p.name for p in remove],'uploadArchives':[p.name for p in archives]}, ensure_ascii=False))
if '--dry-run' not in sys.argv:
    for directory in remove: shutil.rmtree(directory)
    for archive in archives: archive.unlink()
