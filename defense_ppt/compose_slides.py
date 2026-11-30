from pathlib import Path
from PIL import Image,ImageOps,ImageDraw,ImageFont
import numpy as np
import json

HERE=Path(__file__).parent
RAW=HERE/'generated_raw';FINAL=HERE/'slide_pngs_final';FINAL.mkdir(exist_ok=True)
prompts={p['n']:p for p in json.loads((HERE/'prompts.json').read_text(encoding='utf-8'))}
def runs(bits):
    v=np.diff(np.pad(bits.astype(np.int8),(1,1)))
    return list(zip(np.flatnonzero(v==1),np.flatnonzero(v==-1)))
def frame_bounds(im,expected):
    ar=np.array(im.convert('RGB')).astype(np.int16);r,g,b=ar[:,:,0],ar[:,:,1],ar[:,:,2];h,w=r.shape
    green=(g-r>15)&(g-b>4)&(r>35)&(r<220)&(g>90)
    ex,ey,ew,eh=expected
    lines=[]
    for y in range(int(.17*h),int(.89*h)):
        for a,z in runs(green[y]):
            if z-a>.30*w and abs(a-ex*w)<.14*w and abs(z-(ex+ew)*w)<.14*w:
                lines.append((y,int(a),int(z)))
    options=[]
    for y1,a1,z1 in lines:
        for y2,a2,z2 in lines:
            if y2-y1<.35*h or y1>.43*h or y2<.60*h:continue
            if abs(a1-a2)>.03*w or abs(z1-z2)>.03*w:continue
            bounds=(max(a1,a2),y1,min(z1,z2),y2)
            cost=abs(y1/h-ey)+abs(y2/h-(ey+eh))+abs(a1/w-ex)+abs(z1/w-(ex+ew))
            options.append((cost,bounds))
    if not options:raise ValueError(f'Unable to locate an empty evidence rectangle: {expected}')
    return min(options)[1]

placements=[]
for n in range(1,19):
    path=RAW/f'P{n:02d}.png'
    if not path.exists():continue
    im=Image.open(path).convert('RGB');spec=prompts[n]
    if spec.get('frame'):
        box=frame_bounds(im,spec['frame']);pad=16
        x1,y1,x2,y2=box;inner=(x1+pad,y1+pad,x2-pad,y2-pad)
        evidence=Image.open(HERE/'evidence'/spec['asset']).convert('RGB')
        im.paste('white',inner)
        fit=ImageOps.contain(evidence,(inner[2]-inner[0],inner[3]-inner[1]),Image.Resampling.LANCZOS)
        x=inner[0]+(inner[2]-inner[0]-fit.width)//2;y=inner[1]+(inner[3]-inner[1]-fit.height)//2
        im.paste(fit,(x,y))
        placements.append({'slide':n,'reserved_frame':box,'evidence':spec['asset'],'paste':[x,y,fit.width,fit.height]})
    fit=ImageOps.contain(im,(1920,1080),Image.Resampling.LANCZOS)
    canvas=Image.new('RGB',(1920,1080),'white');canvas.paste(fit,((1920-fit.width)//2,(1080-fit.height)//2));canvas.save(FINAL/f'P{n:02d}.png',optimize=True)
(HERE/'evidence_placements.json').write_text(json.dumps(placements,ensure_ascii=False,indent=2),encoding='utf-8')
paths=sorted(FINAL.glob('P*.png'))
font=ImageFont.truetype('C:/Windows/Fonts/msyh.ttc',22)
cols=3;tw=600;th=338;gap=18;label=36;rows=(len(paths)+cols-1)//cols
sheet=Image.new('RGB',(cols*tw+(cols+1)*gap,rows*(th+label)+(rows+1)*gap),'#EAF1EF');draw=ImageDraw.Draw(sheet)
for i,p in enumerate(paths):
    x=gap+(i%cols)*(tw+gap);y=gap+(i//cols)*(th+label+gap)
    thumb=Image.open(p).resize((tw,th),Image.Resampling.LANCZOS);sheet.paste(thumb,(x,y));draw.text((x+7,y+th+6),f'{i+1:02d} / 18',font=font,fill='#125F59')
sheet.save(HERE/'全页预览.png',optimize=True)
print(json.dumps({'composed':len(paths),'evidence_frames':placements},ensure_ascii=True))
