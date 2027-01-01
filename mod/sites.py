"""Original T0 structures. Regenerate via assets.py. No external NBT library required."""
import gzip
import json
import struct

def string(s):
    raw=s.encode('utf8')
    return struct.pack('>H',len(raw))+raw

def kind(v):
    return {bool:1,int:3,float:6,str:8,list:9,dict:10}[type(v)]

def payload(v):
    t=kind(v)
    if t==8:return string(v)
    if t==10:return b''.join(bytes([kind(x)])+string(k)+payload(x) for k,x in v.items())+b'\0'
    if t==9:
        typ=kind(v[0]) if v else 0
        assert all(kind(x)==typ for x in v)
        return struct.pack('>Bi',typ,len(v))+b''.join(map(payload,v))
    return struct.pack({1:'>b',3:'>i',6:'>d'}[t],v)

def key(name):
    return name if ':' in name else 'minecraft:'+name

class Site:
    def __init__(self,w,h,d):
        self.size=[w,h,d]
        self.blocks={}
        self.entities=[]

    def put(self,x,y,z,name,nbt=None,**properties):
        assert all(0<=p<n for p,n in zip((x,y,z),self.size))
        self.blocks[x,y,z]=(key(name),tuple(sorted(properties.items())),nbt)

    def fill(self,x,y,z,a,b,c,name,**properties):
        for xx in range(x,a+1):
            for yy in range(y,b+1):
                for zz in range(z,c+1):self.put(xx,yy,zz,name,**properties)

    def local(self,x,y,z,job,name,trades):
        def offer(buy,n,sell,m):
            return dict(buy=dict(id=key(buy),count=n),sell=dict(id=key(sell),count=m),maxUses=12,xp=1)
        npc=dict(id=key('villager'),CustomName=json.dumps(name),PersistenceRequired=True,Xp=10,
                 VillagerData=dict(type=key('plains'),profession=key(job),level=2),
                 Offers=dict(Recipes=[offer(*trade) for trade in trades]))
        self.entities.append(dict(pos=[x+.5,float(y),z+.5],blockPos=[x,y,z],nbt=npc))

    def save(self,base,name):
        palette=[]
        blocks=[]
        for pos,(block,params,data) in self.blocks.items():
            spec=dict(Name=block)
            if params:spec['Properties']=dict(params)
            if spec not in palette:palette.append(spec)
            entry=dict(pos=list(pos),state=palette.index(spec))
            if data is not None:entry['nbt']=data
            blocks.append(entry)
        root=dict(DataVersion=3955,size=self.size,palette=palette,blocks=blocks,entities=self.entities)
        f=base/'structure'/(name+'.nbt')
        f.parent.mkdir(exist_ok=True,parents=True)
        f.write_bytes(gzip.compress(b'\x0a\0\0'+payload(root),mtime=0))

