"""The T0 workstations use cuboids and the game's existing block textures."""
import json


def build(root,write,sprite):
    data=root/'data/craftingepochs'
    assets=root/'assets/craftingepochs'
    names={
        'assembly_bench':('手工装配台','Assembly Bench'),
        'artisan_forge':('工匠锻造台','Artisan Forge'),
        'camp_kettle':('篝火铁锅','Campfire Kettle'),
        'clay_oven':('陶制烤炉','Clay Oven'),
        'honey_recipe':('食谱 · 蜂蜜烤饼','Recipe · Honey Flatbread'),
        'honey_flatbread':('蜂蜜烤饼','Honey Flatbread'),
    }
    for i,lang in enumerate(['zh_cn','en_us']):
        strings=json.loads((assets/'lang'/(lang+'.json')).read_text())
        for key,titles in names.items():
            strings[('item' if key.startswith('honey') else 'block')+'.craftingepochs.'+key]=titles[i]
        write('lang/'+lang,strings)
    tags=root/'data/minecraft/tags/block'
    mine=json.loads((tags/'mineable/pickaxe.json').read_text())
    def station(name,boxes):
        key='craftingepochs:'+name
        path='craftingepochs:block/'+name
        textures={t:'minecraft:block/'+t for t,*_ in boxes}
        textures['particle']=textures[boxes[0][0]]
        elements=[{'from':list(a),'to':list(b),'faces':{face:{'texture':'#'+t} for face in
                   ['east','south','north','west','up','down']}} for t,a,b in boxes]
        write('blockstates/'+name,{'variants':{'':{'model':path}}})
        write('models/block/'+name,{'parent':'minecraft:block/block','textures':textures,'elements':elements})
        write('models/item/'+name,{'parent':path})
        loot=(data/'loot_table/blocks/desk.json').read_text().replace('craftingepochs:desk',key)
        write('loot_table/blocks/'+name,json.loads(loot),data)
        if key not in mine['values']:
            mine['values'].append(key)
    station('assembly_bench',[
        ('spruce_planks',(0,10,0),(16,13,16)),('oak_planks',(1,2,1),(15,4,15)),
        ('stripped_oak_log',(1,13,2),(15,14,11)),('iron_block',(10,13,11),(14,16,15)),
        ('copper_block',(4,13,11),(7,15,14)),('dark_oak_planks',(1,13,12),(4,14,13)),
        *[('dark_oak_planks',(x,0,z),(x+3,10,z+3)) for x in (0,13) for z in (0,13)]])
    station('artisan_forge',[
        ('polished_deepslate',(1,0,1),(15,7,15)),('copper_block',(0,6,0),(16,8,16)),
        ('iron_block',(2,8,3),(14,9,13)),('anvil',(5,9,5),(11,13,11)),
        ('anvil',(1,13,4),(15,16,12)),('anvil',(0,14,6),(1,16,10))])
    station('camp_kettle',[
        ('anvil',(2,1,2),(14,10,14)),('polished_blackstone',(3,0,3),(13,1,13)),
        ('orange_terracotta',(3,10,3),(13,11,13)),
        ('anvil',(2,10,2),(14,12,3)),('anvil',(2,10,13),(14,12,14)),
        *[('anvil',(x,10,3),(x+1,12,13)) for x in (2,13)],
        *[('copper_block',(x,8,5),(x+2,10,11)) for x in (0,14)]])
    station('clay_oven',[
        ('bricks',(0,0,0),(16,10,16)),('terracotta',(1,10,1),(15,13,15)),
        ('terracotta',(3,13,3),(13,15,13)),('bricks',(6,15,6),(10,16,10)),
        *[('black_terracotta',(4,2,z),(12,8,z+0.2)) for z in (-0.2,16)],
        *[('magma',(5,2,z),(11,4,z+0.2)) for z in (-0.4,16.2)]])
    write('mineable/pickaxe',mine,tags)
    write('recipe/assembly_bench',{'type':'minecraft:crafting_shapeless',
          'ingredients':[{'item':'minecraft:crafting_table'},{'tag':'minecraft:logs'},{'tag':'minecraft:logs'}],
          'result':{'id':'craftingepochs:assembly_bench','count':1}},data)
    palette=dict(k='55362c',b='9c5025',o='d77e23',h='ffc34a',l='ffefad',g='45776b',p='e4bc79')
    art={
        'honey_flatbread':[
            '     kkkkkk','   kkhllllhkk','  khlhhhhhlohk',' khhhohbhhhhohk',
            ' klhohhhhhbhook',' khhhbhhlhhhobk',' khhhhhhhhooobk',' kbohhhooooobbk',
            '  kbbooooobbbk','   kkbbbbbbkk','     kkkkkk'],
        'honey_recipe':[
            '   kkkkkkkkkk','  kplllllllpk','  kplggggglpk','  kplllllllpk',
            '  kpllbblllpk','  kplbhhbllpk','  kplboohblpk','  kpllbbbllpk',
            '  kplllllllpk','  kplggglllpkk','  kppppppppppk','   kkkkkkkkkk']}
    for name,lines in art.items():
        pixels=[[None]*16 for _ in range(16)]
        for y,row in enumerate(lines,2):
            for x,c in enumerate(row):
                pixels[y][x]=palette.get(c)
        sprite('item/'+name,pixels)
        write('models/item/'+name,{'parent':'minecraft:item/generated','textures':{'layer0':'craftingepochs:item/'+name}})
