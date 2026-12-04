'use strict';
const $=id=>document.getElementById(id);
const paths={home:'M3 10l9-7 9 7v10h-6v-6H9v6H3z',chart:'M4 20V12m6 8V6m6 14V3m5 17H2',clock:'M12 7v5l3 2 M21 12a9 9 0 1 1-18 0 9 9 0 1 1 18 0',settings:'M4 7h7m4 0h5M4 17h3m4 0h9 M15 7a2 2 0 1 1-4 0 2 2 0 1 1 4 0 M11 17a2 2 0 1 1-4 0 2 2 0 1 1 4 0',fitness:'M2 9v6m3-9v12m14-12v12m3-9v6M5 12h14',reading:'M12 6Q7 3 2 5v14q5-2 10 1 5-3 10-1V5q-5-2-10 1v14',health:'M12 2Q4 12 4 15a8 8 0 0 0 16 0q0-4-8-13z',habit:'M12 21V10m0 5Q3 15 3 6q9 0 9 9zm0-3q0-9 9-9 0 9-9 9z',focus:'M4 5h16v12H4z M8 21h8m-4-4v4',plus:'M5 12h14m-7-7v14',play:'M7 3l14 9-14 9z',check:'M4 12l5 5L20 6',close:'M6 6l12 12M6 18L18 6',log:'M4 5h16M4 12h16M4 19h11'};
Object.assign(paths, {
 calendar: 'M4 6h16v15H4z M4 10h16 M8 3v5m8-5v5',
 left: 'M15 5l-7 7 7 7', right: 'M9 5l7 7-7 7',
 settings: 'M10 3h4l.7 2.6 2 .9L19 5.3l2 3.5-2 1.8v2.8l2 1.8-2 3.5-2.3-1.2-2 .9L14 21h-4l-.7-2.6-2-.9L5 18.7l-2-3.5 2-1.8v-2.8L3 8.8l2-3.5 2.3 1.2 2-.9z M15 12a3 3 0 1 1-6 0 3 3 0 1 1 6 0'
});
const icon=k=>'<svg aria-hidden="true" class="i" viewBox="0 0 24 24"><path d="'+paths[k]+'"/></svg>';
const esc=v=>String(v).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const stored=JSON.parse(localStorage.getItem('tempo.v1')||'null');
const state=stored||{items:[
{id:'push',name:'Push-ups',cat:'fitness',mode:'reps',unit:'reps',goal:15},
{id:'book',name:'Daily reading',cat:'reading',mode:'number',unit:'pages',goal:10},
{id:'water',name:'Drink water',cat:'health',mode:'number',unit:'glasses',goal:1},
{id:'plank',name:'Plank hold',cat:'fitness',mode:'timed',unit:'sec',goal:60},
{id:'mind',name:'Mindful moment',cat:'habit',mode:'check',unit:'check-in',goal:1}],
logs:[],sound:true,gyro:false,timer:null};
function persist(){localStorage.setItem('tempo.v1',JSON.stringify(state))}
function key(d=new Date()){return [d.getFullYear(),String(d.getMonth()+1).padStart(2,'0'),String(d.getDate()).padStart(2,'0')].join('-')}
function date(k){return new Date(k+'T12:00:00')}
function shift(d,n){const a=new Date(d);a.setDate(a.getDate()+n);return a}
let page='Today',filter='All',selected=key(),metric='push',toastTimeout,ctx;
const fmt=(d,opt)=>d.toLocaleDateString(undefined,opt);
const cats={fitness:'Fitness',reading:'Reading',health:'Health',habit:'Habits',focus:'Focus'};
const item=id=>id==='focus'?{id,name:'Focus session',cat:'focus',mode:'timed',unit:'sec',goal:1500}:state.items.find(a=>a.id===id);
const logsFor=(day,id)=>state.logs.filter(x=>x.day===day&&(!id||x.id===id));
const sum=(day,id)=>logsFor(day,id).reduce((a,x)=>a+x.v,0);
function tone(win=false){if(!state.sound)return;try{ctx=ctx||new AudioContext();ctx.resume();(win?[523,784]:[440]).forEach((freq,i)=>{const o=ctx.createOscillator(),g=ctx.createGain(),t=ctx.currentTime+i*.1;o.frequency.value=freq;g.gain.setValueAtTime(.0001,t);g.gain.exponentialRampToValueAtTime(.035,t+.012);g.gain.exponentialRampToValueAtTime(.0001,t+.18);o.connect(g);g.connect(ctx.destination);o.start(t);o.stop(t+.19)})}catch{}}
document.addEventListener('click',e=>{if(e.target.closest('button'))tone()});
function toast(msg){$('toast').textContent=msg;$('toast').className='show';clearTimeout(toastTimeout);toastTimeout=setTimeout(()=>$('toast').className='',1900)}
function record(id,v,day=selected){state.logs.push({id,v,day,at:Date.now()});persist();tone(true);toast(item(id).name+' · '+v+' '+item(id).unit)}
const button=(action,label,cls='action',id='')=>'<button class="'+cls+'" data-act="'+action+'" data-id="'+esc(id)+'">'+label+'</button>';
function header(title,sub){return '<div class="intro"><div class="eyebrow">'+sub+'</div><h1>'+title+'</h1></div>'}
function entries(logs){return logs.length?logs.slice().reverse().map(x=>{const a=item(x.id);return '<div class="listrow '+a.cat+'"><span class="bubble">'+icon(a.cat)+'</span><div><strong>'+esc(a.name)+'</strong><small>'+fmt(date(x.day),{month:'short',day:'numeric'})+' · '+new Date(x.at).toLocaleTimeString([],{hour:'2-digit',minute:'2-digit'})+'</small></div><strong class="end">'+x.v+' '+esc(a.unit)+'</strong></div>'}).join(''):'<p class="empty">Your logged activities will appear here.</p>'}
function today(){
 const d=date(selected),monday=shift(d,-((d.getDay()+6)%7)),done=state.items.filter(a=>sum(selected,a.id)>=a.goal).length,n=state.items.length,p=Math.round(done/n*100);
 const days=Array.from({length:7},(_,i)=>{const t=shift(monday,i);return button('day','<small>'+fmt(t,{weekday:'short'})+'</small>'+t.getDate(),'day '+(key(t)===selected?'selected':''),key(t))}).join('');
 const cards=state.items.filter(a=>filter==='All'||cats[a.cat]===filter).map(a=>{
 const v=sum(selected,a.id),timed=a.mode==='timed'||a.mode==='reps';
 return '<article class="card '+a.cat+'"><div class="between"><span class="bubble">'+icon(a.cat)+'</span><span class="tag">'+cats[a.cat]+'</span></div><div><h3>'+esc(a.name)+'</h3><small>'+v+' / '+a.goal+' '+esc(a.unit)+'</small></div>'+button('activity',icon(timed?'play':v>=a.goal?'check':'plus')+(timed?'Start set':a.mode==='check'?'Check in':'Quick log'),'cardbutton',a.id)+'</article>'}).join('');
 return header(selected===key()?'Today’s rhythm':fmt(d,{weekday:'long'})+'’s rhythm',fmt(d,{weekday:'long',month:'long',day:'numeric'}))+'<div class="week">'+days+'</div><section class="hero between"><div><div class="eyebrow">Daily momentum</div><h2>'+(done===n?'Goals complete':done?'Keep it going':'Build your streak')+'</h2><small>'+done+' of '+n+' daily goals complete</small></div><div class="ring" style="--p:'+p+'%"><b>'+p+'%</b></div></section><div class="section between"><h2>Your activities</h2>'+button('add',icon('plus')+'Add','add')+'</div><div class="filters">'+['All','Fitness','Reading','Health','Habits'].map(f=>button('filter',f,'chip '+(f===filter?'on':''),f)).join('')+'</div><div class="grid">'+cards+'</div><div class="section"><h2>Activity log</h2></div>'+entries(logsFor(selected))}
