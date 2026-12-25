import os
from pathlib import Path
Path("checks").mkdir(exist_ok=True)
from playwright.sync_api import sync_playwright
with sync_playwright() as w:
 b=w.chromium.launch(executable_path=os.getenv('CHROMIUM_PATH'))
 p=b.new_page()
 for f in sorted(Path.cwd().glob('publish/*1.0.html')):
  p.goto(f.as_uri())
  print(f.name, p.locator('table').count(),p.locator('section').count(),p.locator('tr').count())
  assert p.evaluate('''[...document.querySelectorAll("a[href^='#']")].every(a=>document.querySelector(a.hash))''')
  for x in [320,390,625,768,900,1340]:
   p.set_viewport_size(dict(width=x,height=800))
   assert p.evaluate('document.documentElement.scrollWidth<=innerWidth'),(x,f)
   if x==390 and '开发' in f.name:p.locator('figure').screenshot(path='checks/build.png')
 b.close()