def generation(write,base,name,biomes,spacing,salt,offset=-1):
    site='craftingepochs:'+name
    write('worldgen/structure/'+name,dict(type=key('jigsaw'),biomes=[key(b) for b in biomes],
        step='surface_structures',spawn_overrides={},terrain_adaptation='beard_thin',start_pool=site,
        size=1,start_height=dict(absolute=offset),project_start_to_heightmap='WORLD_SURFACE_WG',
        max_distance_from_center=40,use_expansion_hack=False),base)
    piece=dict(element_type=key('single_pool_element'),location=site,processors=key('empty'),projection='rigid')
    write('worldgen/template_pool/'+name,dict(name=site,fallback=key('empty'),elements=[dict(weight=1,element=piece)]),base)
    write('worldgen/structure_set/'+name,dict(structures=[dict(structure=site,weight=1)],
        placement=dict(type=key('random_spread'),spacing=spacing,separation=spacing//2,salt=salt)),base)

def hamlet():
    s=Site(21,10,15)
    # Stone sill below a walkable yard. Clear only the footprint of buildings and paths.
    s.fill(1,0,1,19,0,13,'cobblestone')
    s.fill(1,1,1,19,1,13,'grass_block')
    s.fill(1,2,1,19,6,13,'air')
    s.fill(4,1,9,16,1,10,'gravel')
    s.fill(9,1,10,11,1,13,'gravel')
    for x in (1,13):
        s.fill(x,1,2,x+6,1,8,'oak_planks')
        for z in (2,8):s.fill(x,2,z,x+6,4,z,'oak_planks')
        for u in (x,x+6):
            s.fill(u,2,2,u,4,8,'oak_planks')
            for z in (2,8):s.fill(u,2,z,u,5,z,'spruce_log')
            s.fill(u,3,4,u,3,6,'glass')
        s.fill(x+3,2,8,x+3,3,8,'air')
        for u in (x+1,x+5):s.put(u,3,8,'glass')
        for r in range(4):
            for u in (x-1+r,x+7-r):
                s.fill(u,5+r,1,u,5+r,9,'craftingepochs:roof_tiles' if x==13 else 'spruce_planks')
            for z in (2,8):s.fill(x+r,5+r,z,x+6-r,5+r,z,'oak_planks')
        s.fill(x+3,8,1,x+3,8,9,'spruce_log',axis='z')
        s.put(x+3,4,5,'lantern',hanging='true')
        s.fill(x+3,5,3,x+3,5,7,'oak_log',axis='z')
        for z,part in [(3,'head'),(4,'foot')]:s.put(x+1,2,z,'red_bed',part=part,facing='north')
    s.put(5,2,4,'composter')
    s.put(3,2,6,'oak_fence')
    s.put(3,3,6,'oak_pressure_plate')
    s.put(6,2,6,'hay_block')
    s.put(16,2,4,'smithing_table')
    s.put(17,2,6,'anvil')
    s.put(18,2,3,'furnace',facing='south')
    s.fill(18,3,3,18,8,3,'bricks')
    s.put(18,9,3,'campfire')
    s.put(15,2,6,'craftingepochs:mill',facing='south')
    s.put(18,2,7,'chest',dict(id=key('chest'),LootTable=key('chests/village/village_toolsmith')),facing='west')
    # Wheat, water and a communal cooking fire identify the settlement from a distance.
    for u in range(9,12):
        for z in range(2,6):
            s.put(u,1,z,'farmland',moisture='7')
            s.put(u,2,z,'wheat',age=str((u+z)%4+4))
    s.put(10,1,3,'water')
    s.put(10,2,3,'air')
    s.put(10,2,8,'campfire')
    for u in (8,12):s.fill(u,2,7,u,2,9,'spruce_log',axis='z')
    s.fill(2,2,11,3,2,12,'hay_block')
    s.put(16,2,12,'grindstone',face='floor')
    s.local(4,2,5,'farmer','谷场农夫',[('wheat',8,'craftingepochs:flour',5),('emerald',1,'craftingepochs:ration',3),
        ('carrot',12,'emerald',1),('emerald',3,'craftingepochs:honey_recipe',1)])
    s.local(16,2,5,'toolsmith','河谷铁匠',[('copper_ingot',3,'craftingepochs:fitting',2),
        ('craftingepochs:gear',2,'emerald',1),('emerald',3,'craftingepochs:mold',2)])
    return s

def build(root,write):
    base=root/'data/craftingepochs'
    hamlet().save(base,'river_hamlet')
    generation(write,base,'river_hamlet',['plains','sunflower_plains','meadow','taiga','savanna','forest'],23,950226,-1)
    pump().save(base,"old_pump")
    generation(write,base,"old_pump",["river","beach","stony_shore","ocean","lukewarm_ocean","warm_ocean","cold_ocean"],24,950227,-2)
def pump():
    s=Site(17,10,17)
    s.fill(0,0,0,16,1,16,'deepslate_tiles')
    s.fill(1,2,1,15,7,15,'air')
    for z in (0,16):s.fill(0,2,z,16,6,z,'deepslate_bricks')
    for x in (0,16):s.fill(x,2,0,x,6,16,'deepslate_bricks')
    for x in (0,4,8,12,16):
        for z in (0,16):
            s.fill(x,2,z,x,7,z,'polished_basalt')
            s.put(x,7,z,'chiseled_deepslate')
    for z in (4,8,12):
        for x in (0,16):
            s.fill(x,2,z,x,7,z,'polished_basalt')
            s.put(x,7,z,'chiseled_deepslate')
    for i in range(17):
        for k in (0,16):
            s.put(i,5,k,'waxed_oxidized_cut_copper')
            s.put(k,5,i,'waxed_oxidized_cut_copper')
    s.fill(7,2,16,9,5,16,'air')
    s.fill(7,1,1,9,1,16,'polished_deepslate')
    s.fill(1,1,7,15,1,9,'polished_deepslate')
    for x in (5,11):
        for z in (5,11):
            s.fill(x,2,z,x,5,z,'deepslate_tiles')
            s.put(x,6,z,'sea_lantern')
            s.put(x,7,z,'waxed_cut_copper')
            s.fill(x,2,z-2,x,3,z-1,'deepslate_bricks')
        s.fill(x,6,0,x,6,16,'waxed_oxidized_cut_copper')
    for x in (2,14):
        for z in (3,13):
            s.fill(x-1,1,z-1,x+1,1,z+1,'dark_prismarine')
            s.put(x,1,z,'sea_lantern')
    s.fill(0,7,0,16,7,16,'deepslate_tiles')
    s.fill(4,7,4,12,7,12,'cyan_stained_glass')
    for x in (5,11):s.fill(x,7,0,x,7,16,'waxed_oxidized_cut_copper')
    for z in (5,11):s.fill(0,7,z,16,7,z,'waxed_oxidized_cut_copper')
    s.fill(7,2,1,9,2,3,'waxed_cut_copper')
    s.put(8,3,2,'craftingepochs:pump_core')
    s.put(8,2,8,'craftingepochs:pump_cache')
    s.put(6,2,15,'craftingepochs:pump_entrance')
    s.put(2,2,8,'craftingepochs:pump_inlet')
    s.put(14,2,8,'craftingepochs:pump_outlet')
    return s
