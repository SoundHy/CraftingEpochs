import os
from pathlib import Path
Path("checks").mkdir(exist_ok=True)
from playwright.sync_api import sync_playwright
p0=next(Path.cwd().glob('publish/*河谷*'))
with sync_playwright() as w:
 b=w.chromium.launch(executable_path=os.getenv('CHROMIUM_PATH'))
 for wind,W in enumerate([1200,390]):
  p=b.new_page(viewport={'width':W,'height':850})
  p.set_default_timeout(1600)
  p.on('pageerror',lambda e:print('Error!',e))
  p.add_init_script("window.setInterval=f=>{window.step=f}")
  p.goto(p0.as_uri())
  def c(id):
   try:p.locator('#'+id).click()
   except Exception:
    print('failed',id,p.locator('#goal').inner_text(),p.locator('#actions').inner_text());raise
  def tick(n):p.evaluate('n=>{for(let a=0;a<n;a++)step()}',n)
  p.screenshot(path=f'checks/i{W}.png')
  p.locator('.hero .btn').click()
  p.wait_for_selector('#game:visible')
  assert p.locator('#bench').is_disabled()
  c('wood');c('rock');c('bench');c('t1');c('rsmech')
  for i in range(4):tick(2);c('wood');c('rock')
  c('t0');c('hand0');c('t1');c('rswind' if wind else 'rswater')
  tick(10);c('rsclay');c('t0');c('buildwind' if wind else 'buildwater')
  tick(9)
  p.screenshot(path=f'checks/g{W}.png')
  c('t2')
  if wind:
   c('visit');c('scan')
   for i in range(2):
    c('bridge');c('wheel');c('cache')
    if not i:c('loot');c('attach')
    else:assert not p.locator('#loot').count()
    c('return')
  for i in range(8):tick(2);c('wood');c('rock')
  tick(26);c('t0');c('mode2');tick(42);c('mode0');c('t1')
  if not wind:c('rssteam');tick(12)
  c('rsplan');tick(14);c('rscore');tick(10)
  p.reload();p.wait_for_selector('#game:visible')
  c('t3');c('part0');c('part1');c('part2');c('module');c('fire');c('ok')
  print(p.locator('#era').inner_text(),W)
  p.screenshot(path=f'checks/end{W}.png')
  c('reset');c('ok');c('t0')
  assert p.locator('#bench').is_disabled()
  for x in [320,390,768,855,1360]:
   p.set_viewport_size({'width':x,'height':800})
   assert p.evaluate('document.documentElement.scrollWidth<=innerWidth'),x
  p.close()
 b.close()
