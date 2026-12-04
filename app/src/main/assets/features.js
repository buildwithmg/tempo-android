'use strict';
state.plans ||= [];
let period = 'Weekly', anchor = key(), selectedPlan;
const allActivities = () => [...state.items, item('focus')];
const getPlan = id => state.plans.find(p => p.id === id);
function bounds(day, granularity, offset=0) {
 const d = date(day);
 if (granularity === 'Daily') return [shift(d,offset),shift(d,offset+1)];
 if (granularity === 'Weekly') {
   const start=shift(d, -((d.getDay()+6)%7)+7*offset);
   return [start,shift(start,7)];
 }
 return [new Date(d.getFullYear(),d.getMonth()+offset,1,12),new Date(d.getFullYear(),d.getMonth()+offset+1,1,12)];
}
function insights() {
 const activity=item(metric), [start,end]=bounds(anchor,period);
 const [previous]=bounds(anchor,period,-1);
 const values=state.logs.filter(log=>log.id===metric);
 const inRange=(from,to)=>values.filter(log=>log.day>=key(from)&&log.day<key(to));
 const logs=inRange(start,end), past=inRange(previous,start);
 const total=list=>list.reduce((acc,log)=>acc+log.v,0);
 const best=list=>list.reduce((acc,log)=>Math.max(acc,log.v),0);
 const unit=esc(activity.unit);
 const bestChange=best(logs)-best(past), totalChange=total(logs)-total(past);
 const change=n=>logs.length&&past.length?(n>0?'+':'')+n+' '+unit+' vs previous period':'No comparison yet';
 const totalsByDay=new Map(), activeDays=new Set();
 for(const log of state.logs) {
   activeDays.add(log.day);
   if(log.id===metric)totalsByDay.set(log.day,(totalsByDay.get(log.day)||0)+log.v);
 }
 let streak=0, cursor=date(key());
 if(!activeDays.has(key(cursor)))cursor=shift(cursor,-1);
 while(activeDays.has(key(cursor))){streak++;cursor=shift(cursor,-1)}
 const bestDay=Array.from(totalsByDay.values()).reduce((largest,v)=>Math.max(largest,v),0);
 const bars=[];
 if(period==='Daily') {
   logs.forEach((log,i)=>bars.push({label:String(i+1),value:log.v,detail:'Entry '+(i+1)}));
 } else {
   for(let d=start;d<end;d=shift(d,1)) {
     const value=total(logs.filter(log=>log.day===key(d)));
     bars.push({value,label:period==='Weekly'?fmt(d,{weekday:'short'}):String(d.getDate()),detail:fmt(d,{month:'short',day:'numeric'})});
   }
 }
 const max=bars.reduce((n,b)=>Math.max(n,b.value),1);
 const dateLabel=period==='Monthly'?fmt(start,{month:'long',year:'numeric'}):period==='Weekly'?fmt(start,{month:'short',day:'numeric'})+' – '+fmt(shift(end,-1),{month:'short',day:'numeric',year:'numeric'}):fmt(start,{month:'long',day:'numeric',year:'numeric'});
 const plot=bars.map(b=>'<div class="bar" title="'+esc(b.detail)+': '+b.value+' '+unit+'">'+b.value+'<i style="height:'+Math.max(2,80*b.value/max)+'px"></i>'+b.label+'</div>').join('');
 return header('Your progress','Insights')+'<div class="period-tabs">'+['Daily','Weekly','Monthly'].map(p=>button('period',p,'chip '+(p===period?'on':''),p)).join('')+'</div><div class="period-date">'+button('earlier',icon('left')+'<span class="sr">Previous period</span>','iconbtn')+'<strong>'+dateLabel+'</strong>'+button('later',icon('right')+'<span class="sr">Next period</span>','iconbtn')+'</div><div class="stats"><label for="metric">Activity</label><select id="metric">'+allActivities().map(a=>'<option value="'+a.id+'" '+(metric===a.id?'selected':'')+'>'+esc(a.name)+'</option>').join('')+'</select><p class="charthead">'+(period==='Daily'?'Each entry':'Daily totals')+' · '+unit+'</p>'+(logs.length?'<div class="chart-scroll"><div class="plot" style="min-width:'+bars.length*34+'px">'+plot+'</div></div>':'<p class="empty">No entries this period.</p>')+'</div><div class="summary-grid"><article class="metric-card"><span>Period total</span><b>'+total(logs)+' '+unit+'</b><small>'+change(totalChange)+'</small></article><article class="metric-card best"><span>Best single entry</span><b>'+best(logs)+' '+unit+'</b><small>'+change(bestChange)+'</small></article><article class="metric-card"><span>Active streak</span><b>'+streak+' days</b><small>Across all activities</small></article><article class="metric-card best"><span>Best day</span><b>'+bestDay+' '+unit+'</b><small>All-time daily total</small></article></div><div class="section"><h2>Entries</h2></div>'+entries(logs);
}
function plansSection() {
 return '<div class="section between"><h2>My plans</h2>'+button('newPlan','+ Plan','add')+'</div>'+state.plans.map(p=>'<div class="listrow"><div><strong>'+esc(p.name)+'</strong><small>'+p.steps.length+' activities</small></div>'+button('openPlan','Open','action end',p.id)+'</div>').join('')+(state.plans.length?'':'<p class="empty">Combine activities into a workout or daily routine.</p>');
}
function editPlan(id) {
 const existing=getPlan(id), steps=existing?[...existing.steps]:[];
 modal(existing?'Edit plan':'Create a plan','<form id="planForm"><label for="planName">Plan name</label><input id="planName" required maxlength="46" placeholder="Morning workout" value="'+esc(existing?.name||'')+'"><label for="chooseStep">Activities in order</label><div id="stepList"></div><div class="step"><select id="chooseStep">'+allActivities().map(a=>'<option value="'+a.id+'">'+esc(a.name)+'</option>').join('')+'</select><button type="button" id="appendStep">Add</button></div><button class="primary">Save plan</button></form>');
 function list() {
   $('stepList').innerHTML=steps.map((step,i)=>'<div class="between plan-line"><span>'+(i+1)+'. '+esc(item(step).name)+'</span><button type="button" data-remove="'+i+'" aria-label="Remove step '+(i+1)+'">×</button></div>').join('');
 }
 $('stepList').onclick=e=>{const b=e.target.closest('[data-remove]');if(b){steps.splice(Number(b.dataset.remove),1);list()}};
 $('appendStep').onclick=()=>{steps.push($('chooseStep').value);list()};
 list();
 $('planForm').onsubmit=e=>{e.preventDefault();const name=$('planName').value.trim();if(!name||!steps.length){toast('Name your plan and add an activity');return}
   if(existing){existing.name=name;existing.steps=steps}else state.plans.push({id:'p'+Date.now(),name,steps});
   persist();close();render();
 };
}
function openPlan(id) {selectedPlan=id;page='Plan';render();window.scrollTo(0,0)}
function planView() {
 const plan=getPlan(selectedPlan),run=state.planRun?.id===plan.id?state.planRun:null;
 return header(esc(plan.name),'Activity plan')+'<div class="filters">'+button('planReminder','Set reminder','chip',plan.id)+(run?'':button('editPlan','Edit plan','chip',plan.id))+'</div>'+plan.steps.map((id,i)=>'<div class="listrow"><div><small>Step '+(i+1)+'</small><strong>'+esc(item(id).name)+'</strong></div>'+(run&&i<run.index?'<span class="end">✓</span>':'')+'</div>').join('')+(run?button('runStep','Continue · '+esc(item(plan.steps[run.index]).name),'primary wide')+button('endPlan','End plan','action wide'):button('startPlan','Start plan','primary wide',plan.id));
}
function advancePlan(id) {
 const run=state.planRun;
 if(!id||run?.id!==id)return;
 run.index++;
 if(run.index>=getPlan(id).steps.length){state.planRun=null;toast('Plan complete ✓')}
 persist();
}
function startPlan(id) {
 if(state.planRun&&state.planRun.id!==id&&!confirm('End your current plan and begin this one? Completed logs will be kept.'))return;
 state.planRun={id,index:0,day:key()};persist();render();runStep();
}
function runStep(){const run=state.planRun;quick(getPlan(run.id).steps[run.index],run.id)}
function reminderList(){return JSON.parse(window.Device?.reminders?.()||'[]').sort((a,b)=>firstMinute(a)-firstMinute(b))}
const two=n=>String(n).padStart(2,'0');
const firstMinute=r=>r.windows?Math.min(...r.windows.map(w=>w.start)):r.hour*60+r.minute;
const timeInput=m=>two(Math.floor(m/60))+':'+two(m%60);
function timeLabel(minute){
 const d=new Date(2000,0,1,Math.floor(minute/60),minute%60);
 return d.toLocaleTimeString(undefined,{hour:'numeric',minute:'2-digit'});
}
const waterWindows=()=>[{start:540,end:1020,interval:60},{start:1020,end:1320,interval:120}];
function describeReminder(r){
 if(!r.windows)return 'Daily · '+timeLabel(firstMinute(r));
 return r.windows.map(w=>timeLabel(w.start)+'–'+timeLabel(w.end)+' · every '+w.interval+' min').join('<br>');
}
function remindersSection(){
 const reminders=reminderList();
 return '<div class="section between"><h2>Daily reminders</h2>'+button('reminder','+ Reminder','add')+'</div>'+button('waterSchedule','Water schedule','chip')+(!window.Device?.reminderAccess?.()&&reminders.length?button('allowReminder','Enable Android notifications','primary wide'):'')+reminders.map(r=>'<div class="listrow"><div><strong>'+esc(r.name)+'</strong><small>'+describeReminder(r)+'</small></div>'+button('editReminder','Edit','action end',r.id)+'</div>').join('')+(reminders.length?'':'<p class="empty">Choose a time for an activity or plan.</p>');
}
function reminderEditor(target='',existing=null,preset=false){
 const options=[...allActivities(),...state.plans];
 const useWindows=preset||!!existing?.windows;
 modal(existing?'Edit reminder':'Daily reminder','<form id="reminderForm"><label for="target">Activity or plan</label><select id="target">'+options.map(o=>'<option value="'+o.id+'" '+(target===o.id?'selected':'')+'>'+esc(o.name)+'</option>').join('')+'</select><label for="rhythm">Schedule</label><select id="rhythm"><option value="once">Once a day</option><option value="windows">Repeat in time windows</option></select><div id="singleTime"><label for="remindTime">Every day at</label><input type="time" id="remindTime" value="'+timeInput(existing&&!existing.windows?firstMinute(existing):540)+'"></div><div id="windowFields"><div id="windows"></div><button type="button" class="add" id="addWindow">+ Time window</button><p class="hint" id="schedulePreview" aria-live="polite"></p></div><button class="primary">Save reminder</button></form>'+(existing?button('deleteReminder','Delete reminder','action wide',existing.id):''));
 const form=$('reminderForm'),mode=$('rhythm');
 function readTime(v){if(!v)return NaN;const [h,m]=v.split(':').map(Number);return h*60+m}
 function windows(){return Array.from($('windows').children,row=>({start:readTime(row.querySelector('.from').value),end:readTime(row.querySelector('.until').value),interval:row.querySelector('.interval').valueAsNumber}))}
 function preview(){
   const times=new Set(), rows=windows();
   for(const w of rows){
     if(!Number.isInteger(w.start)||!Number.isInteger(w.end)||w.end<=w.start||!Number.isInteger(w.interval)||w.interval<1||w.interval>1440){$('schedulePreview').textContent='Choose a later end time and an interval of 1–1440 minutes.';return false}
     for(let m=w.start;m<=w.end;m+=w.interval)times.add(m);
   }
   const ordered=[...times].sort((a,b)=>a-b);
   $('schedulePreview').textContent=ordered.length+' alerts each day · '+ordered.slice(0,12).map(timeLabel).join(', ')+(ordered.length>12?' … '+timeLabel(ordered[ordered.length-1]):'');
   return !!rows.length;
 }
 function addWindow(w){
   const row=document.createElement('fieldset');row.className='reminder-window';
   row.innerHTML='<legend>Time window</legend><div class="window-times"><label>From<input type="time" required class="from" value="'+timeInput(w.start)+'"></label><label>Until<input type="time" required class="until" value="'+timeInput(w.end)+'"></label></div><label>Repeat every (minutes)<input class="interval" type="number" required min="1" max="1440" value="'+w.interval+'"></label><button type="button" class="chip remove-window">Remove window</button>';
   $('windows').append(row);
   row.querySelector('button').onclick=()=>{if($('windows').children.length>1){row.remove();preview()}else toast('Keep at least one time window')};
 }
 (existing?.windows||waterWindows()).forEach(addWindow);
 $('addWindow').onclick=()=>{addWindow({start:1020,end:1320,interval:120});preview()};
 mode.value=useWindows?'windows':'once';
 function switchMode(){
   const repeat=mode.value==='windows';$('singleTime').hidden=repeat;$('windowFields').hidden=!repeat;
   $('remindTime').disabled=repeat;$('remindTime').required=!repeat;
   for(const row of $('windows').children)row.disabled=!repeat;
   if(repeat)preview();
 }
 mode.onchange=switchMode;switchMode();$('windows').oninput=preview;
 form.onsubmit=e=>{
   e.preventDefault();
   const target=$('target').value,r={id:existing?.id||'r'+Date.now(),target,name:options.find(o=>o.id===target).name};
   if(mode.value==='windows'){if(!preview())return;r.windows=windows()}else{[r.hour,r.minute]=$('remindTime').value.split(':').map(Number)}
   if(!window.Device?.saveReminder?.(JSON.stringify(r))){toast('Could not schedule on this device');return}
   close();render();toast('Daily reminder saved');if(!Device.reminderAccess())Device.allowReminders();
 };
}
Object.assign(actions,{
 period:p=>{period=p;render()},earlier:()=>{anchor=key(bounds(anchor,period,-1)[0]);render()},later:()=>{anchor=key(bounds(anchor,period,1)[0]);render()},
 newPlan:()=>editPlan(),editPlan,openPlan,startPlan,runStep,endPlan:()=>{if(confirm('End this plan? Completed logs are saved.')){state.planRun=null;persist();render()}},
 waterSchedule:()=>reminderEditor('water',reminderList().find(r=>r.target==='water'&&r.windows),true),planReminder:id=>reminderEditor(id),reminder:()=>reminderEditor(),editReminder:id=>{const r=reminderList().find(v=>v.id===id);reminderEditor(r.target,r)},
 allowReminder:()=>Device.allowReminders(),deleteReminder:id=>{Device.removeReminder(id);close();render()}
});
window.openReminder=()=>{
 if(state.timer)return;
 const id=window.Device?.reminderTarget?.();
 if(!id)return;
 close();
 if(getPlan(id)){openPlan(id);return}
 if(item(id)){selected=key();actions.page('Today');if(item(id).mode==='check')modal(esc(item(id).name),button('confirmCheck','Check in','primary',id));else quick(id)}
};
actions.confirmCheck=id=>{close();quick(id)};
window.refreshReminders=()=>{if(page==='Settings'&&!$('sheet').open)render()};
window.syncWater=()=>{
 const incoming=JSON.parse(window.Device?.waterLogs?.()||'[]');
 const known=new Set(state.logs.map(entry=>entry.notificationId));
 const added=incoming.filter(entry=>!known.has(entry.notificationId));
 if(!added.length)return;
 state.logs.push(...added);
 state.logs.sort((a,b)=>a.at-b.at);
 persist();
 render();
};
window.syncWater();
render();drawClock();window.openReminder();
