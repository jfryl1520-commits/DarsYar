'use strict';
const $=q=>document.querySelector(q), app=$('#app'),modal=$('#modal');
const esc=x=>String(x??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const fa=x=>String(x).replace(/\d/g,d=>'۰۱۲۳۴۵۶۷۸۹'[d]);
const num=x=>String(x).replace(/[۰-۹٠-٩]/g,d=>d.charCodeAt(0)%16);
const key=x=>num(x).toLowerCase().replace(/ك/g,'ک').replace(/ي/g,'ی').replace(/[\s\u200cـَِّ-]/g,'');
const id=()=>crypto.randomUUID(),day=()=>Math.floor((Date.now()-new Date().getTimezoneOffset()*60000)/86400000);
const today=()=>new Date().toLocaleDateString('fa-IR',{weekday:'long',month:'long',day:'numeric'});
const tabs=[['home','خانه'],['books','کتاب‌ها'],['review','مرور'],['stats','آمار'],['settings','تنظیمات']];
const topics=['ریاضی و هندسه','فیزیک','شیمی','زیست‌شناسی','برنامه‌نویسی و کامپیوتر','زبان انگلیسی','فارسی و ادبیات','تاریخ','جغرافیا','عربی','دینی','نقشه‌کشی فنی','شبکه و سیستم‌عامل','سایر درس‌ها'];
const colors=['#4a9fec','#29bbca','#0dbb95','#69b963','#488ccc','#fe8164','#f3a342','#df9155','#27b5aa','#ffbf49','#21ac7f','#60ade0','#318ebb'];
const tint=['#fffbdf','#e3f7ff','#eafff3','#ffe8df','#f3faff','#fff2d6'];
const kinds={NOTE:'نوت',QUESTION:'سؤال',CARD:'فلش‌کارت'}, statusText=['بی‌پاسخ','در حال یادگیری','یاد گرفتم'],levels=['آسان','متوسط','سخت'];
const art=(n,cls='ico')=>n?`<img alt="" class="${cls}" src="assets/${n}.${n.startsWith('nav_')?'svg':'png'}">`:'';
const btn=(a,t,cls='',img='')=>`<button type="button" class="${cls}" data-a="${esc(a)}">${art(img)}${esc(t)}</button>`;
const field=(label,n,v='',type='text',extra='')=>`<label>${label}<input type="${type}" name="${n}" value="${esc(v)}" ${extra}></label>`;
const select=(n,pairs,v)=>`<select name="${n}" aria-label="${n}">${pairs.map(([x,t])=>`<option value="${esc(x)}" ${String(x)===String(v)?'selected':''}>${esc(t)}</option>`).join('')}</select>`;
const opts=a=>a.map((t,i)=>[i,t]);
const bar=x=>`<progress max="100" value="${x}"></progress>`;
const empty=(title,body,img='stack')=>`<div class="empty">${art(img)}<h3>${esc(title)}</h3><p class="hint">${esc(body)}</p></div>`;
const section=(s,icon)=>`<h2 class="title">${art(icon)}${esc(s)}</h2>`;
function identify(name){
 const s=key(name).replace(/[\p{M}\u200e\u200f]/gu,'');
 return window.topicRules.find(([i,p])=>new RegExp(p).test(s))?.[0]??13;
}
const init={first:'',last:'',books:[],focus:25,goal:30,days:{},xp:0,until:0,left:0};
let db, data=structuredClone(init), view='home',current='',kind='NOTE',search='',order=0,filter=-1,level=-1,reviewBook='',cardIndex=0,toastId,working=false;
const book=()=>data.books.find(b=>b.key===current);
const all=()=>data.books.flatMap(b=>b.records.map(r=>({b,r})));
const ready=r=>r.back.trim()||r.kind==='NOTE'&&(r.audio||r.image);
const due=()=>all().filter(({r})=>ready(r)&&r.due<=Date.now()).sort((a,b)=>a.r.due-b.r.due);
const progress=b=>b.total?Math.floor(b.page/b.total*100):b.chapters.length?Math.floor(100*b.chapters.filter(x=>x[1]).length/b.chapters.length):0;
const done=()=>data.days[day()]||0;
function tell(t){
 if(modal.open){modal.querySelector('.error').textContent=t;return}
 $('#toast').textContent=t;clearTimeout(toastId);toastId=setTimeout(()=>$('#toast').textContent='',3500)
}
const request=r=>new Promise((resolve,reject)=>{r.onsuccess=()=>resolve(r.result);r.onerror=()=>reject(r.error)});
async function start(){
 const r=indexedDB.open('DarsYar',1);r.onupgradeneeded=()=>r.result.createObjectStore('library');
 db=await request(r);data=await request(db.transaction('library').objectStore('library').get('profile'))||data;
 render();tick();setInterval(tick,1000)
}
async function commit(fn,msg){
 if(working)return;
 working=true;
 const before=structuredClone(data);
 try{
  fn();
  const tx=db.transaction('library','readwrite');
  tx.objectStore('library').put(data,'profile');
  await new Promise((ok,fail)=>{tx.oncomplete=ok;tx.onabort=()=>fail(tx.error)});
 }catch(e){data=before;tell(e.message||'ذخیره انجام نشد. فضای سیستم را بررسی کن.');return}
 finally{working=false}
 modal.close();render();if(msg)tell(msg)
}
function nav(v,bookKey=''){
 view=v;current=bookKey;kind='NOTE';search='';level=filter=-1;reviewBook='';cardIndex=0;render();scrollTo(0,0)
}
function names(){return `<div class="cols">${field('نام','first',data.first,'text','required maxlength="64" autofocus')}${field('نام خانوادگی','last',data.last,'text','required maxlength="64"')}</div>`}
function profile(f){
 const first=f.get('first').trim(),last=f.get('last').trim();
 if(![first,last].every(x=>/\p{L}/u.test(x)&&/^[\p{L}\p{M} ‌’'.-]+$/u.test(x)))throw Error('نام و نام خانوادگی را با حروف وارد کن.');
 Object.assign(data,{first,last})
}
function render(){
 if(!data.first){
 app.innerHTML=`<div class="center"><div class="welcome"><form id="signup" class="stack"><h1>خوش اومدی!</h1><p>اسمت رو بنویس تا قفسهٔ خودت رو بسازی.</p>${names()}<button class="primary">${art('star')}شروع درس‌یار</button><small>پروفایل و کتاب‌ها روی همین کامپیوتر ذخیره می‌شوند.</small></form><div class="scene"><div class="brand title">${art('logo')}درس‌یار</div><h2>هر نوت، یه فلش‌کارت!</h2>${art('owl')}</div></div></div>`;
 $('#signup').onsubmit=e=>{e.preventDefault();const f=new FormData(e.target);commit(()=>profile(f),'به درس‌یار خوش اومدی!')};return
 }
 const label=tabs.find(([v])=>v===view);
 app.innerHTML=`<aside><div class="brand title">${art('logo')}درس‌یار</div>${tabs.map(([v,t])=>btn('go:'+v,t,'nav '+(view===v?'active':''),'nav_'+v)).join('')}${btn('go:settings',data.first+' '+data.last,'user','hand')}</aside>
 <main><div class="stack"><header class="row"><h1 class="title">${art('nav_'+view)}${current?'میز مطالعه':view==='home'?'خانهٔ من':label[1]}</h1><div class="actions"><span class="hint">${today()}</span><span class="badge">★ سطح ${fa(Math.floor(data.xp/100)+1)}</span>${!current&&['home','books'].includes(view)?btn('add','افزودن کتاب','primary','books'):''}</div></header>
 ${current?details():view==='home'?home():view==='books'?library():view==='review'?review():view==='stats'?stats():settings()}</div></main>`;
 updateTimer();
 if($('#results'))list();
}
function home(){
 const next=data.books.filter(b=>progress(b)<100).sort((a,b)=>SolarCalendar.rank(a)-SolarCalendar.rank(b)||b.pinned-a.pinned||progress(b)-progress(a))[0];
 const n=due().length;
 let tip=next?'«'+next.name+'» رو باز کن. '+(next.total?'از صفحهٔ '+fa(next.page+1)+' شروع کن.':'فقط یک صفحه بخون و یک نکته بنویس.'):n?fa(n)+' کارت آمادهٔ مروره. با یکی شروع کنیم؟':data.books.length?'مطالعهٔ همهٔ کتاب‌ها رو تموم کردی!':'اولین کتابت رو فقط با نوشتن اسمش به قفسه اضافه کن.';
 return `<div class="split"><div class="hero"><div class="stack"><h2>سلام، ${esc(data.first)}!</h2><p>${esc(tip)}</p>${next?btn('open:'+next.key,'ادامهٔ مطالعه','primary','nav_books'):n?btn('go:review','مرور امروز','primary','nav_review'):btn('add','یک کتاب تازه','primary','books')}</div>${art('owl','')}</div>
 <div class="panel timer stack">${section('زمان تمرکز','recent')}<strong dir="ltr" id="time"></strong><small>هدف امروز · ${fa(done())} از ${fa(data.goal)} دقیقه</small>${bar(100*done()/data.goal)}<div class="actions">${btn('timer',data.until?'مکث':data.left?'ادامه':'شروع','primary')}${btn('reset','بازنشانی','flat')}</div></div></div>
 ${metrics()}${library()}`
}
function metrics(){
 const items=all();
 return `<div class="stats">${[['books','کتاب',data.books.length,'books','#e8f4ff'],['note','نوت',items.filter(x=>x.r.kind==='NOTE').length,'stats','#fff5d8'],['target','مرور امروز',due().length,'review','#ddf8ef'],['flame','دقیقه تمرکز',done(),'stats','#ffece2']].map(([img,label,n,route,bg])=>`<button class="stat" data-a="go:${route}"><span class="tile" style="--bg:${bg}">${art(img)}</span><span><b>${fa(n)}</b><small>${label}</small></span></button>`).join('')}</div>`
}
function library(){return `<section class="panel stack"><div class="row">${section('قفسهٔ کتاب‌ها','shelf')}${data.books.length?`<div class="tools"><input type="search" placeholder="جست‌وجوی کتاب…" id="search" value="${esc(search)}">${select('order',opts(['جدیدترین','نام کتاب','پیشرفت']),order)}</div>`:''}</div><div id="results"></div></section>`}
function cover(b,interactive=true){
 const topic=b.subject<0?identify(b.name):b.subject;
 const color=colors[b.color<0?(topic===13?Array.from(b.name).reduce((s,c)=>(s*31+c.codePointAt(0))%13,0):topic):b.color];
 const tag=interactive?'button':'div';
 return `<${tag} class="cover" style="--c:${color}" ${interactive?'data-a="open:'+esc(b.key)+'"':''} aria-label="${esc(b.name)}">${b.cover?`<img class="photo" src="${esc(b.cover)}" alt="">`:art(topic===13?'logo':'lesson'+topic)+`<b>${esc(b.name||'نام کتاب')}</b>`}</${tag}>`
}
function list(){
 if(current){notes();return}
 const books=data.books.filter(b=>key(b.name).includes(key(search))).sort((a,b)=>b.pinned-a.pinned||(order===1?a.name.localeCompare(b.name,'fa'):order===2?progress(b)-progress(a):0));
 $('#results').innerHTML=books.length?`<div class="shelf">${books.map(b=>`<div class="book"><div class="row"><b>${fa(progress(b))}٪</b>${btn('pin:'+b.key,b.pinned?'★ سنجاق شد':'☆ سنجاق','flat')}</div>${cover(b)}${btn('open:'+b.key,b.name,'flat')}${bar(progress(b))}${exam(b)}</div>`).join('')}</div>`:data.books.length?empty('کتابی پیدا نشد','نام کوتاه‌تری جست‌وجو کن.','ask'):empty('قفسه‌ات آماده است','کتاب تازه بساز یا از تنظیمات، پشتیبان اندروید را وارد کن.')+`<div class="actions" style="justify-content:center">${btn('add','افزودن اولین کتاب','primary','books')}${btn('load','ورود کتابخانه')}</div>`
}
function exam(b){
 if(b.exam==null)return '';
 return `<div class="exam-badge"><b>${SolarCalendar.stamp(b.exam,b.examMinute)}</b><small data-countdown="${esc(b.key)}">${SolarCalendar.countdown(b)}</small></div>`
}
function details(){
 const b=book();
 return `<div class="row">${btn('go:books','→ بازگشت به قفسه','flat')}<div class="actions">${btn('edit','ویرایش کتاب','','pencil')}${btn('remove','حذف کتاب','danger')}</div></div>
 <div class="panel actions" style="gap:32px">${cover(b,false)}<div class="stack flex"><div class="row"><h2>${esc(b.name)}</h2>${exam(b)}</div><p>${topics[b.subject<0?identify(b.name):b.subject]} · ${b.total?'صفحهٔ '+fa(b.page)+' از '+fa(b.total)+' · ':''}${fa(progress(b))}٪ مطالعه</p>${bar(progress(b))}<div class="actions">${b.page<b.total?btn('page','صفحهٔ '+fa(b.page+1)+' رو خوندم','primary','done'):btn('edit',b.total?'ویرایش پیشرفت':'ثبت تعداد صفحات')}${btn('print','چاپ و PDF نوت‌ها')}</div></div></div>
 ${b.chapters.length?`<div class="panel stack">${section('فصل‌ها','books')}<div class="actions">${b.chapters.map(([t,checked],i)=>`<label class="actions"><input type="checkbox" data-chapter="${i}" ${checked?'checked':''}>${esc(t)}</label>`).join('')}</div></div>`:''}
 <div class="panel stack"><div class="row"><div class="actions">${Object.entries(kinds).map(([v,t])=>btn('kind:'+v,t+' · '+fa(b.records.filter(x=>x.kind===v).length),v===kind?'primary':'')).join('')}</div>${btn('entry','افزودن '+kinds[kind],'primary','pencil')}</div>
 <div class="tools"><input id="search" type="search" value="${esc(search)}" placeholder="جست‌وجوی متن، فصل و برچسب">${kind==='QUESTION'?select('filter',[[-1,'همهٔ وضعیت‌ها'],...opts(statusText)],filter)+select('level',[[-1,'همهٔ سطح‌ها'],...opts(levels)],level):''}</div><div class="stack" id="results"></div></div>`
}
function locationText(r){return [r.page?'صفحهٔ '+fa(r.page):'',r.chapter,r.tag?'#'+r.tag:''].filter(Boolean).map(esc).join(' · ')}
function media(r){return (r.image?`<img class="media" alt="عکس نوت" data-a="zoom" src="${esc(r.image)}">`:'')+(r.audio?`<audio controls src="${esc(r.audio)}"></audio>`:'')}
function notes(){
 const recs=book().records.filter(r=>r.kind===kind&&key([r.front,r.back,r.page,r.chapter,r.tag].join(' ')).includes(key(search))&&(kind!=='QUESTION'||(filter<0||r.status===filter)&&(level<0||r.difficulty===level))).sort((a,b)=>b.pinned-a.pinned);
 $('#results').innerHTML=recs.map(r=>`<div class="panel note stack" style="--tint:${tint[r.color]}"><div class="row"><h3>${esc(r.front)}</h3>${kind==='QUESTION'?`<span class="badge ${r.status?'':'hot'}">${statusText[r.status]} · ${levels[r.difficulty]}</span>`:''}</div><small>${locationText(r)}</small><p class="content">${esc(r.back)}</p>${media(r)}<div class="actions">${btn('entry:'+r.id,'ویرایش')}${btn('stick:'+r.id,r.pinned?'برداشتن سنجاق':'سنجاق')}${btn('copy:'+r.id,'کپی متن')}${btn('delete:'+r.id,'حذف','danger')}</div></div>`).join('')||empty('موردی پیدا نشد','از دکمهٔ افزودن استفاده کن یا فیلترها را تغییر بده.','note')
}
function dialog(title,content,onSave,submit='ذخیره'){
 modal.innerHTML=`<form class="stack"><div class="row"><h2>${esc(title)}</h2>${btn('close','بستن','flat')}</div>${content}<p class="error" role="alert"></p>${onSave?`<button class="primary">${esc(submit)}</button>`:''}</form>`;
 modal.querySelector('form').onsubmit=e=>{e.preventDefault();if(!working&&onSave)try{onSave(new FormData(e.target))}catch(err){tell(err.message)}};
 modal.showModal();
}
function value(f,k){return String(f.get(k)||'').trim()}
function editBook(b){
 const o=b||{name:'',key:id(),subject:-1,color:-1,cover:'',records:[],total:0,page:0,highest:0,pinned:false,finished:false,web:'',chapters:[]};
 let image=o.cover;
 const schedule={exam:o.exam??null,examMinute:o.examMinute??null};
 dialog(b?'ویرایش کتاب':'افزودن کتاب',`<div class="actions"><div class="stack flex">${field('نام کتاب','name',o.name,'text','required autofocus maxlength="180"')}<label>موضوع${select('subject',[[-1,'خودکار'],...opts(topics)],o.subject)}</label><label>رنگ جلد${select('color',[[-1,'خودکار'],...opts(['آبی','فیروزه‌ای','سبز','بهاری','آسمانی','مرجانی','نارنجی','هلویی','دریایی','زرد','یشمی','آبی روشن','لاجوردی'])],o.color)}</label></div><div id="preview"></div></div>
 <label>عکس جلد<input id="file" type="file" accept="image/*"></label><button type="button" id="clear" class="flat">حذف عکس جلد</button>
 <div class="cols">${field('کل صفحات','total',o.total||'','text','inputmode="numeric"')}${field('صفحهٔ فعلی','page',o.page||'','text','inputmode="numeric"')}</div>
 <button class="exam-button" type="button" id="examButton"></button>
 <label>فصل‌ها، هر فصل در یک خط<textarea name="chapters">${esc(o.chapters.map(x=>x[0]).join('\n'))}</textarea></label>`,f=>{
 const name=value(f,'name'),total=+num(value(f,'total')),page=+num(value(f,'page'));
 if(!name||![total,page].every(n=>Number.isInteger(n)&&n>=0&&n<=1000000)||page>total)throw Error('نام و تعداد صفحه‌ها را بررسی کن.');
 const chapters=value(f,'chapters').split('\n').map(s=>s.trim()).filter(Boolean).map(t=>[t,o.chapters.find(x=>x[0]===t)?.[1]||false]);
 const obj={...o,name,total,page,cover:image,chapters,subject:+f.get('subject'),color:+f.get('color'),...schedule};
 commit(()=>{if(!b){data.books.unshift(obj);data.xp+=10;search=''}else Object.assign(b,obj);award(b||obj)},'کتاب ذخیره شد')
 },'ذخیرهٔ کتاب');
 SolarCalendar.bind($('#examButton'),schedule);
 const preview=()=>{const f=new FormData(modal.querySelector('form'));const name=value(f,'name');$('#preview').innerHTML=cover({name,subject:+f.get('subject'),color:+f.get('color'),cover:image},false);modal.querySelector('[name=subject] option').textContent='خودکار · '+topics[identify(name)];$('#clear').hidden=!image;$('#clear').style.display=image?'':'none'};
 modal.querySelector('form').oninput=preview;
 fileField(x=>{image=x;preview()});preview()
}
function award(b){
 data.xp+=Math.max(0,b.page-b.highest);
 b.highest=Math.max(b.highest,b.page);
 if(!b.finished&&progress(b)===100){data.xp+=25;b.finished=true}
}
function fileField(change){
 const f=$('#file'),submit=modal.querySelector('button:not([type])');
 $('#clear').onclick=()=>{f.value='';change('')};
 f.onchange=async()=>{
  if(!f.files.length)return;
  submit.disabled=f.disabled=$('#clear').disabled=true;
  try{
   const image=await createImageBitmap(f.files[0]);
   const scale=Math.min(1,1800/Math.max(image.width,image.height));
   const c=document.createElement('canvas');
   c.width=Math.max(1,Math.round(image.width*scale));c.height=Math.max(1,Math.round(image.height*scale));
   const ctx=c.getContext('2d');ctx.fillStyle='#fff';ctx.fillRect(0,0,c.width,c.height);ctx.drawImage(image,0,0,c.width,c.height);image.close();
   if(f.isConnected){change(c.toDataURL('image/jpeg',.9));tell('')}
  }catch{tell('فایل تصویر خوانده نشد. یک عکس دیگر انتخاب کن.')}
  finally{submit.disabled=f.disabled=$('#clear').disabled=false}
 }
}
function editEntry(r){
 const x=r||{id:id(),kind,front:'',back:'',tag:'',chapter:'',page:'',audio:'',image:'',pinned:false,difficulty:1,status:0,color:0,due:0,interval:0,reviewed:0,answered:false};
 let image=x.image,audio=x.audio;
 dialog((r?'ویرایش ':'افزودن ')+kinds[kind],`${field(kind==='NOTE'?'عنوان':kind==='CARD'?'روی کارت':'سؤال','front',x.front,'text','required autofocus')}
 <label>${kind==='NOTE'?'متن نوت':kind==='QUESTION'?'پاسخ (اختیاری)':'پشت کارت'}<textarea name="back">${esc(x.back)}</textarea></label>
 ${kind==='QUESTION'?`<div class="cols"><label>سختی${select('difficulty',opts(levels),x.difficulty)}</label><label>وضعیت پاسخ${select('status',opts(statusText),x.status)}</label></div>`:''}
 <div class="cols">${field('صفحه','page',x.page)}${field('فصل','chapter',x.chapter)}${field('برچسب','tag',x.tag)}<label>رنگ${select('color',opts(['لیمویی','آبی','نعنایی','هلویی','آسمانی','طلایی']),x.color)}</label></div>
 <label>عکس<input id="file" type="file" accept="image/*"></label><div id="entrypic"></div><button id="clear" class="flat" type="button">حذف عکس</button>
 <label>فایل صوتی<input id="sound" type="file" accept="audio/*"></label><div id="player"></div><button id="clearSound" type="button" class="flat">حذف صدا</button>`,f=>{
 const front=value(f,'front'),back=value(f,'back');
 if(!front||kind==='CARD'&&!back||kind==='NOTE'&&!back&&!image&&!audio)throw Error('عنوان و محتوای لازم را کامل کن.');
 const status=kind==='QUESTION'?(back?Math.max(1,+f.get('status')):0):x.status;
 const obj={...x,front,back,image,audio,status,answered:x.answered||!!back,page:value(f,'page'),chapter:value(f,'chapter'),tag:value(f,'tag'),color:+f.get('color'),difficulty:+(f.get('difficulty')??1)};
 if(front!==x.front||back!==x.back)Object.assign(obj,{due:0,interval:0});
 commit(()=>{if(r)Object.assign(r,obj);else{book().records.unshift(obj);data.xp+=5}search='';filter=level=-1},'ذخیره شد')
 });
 const redraw=()=>{$('#entrypic').innerHTML=image?`<img class="media" alt="" src="${esc(image)}">`:'';$('#clear').style.display=image?'':'none';$('#player').innerHTML=audio?`<audio controls src="${esc(audio)}"></audio>`:'';$('#clearSound').style.display=audio?'':'none'};
 fileField(v=>{image=v;redraw()});redraw();
 $('#clearSound').onclick=()=>{audio='';$('#sound').value='';redraw()};
 $('#sound').onchange=e=>{
  const f=e.target.files[0];if(!f)return;if(!f.type.startsWith('audio/')||f.size>16*1024*1024){tell('یک فایل صوتی تا ۱۶ مگابایت انتخاب کن.');return}
  const submit=modal.querySelector('button:not([type])'),reader=new FileReader();submit.disabled=true;
  reader.onload=()=>{if(submit.isConnected){audio=reader.result;redraw()}};reader.onloadend=()=>submit.disabled=false;reader.onerror=()=>tell('صدا خوانده نشد.');reader.readAsDataURL(f)
 }
}
let activeReview=null;
function review(){
 const queue=due().filter(x=>!reviewBook||x.b.key===reviewBook);
 const pair=activeReview=queue[cardIndex%Math.max(queue.length,1)];
 return `<section class="panel stack"><div class="row">${section('مرور هوشمند','nav_review')}<span class="badge">${fa(queue.length)} کارت آماده</span></div>
 ${select('reviewBook',[['','همهٔ کتاب‌ها'],...data.books.map(b=>[b.key,b.name])],reviewBook)}
 ${pair?`<p>${esc(pair.b.name)} · ${locationText(pair.r)}</p>
 <div class="flip" data-a="flip" tabindex="0" role="button"><div class="flipface front"><small>روی کارت</small><b>${esc(pair.r.front)}</b><small>برای دیدن جواب کلیک کن</small></div>
 <div class="flipface back"><small>پاسخ</small><p class="content">${esc(pair.r.back)}</p>${media(pair.r)}</div></div>
 <div id="grades" class="actions" style="justify-content:center;display:none">${btn('grade:0','دوباره · ۱۰ دقیقه','danger')}${btn('grade:1','سخت بود · فردا')}${btn('grade:2','بلدم · '+fa(Math.min(90,pair.r.interval*2+2))+' روز','primary')}</div>`:empty('فعلاً کارتی برای مرور نداری','نوت یا سؤال پاسخ‌دار بساز تا کارت مرورش اینجا بیاد.','target')}
 ${data.books.length?btn('go:books','رفتن به کتاب‌ها','','books'):btn('add','افزودن کتاب','primary')}</section>`
}
function stats(){
 const days=Array.from({length:7},(_,i)=>day()-6+i),max=Math.max(1,...days.map(d=>data.days[d]||0));
 return metrics()+`<section class="panel stack">${section('دقیقه‌های تمرکز در هفت روز اخیر','growth')}<div class="bars">${days.map(d=>`<div>${fa(data.days[d]||0)}<i style="height:${8+125*(data.days[d]||0)/max}px"></i>${new Date(d*86400000).toLocaleDateString('fa-IR',{weekday:'short',timeZone:'UTC'})}</div>`).join('')}</div></section>
 <div class="panel stack">${section('پیشرفت من','star')}<p>${fa(data.xp)} امتیاز · ${fa(all().reduce((s,x)=>s+x.r.reviewed,0))} مرور · ${fa(data.books.filter(b=>progress(b)===100).length)} کتاب تمام‌شده</p>${data.books.map(b=>`<div><div class="row">${btn('open:'+b.key,b.name,'flat')}<b>${fa(progress(b))}٪</b></div>${bar(progress(b))}</div>`).join('')}</div>`
}
function settings(){return `<div class="panel stack">${section('پروفایل من','hand')}<div class="row"><b>${esc(data.first+' '+data.last)}</b>${btn('profile','ویرایش نام','','pencil')}</div></div>
 <div class="panel stack">${section('برنامهٔ امروز','target')}<div class="row"><p>هدف ${fa(data.goal)} دقیقه · هر نوبت ${fa(data.focus)} دقیقه</p>${btn('goals','تنظیم زمان')}</div></div>
 <div class="panel stack">${section('انتقال بین ویندوز و اندروید','books')}<p>کتاب‌ها، فصل‌ها، نوت‌ها، تصاویر، صداها و فلش‌کارت‌ها را با فایل ZIP منتقل کن.</p>
 <div class="actions">${btn('save','ذخیرهٔ پشتیبان','primary')}${btn('load','ورود کتابخانه')}</div>
 <small>فقط کتاب‌های تازه اضافه می‌شوند. پروفایل، امتیازها و تایمر روی همین دستگاه می‌مانند. فایل پشتیبان رمزگذاری نمی‌شود.</small></div><p class="hint">درس‌یار برای ویندوز · ۱٫۱</p>`}
function updateTimer(){
 const t=$('#time');if(!t)return;
 const s=Math.max(0,Math.ceil((data.until?data.until-Date.now():data.left||data.focus*60000)/1000));
 t.textContent=fa([Math.floor(s/60),s%60].map(n=>String(n).padStart(2,'0')).join(':'))
}
let shownMinute=-1;
function tick(){
 if(working||modal.open)return;
 if(shownMinute!==Math.floor(Date.now()/60000)){
  shownMinute=Math.floor(Date.now()/60000);
  document.querySelectorAll('[data-countdown]').forEach(node=>{
   const b=data.books.find(x=>x.key===node.dataset.countdown);
   if(b)node.textContent=SolarCalendar.countdown(b)
  })
 }
 if(data.until&&data.until<=Date.now()){commit(()=>{data.days[day()]=done()+data.focus;data.xp+=data.focus+10;data.left=data.until=0},'آفرین! نوبت تمرکزت کامل شد.');return}
 updateTimer()
}

const send=message=>window.chrome.webview.postMessage(message);
function saveZip(){
 const assets=[];
 function file(value){if(!value)return '';assets.push(value);return 'asset-'+(assets.length-1)}
 const library=data.books.slice().reverse().map(b=>({...b,exam:b.exam??undefined,cover:file(b.cover),chapters:JSON.stringify(b.chapters),records:b.records.slice().reverse().map(r=>({...r,image:file(r.image),audio:file(r.audio)}))}));
 const manifest=JSON.stringify({darsyar:1,library});
 const total=new TextEncoder().encode(manifest).length+assets.reduce((s,x)=>s+x.length*.75,0);
 if(total>96*1024*1024||assets.length>20000)throw Error('حجم داده‌ها برای پشتیبان مستقیم بیشتر از حد مجاز است.');
 send({cmd:'save',manifest,assets})
}
function readZip(msg){
 const o=JSON.parse(msg.manifest),books=[],seen=new Set(data.books.map(b=>b.key));
 const check=ok=>{if(!ok)throw Error('فایل پشتیبان معتبر نیست.')};
 check(o.darsyar===1&&Array.isArray(o.library));
 function mediaUrl(k,audio=false){
  if(!k)return '';
  check(/^asset-\d+$/.test(k));const s=msg.assets[+k.slice(6)];check(typeof s==='string'&&s.length>0);
  const type=audio?s.startsWith('GkXf')?'audio/webm':s.startsWith('SUQz')||s.startsWith('//')?'audio/mpeg':s.startsWith('UklG')?'audio/wav':'audio/mp4':s.startsWith('iVBOR')?'image/png':s.startsWith('UklG')?'image/webp':'image/jpeg';
  return 'data:'+type+';base64,'+s
 }
 function integer(n,lo,hi){check(Number.isInteger(n)&&n>=lo&&n<=hi);return n}
 const str=x=>{check(typeof x==='string');return x};
 for(const b of o.library){
  check(str(b.name).trim()&&/^[a-zA-Z0-9_-]{1,128}$/.test(str(b.key))&&Array.isArray(b.records));
  if(seen.has(b.key))continue;
  const chapters=JSON.parse(b.chapters);check(Array.isArray(chapters)&&chapters.every(a=>Array.isArray(a)&&typeof a[0]==='string'&&typeof a[1]==='boolean'));
  const records=b.records.map(r=>{
   check(Object.hasOwn(kinds,r.kind)&&str(r.front).trim());
   return {id:id(),kind:r.kind,front:r.front,back:str(r.back),page:str(r.page),chapter:str(r.chapter),tag:str(r.tag),color:integer(r.color,0,5),image:mediaUrl(r.image),audio:mediaUrl(r.audio,true),pinned:!!r.pinned,status:integer(r.status,0,2),difficulty:integer(r.difficulty,0,2),answered:!!r.answered,due:integer(r.due,0,Number.MAX_SAFE_INTEGER),interval:integer(r.interval,0,90),reviewed:integer(r.reviewed,0,2147483647)}
  }).reverse();
  books.unshift({key:b.key,name:b.name,subject:integer(b.subject,-1,13),color:integer(b.color,-1,12),cover:mediaUrl(b.cover),total:integer(b.total,0,2147483647),page:integer(b.page,0,b.total),highest:integer(b.highest,b.page,2147483647),pinned:!!b.pinned,web:str(b.web),exam:b.exam==null?null:integer(b.exam,-719162,2932896),examMinute:b.exam==null||b.examMinute==null?null:integer(b.examMinute,0,1439),finished:!!b.finished,chapters,records});
  seen.add(b.key)
 }
 if(!books.length){tell('کتاب تازه‌ای در فایل نبود.');return}
 commit(()=>{data.books.unshift(...books);view='books';current='';search=''},fa(books.length)+' کتاب اضافه شد.')
}
window.chrome?.webview?.addEventListener('message',e=>{
 try{if(e.data.cmd==='import')readZip(e.data);else tell(e.data.cmd==='saved'?'پشتیبان ذخیره شد.':'خواندن یا ذخیرهٔ فایل انجام نشد.')}
 catch(err){tell('فایل پشتیبان خوانده نشد.')}
});
function printNotes(){
 const b=book(),items=b.records.filter(r=>r.kind==='NOTE');if(!items.length){tell('هنوز نوتی برای چاپ نداری.');return}
 $('#paper').innerHTML=`<h1>${esc(b.name)}</h1>`+items.map(r=>`<div class="note panel"><h2>${esc(r.front)}</h2><small>${locationText(r)}</small><p class="content">${esc(r.back)}</p>${media({...r,audio:''})}</div>`).join('');
 Promise.allSettled([...$('#paper').querySelectorAll('img')].map(i=>i.decode())).then(()=>send({cmd:'print'}))
}
document.addEventListener('input',e=>{if(e.target.id==='search'){search=e.target.value;list()}});
document.addEventListener('change',e=>{
 const t=e.target;
 if(t.dataset.chapter!==undefined){const b=book();commit(()=>{b.chapters[+t.dataset.chapter][1]=t.checked;award(b)},t.checked?'یک فصل جلو رفتی!':'ثبت شد')}
 if(t.name==='order'){order=+t.value;list()}
 if(t.name==='filter'){filter=+t.value;list()}
 if(t.name==='level'){level=+t.value;list()}
 if(t.name==='reviewBook'){reviewBook=t.value;cardIndex=0;render()}
});
document.addEventListener('keydown',e=>{
 if(e.target.matches('.flip')&&['Enter',' '].includes(e.key)){e.preventDefault();e.target.click()}
 if(modal.open)return;
 if(e.ctrlKey&&e.key.toLowerCase()==='f'&&$('#search')){e.preventDefault();$('#search').focus()}
 if(e.ctrlKey&&e.key.toLowerCase()==='b'&&data.first){e.preventDefault();editBook()}
});
document.addEventListener('click',async e=>{
 const t=e.target.closest('[data-a]');if(!t||working||e.target.closest('audio'))return;
 const [a,v]=t.dataset.a.split(':'),b=book(),r=b?.records.find(x=>x.id===v);
 try{switch(a){
 case 'go':nav(v);break;
 case 'open':nav('books',v);break;
 case 'close':modal.close();break;
 case 'add':editBook();break;
 case 'edit':editBook(b);break;
 case 'entry':editEntry(r);break;
 case 'remove':dialog('حذف کتاب',`<p>کتاب «${esc(b.name)}» و همهٔ نوت‌ها و کارت‌های آن حذف شوند؟</p>`,()=>commit(()=>{data.books=data.books.filter(o=>o!==b);current='';search=''},'کتاب حذف شد'),'حذف کتاب و مطالب');break;
 case 'delete':dialog('حذف مطلب','<p>این مطلب و کارت مرور آن حذف شود؟</p>',()=>commit(()=>{b.records=b.records.filter(x=>x!==r)},'حذف شد'),'حذف');break;
 case 'kind':kind=v;search='';level=filter=-1;render();break;
 case 'pin':commit(()=>{const o=data.books.find(x=>x.key===v);o.pinned=!o.pinned});break;
 case 'stick':commit(()=>{r.pinned=!r.pinned});break;
 case 'page':commit(()=>{b.page++;award(b)},b.page+1===b.total?'تبریک! کتاب رو تموم کردی.':'آفرین! یک صفحه جلو رفتی.');break;
 case 'copy':await navigator.clipboard.writeText(r.front+'\n'+r.back);tell('متن کپی شد.');break;
 case 'zoom':dialog('تصویر',`<img style="max-width:100%" src="${esc(t.src)}">`);break;
 case 'flip':$('#grades').style.display=t.classList.toggle('turned')?'flex':'none';break;
 case 'grade':if(activeReview)commit(()=>{const x=activeReview.r;x.interval=+v===0?0:+v===1?1:Math.min(90,x.interval*2+2);x.due=Date.now()+(x.interval*86400000||600000);x.reviewed++;x.status=+v===2?2:1;data.xp+=3},'مرور ثبت شد.');break;
 case 'reset':commit(()=>{data.left=data.until=0});break;
 case 'timer':commit(()=>{if(data.until){data.left=Math.max(1,data.until-Date.now());data.until=0}else{data.until=Date.now()+(data.left||data.focus*60000);data.left=0}});break;
 case 'profile':dialog('ویرایش نام',names(),f=>commit(()=>profile(f),'پروفایل ذخیره شد.'));break;
 case 'goals':if(data.until||data.left){tell('اول بازهٔ تمرکز را تمام یا بازنشانی کن.');break}
 dialog('زمان‌های مطالعه',field('هدف روزانه به دقیقه','goal',data.goal,'number','min="1" max="1440" required')+field('هر نوبت تمرکز به دقیقه','focus',data.focus,'number','min="1" max="180" required'),f=>commit(()=>{data.goal=+f.get('goal');data.focus=+f.get('focus')},'ذخیره شد.'));break;
 case 'print':printNotes();break;
 case 'load':send({cmd:'load'});break;
 case 'save':saveZip();break;
 }}catch(err){tell(err.message||'انجام نشد. دوباره امتحان کن.')}
});
start().catch(()=>{app.innerHTML='<div class="center">کتابخانه باز نشد. فضای سیستم و دسترسی به پوشهٔ برنامه را بررسی کن.</div>'});
