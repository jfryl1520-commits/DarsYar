'use strict';
// A whole day and a local minute travel independently. No timezone conversion on import.
const SolarCalendar = (() => {
 const months='فروردین اردیبهشت خرداد تیر مرداد شهریور مهر آبان آذر دی بهمن اسفند'.split(' ');
 const names='شنبه یکشنبه دوشنبه سه‌شنبه چهارشنبه پنجشنبه جمعه'.split(' ');
 const format=new Intl.DateTimeFormat('en-US-u-ca-persian-nu-latn',{timeZone:'UTC',year:'numeric',month:'numeric',day:'numeric'});
 function parts(epoch){
   const parts=Object.fromEntries(format.formatToParts(new Date(epoch*86400000)).map(p=>[p.type,+p.value]));
   return [parts.year,parts.month,parts.day];
 }
 const week=epoch=>((epoch+5)%7+7)%7;
 const start=epoch=>epoch-parts(epoch)[2]+1;
 const last=epoch=>start(epoch+32)-1;
 function label(epoch){
   const [y,m,d]=parts(epoch);
   return fa(d)+' '+months[m-1]+' '+fa(y);
 }
 const digits=n=>fa(String(n).padStart(2,'0'));
 const time=t=>digits(Math.floor(t/60))+':'+digits(t%60);
 const stamp=(date,t)=>label(date)+(t==null?'':' · <bdi dir="ltr">'+time(t)+'</bdi>');
 const now=()=>{const d=new Date();return d.getHours()*60+d.getMinutes()};
 const rank=b=>b.exam==null||b.exam<day()||b.exam===day()&&b.examMinute!=null&&b.examMinute<now()?Infinity:b.exam*1440+(b.examMinute??1440);
 function countdown(b){
   const n=b.exam-day();
   if(n<0)return 'امتحان گذشته';
   if(n>0)return fa(n)+' روز تا امتحان';
   if(b.examMinute==null)return 'امروز امتحان داری';
   const diff=b.examMinute-now();
   if(diff<0)return 'زمان شروع گذشت';
   if(diff===0)return 'الان وقت امتحانه!';
   const words=[];
   if(diff>=60)words.push(fa(Math.floor(diff/60))+' ساعت');
   if(diff%60)words.push(fa(diff%60)+' دقیقه');
   return words.join(' و ')+' تا امتحان';
 }
 function bind(button,model){
   function draw(){
     button.innerHTML=art('nav_review')+`<span>تاریخ و ساعت امتحان<small>${model.exam==null?'انتخاب روز شمسی و ساعت':stamp(model.exam,model.examMinute)}</small></span>`+art('pencil');
   }
   draw();
   button.onclick=()=>open(model,(exam,examMinute)=>{Object.assign(model,{exam,examMinute});draw()});
 }
 function open(model,save){
   const dlg=document.createElement('dialog');
   dlg.className='planner';
   dlg.dir='rtl';
   dlg.setAttribute('aria-label','تقویم شمسی امتحان');
   let chosen=model.exam??day(), cursor=start(chosen);
   dlg.innerHTML=`<form>
    <div class="row"><h2>برنامهٔ امتحان</h2><button type="button" class="flat" id="cancelExam">بستن</button></div>
    <div class="exam-summary">${art('nav_review')}<div><b id="chosenDate"></b><small id="chosenTime"></small></div><button type="button" id="goToday">امروز</button></div>
    <div class="date-panel">
     <div class="month-nav"><button type="button" id="before" aria-label="ماه قبل">→</button>
     <select id="solarMonth" aria-label="ماه">${months.map((name,i)=>`<option value="${i+1}">${name}</option>`).join('')}</select>
     <select id="solarYear" aria-label="سال"></select><button id="after" type="button" aria-label="ماه بعد">←</button></div>
     <div class="dates" id="week">${['ش','ی','د','س','چ','پ','ج'].map(x=>`<b>${x}</b>`).join('')}</div>
     <div id="solarDays" class="dates"></div>
    </div>
    <div class="clock-panel">
     <div class="row"><b class="title">${art('recent')}ساعت امتحان</b>
      <div class="hhmm" dir="ltr"><input aria-label="ساعت" inputmode="numeric" id="hour" placeholder="ساعت" maxlength="2"><b>:</b><input aria-label="دقیقه" inputmode="numeric" id="minute" placeholder="دقیقه" maxlength="2"></div>
     </div>
     <div id="presets">${[480,600,840,960].map(t=>`<button type="button" dir="ltr" data-t="${t}">${time(t)}</button>`).join('')}<button type="button" data-t="">بدون ساعت</button></div>
     <p class="error" role="alert"></p>
    </div>
    <div class="actions"><button type="submit" class="primary flex">${art('done')}تأیید تاریخ و ساعت</button>
     ${model.exam!=null?'<button type="button" class="danger" id="removeExam">حذف زمان امتحان</button>':''}
    </div>
   </form>`;
   document.body.appendChild(dlg);
   const get=s=>dlg.querySelector(s), hour=get('#hour'),minute=get('#minute');
   const month=get('#solarMonth'),year=get('#solarYear');
   function readTime(){
     const h=num(hour.value),m=num(minute.value);
     if(!h&&!m)return null;
     return /^\d{1,2}$/.test(h)&&/^\d{1,2}$/.test(m)&&+h<24&&+m<60?+h*60+Number(m):NaN
   }
   function summary(){
     const t=readTime();
     get('#chosenDate').textContent=names[week(chosen)]+'، '+label(chosen);
     get('#chosenTime').innerHTML=Number.isNaN(t)?'ساعت را کامل کن':t==null?'بدون ساعت':'ساعت <bdi dir="ltr">'+time(t)+'</bdi>';
     get('.error').textContent='';
     dlg.querySelectorAll('[data-t]').forEach(x=>x.classList.toggle('picked',x.dataset.t===String(t??'')));
   }
   function setTime(t){
     hour.value=t==null?'':digits(Math.floor(t/60));
     minute.value=t==null?'':digits(t%60);
     summary()
   }
   function paint(){
     const [yr,mo]=parts(cursor);
     month.value=mo;
     year.innerHTML=Array.from({length:81},(_,i)=>yr+i-40).filter(y=>y>=1&&y<=9377).map(y=>`<option value="${y}">${fa(y)}</option>`).join('');
     year.value=yr;
     const count=last(cursor)-cursor+1;
     get('#solarDays').innerHTML='<span></span>'.repeat(week(cursor))+Array.from({length:count},(_,i)=>{
       const d=cursor+i;
       return `<button type="button" aria-label="${names[week(d)]+' '+label(d)}" aria-pressed="${d===chosen}" class="${d===chosen?'picked ':''}${d===day()?'today':''}" data-date="${d}">${fa(i+1)}</button>`
     }).join('');
     get('#before').disabled=yr<=1&&mo===1;
     get('#after').disabled=yr>=9377&&mo===12;
     summary()
   }
   function move(to){
     cursor=start(to);
     chosen=cursor+Math.min(parts(chosen)[2]-1,last(cursor)-cursor);
     paint()
   }
   month.onchange=year.onchange=()=>{
     const mid=Date.UTC(Number(year.value)+621,2,25)/86400000;
     const m=+month.value-1;
     move(start(mid)+30*m+Math.min(6,m))
   };
   get('#before').onclick=()=>move(cursor-1);
   get('#after').onclick=()=>move(last(cursor)+1);
   get('#goToday').onclick=()=>{chosen=day();cursor=start(chosen);paint()};
   get('#solarDays').onclick=e=>{if(e.target.dataset.date){chosen=+e.target.dataset.date;paint();get('[aria-pressed=true]').focus({preventScroll:true})}};
   get('#presets').onclick=e=>{const t=e.target.dataset.t;if(t!=null)setTime(t===''?null:+t)};
   for(const input of [hour,minute]){
     input.onfocus=()=>input.select();
     input.oninput=()=>{input.value=fa(num(input.value).replace(/\D/g,''));summary()};
   }
   get('form').onsubmit=e=>{
     e.preventDefault();
     const t=readTime();
     if(Number.isNaN(t)){get('.error').textContent='ساعت ۰ تا ۲۳ و دقیقه ۰ تا ۵۹ را کامل کن.';return}
     save(chosen,t);
     dlg.close();
   };
   get('#cancelExam').onclick=()=>dlg.close();
   if(get('#removeExam'))get('#removeExam').onclick=()=>{save(null,null);dlg.close()};
   dlg.onclose=()=>dlg.remove();
   paint();setTime(model.examMinute);dlg.showModal();
 }
 return {parts,stamp,countdown,rank,bind};
})();