function insights(){
 const a=item(metric),series=Array.from({length:7},(_,i)=>{const d=shift(new Date(),i-6);return {day:d,v:sum(key(d),a.id)}}),max=Math.max(1,...series.map(x=>x.v));
 let streak=0,d=new Date();if(!logsFor(key(d)).length)d=shift(d,-1);while(logsFor(key(d)).length){streak++;d=shift(d,-1)}
 return header('Your progress','Insights')+'<div class="stats"><h2>Last 7 days</h2><select aria-label="Activity to chart" id="metric">'+[...state.items,item('focus')].map(it=>'<option value="'+it.id+'" '+(it.id===a.id?'selected':'')+'>'+esc(it.name)+'</option>').join('')+'</select><div class="plot">'+series.map(x=>'<div class="bar">'+x.v+'<i style="height:'+Math.max(2,x.v/max*80)+'px"></i>'+fmt(x.day,{weekday:'short'})+'</div>').join('')+'</div><strong>'+series.reduce((v,x)=>v+x.v,0)+' '+esc(a.unit)+' this week</strong></div><div class="summary-grid"><article class="metric-card"><span>Active streak</span><b>'+streak+' days</b><small>Consecutive active days</small></article><article class="metric-card best"><span>Best '+esc(a.name.toLowerCase())+' day</span><b>'+Math.max(0,...[...new Set(state.logs.filter(x=>x.id===a.id).map(x=>x.day))].map(day=>sum(day,a.id)))+' '+esc(a.unit)+'</b><small>Highest daily total</small></article></div><div class="section"><h2>History</h2></div>'+entries(state.logs)}
