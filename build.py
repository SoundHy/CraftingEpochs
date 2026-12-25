import os,sys,subprocess
from pathlib import Path
os.chdir(Path(__file__).resolve().parent)
Path('publish').mkdir(exist_ok=True)
for name in ('webbase','dev','datapack','test_mc'):
 subprocess.run([sys.executable,'-X','utf8','work/'+name+'.py'],check=True)
