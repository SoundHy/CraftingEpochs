"""Rebuild original pixel sprites and cuboid assets with Python 3 (stdlib only)."""
from pathlib import Path
import json, random, zlib, struct
root=Path(__file__).parent/'src/main/resources'
mod='craftingepochs'
assets=root/'assets'/mod
def write(name,data,base=assets):
    path=base/(name+'.json')
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n','utf8')
def sprite(path,pixels):
    def chunk(key,raw):
        return struct.pack('>I',len(raw))+key+raw+struct.pack('>I',zlib.crc32(key+raw))
    data=b''.join(b'\0'+b''.join(bytes.fromhex(p+'ff') if p else bytes(4) for p in row) for row in pixels)
    content=b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',16,16,8,6,0,0,0))+chunk(b'IDAT',zlib.compress(data,9))+chunk(b'IEND',b'')
    p=assets/'textures'/(path+'.png')
    p.parent.mkdir(parents=True,exist_ok=True)
    p.write_bytes(content)
colors={'wood':['683f30','875139','a56641','be8150','cb9056'],
        'oak':['916438','af7640','cf9151','e4ab67','edbc78'],
        'iron':['29343b','435155','64727a','93a49d','cad6bd'],
        'brass':['874721','ad642a','da882e','f6b74c','ffdf85'],
        'teal':['204340','2d6059','458879','6ba493','97c7ad'],
        'paper':['b58b63','c9aa78','e0c28e','eed7a9','fff0bc']}
rng=random.Random(111)
for key,pal in colors.items():
    tiles=[]
    for y in range(16):
        band=rng.choice([1,2,2,3])
        tiles.append([pal[0 if y in (0,15) or x==15 else 4 if y==1 else rng.choice([band,band,band,2,1,3])] for x in range(16)])
    sprite('block/'+key,tiles)
for kind in ['gear','shaft','fitting','blank','precision','steam_core','terminal','machining_notes','tide_rotor']:
    def pixel(x,y):
        a,b=abs(x-7.5),abs(y-7.5)
        r=a*a+b*b
        if kind=='terminal':
            if a>6 or b>7:return ''
            if a>=5 or b>=6:return colors['brass'][3 if x+y<14 else 1]
            if y==12:return colors['brass'][4] if a<1 else colors['iron'][0]
            return colors['teal'][4 if y in (4,6,8) and 5<=x<=10-(y%3) else 1 if y<10 else 0]
        if kind=='machining_notes':
            if a>6 or b>7:return ''
            if y in (1,2,13,14):return colors['wood'][3 if y in (1,13) else 1]
            if x in (2,13):return ''
            if 6<r<14 or a<1 and b<2 or y==11 and a<4:return colors['teal'][0]
            return colors['paper'][4 if x<10 else 2]
        if kind=='tide_rotor':
            if r>51 or 6<r<22 and a>1 and b>1:return ''
            if r<6 or 22<=r<29:return colors['brass'][4 if x<8 else 2]
            return colors['teal'][0 if r>42 else 4 if (x+y)%4==0 else 2]
        if kind in ('blank','precision','steam_core'):
            if max(a,b)>6 or a+b>10:return ''
            if kind=='steam_core':
                mat='brass' if a+b<3 or a+b>=8 else 'teal'
            elif kind=='blank': mat='wood' if r>23 else 'iron'
            else: mat='brass' if 6<r<29 else 'teal'
            return colors[mat][4 if x+y<11 else 1 if x+y>19 else 3 if x%3 else 2]
        if kind=='gear':
            if max(a,b)>6 and min(a,b)>1.5 or r>42 and min(a,b)>1.5 and not (min(a,b)>=3.5 and max(a,b)<=5.5):return ''
            if max(a,b)<1.6 or (12<r<22 and a>0.6 and b>0.6):return ''
            return colors['iron' if r<10 else 'brass'][4 if y<5 else 1 if y>=10 else 3 if x<10 else 2]
        if kind=='shaft':
            if abs(x+y-15)>2 or abs(x-y)>12:return ''
            return colors['iron' if abs(x-y) in (8,9,10) else 'oak'][max(0,17-x-y)]
        if not (2<=x<=13 and 3<=y<=12) or (5<=x<=10 and 6<=y<=9):return ''
        return colors['brass' if x in (3,12) and y in (4,11) else 'iron'][4 if y==3 or y==10 else 1 if y in (5,12) else 3]
    raw=[[pixel(x,y) for x in range(16)] for y in range(16)]
    sprite('item/'+kind,[[raw[y][x] or ('302326' if any(0<=i<16 and 0<=j<16 and raw[j][i] for i,j in ((x+1,y),(x-1,y),(x,y-1),(x,y+1))) else '') for x in range(16)] for y in range(16)])
    write('models/item/'+kind,{'parent':'minecraft:item/generated','textures':{'layer0':mod+':item/'+kind}})
