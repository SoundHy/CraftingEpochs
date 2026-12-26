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
for lang,strings in [('zh_cn',['手工业研发台','手摇加工机','直驱水车','直驱风车','木轴','铁件','传动齿轮','精密坯件','精密件','蒸汽工业核心模块','便携研发终端','机械加工图纸','回澜轮']),('en_us',['Workshop Desk','Hand Mill','Waterwheel','Windmill','Wooden Shaft','Iron Fitting','Drive Gear','Machining Blank','Precision Part','Steam Industrial Core','Research Terminal','Machining Notes','Tide Rotor'])]:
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
