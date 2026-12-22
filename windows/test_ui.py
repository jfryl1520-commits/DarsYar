from playwright.sync_api import sync_playwright
from pathlib import Path
import sys
ui=sorted((Path(sys.argv[1]) if len(sys.argv)>1 else Path(__file__).parent/'build').glob("files-*/ui"),key=lambda p:p.stat().st_mtime)[-1]
print(ui)
with sync_playwright() as pw:
 b=pw.chromium.launch(channel='chrome',headless=True,args=['--disable-background-networking'])
 p=b.new_page(viewport={"width":1180,"height":800})
 p.set_default_timeout(4300)
 errors=[]
 p.on('pageerror',lambda e: errors.append(str(e)))
 p.on('console',lambda e:print(e.text[:140]) if e.type=='error' else None)
 p.add_init_script('Object.defineProperty(window.chrome,"webview",{value:{postMessage(o){window.zip=o},addEventListener(){}}})')
 p.goto((ui/'index.html').resolve().as_uri())
 def wait_for(expression):
  for i in range(90):
   if p.evaluate(expression):return
   p.wait_for_timeout(70)
  raise AssertionError(expression)
 def click(a):p.locator('[data-a="'+a+'"]').first.click()
 def field(n,v):p.locator('input[name="'+n+'"],textarea[name="'+n+'"]').fill(v)
 def shot(n):p.screenshot(path=str(ui.parent/('Win-'+n+'.png')))
 def save():
  p.locator('dialog form button:not([type])').click()
  p.locator('dialog').wait_for(state="hidden")
 try:
  field('first','سارا');field('last','کریمی');shot('welcome')
  p.locator('#signup button').click()
  p.locator('.hero').wait_for()
  shot('empty')
  click('add')
  field('name','فیزیک دوازدهم')
  field('total','120')
  assert p.locator('[name=subject] option').first.text_content().endswith('فیزیک')
  p.locator('#file').set_input_files(ui/'assets'/'owl.png')
  p.locator('#preview .photo').wait_for()
  save()
  p.locator('.book .photo').wait_for()
  p.reload()
  p.locator('.book .photo').wait_for()
  assert p.locator('.book .photo').evaluate('el=>el.naturalWidth')>0
  p.locator('button.cover').first.click()
  click('page')
  wait_for('book().page===1')
  click('entry')
  field('front','سرعت')
  field('back','مسافت تقسیم بر زمان')
  save()
  p.locator('.note').wait_for()
  click('go:review')
  click('flip')
  click('grade:2')
  wait_for('data.books[0].records[0].interval===2')
  click('go:settings')
  click('save')
  assert p.evaluate("JSON.parse(zip.manifest).library[0].records[0].reviewed===1 && zip.assets.length===1")
  p.evaluate("data.books=[]; readZip({...zip,assets:zip.assets.map(x=>x.split(',')[1])})")
  p.locator('.book .photo').wait_for()
  wait_for('document.querySelector(".book .photo").naturalWidth>0')
  click('go:home')
  for name in ['حسابان یازدهم','برنامه‌نویسی و پایگاه داده','زیست‌شناسی']:
   click('add');field('name',name);save()
  click('timer')
  wait_for('data.until>0')
  click('reset')
  wait_for('data.until===0')
  wait_for('document.querySelector("#toast").textContent===""'); shot('home')
  p.set_viewport_size({"width":750,"height":610})
  shot('small')
  assert p.evaluate('document.body.scrollWidth<=innerWidth')
  click('go:books')
  p.locator('#search').fill('فیزیک')
  assert p.locator('.book').count()==1
  p.locator('.book .cover').click()
  assert p.locator('.note h3').text_content()=='سرعت'
  click('edit')
  field('name','فیزیک')
  save()
  wait_for('book().name==="فیزیک"')
  click('kind:QUESTION')
  click('entry')
  field('front','نور چیست؟')
  save()
  assert p.locator('.note .hot').count()==1
  click('kind:CARD')
  click('entry')
  field('front','دو به علاوه دو')
  field('back','چهار')
  save()
  p.locator('.note').wait_for()
  click('go:stats')
  assert p.locator('.bars div').count()==7
  assert not errors,errors
  print('UI tests passed')
 except:
  shot('failed');print(errors);print(p.locator('body').inner_text()[:350]);raise
 finally:b.close()