def box(tex,x,y,z,X,Y,Z,angle=0):
    elem={'from':[x,y,z],'to':[X,Y,Z],'faces':{d:{'texture':'#'+tex} for d in 'north south east west up down'.split()}}
    if angle:elem['rotation']={'origin':[8,8,8],'axis':'z','angle':angle}
    return elem
def model(name,els):
    textures={key:mod+':block/'+key for key in colors}
    textures['particle']='#wood'
    write('models/'+name,{'parent':'minecraft:block/block','textures':textures,'elements':els})
feet=[box('wood',x,0,z,x+3,13,z+3) for x in [1,12] for z in [1,12]]
desk=feet+[box('oak',0,11,0,16,13,16),box('teal',3,5,2,13,11,14),box('brass',7,7,1,9,9,2),
           box('wood',1,2,1,15,4,15),box('paper',2,13,2,11,13.3,12),box('iron',3,13.3,6,9,13.5,7),
           box('teal',3,13.3,8,6,13.5,9),box('brass',12,13,9,15,16,12),box('iron',13,13,4,14,14,8)]
mill=feet+[box('iron',0,0,0,16,2,16),box('oak',2,2,3,14,13,15),box('wood',0,12,1,16,14,16),
           box('iron',3,3,2,13,12,3),box('brass',6,6,1,10,10,2),box('iron',4,14,4,12,15,12)]
crank=[box('iron',6,6,0,10,10,1),box('brass',7,7,-1,9,14,0),box('oak',6.8,12,-4,9.2,14,0)]
wheel=[box('wood',0,0,7,16,2,16),box('oak',6,1,9,10,14,13),box('iron',5,5,7,11,11,10),box('brass',7,7,2,9,9,8)]
rotor=[]
for a in [0,45]:
    rotor.extend([box('wood',7,1,3,9,15,5,a),box('wood',1,7,3,15,9,5,a)])
    for i in [1,14]:
        rotor.extend([box('oak',5,i,1,11,i+1,7,a),box('oak',i,5,1,i+1,11,7,a)])
rotor.extend([box('iron',5,5,1,11,11,6),box('brass',6,6,0,10,10,1)])
windmill=[box('wood',1,0,6,15,2,15),box('teal',5,2,7,11,13,13),box('oak',4,12,6,12,14,14),box('iron',7,7,2,9,9,9)]
sails=[box('oak',7.5,1,2,8.5,15,3),box('oak',1,7.5,2,15,8.5,3),box('brass',6.5,6.5,0,9.5,9.5,2),
       box('paper',8.5,1.5,2,11.5,6,3),box('paper',10,8.5,2,14.5,11.5,3),
       box('paper',4.5,10,2,7.5,14.5,3),box('paper',1.5,4.5,2,6,7.5,3)]
