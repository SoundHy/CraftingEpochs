"""Validate a single development JAR, then package it with the player guide."""
from hashlib import sha256
import io
import json
from pathlib import Path
import re
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parent


def package():
    gradle = (ROOT / 'build.gradle').read_text(encoding='utf-8')
    version = re.search(r"^version = '([^']+)'", gradle, re.M)[1]
    jar = ROOT / 'build' / 'libs' / f'CraftingEpochs-1.21.1-{version}.jar'
    blob = jar.read_bytes()
    tag = 'data/craftingepochs/tags/item/dispatchable.json'
    with ZipFile(io.BytesIO(blob)) as mod:
        if mod.testzip() or len(mod.namelist()) != len(set(mod.namelist())):
            raise ValueError('Damaged JAR or duplicate entries')
        meta = mod.read('META-INF/neoforge.mods.toml').decode('utf-8')
        if f'version="{version}"' not in meta.split('[[dependencies.')[0]:
            raise ValueError('JAR metadata differs from build version')
        for name in mod.namelist():
            if any(word in name for word in ('/WorkshopTests', '/MapProbe', 'test_room.nbt')):
                raise ValueError(f'Test asset in JAR: {name}')
            if name.endswith('.json'):
                json.loads(mod.read(name))
        for name in ['dev/craftingepochs/Epochs.class', 'dev/craftingepochs/Terrace.class',
                     'dev/craftingepochs/CraftScreen.class',
                     'data/craftingepochs/recipe/assembly_bench.json',
                     'data/craftingepochs/structure/old_pump.nbt',
                     'data/craftingepochs/structure/river_hamlet.nbt',
                     'data/craftingepochs/dimension/steam_valley.json']:
            if not mod.getinfo(name).file_size:
                raise ValueError(f'Empty entry: {name}')
        whitelist = mod.read(tag)
    guide = (ROOT / 'README.md').read_text(encoding='utf-8')
    if jar.name not in guide:
        raise ValueError('Update the installation guide first')
    guide = guide.replace('src/main/resources/' + tag, 'dispatchable.json')
    manual = (ROOT / 'PLAYTEST.md').read_bytes()
    offline = (ROOT / 'PLAYTEST.html').read_bytes()
    if jar.name.encode() not in manual or jar.name.encode() not in offline:
        raise ValueError('Update the system guide before packaging')
    contents = {
        'PLAYTEST.html': offline,
        '版本更新日志.txt': (ROOT / '版本更新日志.txt').read_bytes(),
        '全部指令说明.txt': (ROOT / '全部指令说明.txt').read_bytes(),
        'PLAYTEST.md': manual,
        jar.name: blob,
        '先读我.txt': ('工艺纪元 T0 · ' + version + '\n\n'
                    '解压后，仅将 ' + jar.name + ' 放入新实例的 mods 文件夹。\n'
                    'Minecraft Java 1.21.1 · NeoForge 21.1.217 · Java 21。\n'
                    '移走同名旧版模组。联机时服务端和所有玩家必须使用同一版。\n'
                    '新建普通世界，开启结构生成。打旧泵站需要非和平难度。\n'
                    '右键工匠手册查看流程。完整命令和改动请看全部指令说明.txt、版本更新日志.txt。\n'
                    '工作台 1、铁锭 1、木板 2 无序合成研发台。基础工艺后在研发台用工作台 1 和原木 2 制手工装配台。\n'
                    '基础工艺后在装配台用 3 铁锭和 2 圆石制工匠锻造台。厨具与食谱看第 15 章。\n'
                    '浏览器打开 PLAYTEST.html，按系统打勾并查询配方。文本版见 PLAYTEST.md，README.md 按版本记录。\n').encode('utf-8-sig'),
        'README.md': guide.encode('utf-8'),
        'dispatchable.json': whitelist,
        'SHA256SUMS.txt': f'{sha256(blob).hexdigest()}  {jar.name}\n'.encode('ascii')
    }
    out = ROOT / 'build' / 'distributions' / f'CraftingEpochs-T0-{version}-Playtest.zip'
    out.parent.mkdir(parents=True, exist_ok=True)
    with ZipFile(out, 'w') as archive:
        for name, data in contents.items():
            archive.writestr(ZipInfo(name), data, compress_type=ZIP_DEFLATED)
    with ZipFile(out) as archive:
        if archive.testzip() or archive.read(jar.name) != blob:
            raise ValueError('Playtest archive verification failed')
    return out


if __name__ == '__main__':
    print(package())
