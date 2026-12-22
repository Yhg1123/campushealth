#!/usr/bin/env python3
# 【数据备份】处理海报等上传素材的归档和还原。
"""Back up immutable uploaded posters and restore only validated image members."""
import os, re, sys, tarfile, shutil
from pathlib import Path
root = Path('/var/lib/campus-health/media/posters')
action, filename = sys.argv[1:]
archive = Path(filename)
if action == 'backup':
    temporary = archive.with_suffix('.tmp')
    with tarfile.open(temporary, 'w:gz') as output:
        if root.is_dir():
            for image in root.glob('PI*.jpg'):
                if re.fullmatch(r'PI[a-f0-9]{24}\.jpg', image.name) and image.is_file() and not image.is_symlink():
                    output.add(image, arcname='posters/' + image.name, recursive=False)
    os.chmod(temporary, 0o600)
    os.replace(temporary, archive)
elif action in ('check', 'restore'):
    if not archive.exists():
        raise SystemExit(0)  # Backups created before image uploads have no media archive.
    if archive.is_symlink():
        raise SystemExit('Invalid media archive.')
    with tarfile.open(archive, 'r:gz') as source:
        members = source.getmembers()
        for member in members:
            if not member.isfile() or not re.fullmatch(r'posters/PI[a-f0-9]{24}\.jpg', member.name) or member.size > 20 * 1024 * 1024:
                raise SystemExit('Invalid poster archive member.')
        if action == 'restore':
            root.mkdir(parents=True, exist_ok=True)
            shutil.chown(root, user='campushealth', group='campushealth')
            for member in members:
                destination = root / Path(member.name).name
                if destination.is_symlink():
                    raise SystemExit('Invalid poster destination.')
                with source.extractfile(member) as content, destination.open('wb') as output:
                    shutil.copyfileobj(content, output)
                os.chmod(destination, 0o640)
                shutil.chown(destination, user='campushealth', group='campushealth')
else:
    raise SystemExit('Unknown media archive action.')