model('block/sails',sails)
model('block/rotor',rotor)
model('block/crank',crank)
for name,fixed,moving in [('desk',desk,[]),('mill',mill,crank),('wheel',wheel,rotor),('windmill',windmill,sails)]:
    model('block/'+name,fixed)
    model('item/'+name,fixed+moving)
    write('blockstates/'+name,{'variants':{'facing='+d:{'model':mod+':block/'+name,'y':i*90} for i,d in enumerate(['north','east','south','west'])}})
    write('loot_table/blocks/'+name,{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':mod+':'+name}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]},root/'data'/mod)
for lang,strings in [('zh_cn',['手工业研发台','手摇加工机','直驱水车','直驱风车','木轴','铁件','传动齿轮','精密坯件','精密件','蒸汽工业核心模块','便携研发终端','精密坯件工艺图纸','回澜轮']),('en_us',['Workshop Desk','Hand Mill','Waterwheel','Windmill','Wooden Shaft','Iron Fitting','Drive Gear','Machining Blank','Precision Part','Steam Industrial Core','Research Terminal','Machining Plan · Precision Blank','Tide Rotor'])]:
    write('lang/'+lang,{('block.' if i<4 else 'item.')+mod+'.'+k:strings[i] for i,k in enumerate(['desk','mill','wheel','windmill','shaft','fitting','gear','blank','precision','steam_core','terminal','machining_notes','tide_rotor'])})
write('recipe/desk',{'type':'minecraft:crafting_shapeless','ingredients':[{'item':'minecraft:crafting_table'},{'item':'minecraft:iron_ingot'},{'tag':'minecraft:planks'},{'tag':'minecraft:planks'}],'result':{'id':mod+':desk','count':1}},root/'data'/mod)
write('neoforge/loot_modifiers/global_loot_modifiers',{'replace':False,'entries':[mod+':archives']},root/'data')
write(mod+'/loot_modifiers/archives',{'type':mod+':archives','conditions':[]},root/'data')
# Empty 8 x 7 x 8 GameTest arena, with no copied game assets.
import gzip
def tag(kind,name):
    return bytes([kind])+struct.pack('>H',len(name))+name.encode()
def seq(name,kind,n):
    return tag(9,name)+struct.pack('>Bi',kind,n)
room=tag(10,'')+tag(3,'DataVersion')+struct.pack('>i',3955)+seq('size',3,3)+struct.pack('>iii',8,7,8)
room+=seq('palette',10,1)+tag(8,'Name')+struct.pack('>H',13)+b'minecraft:air\0'
room+=seq('blocks',10,0)+seq('entities',10,0)+b'\0'
p=root/'data'/mod/'structure/test_room.nbt'
p.parent.mkdir(exist_ok=True,parents=True)
p.write_bytes(gzip.compress(room,mtime=0))
# Field equipment and food use small indexed sprites for reproducible builds.
palette=dict(k='302329',s='603438',r='994939',c='c8633e',o='e78d4f',y='ffc165',w='ffedb6',
             b='74442b',l='aa6b3e',t='d99d61',d='174543',g='367366',m='7fb492',a='71919b',i='bcd4cf')
goods={
 'flour':('面粉','Flour',[
 '...kk...kk...','..kttkkktlk..','..kwttttlsk..','...kgggggk...','..ktwwwwtlk..',
 '.ktwwwwwttlk.','ktwwwwytttlbk','kwwttybytttlk','kwttyybyyttlk','ktttttbytttlk',
 'ktttttbtttllk','kltltttttllbk','.kbblllllbbk.','..kkkkkkkkk..']),
 'travel_pack':('旅行背包','Travel Pack',[
 '....kkkkkk....','...klkkkkbk...','..kkkkkkkkkk..','.ktttttttttlk.','.klllggggllbk.',
 'kkbblgggglbbkk','kakbkkddkkbktk','kikbykyykybklk','kakbykkkkybkbk','kgkkttttttkkdk',
 'kmklllyyllbkdk','kgkbbbyybbbkgk','kkkkllllllkkkk','...kkkkkkkk...']),
 'harvest_glove':('农夫手套','Harvest Glove',[
 '....kk.kk.....','..kkyykookk...','..kytykotoyk..','..kotocttoyk..','..ktotctcccokk',
 'kkkcoocccccork','kookoccccccrrk','ktooccccccrrsk','.kooccccrrrsk.','..koccccrrsk..',
 '...krrrrssk...','..kggmmmmggk..','..kddggggddk..','...kkkkkkkk...']),
 'ration':('远行干粮','Trail Ration',[
 '.......kkkk...','.....kkyyyyk..','...kkyywwoyyk.','..kyywowwogoyk','.kywwogygggook',
 'kyooyggdoyycrk','kyyggdooyycrsk','kggdoywwycrrsk','kddoywwycrrsk.',
 'koyywwycrrsk..','.kowyccrrsk...','..kocrrssk....','...krrsk......','....kkk.......']),
 'trail_lunch':('轻装远行','Trail Lunch',[
 '........kkkk..','...kk..kmmmgk.','..kggkkmmggdk.','..kmgkmgdgdk..','...kgggdgdk...',
 'kkkkmgddkk....','kmmgggdk......','.kgggddkkk....','..kkdkkgyyk...','...kdkgyyyk...',
 '..kdkkgyyk....','.kdk..kkk.....','..k...........']),
 'miners_lunch':('矿工饱餐','Miner’s Lunch',[
 '...kkkkk......','..kiiiiakk....','...kaaaiaakk..','....kkkayyyk..','.....kltkyyak.',
 '....kltk.kaak.','...kltk...kak.','..kltk....kak.','.kltk......k..','kltk..........',
 'kbk...........','.k............'])}
pot=['....w...w.....','...w...w..w...','....w....w....','..kkkkkkkkkk..','.koyyccroyyrk.',
     'kkrrrrrrrrrrkk','kckoooooccrkrk','kkcyoccccrrkkk','.kcooccccrrsk.','.kcmggggggdsk.',
     '.kccrrrrrrssk.','..kcrrrrrssk..','...kssssssk...','....kkkkkk....']
goods['miner_stew']=('矿工炖肉','Miner’s Stew',pot)
goods['pot']=('陶锅','Fired Pot',['.'*14]*3+pot[3:4]+['.kcssssssssrk.']+pot[5:])
goods['clay_pot']=('陶锅坯','Unfired Pot',[row.translate(str.maketrans('coyrgmd','aiiaaaa')) for row in goods['pot'][2]])
extra={}
for key,(zh,en,rows) in goods.items():
    assert max(map(len,rows))<=16 and len(rows)<=16
    effect=key.endswith('_lunch')
    lines=['']*((16-len(rows))//2)+rows
    sprite(('mob_effect/' if effect else 'item/')+key,
           [[palette.get(c,'') for c in row.center(16,'.')] for row in lines+['']*(16-len(lines))])
    if not effect:
        write('models/item/'+key,{'parent':'minecraft:item/generated','textures':{'layer0':mod+':item/'+key}})
    extra[('effect.' if effect else 'item.')+mod+'.'+key]=(zh,en)
# Field markers share the workshop materials. The torch burns out without a drop.
flag=[box('iron',3,0,5,9,2,11),box('wood',5,2,7,7,15,9),box('brass',4.5,14,6.5,7.5,16,9.5),
      box('teal',7,7,7.5,12,14,8.5),box('teal',12,8,7.5,14,14,8.5),box('teal',14,10,7.5,15,14,8.5),
      box('paper',7,12,7,14,13,9),box('brass',7,8,7,9,10,9)]
torch=[box('wood',7,0,7,9,10,9),box('teal',6,2,6,10,4,10),box('iron',5.5,8,5.5,10.5,10,10.5),
       box('brass',6,10,6,10,12,10),box('paper',7,12,7,9,15,9),box('brass',9,12,7,10,13,9)]
for key,parts,zh,en in [('trail_flag',flag,'路标旗帜','Trail Flag'),('signal_torch',torch,'信号火把','Signal Torch')]:
    extra['block.'+mod+'.'+key]=(zh,en)
    model('block/'+key,parts)
    write('blockstates/'+key,{'variants':{'':{'model':mod+':block/'+key}}})
    write('models/item/'+key,{'parent':mod+':block/'+key})
write('loot_table/blocks/trail_flag',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':mod+':trail_flag'}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]},root/'data'/mod)
extra['block.'+mod+'.roof_tiles']=('赤陶瓦','Clay Roof Tiles')
for idx,lang in enumerate(['zh_cn','en_us']):
    strings=json.loads((assets/'lang'/(lang+'.json')).read_text('utf8'))
    strings.update({k:v[idx] for k,v in extra.items()})
    write('lang/'+lang,strings)
sprite('block/roof_tiles',[[['71312b','b24d36','cf6342','e88a59','d36a4a','b8533b','a74432','8b392e'][(x+4*(y//8))%8]
                            if y%8!=7 else '592e2a' for x in range(16)] for y in range(16)])
write('blockstates/roof_tiles',{'variants':{'':{'model':mod+':block/roof_tiles'}}})
write('models/block/roof_tiles',{'parent':'minecraft:block/cube_all','textures':{'all':mod+':block/roof_tiles'}})
write('models/item/roof_tiles',{'parent':mod+':block/roof_tiles'})
write('loot_table/blocks/roof_tiles',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':mod+':roof_tiles'}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]},root/'data'/mod)
write('tags/block/mineable/pickaxe',{'replace':False,'values':[mod+':roof_tiles']},root/'data/minecraft')
write('recipe/fire_pot',{'type':'minecraft:smelting','category':'misc','ingredient':{'item':mod+':clay_pot'},
                         'result':{'id':mod+':pot'},'experience':0.3,'cookingtime':200},root/'data'/mod)

# Metallurgy uses the same six materials as the old workshop.
def frame(t,lo=3,hi=13,w=2):
    return [box(t,lo,lo,6,lo+w,hi,10),box(t,hi-w,lo,6,hi,hi,10),
            box(t,lo+w,lo,6,hi-w,lo+w,10),box(t,lo+w,hi-w,6,hi-w,hi,10)]
def pipe(band):
    return [box('brass',6,1,6,10,15,10)]+[box(band,5,y,5,11,y+2,11) for y in (1,12)]
metal={
 'raw_mold':('陶模坯','Unfired Mould',frame('iron',2,14)+[box('iron',4,4,7,12,12,9)]),
 'mold':('陶模','Ceramic Mould',frame('wood',2,14)+[box('oak',4,4,7,12,12,9)]),
 'copper_grit':('铜精砂','Copper Grit',[box('brass',1,3,6,6,7,11),box('teal',7,4,4,11,9,9),box('brass',10,8,8,14,13,13)]),
 'copper_pipe':('铜管','Copper Pipe',pipe('wood')),
 'lining':('耐火砖','Refractory Brick',[box('wood',1,4,4,15,12,12),box('paper',1,7,3.8,15,8,12.2)]),
 'bearing':('轴承','Bearing',frame('iron',2,14,3)+frame('brass',5,11,1)),
 'rated_pipe':('耐压铜管','Pressure Pipe',pipe('iron')+[box('teal',5.5,6,5.5,10.5,10,10.5)]),
 'regulator':('蒸汽调节件','Steam Regulator',pipe('iron')+frame('teal')+[box('brass',2,7,4,14,9,6)])}
for key,(_,_,parts) in metal.items():
    model('item/'+key,parts)
rig=[box('iron',0,0,0,16,3,16),box('brass',1,3,1,15,12,15),box('wood',0,12,0,16,14,16),
     box('iron',2,14,2,6,16,6),box('iron',10,14,10,14,16,14)]
for x in (2,12):
    rig.append(box('iron',x,3,0,14 if x==12 else 4,12,16))
for state,face in [('empty','iron'),('active','teal'),('done','paper')]:
    model('block/steam_rig_'+state,rig+[box(face,5,5,0,11,10,16),box('brass',7,6,0,9,9,16)])
write('models/item/steam_rig',{'parent':mod+':block/steam_rig_empty'})
write('blockstates/steam_rig',{'variants':{'step='+str(i):{'model':mod+':block/steam_rig_'+('empty' if i==0 else 'done' if i==11 else 'active')} for i in range(12)}})
rig_id=mod+':steam_rig'
retain_test=dict(function='minecraft:copy_state',block=rig_id,properties=['tested'],
    conditions=[dict(condition='minecraft:block_state_property',block=rig_id,properties={'tested':'true'})])
write('loot_table/blocks/steam_rig',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':rig_id,'functions':[retain_test]}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]},root/'data'/mod)
write('recipe/fire_mold',{'type':'minecraft:smelting','category':'misc','ingredient':{'item':mod+':raw_mold'},
                         'result':{'id':mod+':mold'},'experience':0.3,'cookingtime':200},root/'data'/mod)
for i,lang in enumerate(['zh_cn','en_us']):
    strings=json.loads((assets/'lang'/(lang+'.json')).read_text('utf8'))
    strings.update({'item.'+mod+'.'+k:v[i] for k,v in metal.items()})
    strings['block.'+mod+'.steam_rig']=['试验锅炉','Steam Test Rig'][i]
    write('lang/'+lang,strings)

def simple_block(key,zh,en,parts):
    model('block/'+key,parts)
    write('blockstates/'+key,{'variants':{'':{'model':mod+':block/'+key}}})
    write('models/item/'+key,{'parent':mod+':block/'+key})
    write('loot_table/blocks/'+key,{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':mod+':'+key}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]},root/'data'/mod)
    for i,lang in enumerate(['zh_cn','en_us']):
        strings=json.loads((assets/'lang'/(lang+'.json')).read_text('utf8'))
        strings['block.'+mod+'.'+key]=[zh,en][i]
        write('lang/'+lang,strings)
crate=[box('wood',0,0,0,16,2,16),box('oak',1,2,1,15,14,15),
       box('wood',0,14,0,16,16,16)]+[box('iron',x,2,z,x+2,14,z+2) for x in (0,14) for z in (0,14)]
simple_block('depot','材料仓库','Home Warehouse',crate+[box('brass',2,9,0,14,11,16),box('iron',6,6,0,10,9,16)])
simple_block('dispatch','外地投送站','Field Dispatch',crate+[box('teal',2,4,0,14,12,16),box('paper',7,5,-0.1,9,9,16.1),box('paper',5,8,-0.1,11,10,16.1),box('paper',7,10,-0.1,9,11,16.1)])
raw='''cobblestone stone cobbled_deepslate sand gravel clay_ball brick flint coal charcoal raw_iron raw_gold raw_copper
iron_ingot copper_ingot gold_ingot redstone diamond emerald lapis_lazuli amethyst_shard quartz glowstone_dust
netherrack ancient_debris netherite_scrap blackstone basalt end_stone chorus_fruit leather rabbit_hide feather string
sugar_cane bamboo paper wheat wheat_seeds beetroot beetroot_seeds potato carrot apple sweet_berries glow_berries
egg melon_slice pumpkin cocoa_beans sugar red_mushroom brown_mushroom kelp beef chicken porkchop rabbit mutton cod salmon'''.split()
write('tags/item/dispatchable',{'replace':False,'values':['#minecraft:logs','#minecraft:wool']+
      ['minecraft:'+v for v in raw]+[mod+':'+v for v in ['flour','copper_grit','lining','shaft','fitting']]},root/'data'/mod)

def equipment(key,zh,en,parts):
    model('item/'+key,parts)
    for i,lang in enumerate(['zh_cn','en_us']):
        strings=json.loads((assets/'lang'/(lang+'.json')).read_text('utf8'))
        strings['item.'+mod+'.'+key]=[zh,en][i]
        write('lang/'+lang,strings)
equipment('speed_kit','研发加速模块','Research Accelerator',frame('brass',1,15)+[box('teal',3,3,7,13,13,9),
          box('paper',5,6,5,11,8,7),box('paper',7,8,5,9,10,7)])
equipment('queue_kit','研发队列模块','Research Scheduler',frame('wood',1,15)+[box('iron',3,3,7,13,13,9)]+
          [box('paper',4,y,5,12,y+2,7) for y in (4,7,10)])
equipment('wrench','工坊扳手','Workshop Wrench',[box('iron',7,1,7,10,12,9),box('brass',6,2,6.8,11,6,9.2),
            box('iron',4,10,7,13,12,9),box('iron',4,12,7,6,15,9),box('iron',11,12,7,13,15,9)])
equipment('dagger','猎刃','Hunting Dagger',[box('wood',7,1,7,9,6,9),box('brass',5,5,6,11,7,10),
            box('iron',6,7,7,10,12,9),box('iron',7,12,7,9,15,9),box('paper',6,7,6.9,7,12,7)])
equipment('war_hammer','破甲战锤','Armour Hammer',[box('wood',7,0,7,9,14,9),box('iron',2,9,5,14,14,11),
            box('brass',6,8,4.8,10,15,11.2),box('iron',1,8,4,4,15,12),box('teal',7,1,6.7,9,5,9.3)])

import sites
sites.build(root,write)
for id,zh,en,trim in [
    ('pump_entrance','旧泵站铭牌','Pump Station Plaque','paper'),
    ('pump_inlet','进水阀','Inlet Valve','teal'),
    ('pump_outlet','排水阀','Outlet Valve','brass'),
    ('pump_cache','泵站补给箱','Pump Supply Cache','oak'),
    ('pump_core','回澜机芯','Tide Engine','iron'),
    ('pump_return','归返按钮','Return Switch','teal')]:
    face=[box('iron',0,0,0,16,2,16),box('teal',1,2,1,15,14,15),box('iron',0,14,0,16,16,16),
        box(trim,3,3,0,13,13,16),box(trim,0,3,3,16,13,13),box('brass',4,14.5,4,12,16.2,12)]
    if id=='pump_entrance':
        for y in (5,8,11):face.extend([box('wood',5,y,-.05,11,y+1,16.05),box('wood',-.05,y,5,16.05,y+1,11)])
    elif id=='pump_return':
        face.extend([box('paper',5,5,-.2,11,11,16.2),box('paper',-.2,5,5,16.2,11,11)])
    else:
        face.extend([box('iron',5,5,-.05,11,11,16.05),box('iron',-.05,5,5,16.05,11,11),
                     box('paper',7,6,-.1,9,10,16.1),box('paper',-.1,6,7,16.1,10,9)])
    model('block/'+id,face)
    write('blockstates/'+id,{'variants':{'':{'model':mod+':block/'+id}}})
    for i,lang in enumerate(['zh_cn','en_us']):
        strings=json.loads((assets/'lang'/(lang+'.json')).read_text('utf8'))
        strings['block.'+mod+'.'+id]=[zh,en][i]
        write('lang/'+lang,strings)

for key,zh,en,tone,effect,ez,ee in [('honey_tea','蜂蜜茶','Honey Tea','brass','honey_rest','蜜香回甘','Honey Recovery'),
                                     ('berry_drink','浆果饮','Berry Drink','teal','berry_swim','踏浪','Berry Swim')]:
    equipment(key,zh,en,[box('paper',6,10,6,10,13,10),box('wood',5,13,5,11,15,11),
                        box(tone,3,2,4,13,10,12),box('paper',4,3,3.8,5,8,4)])
    sprite('mob_effect/'+effect,[[colors[tone][(x+y)//4%5] if abs(x-7)+abs(y-8)<7 else '' for x in range(16)] for y in range(16)])
    for i,lang in enumerate(['zh_cn','en_us']):
        strings=json.loads((assets/'lang'/(lang+'.json')).read_text('utf8'))
        strings['effect.'+mod+'.'+effect]=[ez,ee][i]
        write('lang/'+lang,strings)
table=[box('wood',2,0,2,14,2,14),box('oak',5,2,5,11,10,11),box('wood',0,10,0,16,12,16)]
simple_block('meal_table','分享餐桌','Sharing Table',table)
variants={'tray=0':{'model':mod+':block/meal_table'}}
for n in range(1,17):
    dish=(n-1)//4
    parts=table.copy()
    for x,z in [(4,4),(12,12),(12,4),(4,12)][:1+(n-1)%4]:
        parts.append(box('paper',x-3,12,z-3,x+3,12.5,z+3))
        if dish==0:parts.append(box('oak',x-2,12.5,z-1,x+2,14,z+1))
        elif dish==1:parts.extend([box('iron',x-2,12.5,z-2,x+2,14.5,z+2),box('brass',x-1.5,14.5,z-1.5,x+1.5,14.7,z+1.5)])
        else:parts.extend([box('brass' if dish==2 else 'teal',x-1.5,12.5,z-1.5,x+1.5,15,z+1.5),box('paper',x-1,15,z-1,x+1,16,z+1)])
    model('block/meal_table_'+str(n),parts)
    variants['tray='+str(n)]={'model':mod+':block/meal_table_'+str(n)}
write('blockstates/meal_table',{'variants':variants})

for k,zh,en,cloth,trim in [('hunter','猎人','Hunter','wood','paper'),('ranger','游侠','Ranger','teal','brass'),
                           ('knight','骑士','Knight','iron','brass'),('runner','轻装','Light','oak','teal')]:
    equipment(k+'_chestplate',zh+'胸甲',en+' Vest',[box(cloth,3,2,5,13,11,11),box(cloth,1,9,4,6,14,12),
        box(cloth,10,9,4,15,14,12),box(trim,3,4,4.8,13,6,11.2),box(trim,7,7,4.8,9,10,11.2)])
    boots=[]
    for x in (2,9):
        boots.extend([box(cloth,x,2,4,x+5,5,12),box(cloth,x,5,7,x+5,11,12),box(trim,x,9,6.8,x+5,11,12.2)])
    equipment(k+'_boots',zh+'靴',en+' Boots',boots)
equipment('lamp','矿工灯帽','Miner’s Lamp Helmet',[box('iron',2,5,2,14,12,14),box('brass',1,4,1,15,6,15),
    box('wood',5,6,1,11,11,2),box('paper',6,7,0,10,10,1)])
equipment('belt','建筑腰带','Builder’s Belt',[box('wood',1,6,4,15,10,12),box('brass',6,5,3,10,11,4),
    box('oak',1,3,3,5,8,6),box('iron',11,2,3,13,13,5)])
equipment('artisan_mitt','工匠手套','Artisan Mitt',[box('wood',3,3,6,11,13,10),box('wood',10,5,6,14,10,10),
    box('brass',2,2,5,12,5,11),box('oak',4,6,5,10,9,6)])
equipment('hook','攀登钩索','Grappling Hook',[box('wood',4,1,5,12,6,11),box('brass',6,2,4,10,5,12),
    box('iron',7,6,7,9,15,9),box('iron',3,8,7,13,10,9),box('iron',2,9,7,4,13,9),box('iron',12,9,7,14,13,9)])
for key,zh,en,tone in [('swing_hook','摆荡钩索','Swing Hook','brass'),('reel_hook','卷扬钩索','Reel Hook','teal')]:
    equipment(key,zh,en,[box(tone,4,1,5,12,6,11),box('paper',6,2,4,10,5,12),
        box('iron',7,6,7,9,15,9),box(tone,3,8,7,13,10,9),box('iron',2,9,7,4,13,9),box('iron',12,9,7,14,13,9)]
        +([box('brass',11,2,6,14,4,8),box('iron',13,2,7,15,7,9)] if key=='reel_hook' else []))
equipment('thermal','隔热护板','Basalt Heat Guard',frame('iron',2,14)+[box('wood',4,4,7,12,12,9),box('brass',6,5,6,10,11,10)])
equipment('recall','回程锚','Chorus Anchor',frame('teal',2,14)+[box('iron',5,5,5,11,11,11),
    box('paper',7,7,4,9,9,12),box('brass',7,1,7,9,15,9)])
simple_block('terrace','丰收台','Harvest Altar',[box('wood',0,0,0,16,3,16),box('oak',2,3,2,14,12,14),
    box('teal',1,6,1,15,9,15),box('brass',0,12,0,16,14,16),box('paper',2,14,2,14,15,14),box('teal',4,15,4,12,16,12)])
sprite('mob_effect/harvest',[[colors['brass'][x%5] if (x in [7,8] and 2<=y<=14) or (2<=abs(x-7)<=5 and (x+y)%4<2 and 2<y<12) else '' for x in range(16)] for y in range(16)])
for i,lang in enumerate(['zh_cn','en_us']):
    strings=json.loads((assets/'lang'/(lang+'.json')).read_text('utf8'))
    strings['effect.'+mod+'.harvest']=['谷物丰收','Bountiful Fields'][i]
    write('lang/'+lang,strings)

# Field guide with a copper clasp and linen pages
palette={'_':'','X':'241e1a','w':'ffe1a1','o':'b26631','t':'245149','j':'3e8270','g':'ffbb54','b':'894521','p':'cb9463'}
cover=[
    '________________',
    '___XXXXXXXXXX___',
    '__XojjjjjjjjtX__',
    '__XotttttttttX__',
    '__XotjtggtjjtX__',
    '__XotjggggtjtX__',
    '__XotggttggttX__',
    '__XotggttggtgoX_',
    '__XotjggggttgoX_',
    '__XotjtggtjjtX__',
    '__XotttttttttX__',
    '__XbbbbbbbbbbX__',
    '__XpwwwwwwwwpX__',
    '__XoppppppppgX__',
    '___XXXXXXXXXX___',
    '________________']
sprite('item/field_guide',[[palette[p] for p in line] for line in cover])
write('models/item/field_guide',{'parent':'minecraft:item/generated','textures':{'layer0':mod+':item/field_guide'}})
write('recipe/field_guide',{'type':'minecraft:crafting_shapeless','ingredients':[{'item':'minecraft:paper'},{'tag':'minecraft:planks'}],
    'result':{'id':mod+':field_guide','count':1}},root/'data'/mod)
for lang,title in [('zh_cn','工艺纪元·工匠手册'),('en_us',"Crafting Epochs · Artisan's Guide")]:
    strings=json.loads((assets/'lang'/(lang+'.json')).read_text('utf8'))
    strings['item.'+mod+'.field_guide']=title
    tabs = {
        'workshop': ('工坊机械', 'Workshop'),
        'parts': ('材料零件', 'Parts'),
        'expedition': ('装备远征', 'Expedition'),
        'living': ('农业生活', 'Farm & Food'),
    }
    for key, (zh, en) in tabs.items():
        strings['itemGroup.'+mod+'.'+key] = '工艺纪元 · '+zh if lang=='zh_cn' else 'Crafting Epochs · '+en
    write('lang/'+lang,strings)

# Keep movement controls and gateway names when regenerating assets.
for lang,extra in {
    "zh_cn": {
        "block.craftingepochs.valley_portal": "河谷传送门",
        "block.craftingepochs.gate_frame": "门楼框架",
        "config.jade.plugin_craftingepochs.workshop": "工坊设备状态",
        "key.craftingepochs.pack": "打开个人行囊",
        "key.craftingepochs.map": "打开远征地图",
        "key.categories.craftingepochs": "工艺纪元"
    },
    "en_us": {
        "block.craftingepochs.valley_portal": "Valley Portal",
        "block.craftingepochs.gate_frame": "Sealed Gate Frame",
        "config.jade.plugin_craftingepochs.workshop": "Workshop status",
        "key.craftingepochs.pack": "Open pack",
        "key.craftingepochs.map": "Open map",
        "key.categories.craftingepochs": "Crafting Epochs"
    }
}.items():
    strings=json.loads((assets/'lang'/(lang+'.json')).read_text('utf8'))
    strings.update(extra)
    write('lang/'+lang,strings)

import workstation_assets
workstation_assets.build(root,write,sprite)
