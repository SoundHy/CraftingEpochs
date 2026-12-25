"""Local regression harness for the subset of commands used by this pack. Does not run Minecraft."""
from pathlib import Path
import re,collections,zipfile
pack=Path('publish/CraftingEpochs_T0_1.21.1.zip')
with zipfile.ZipFile(pack) as z:
 assert z.testzip() is None and 'pack.mcmeta' in z.namelist()
 cmds={Path(p).stem:z.read(p).decode().splitlines() for p in z.namelist() if p.endswith('.mcfunction')}
points={}; inv=collections.Counter(); blocks={}
def fits(key,r):
 if key not in points:return False
 a,b=r.split('..') if '..' in r else (r,r)
 return (not a or int(a)<=points[key]) and (not b or int(b)>=points[key])
def call(k):
 for x in cmds[k]:run(x)
def run(l):
 a=l.split()
 match a[0]:
  case 'execute':
   if a[1]=='store':points[a[5]]=inv[a[-2]];return
   q,action=l[8:].split(' run ',1);c=q.split()
   while c:
    t=c.pop(0)
    if t in ('as','at','align'):
     match=re.search(r'scores=\{(ce_\w+)=(.*?)\}',c.pop(0))
     if match and not fits(*match.groups()):return
    else:
     assert t in ('if','unless')
     if c[0]=='score':val=fits(c[2],c[4])
     elif c[0]=='block':val=blocks.get(tuple(int(x[1:] or 0) for x in c[1:4]),'minecraft:air')==c[4]
     else:raise Exception(c)
     c=c[5:]
     if val!=(t=='if'):return
   run(action)
  case 'function':call(a[1].split(':')[1])
  case 'scoreboard':
   if a[2]=='enable':return
   k,v=a[-2],int(a[-1])
   points[k]={'add':points.get(k,0)+v,'remove':points.get(k,0)-v,'set':v}[a[2]]
  case 'clear'|'give':
   inv[a[2]]+=(1 if a[0]=='give' else -1)*int(a[-1]);assert inv[a[2]]>=0
  case 'title'|'playsound'|'particle'|'tellraw':pass
  case _:raise Exception(l)
def step(n=1):
 for i in range(n):call('tick')
def button(v=3):points['ce_river']=v;step();assert points['ce_river']==0
def stage(v):assert points['ce_step']==v,points
step();stage(0)
blocks[0,-1,0]='minecraft:crafting_table'
button();stage(0)
button(2);button(2);assert inv['minecraft:iron_ingot']==4
button();stage(1);step(159);stage(1);step();stage(2)
button();stage(3)
step(150);assert points['ce_time']==100
blocks[-1,-1,0]='minecraft:barrel';blocks[1,-1,0]='minecraft:furnace';blocks[-2,-1,0]='minecraft:water[level=0]'
step(50);del blocks[0,-1,0];step(100);assert points['ce_time']==50
blocks[0,-1,0]='minecraft:crafting_table';step(50);assert points['ce_gear']==2
inv['minecraft:copper_ingot']=0;step(100);stage(3)
inv['minecraft:copper_ingot']=1;step(40);stage(4)
step(200);stage(5)
button();stage(5);assert points['ce_miss']==16 and inv['minecraft:iron_ingot']==2
for x in range(-2,3):
 blocks[x,0,-2]='minecraft:cobblestone';blocks[x,4,-2]='minecraft:oak_planks'
for x in [-2,2]:
 for y in [1,2,3]:blocks[x,y,-2]='minecraft:oak_log'
for x in range(-2,3):
 for y in range(5):
  orig=blocks.get((x,y,-2),'minecraft:air')
  blocks[x,y,-2]='minecraft:dirt';button();stage(5);assert points['ce_miss']==1 and points['ce_gear']==3
  blocks[x,y,-2]=orig
button();stage(6);assert points['ce_gear']==0 and inv['minecraft:iron_ingot']==0
del blocks[0,4,-2];button();stage(6)
blocks[0,4,-2]='minecraft:oak_planks';button();stage(7)
button();stage(7);button(2);assert inv['minecraft:iron_ingot']==0
print('PASS simulated 0 to 7, 25 single-cell failures, resume, exhaustion, kit replay and ignition')
