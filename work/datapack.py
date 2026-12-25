"""Generate the independent Minecraft Java Edition 1.21.1 playtest."""
import json,re,zipfile
from pathlib import Path
BASE=Path('work/river')
F=BASE/'data/ce_river/function'
F.mkdir(exist_ok=True,parents=True)
def dump(p,o):
 p.parent.mkdir(parents=True,exist_ok=True)
 p.write_text(json.dumps(o,ensure_ascii=False,indent=1)+'\n')
dump(BASE/'pack.mcmeta',{'pack':{'pack_format':48,'description':'工艺纪元 · 百工之门 | 单人试玩 0.1 | Java 1.21.1'}})
def fn(name,*lines):
 (F/(name+'.mcfunction')).write_text('\n'.join(lines)+'\n')
def call(f):return 'function ce_river:'+f
def text(t,c='aqua'):
 return 'tellraw @s '+json.dumps(dict(text=t,color=c),ensure_ascii=False)
def score(k,v):return f'scoreboard players set @s ce_{k} {v}'
def test(k,n):return f'if score @s ce_{k} matches {n}'
def do(condition,action):return f'execute {condition} run {action}'
def st(n,action):return do(test('step',n),action)
def at(n):
 return '~'+str(n) if n else '~'
def pos(x,y,z):return ' '.join(map(at,(x,y,z)))
def btn(*items):
 return 'tellraw @s '+json.dumps([{'text':'  '}]+[{'text':'['+title+']  ','color':col,'bold':True,'clickEvent':{'action':'run_command','value':'/trigger ce_river set '+str(num)}} for title,col,num in items],ensure_ascii=False)
for name in ['load','tick']:dump(BASE/f'data/minecraft/tags/function/{name}.json',dict(values=['ce_river:'+name]))
fn('load',*[f'scoreboard objectives add ce_{k} '+('trigger' if k=='river' else 'dummy') for k in ['river','step','kit','amt','time','gear','miss','err']])
fn('tick','execute as @a unless score @s ce_step matches 0.. run '+call('init'),
 'execute as @a[scores={ce_step=1}] at @s run '+call('research'),
 'execute as @a[scores={ce_step=4}] at @s run '+call('research'),
 'execute as @a[scores={ce_step=3}] at @s run '+call('run'),
 'execute as @a[scores={ce_river=1..}] at @s align xyz run '+call('dispatch'),
 'execute as @a[scores={ce_river=..-1}] run '+score('river',0),
 'scoreboard players enable @a ce_river')
fn('init',*[score(k,0) for k in ['step','gear','kit','river','time']],text('◆ 工艺纪元 · 单人试验场   输入 /trigger ce_river 查看任务。','gold'),text('仅用于新建测试世界。可自备资源或领取一次测试箱，点聊天栏按钮操作。'))
fn('dispatch',do(test('river',1),call('menu')),do(test('river',2),call('kit')),do(test('river',3),call('act')),do(test('river',4),call('guide')),do(test('river','5..'),call('menu')),score('river',0))
menu=btn(('任务','aqua',1),('测试物资','yellow',2),('执行本步','green',3),('施工图','light_purple',4))
tips=['研究传动 · 站到工作台顶面，带 2 铁锭执行本步。','传动研究进行中。可离开工作台准备材料。','手摇加工 · 站在工作台上，投入 2 橡木木板制作 1 齿轮。','水力加工 · 按施工图布置工坊。站在工作台上等待两批，每批消耗 1 铜锭。','正在自主研究门楼与模块，等待完成时可施工。','验收百工之门 · 站在工作台上，备好 3 齿轮和 2 铁锭，执行本步。','门楼就绪 · 站在工作台顶再次执行本步，安装模块并点火。','T1 已解锁 · 本次试玩到此结束。站在工作台上可再次演示点火。']
fn('menu',text('◆ 百工之门　/　试验记录','gold'),*[st(n,text(t)) for n,t in enumerate(tips)],'tellraw @s [{"text":"工坊齿轮  ","color":"yellow"},{"score":{"name":"@s","objective":"ce_gear"}}]',menu)
kit={'crafting_table':1,'barrel':1,'furnace':1,'water_bucket':1,'iron_ingot':4,'copper_ingot':2,'oak_planks':7,'oak_log':6,'cobblestone':5,'dirt':24,'stone_pickaxe':1,'stone_axe':1,'stone_shovel':1}
fn('kit',do(test('kit',1),text('每位玩家只能领取一次。缺少的材料可通过正常生存补充。','yellow')),do(test('kit',0),call('give')))
fn('give',score('kit',1),*[f'give @s minecraft:{k} {n}' for k,n in kit.items()],text('已发放测试物资。背包已满时请拾取地面掉落物。','green'),call('guide'))
fn('guide',text('◆ 平地施工图 · F3 查看方向，朝北为 Z 减小','gold'),
 text('地面挖一条东西向的 4 格浅槽，深 1 格。依次与地面齐平放置。'),
 text('西 ← 水源 ｜ 木桶 ｜ 工作台 ｜ 熔炉 → 东','yellow'),
 text('人站工作台顶，空一排。北面第 2 格起门楼，横向居中，宽 5 高 5。'),
 text('第 1 层　圆石 ×5。第 2～4 层　两端橡木原木，中间留空。'),
 text('第 5 层　橡木木板 ×5。门洞 3×3 需净空。','yellow'),menu)
