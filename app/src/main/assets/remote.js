'use strict';
const paths={
 youtube:'M6 5H18Q22 5 22 9V15Q22 19 18 19H6Q2 19 2 15V9Q2 5 6 5ZM10 9L15 12 10 15Z',
 full:'M3 9V3h6m6 0h6v6m0 6v6h-6m-6 0H3v-6',
 sports:'M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0Zm-5.5 0L12 8.5 7.5 12l2 5h5Z',
 home:'M3 10.5 12 3l9 7.5V21h-6v-7H9v7H3Z',
 search:'M18 10a8 8 0 1 1-16 0 8 8 0 0 1 16 0Zm-2.3 5.7L22 22',
 films:'M3 8h18v13H3zM3 8 2 4l18-3 1 4-18 3m5-5 3 3m4-4 3 3',
 series:'M2 6h20v14H2zM6 2h12M9 10l6 3-6 3Z',
 tv:'M2 5h20v14H2zM8 22h8M9 10l6 3-6 3Z',
 saved:'M5 3h14v19l-7-5-7 5Z',
 recent:'M3 11a9 9 0 1 1 1 6M3 5v6h6m3-4v6l4 2',
 audio:'M9 18V5l12-3v13M9 9l12-3M9 18a3.5 3 0 1 1-7 0 3.5 3 0 1 1 7 0M21 15a3.5 3 0 1 1-7 0 3.5 3 0 1 1 7 0',
 library:'M2 5h8l2 3h10v12H2ZM10 11l5 3-5 3Z',
 play:'M6 4v16l13-8Z',info:'M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0ZM12 11v6m0-10v.4',
 back:'M20 12H4m7-7-7 7 7 7',more:'M5 12h.2M12 12h.2M19 12h.2',
 down:'m6 9 6 6 6-6',plus:'M4 12h16M12 4v16',check:'m4 12 5 5L20 6',
 anime:'M12 2l2.8 7.2L22 12l-7.2 2.8L12 22l-2.8-7.2L2 12l7.2-2.8Z'
};
function icon(parent,name){
 const ns='http://www.w3.org/2000/svg',svg=document.createElementNS(ns,'svg'),path=document.createElementNS(ns,'path');
 for(const [k,v] of Object.entries({viewBox:'0 0 24 24',fill:name==='play'?'currentColor':'none',stroke:'currentColor','stroke-width':name==='more'?4:1.9,'stroke-linecap':'round','stroke-linejoin':'round','aria-hidden':'true'}))svg.setAttribute(k,v);
 path.setAttribute('d',paths[name]);svg.appendChild(path);parent.insertBefore(svg,parent.firstChild);
}
const picker=document.getElementById('picker');
let pickerTrigger=null,returnPoint=null;
const smallMenu=()=>matchMedia('(max-width:680px) and (orientation:portrait)').matches;
const candidatesIn=parent=>Array.from(parent.querySelectorAll('button,input,select')).filter(b=>!b.disabled&&b.offsetWidth&&b.offsetHeight);
function activeNav(){return nav.querySelector('.active')||nav.firstElementChild}
function focusOn(b){
 if(!b||!b.isConnected)return;
 b.focus({preventScroll:true});
 if(nav.contains(b)){
  if(smallMenu())b.scrollIntoView({block:'nearest',inline:'nearest'});
  else{
   if(b.offsetTop<nav.scrollTop)nav.scrollTop=b.offsetTop;
   if(b.offsetTop+b.offsetHeight>nav.scrollTop+nav.clientHeight)nav.scrollTop=b.offsetTop+b.offsetHeight-nav.clientHeight;
  }
  return;
 }
 if(picker.contains(b)){b.scrollIntoView({block:'nearest',inline:'nearest'});return}
 if(b.closest('.detail')){
   if(b.closest('.info'))b.scrollIntoView({block:'nearest',inline:'nearest'});
   return;
 }
 if(b.closest('.hero')){scrollTo(0,0);return}
 const rail=b.closest('.rail');
 if(rail){
  const pos=b.getBoundingClientRect(),strip=rail.getBoundingClientRect();
  if(pos.right>strip.right-8)rail.scrollLeft+=pos.right-strip.right+14;
  if(pos.left<strip.left+8)rail.scrollLeft-=strip.left-pos.left+14;
 }
 const r=b.getBoundingClientRect(),top=smallMenu()?document.querySelector('aside').offsetHeight+10:18;
 if(b.closest('.feature')&&r.bottom<innerHeight*0.68){scrollTo(0,0);return}
 if(r.bottom>innerHeight-20)scrollBy(0,r.bottom-innerHeight+28);
 else if(r.top<top)scrollBy(0,r.top-top-(rail?36:4));
}
function closePicker(){
 if(picker.hidden)return false;
 picker.hidden=true;picker.textContent='';focusOn(pickerTrigger);pickerTrigger=null;
 if(movie)movie.send('show');return true;
}
function pick(trigger,title,values,current,apply){
 if(movie)movie.send('hide');
 picker.textContent='';
 pickerTrigger=trigger;picker.hidden=false;
 const panel=el(picker,'section','','choicePanel');
 el(panel,'h2',title);const list=el(panel,'div','','choices');
 let chosen;
 for(const {value,name} of values){
  const b=btn(list,name,()=>{closePicker();apply(value)},value===current?'active':'');
  if(value===current)chosen=b;
 }
 btn(panel,'Fermer',closePicker,'cancel');
 focusOn(chosen||list.firstChild);
}
picker.onclick=e=>{if(e.target===picker)closePicker()};
function nearest(current,dir,all){
 const rect=current.getBoundingClientRect();
 const vertical=dir==='Up'||dir==='Down',sign=dir==='Up'||dir==='Left'?-1:1;
 const cx=rect.left+rect.width/2,cy=rect.top+rect.height/2;
 let target,best=Infinity;
 for(const b of all){
  if(current===b)continue;
  const r=b.getBoundingClientRect(),dx=r.left+r.width/2-cx,dy=r.top+r.height/2-cy;
  const forward=(vertical?dy:dx)*sign;
  if(forward<5||(!vertical&&(r.top>=rect.bottom-4||r.bottom<=rect.top+4)))continue;
  if(vertical&&(sign>0?r.top<rect.bottom-6:r.bottom>rect.top+6))continue;
  const side=Math.abs(vertical?dx:dy);
  const score=forward+side*(vertical?0.95:2);
  if(score<best){best=score;target=b}
 }
 return target;
}
function enterContent(){
 if(returnPoint&&main.contains(returnPoint)&&returnPoint.offsetWidth)return focusOn(returnPoint);
 focusOn(main.querySelector('[data-start]')||main.querySelector('.card')||candidatesIn(main)[0]);
}
function menuFrom(b){
 if(main.contains(b))returnPoint=b;
 focusOn(activeNav());
}
document.addEventListener('keydown',e=>{
 const current=document.activeElement;
 if(e.key==='Escape'||(e.key==='Backspace'&&!current.matches('input'))){e.preventDefault();goBack();return}
 if(!e.key.startsWith('Arrow'))return;
 const dir=e.key.slice(5);
 if(current.matches('input')&&['Left','Right'].includes(dir)&&current.value)return;
 e.preventDefault();
 if(!picker.hidden)return focusOn(nearest(current,dir,candidatesIn(picker)));
 if(movie){
   const next=nearest(current,dir,candidatesIn(main));
   if(next)focusOn(next);
   else if(dir==='Down'||dir==='Up')main.querySelector('.info').scrollBy(0,dir==='Down'?105:-105);
   else if(dir==='Right'&&current.closest('.screen'))focusOn(main.querySelector('.info button'));
   return;
 }
 if(nav.contains(current)){
  const compact=smallMenu();
  if(dir===(compact?'Down':'Right')){
   if(current===activeNav())enterContent();else visit(current.dataset.key);
   return;
  }
  if(dir===(compact?'Left':'Up'))focusOn(current.previousElementSibling);
  if(dir===(compact?'Right':'Down'))focusOn(current.nextElementSibling);
  return;
 }
 if(!main.contains(current))return focusOn(activeNav());
 if(current.closest('.hero')&&(dir==='Left'||dir==='Right')){
   const next=dir==='Right'?current.nextElementSibling:current.previousElementSibling;
   if(next&&next.matches('button'))focusOn(next);
   else if(dir==='Right')heroStep(1);
   else menuFrom(current);
   return;
 }
 if(current.closest('.rail')&&(dir==='Left'||dir==='Right')){
  const target=dir==='Left'?current.previousElementSibling:current.nextElementSibling;
  if(target)focusOn(target);else if(dir==='Left')menuFrom(current);
  return;
 }
 const visible=candidatesIn(main).filter(b=>{
  const r=b.getBoundingClientRect();
  return !b.closest('.rail')||r.left>=main.getBoundingClientRect().left&&r.left<innerWidth-20;
 });
 const target=nearest(current,dir,visible);
 if(target)focusOn(target);
 else if(dir==='Left'||dir==='Up'&&smallMenu())menuFrom(current);
});

