from PIL import Image, ImageDraw, ImageFont
import random,json,math
import numpy as np
from pathlib import Path
random.seed(11)
root=Path('src/main/resources/assets/arcane_repository')
out=Path('preview');out.mkdir(exist_ok=True)
for path in ('textures/block','textures/gui','models/block'):
 (root/path).mkdir(parents=True,exist_ok=True)
colors={'wood':'372329 432a29 4a302b 5b392e 674331','slate':'211e29 2d2932 35313c 403947','gold':'885027 a26930 c58e44 e2ad59 f2cf80','jade':'235056 347974 4daa9c 8de0c4','cover':'471f28 592632 752e38 8a4140','page':'c39962 ddb881 eacf93 f0d89f'}
tex={}
def grain(im,kind):
 p=['#'+s for s in colors[kind].split()]
 for j in range(im.height):
  c=random.choice(p)
  for i in range(im.width):
   if random.random()<.39:c=random.choice(p)
   im.putpixel((i,j),tuple(bytes.fromhex(c[1:])))
for k in colors:
 im=Image.new('RGB',(16,16));grain(im,k);tex[k]=im
for side in ('left','right'):
 im=Image.new('RGB',(16,16),'#eed49a');d=ImageDraw.Draw(im)
 d.rectangle((0,0,15,15),outline='#b18454');d.rectangle((1,1,14,14),outline='#dbb67c')
 for j in range(3 if side=='left' else 9,14,2):
  d.line((3,j,random.randint(9,12),j),fill='#805636')
  d.point((random.randint(5,8),j),fill='#edd397')
 if side=='right':
  d.polygon([(7,2),(11,5),(7,8),(4,5)],outline='#427877');d.rectangle((7,4,8,6),fill='#96412d')
 else:d.rectangle((3,3,5,5),fill='#983e2d')
 tex[side]=im
im=tex['wood'].copy();d=ImageDraw.Draw(im)
d.rectangle((0,0,15,15),fill='#32222a',outline='#aa723b')
d.line([(1,7),(7,1),(8,1),(14,7),(14,8),(8,14),(7,14),(1,8),(1,7)],fill='#cb964a')
d.polygon([(7,3),(11,7),(8,12),(4,8)],fill='#234447',outline='#488d84')
d.line([(7,5),(9,7),(7,10),(6,8),(7,5)],fill='#9ce3c6')
tex['seal']=im
for k,v in tex.items():v.save(root/f'textures/block/{k}.png')
elements=[]
def box(lo,hi,m,top=None,rot=0,front=None):
 e={'from':lo,'to':hi,'faces':{}}
 for face in ['east','west','north','south','up','down']:
  t=top if face=='up' and top else front if front and face not in ('up','down') else m
  wh=[hi[i]-lo[i] for i in ( (0,2) if face in ('up','down') else (2,1) if face in ('east','west') else (0,1))]
  uv=[0,0,16,16] if t in ('seal','left','right') else [0,0,*[max(1,min(16,int(x))) for x in wh]]
  e['faces'][face]={'texture':'#'+t,'uv':uv}
 if rot:e['rotation']={'origin':[8,14,8],'axis':'z','angle':rot}
 elements.append(e)
box([0,0,0],[16,2,16],'slate')
box([1,2,1],[15,3,15],'gold')
box([2,3,2],[14,11,14],'wood',front='seal')
for x in (1,12):
 for z in (1,12):
  for a,b,m in [(3,4,'gold'),(4,10,'slate'),(10,11,'gold')]:
   box([x,a,z],[x+3,b,z+3],m)
  box([x-.04,5,z-.04],[x+3.04,9,z+3.04],'jade')
  for y0 in (5,8):box([x-.15,y0,z-.15],[x+3.15,y0+.5,z+3.15],'gold')
box([.5,11,.5],[15.5,12,15.5],'gold')
box([0,12,0],[16,13.5,16],'wood')
box([1,13.5,1],[15,14,15],'slate')
for a,b,angle,side in [(1,8,-22.5,'left'),(8,15,22.5,'right')]:
 box([a,14,3],[b,14.45,13],'cover',rot=angle)
 box([a+.25,14.45,3.35],[b-.25,15.3,12.65],'page',side,angle)
box([7.5,14,3],[8.5,15.25,13],'gold')
box([7.65,13.6,13],[8.35,14.4,16],'cover')
box([7.65,11.75,16],[8.35,14.4,16.25],'cover')
model={'parent':'minecraft:block/block','textures':{k:'arcane_repository:block/'+k for k in tex}|{'particle':'#wood'},'elements':elements}
(root/'models/block/desk.json').write_text(json.dumps(model,indent=2))
im=Image.new('RGB',(256,256));grain(im,'wood');d=ImageDraw.Draw(im)
for j,c in enumerate(['1b151e','ae783b','e2b163','523127','241a22','735137','281e26']):
 d.rectangle((j,j,239-j,237-j),outline='#'+c)
d.rectangle((7,7,232,230),fill='#2f2226')
d.rectangle((7,144,171,156),fill='#211920')
for x in (5,234):
 for y in (5,232):
  d.polygon([(x-5,y),(x,y-5),(x+5,y),(x,y+5)],fill='#36272b',outline='#ce974b')
  d.polygon([(x-2,y),(x,y-2),(x+2,y),(x,y+2)],fill='#68bca8')
for x in range(113,171):
 d.point((x,11),fill='#875435')
for x in (116,141,166):
 d.polygon([(x-3,11),(x,8),(x+3,11),(x,14)],fill='#316766',outline='#cf9f5a')
im.save(root/'textures/gui/folio.png')

# Orthographic pixel raster of the JSON elements.
N=256
buf=np.full((N,N),-100.0)
canvas=np.full((N,N,3),[25,22,31],dtype=np.uint8)
yy,xx=np.mgrid[:N,:N]
for e in elements:
 lo,hi=np.array(e['from'],float),np.array(e['to'])
 a=math.radians(e.get('rotation',{}).get('angle',0))
 cs,sn=math.cos(a),math.sin(a)
 origin=np.array([8,14,8])
 def project(v):
  x,y,z=(np.array([[cs,-sn,0],[sn,cs,0],[0,0,1]])@(v-origin))+origin-[8,8,8]
  return np.array([128+(x*.84-z*.54)*10,132+(.54*x+.84*z)*5-y*8.66,(.54*x+.84*z)*.866+y*.5])
 for f,(a1,a2,c),shade in [('south',(0,1,2),.91),('east',(2,1,0),.70),('up',(0,2,1),1.05)]:
  start=lo.copy();start[c]=hi[c]
  u=start.copy();v=start.copy()
  u[a1]=hi[a1];v[a2]=hi[a2]
  p=project(start);U=project(u)-p;V=project(v)-p
  inv=np.linalg.inv(np.array([U[:2],V[:2]]).T)
  s,t=np.einsum('ij,jkl->ikl',inv,np.array([xx-p[0],yy-p[1]]))
  depth=p[2]+s*U[2]+t*V[2]
  mask=(s>=0)&(t>=0)&(s<1)&(t<1)&(depth>buf)
  face=e['faces'][f];w,h=face['uv'][2:]
  tx=np.array(tex[face['texture'][1:]])
  canvas[mask]=np.clip(tx[((t if f=='up' else 1-t)[mask]*h).astype(int).clip(0,15),(s[mask]*w).astype(int).clip(0,15)]*shade,0,255)
  buf[mask]=depth[mask]
Image.fromarray(canvas).resize((768,768),Image.Resampling.NEAREST).save(out/'desk.png')

