# The char that comes off: one face of a block, 16 pixels wide, in four pieces that fit together, and a small flake.
import pathlib, random
from PIL import Image
D = pathlib.Path(__file__).resolve().parent.parent / 'src/main/resources/assets/the_brine/textures/particle'
r=random.Random(41)
# Burned paint: nearly black, with a few lighter scales, darker towards the cracks.
tone=[[r.choice((0,0,0,1,1,2)) for _ in range(16)] for _ in range(16)]
for _ in range(16):
    x,y=r.randrange(16),r.randrange(16)
    for d in range(r.randrange(2,4)): tone[y][min(x+d,15)]=3
C=[(17,17,20),(25,25,29),(35,35,40),(52,52,58)]
# The seeds of the pieces, with ragged borders.
seeds=[(4.2,3.6),(11.8,4.6),(3.8,11.4),(11.2,12.2)]
wob=[[r.uniform(-1.3,1.3) for _ in range(4)] for _ in range(256)]
def piece(x,y): return min(range(4),key=lambda i:((x-seeds[i][0])**2+(y-seeds[i][1])**2)**.5+wob[y*16+x][i]*.45)
own=[[piece(x,y) for x in range(16)] for y in range(16)]
for i in range(4):
    im=Image.new('RGBA',(16,16))
    for y in range(16):
        for x in range(16):
            if own[y][x]!=i: continue
            edge=any(0<=x+a<16 and 0<=y+b<16 and own[y+b][x+a]!=i for a,b in ((1,0),(0,1)))
            im.putpixel((x,y),(9,9,11,255) if edge else C[tone[y][x]]+(255,))
    im.save(D / f'char_{i}.png'); xs=[(x,y) for y in range(16) for x in range(16) if own[y][x]==i]; print(i,len(xs),sum(p[0] for p in xs)/len(xs)+.5,sum(p[1] for p in xs)/len(xs)+.5)
im=Image.new('RGBA',(16,16))
for y in range(16):
    for x in range(16):
        im.putpixel((x,y),C[tone[y][x]]+(255,))
im.save(D / 'char_4.png')
