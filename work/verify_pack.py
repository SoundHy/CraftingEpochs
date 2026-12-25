from mecha import Mecha,CommandTree,CommandSpec
from mecha.api import get_parsers
from pathlib import Path
import json,re
m=Mecha(spec=CommandSpec(tree=CommandTree.load_from('commands.json',version='1.21',patch_only=True),parsers=get_parsers('1.21')))
files=list(Path('work/river').rglob('*.mcfunction'))
total=0
for p in files:
 s=p.read_text()
 for f in re.findall(r'function ce_river:(\w+)',s):assert (p.parent/(f+'.mcfunction')).exists(),f
 try:m.parse(s)
 except:print(p);raise
 for l in s.splitlines():
  if 'tellraw @s ' in l:json.loads(l.split('tellraw @s ')[1])
 total+=len(s.splitlines())
print('valid',len(files),total)
