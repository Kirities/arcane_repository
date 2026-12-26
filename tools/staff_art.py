"""Original indexed pixel sprites for the quill and Fabric tile. Run with Pillow."""
from pathlib import Path
from PIL import Image, ImageDraw

root = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/arcane_repository'
palette = dict(k='201328', p='311f3c', P='492951', v='694361', a='55302b',
               b='87442c', c='be7036', d='e59c46', e='ffce69', f='fff3b0',
               w='fff3cc', s='e3ac73', t='073744', u='09666a', j='14b9a8',
               m='45f8cf', h='cbfff2', x='ffffff')
def color(k):
    return '#'+palette[k]

def canvas():
    global im, draw
    im = Image.new('RGBA',(32,32))
    draw = ImageDraw.Draw(im)

def poly(k,*pts):
    draw.polygon(pts,fill=color(k))

def line(k,*pts):
    draw.line(pts,fill=color(k))

def diamond(x,y,r,edge='t'):
    for i,k in enumerate([edge,'u','m']):
        n=r-i
        poly(k,(x,y-n),(x+n,y),(x,y+n),(x-n,y))
    n=r-2
    poly('j',(x,y-n),(x+n,y),(x,y+n))
    poly('u',(x+n,y),(x,y+n),(x,y+1))
    poly('h',(x-1,y-n+1),(x-1,y),(x-n,y))
    line('x',(x,y-n),(x-1,y-n+1))

def shaft(start,end,colors):
    # Parallel facets along the rising diagonal.
    for x in range(start,end+1):
        for i,k in enumerate(colors):
            y=31-x+i-len(colors)//2
            if 0<=y<32: draw.point((x,y),fill=color(k))

canvas()
shaft(2,21,'kkabckk')
shaft(3,20,'kbcbak')
for i in (4,10,16):
    poly('k',(i-3,30-i),(i-1,28-i),(i+3,32-i),(i+1,34-i))
    line('c',(i-2,31-i),(i+1,34-i))
    line('e',(i-2,30-i),(i+1,33-i))
    line('f',(i-2,30-i),(i-1,31-i))
diamond(3,28,3,'a')
# Two swept, notched vanes, mirrored across the shaft.
def vane(flip):
    def feather(k,*points):
        poly(k,*[(31-y,31-x) if flip else (x,y) for x,y in points])
    feather('k',(13,0),(16,1),(20,5),(20,11),(24,12),(18,17),(12,14),(10,10),(13,11),(10,5),(14,7))
    feather('b',(14,2),(19,5),(19,12),(22,13),(18,16),(13,13),(12,12),(16,13),(12,7),(16,9))
    feather('e',(14,2),(18,5),(19,11),(20,13),(17,12),(13,8),(17,10))
    feather('f',(14,2),(17,5),(18,8))
    feather('d',(12,12),(17,13),(19,15),(16,14))
vane(False)
vane(True)
poly('a',(14,15),(17,12),(20,14),(18,18))
line('f',(15,14),(18,17))
line('d',(15,15),(17,17))
diamond(24,7,6)
shaft_path=root/'textures/item/binding_quill.png'
shaft_path.parent.mkdir(exist_ok=True,parents=True)
im.save(shaft_path)

canvas()
for inset,r,k in [(0,7,'k'),(1,6,'v'),(2,5,'p')]:
    draw.rounded_rectangle((inset,inset,31-inset,31-inset),radius=r,fill=color(k))
poly('P',(2,10),(15,2),(29,10),(29,21),(16,27),(2,21))
for i in [8,23]:
    line('d',(i,4),(i,6))
    line('e',(i-1,5),(i+1,5))
def page(right):
    def half(k,*points):
        poly(k,*[(31-x,y) if right else (x,y) for x,y in points])
    half('k',(2,9),(6,8),(6,7),(11,7),(15,10),(15,28),(8,25),(2,25))
    half('d',(3,10),(9,10),(15,13),(15,27),(9,24),(3,24))
    half('a',(4,12),(9,11),(15,14),(15,25),(10,23),(4,22))
    half('e',(4,9),(9,9),(15,12),(15,23),(9,21),(4,21))
    half('b',(5,9),(9,9),(15,11),(15,22),(9,20),(5,20))
    half('s',(6,8),(10,8),(15,11),(15,21),(10,19),(6,19))
    half('w',(6,8),(10,8),(14,10),(14,19),(10,17),(6,17))
    half('f',(6,8),(10,8),(13,9),(8,9),(6,10))
    half('d',(4,20),(6,20),(6,21),(4,21))
page(False)
page(True)
poly('a',(15,7),(24,16),(15,26),(7,16))
poly('e',(15,8),(23,16),(15,25),(8,16))
diamond(15,16,7)
line('h',(15,3),(15,5))
line('h',(14,4),(16,4))
im.resize((128,128),Image.Resampling.NEAREST).save(root/'icon.png')
