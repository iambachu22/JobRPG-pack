import json,os,math,glob
from PIL import Image,ImageDraw
A='../pack/JobRPG-pack/assets/jobrpg'
def rot(p,r):
    if not r: return p
    a=math.radians(r['angle']); o=r['origin']; x,y,z=[p[i]-o[i] for i in range(3)]
    c,s=math.cos(a),math.sin(a)
    if r['axis']=='x': y,z=y*c-z*s,y*s+z*c
    if r['axis']=='y': x,z=x*c+z*s,-x*s+z*c
    if r['axis']=='z': x,y=x*c-y*s,x*s+y*c
    return [x+o[0],y+o[1],z+o[2]]
# camera looks from front-left (-z side), yaw 35
def proj(p,S,ox,oy):
    x,y,z=p[0]-8,p[1],p[2]-8
    a=math.radians(-35); X=x*math.cos(a)-z*math.sin(a); Z=x*math.sin(a)+z*math.cos(a)
    return (ox+X*S, oy-(y*S*0.95)+Z*S*0.35), Z
files=sorted(glob.glob(A+'/models/mob/*.json'))
W=200; sheet=Image.new('RGB',(W*8,W*4+0),(40,40,48)); d=ImageDraw.Draw(sheet)
for idx,f in enumerate(files):
    m=json.load(open(f)); tex=Image.open(f.replace('models','textures').replace('.json','.png')).convert('RGB')
    ox=(idx%8)*W+W//2; oy=(idx//8)*W+W-30
    ext=max(max(abs(v-8) for e in m['elements'] for v in e['to']+e['from']),12); S=W/ (ext*2.6)
    polys=[]
    for e in m['elements']:
        f0,t0=e['from'],e['to']; uv=e['faces']['north']['uv']; col=tex.getpixel((int(uv[0]*4)+3,int(uv[1]*4)+3))
        corners=lambda xs,ys,zs:[[x,y,z] for x,y,z in zip(xs,ys,zs)]
        x0,y0,z0=f0;x1,y1,z1=t0
        faces={'north':([x0,x1,x1,x0],[y0,y0,y1,y1],[z0]*4,0.8),'south':([x0,x1,x1,x0],[y0,y0,y1,y1],[z1]*4,0.6),
               'west':([x0]*4,[y0,y0,y1,y1],[z0,z1,z1,z0],0.7),'east':([x1]*4,[y0,y0,y1,y1],[z0,z1,z1,z0],0.7),'up':([x0,x1,x1,x0],[y1]*4,[z0,z0,z1,z1],1.0)}
        for k,(xs,ys,zs,sh) in faces.items():
            pts=[rot(p,e.get('rotation')) for p in corners(xs,ys,zs)]
            pp=[proj(p,S,ox,oy) for p in pts]
            depth=sum(q[1] for q in pp)/4 - (sum(p[1] for p in pts)/4)*0.001
            polys.append((depth,[q[0] for q in pp],tuple(int(c*sh) for c in col)))
    for dep,pts,c in sorted(polys,key=lambda t:-t[0]): d.polygon(pts,fill=c,outline=(20,20,20))
    d.text((ox-W//2+4,(idx//8)*W+4),os.path.basename(f)[:-5],fill=(230,230,230))
sheet.save('/home/claude/jobrpg/preview.png')