function timers(){return header('Timer studio','Focus & training')+[item('focus'),...state.items.filter(a=>['timed','reps'].includes(a.mode))].map(a=>'<div class="listrow '+a.cat+'"><span class="bubble">'+icon(a.cat)+'</span><div><strong>'+esc(a.name)+'</strong><small>'+(a.mode==='reps'?'Count reps after each set':a.id==='focus'?'Work and break intervals':'Record elapsed seconds')+'</small></div>'+button('setup','Start','action end',a.id)+'</div>').join('')}
let calendarDay = key();
function monthStep(delta) {
 const day = date(calendarDay);
 const last = new Date(day.getFullYear(), day.getMonth() + delta + 1, 0);
 last.setDate(Math.min(day.getDate(), last.getDate()));
 calendarDay = key(last);
 render();
}
function calendar() {
 const day = date(calendarDay);
 const first = new Date(day.getFullYear(), day.getMonth(), 1, 12);
 const start = shift(first, -((first.getDay() + 6) % 7));
 const count = new Date(day.getFullYear(), day.getMonth() + 1, 0).getDate();
 const weeks = Math.ceil((((first.getDay() + 6) % 7) + count) / 7);
 const marked = new Set(state.logs.map(log => log.day));
 const cells = Array.from({length: weeks * 7}, (_, i) => {
   const d = shift(start, i), id = key(d);
   const classes = ['cal-day', d.getMonth() !== day.getMonth() ? 'outside' : '', marked.has(id) ? 'logged' : ''].join(' ');
   const label = fmt(d, {dateStyle:'full'}) + (marked.has(id) ? ', has activity' : '');
   return '<button class="'+classes+'" data-act="calendarDay" data-id="'+id+'" aria-label="'+esc(label)+'" aria-pressed="'+(id===calendarDay)+'">'+d.getDate()+'</button>';
 }).join('');
 const weekdays = Array.from({length:7}, (_, i) => '<span>'+fmt(shift(start,i),{weekday:'short'})+'</span>').join('');
 const logs = logsFor(calendarDay);
 return '<section class="calendar-panel"><div class="between"><span>'+day.getFullYear()+'</span>'+button('calendarDay','Today','cal-today',key())+'</div><div class="between month-title"><h1>'+fmt(day,{month:'long'})+'</h1><div class="row"><button class="cal-move" data-act="prevMonth" aria-label="Previous month">'+icon('left')+'</button><button class="cal-move" data-act="nextMonth" aria-label="Next month">'+icon('right')+'</button></div></div><div class="calendar-grid">'+weekdays+cells+'</div></section><div class="section"><div class="eyebrow">'+fmt(day,{weekday:'long',month:'short',day:'numeric'})+'</div><h2>Daily activities</h2></div>'+(logs.length?entries(logs):'<p class="empty">No activities logged for this day.</p>');
}
const destinations = {Today:'home', Calendar:'calendar', Insights:'chart', Settings:'settings'};
function render() {
 const views = {Today:today, Calendar:calendar, Insights:insights, Settings:settings, Timers:timers};
 $('main').innerHTML = views[page]();
 $('nav').innerHTML = Object.entries(destinations).map(([name,glyph]) =>
   '<button data-act="page" data-id="'+name+'" aria-label="'+name+'" title="'+name+'" '+(name===page?'class="on" aria-current="page"':'')+'>'+icon(glyph)+'</button>'
 ).join('');
 if ($('metric')) $('metric').onchange = e => {metric=e.target.value;render()};
 if (page==='Settings') {
   $('sound').onchange=e=>{state.sound=e.target.checked;persist();tone()};
   $('gyro').onchange=e=>{state.gyro=e.target.checked;persist()};
 }
}
function close(){if($('sheet').open)$('sheet').close()}
function modal(title,body){close();$('sheet').innerHTML='<div class="between"><h2>'+title+'</h2>'+button('close',icon('close'),'iconbtn')+'</div>'+body;$('sheet').querySelector('.iconbtn').setAttribute('aria-label','Close');$('sheet').showModal()}
const field=(id,label,val,min=1,max=99999)=>'<label for="'+id+'">'+label+'</label><input id="'+id+'" type="number" required inputmode="numeric" min="'+min+'" max="'+max+'" value="'+val+'">';
function setup(id){const a=item(id),f=id==='focus';modal(esc(a.name),'<form id="startform">'+field('length',f?'Work interval (minutes)':'Set timer (seconds)',f?25:a.mode==='reps'?45:a.goal,1,f?240:86400)+field('sets',f?'Focus intervals':'Number of sets',f?1:3,1,100)+field('rest',f?'Break (minutes)':'Rest (seconds)',f?5:30,0,f?240:3600)+'<button class="primary">Start '+(f?'session':'workout')+'</button></form>');$('startform').onsubmit=e=>{e.preventDefault();state.timer={id,day:page==='Timers'?key():selected,phase:'work',start:Date.now(),duration:+$('length').value*(f?60:1),rest:+$('rest').value*(f?60:1),total:+$('sets').value,set:1};close();persist();drawClock()}}
function quick(id){const a=item(id);if(['timed','reps'].includes(a.mode)){setup(id);return}if(a.mode==='check'){record(id,1);render();return}modal(esc(a.name),'<form id="quickform"><label for="amount">'+esc(a.unit)+'</label><div class="step">'+ '<button type="button" data-act="minus" aria-label="Decrease">−</button><input id="amount" required type="number" inputmode="numeric" min="1" max="99999" value="'+a.goal+'"><button type="button" data-act="plus" aria-label="Increase">+</button></div><button class="primary">Save log</button></form>');$('quickform').onsubmit=e=>{e.preventDefault();record(id,+$('amount').value);close();render()}}
function add(){modal('New activity','<form id="newform"><label for="name">Activity name</label><input id="name" required maxlength="46" placeholder="Evening walk"><label for="cat">Category</label><select id="cat">'+Object.entries(cats).filter(([k])=>k!=='focus').map(([k,v])=>'<option value="'+k+'">'+v+'</option>').join('')+'</select><label for="mode">How to log</label><select id="mode"><option value="reps">Count reps after a set</option><option value="timed">Time completed</option><option value="number">Log a quantity</option><option value="check">One-tap check-in</option></select><div id="unitbox"></div>'+field('goal','Daily goal',10)+'<button class="primary">Add activity</button></form>');$('mode').onchange=()=>{$('unitbox').innerHTML=$('mode').value==='number'?'<label for="unit">Unit</label><input id="unit" required maxlength="15" placeholder="e.g. pages">':'';$('goal').value=({timed:60,reps:10,number:1,check:1})[$('mode').value]};$('newform').onsubmit=e=>{e.preventDefault();const name=$('name').value.trim(),mode=$('mode').value,unit=mode==='number'?$('unit').value.trim():({timed:'sec',reps:'reps',check:'check-in'})[mode];if(!name||!unit)return;state.items.push({id:'a'+Date.now(),name,cat:$('cat').value,mode,unit,goal:+$('goal').value});filter='All';persist();close();render();toast('Activity added')}}
function settings(){
 const supported=!!window.Device?.hasGyro();
 return header('Settings','Preferences')+'<div class="glass-settings"><label><input type="checkbox" class="toggle" id="sound" '+(state.sound?'checked':'')+'> Gentle sounds</label><label><input type="checkbox" class="toggle" id="gyro" '+(state.gyro?'checked':'')+' '+(supported?'':'disabled')+'> Pick up to finish a set</label><p class="hint">'+(supported?'Place your phone down before starting. Lift and tilt it to finish. Rest begins on pickup while you enter reps.':'A phone with a gyroscope is required for pickup detection.')+'</p></div>';
}
const time=s=>String(Math.floor(s/60)).padStart(2,'0')+':'+String(s%60).padStart(2,'0');
let view='',deviceMode='';
function display(full,detect){const signature=[full,detect].join();if(deviceMode!==signature){window.Device?.display(full,detect);deviceMode=signature}}
function next(t){t.set++;t.phase='work';t.start=Date.now();delete t.restAt;delete t.cued;persist();drawClock()}
function finished(){state.timer=null;persist();drawClock();render();toast('Session complete ✓')}
function afterSet(t){if(t.set>=t.total){finished();return}if(!t.rest){next(t);return}t.phase='rest';t.start=t.restAt||Date.now();persist();drawClock()}
function stopSet(pickup=false){const t=state.timer;if(!t||t.phase!=='work')return;if(item(t.id).mode==='reps'){t.phase='count';if(pickup)t.restAt=Date.now();persist();drawClock();return}let v=Math.min(t.duration,Math.floor((Date.now()-t.start)/1000));if(v>0)record(t.id,v,t.day);afterSet(t)}
window.onPickup=()=>stopSet(true);
function drawClock(){
 const t=state.timer,el=$('clock');el.hidden=!t;if(!t){view='';el.innerHTML='';display(false,false);return}
 const a=item(t.id),elapsed=Math.max(0,Math.floor((Date.now()-t.start)/1000)),rest=t.phase==='rest',duration=rest?t.rest:t.duration,remain=Math.max(0,duration-elapsed),over=t.phase==='work'&&elapsed>=duration&&a.mode==='reps';
 if(rest&&!remain){next(t);return}if(t.phase==='work'&&!remain&&!over){stopSet();return}if(over&&!t.cued){t.cued=true;persist();tone(true)}
 display(true,t.phase==='work'&&state.gyro&&t.id!=='focus');
 const sig=[t.id,t.phase,t.set,over].join();if(view!==sig){view=sig;el.innerHTML='<div class="eyebrow">'+(t.id==='focus'?'Interval ':'Set ')+t.set+' of '+t.total+'</div><h2>'+esc(rest?'Rest':a.name)+'</h2><h1 id="digits"></h1>'+(t.phase==='count'||over?'<label for="reps">How many reps did you complete?</label><input type="number" id="reps" inputmode="numeric" min="0" max="99999" placeholder="0">'+button('savereps','Save count'):(rest?button('skip','Skip rest'):button('stop',over?'Finish & enter reps':'Stop '+(t.id==='focus'?'focus':'set'))))+(t.phase==='work'?'<small style="color:#fff">'+(over?'Time reached · finish when ready':'Tap anywhere to finish')+'</small>':'')+button('end','End session','secondary')}
 const hue=rest?210:t.phase==='count'?255:Math.round(148-135*Math.min(1,elapsed/duration));el.style.background='radial-gradient(ellipse at top,hsl('+hue+',38%,33%),hsl('+hue+',31%,14%))';
 $('digits').textContent=t.phase==='count'?(t.restAt&&t.set<t.total?'Rest '+time(Math.max(0,t.rest-Math.floor((Date.now()-t.restAt)/1000))):'Reps'):over?'+'+time(elapsed-duration):time(remain)
}
setInterval(drawClock,200);
$('clock').onclick=e=>{if(!e.target.closest('button,input,label')&&state.timer?.phase==='work'&&!document.getElementById('reps'))stopSet()};
const actions={prevMonth:()=>monthStep(-1),nextMonth:()=>monthStep(1),calendarDay:id=>{calendarDay=id;render()},day:id=>{selected=id;render()},page:id=>{page=id;render();window.scrollTo(0,0)},filter:id=>{filter=id;render()},activity:quick,setup,add,close,plus:()=>$('amount').stepUp(),minus:()=>$('amount').stepDown(),stop:()=>stopSet(),skip:()=>next(state.timer),savereps:()=>{const r=$('reps');if(!r.value||!r.reportValidity()){r.focus();return}const t=state.timer;record(t.id,+r.value,t.day);afterSet(t)},end:()=>{if(confirm('End this session? Completed logs will be kept.'))finished()}};
document.addEventListener('click',e=>{const b=e.target.closest('[data-act]');if(b)actions[b.dataset.act](b.dataset.id)});
document.querySelector('.timer-link').insertAdjacentHTML('afterbegin',icon('clock'));
window.goBack=()=>{if($('sheet').open){close();return true}if(state.timer){actions.end();return true}if(page!=='Today'){actions.page('Today');return true}return false};
render();drawClock();