bench='if block ~ ~-1 ~ minecraft:crafting_table'
plant=bench+' if block ~-1 ~-1 ~ minecraft:barrel if block ~-2 ~-1 ~ minecraft:water[level=0] if block ~1 ~-1 ~ minecraft:furnace'
fn('act','execute unless block ~ ~-1 ~ minecraft:crafting_table run '+text('请站到工作台顶面。点击施工图查看朝向与布局。','yellow'),do(bench,call('action')),menu)
fn('action',st(7,call('effect')),st(6,call('ignite')),st(5,call('accept')),st(4,text(tips[4])),st(3,call('status')),st(2,call('hand')),st(1,text(tips[1])),st(0,call('start')))
def inventory(item):return 'execute store result score @s ce_amt run clear @s minecraft:'+item+' 0'
def pay(f,item,num,why,*go):
 fn(f,inventory(item),do(test('amt','..'+str(num-1)),text('材料不足，还需要备齐 '+why+'。','red')),do(test('amt',str(num)+'..'),call(f+'_paid')))
 fn(f+'_paid',f'clear @s minecraft:{item} {num}',*go)
pay('start','iron_ingot',2,'2 铁锭',score('step',1),score('time',160),text('已提交 2 铁锭，开始 8 秒传动研究。','green'))
fn('research','scoreboard players remove @s ce_time 1','execute if score @s ce_time matches ..0 run '+call('finish'))
fn('finish','scoreboard players add @s ce_step 1','playsound minecraft:block.amethyst_block.chime master @s ~ ~ ~ 1 1',text('研究完成。','green'),call('menu'))
pay('hand','oak_planks',2,'2 橡木木板',score('step',3),score('gear',1),score('time',100),text('手摇完成！已制成齿轮。请站在工作台顶面，工坊齐备时自动消耗 2 铜锭生产余下两件。'),call('guide'))
checks=[('~-1 ~-1 ~','barrel','正西 1 格应为木桶'),('~-2 ~-1 ~','water[level=0]','正西 2 格应为水源'),('~1 ~-1 ~','furnace','正东 1 格应为普通熔炉')]
fn('status',*[f'execute unless block {p} minecraft:{block} run '+text('以工作台为中心，'+label+'。','red') for p,block,label in checks],inventory('copper_ingot'),do(test('amt',0),text('背包缺铜锭。','red')),do(plant,text('结构完整。在工作台顶面等候，每批约 5 秒。')))
fn('run',do(plant,call('produce')))
fn('produce','execute if score @s ce_time matches 1.. run scoreboard players remove @s ce_time 1',
 'execute if score @s ce_time matches 0 run '+call('copper'))
fn('copper',inventory('copper_ingot'),do(test('amt',0),text('缺铜锭，生产暂停。补充后继续。','yellow')),do(test('amt',0),score('time',40)),do(test('amt','1..'),call('batch')))
fn('batch','clear @s minecraft:copper_ingot 1','scoreboard players add @s ce_gear 1',score('time',100),'playsound minecraft:block.anvil.use master @s ~ ~ ~ 0.4 1.3',text('水力加工完成 · 齿轮 +1','green'),do(test('gear',3),call('plan')))
fn('plan',score('step',4),score('time',200),text('动力生产达标！试验台自动开始门楼和模块研究，耗时 10 秒。','gold'),call('guide'))
frame=[]
for y in range(5):
 for x in range(-2,3):
  block,label=('cobblestone','圆石') if y==0 else ('oak_planks','橡木木板') if y==4 else ('oak_log','橡木原木') if abs(x)==2 else ('air','空气')
  frame.append((pos(x,y,-2),block,f'第 {y+1} 层，西起第 {x+3} 格应为{label}'))
lines=[score('miss',0)]
for p,block,label in frame:
 lines += [f'execute if score @s ce_miss matches 0 unless block {p} minecraft:{block} run '+text('首处不符 · '+label+'。','yellow'),f'execute unless block {p} minecraft:{block} run scoreboard players add @s ce_miss 1']
lines+=['execute if score @s ce_miss matches 1.. run tellraw @s [{"text":"门楼待调整格数　","color":"gold"},{"score":{"name":"@s","objective":"ce_miss"}}]']
fn('inspect',*lines)
fn('accept',call('inspect'),do(test('miss',0)+' '+test('gear','3..'),call('module')))
pay('module','iron_ingot',2,'2 铁锭',score('gear',0),score('step',6),text('3 枚齿轮、2 铁锭已装配成升级模块。最后一次执行本步即可点火！','green'))
fn('ignite',call('inspect'),do(test('miss',0),call('promotion')))
fn('promotion',score('step',7),call('effect'),text('蒸汽时代开启。测试以此为终点，不会传送或改写世界。','gold'))
fn('effect','title @s times 10 65 15','title @s subtitle {"text":"百工之门 · 河谷的第一声汽笛","color":"aqua"}','title @s title {"text":"T1　蒸汽时代","color":"gold"}','playsound minecraft:block.beacon.activate master @s ~ ~ ~ 1 1','particle minecraft:end_rod ~0.5 ~2 ~-1.5 0.65 0.8 0.15 0.04 120 force @s','particle minecraft:cloud ~0.5 ~1 ~-1.5 0.7 0.3 0.3 0.08 40 force @s')
def pack():
 with zipfile.ZipFile('publish/CraftingEpochs_T0_1.21.1.zip','w',compression=zipfile.ZIP_DEFLATED) as z:
  for p in sorted(BASE.rglob('*')):
   if p.is_file():
    info=zipfile.ZipInfo(p.relative_to(BASE).as_posix(),(2026,12,26,0,0,0))
    info.create_system=3
    info.external_attr=0o100644<<16
    z.writestr(info,p.read_bytes(),compress_type=zipfile.ZIP_DEFLATED)
if __name__=='__main__':pack()
