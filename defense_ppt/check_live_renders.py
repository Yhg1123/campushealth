from pathlib import Path
from PIL import Image, ImageChops, ImageStat
import json

root = Path(__file__).resolve().parent
render = Path('C:/Users/86178/AppData/Local/Packages/OpenAI.Codex_2p2nqsd0c76g0/LocalCache/Roaming/Codex/web/Codex/artifact-sessions/exports/latest/efdf88f91f8308e9914286f8fc815a00f624381cfbab014ca3530eee57b027b9')
results=[]
for n in range(1,19):
    source = Image.open(root/'slide_pngs_final'/f'P{n:02d}.png').convert('RGB')
    actual = Image.open(render/f'slide-{n}.png').convert('RGB')
    assert actual.size == source.size, (n,actual.size)
    diff = ImageStat.Stat(ImageChops.difference(source,actual))
    mean = sum(diff.mean)/3
    assert mean < 1, (n,mean)
    results.append({'slide':n,'size':list(actual.size),'mean_absolute_rgb_difference':round(mean,6)})
(root/'live_render_check.json').write_text(json.dumps(results,ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps({'rendered_pages':len(results),'largest_mean_difference':max(r['mean_absolute_rgb_difference'] for r in results)},ensure_ascii=False))
