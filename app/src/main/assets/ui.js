'use strict';
function el(parent,tag,text='',cls='',fn){
 const v=document.createElement(tag);v.textContent=text;v.className=cls;
 if(fn)v.onclick=fn;
 parent.appendChild(v);return v;
}
const btn=(p,label,fn,c='')=>el(p,'button',label,c,fn);

function action(parent,label,name,fn,cls=''){
 const b=btn(parent,label,fn,cls);icon(b,name);return b;
}
function art(p,x,wide=false){
 if(String(x.id).startsWith('arte-')&&x.arteImage&&/^[a-zA-Z0-9_-]{8,70}$/.test(x.arteImage)){
   const img=el(p,'img');img.alt='';img.loading='lazy';img.src='https://api-cdn.arte.tv/img/v2/image/'+x.arteImage+'/'+(wide?'940x530':'340x192');
   img.onerror=()=>img.remove();return;
 }
 if(!wide&&x.picture&&frAnime.img.test(x.picture)&&!x.picture.includes('..')){
   const img=el(p,'img');img.alt='';img.loading='lazy';img.src=x.picture;img.onerror=()=>img.remove();return;
 }
 const file=wide?x.backdrop:x.poster;
 if(!file||!/^[-\w]+\.(png|jpe?g|webp)$/i.test(file))return;
 const img=el(p,'img');img.alt='';img.loading=wide?'eager':'lazy';
 img.src='https://image.tmdb.org/t/p/'+(wide?'w1280':'w342')+'/'+file;
 img.onerror=()=>img.remove();
}
function cardsInto(p,items,hero){
 if(availability.enabled()){availability.gallery(p,items,hero);return}
 for(const x of frAnime.unique(items))card(p,x)}
let heroStep=()=>{},refreshHero=()=>{};
function mobileBars(){
 const head=el(document.body,'header','','mobile'),line=el(head,'div','','mast');
 line.appendChild(document.querySelector('.brand').cloneNode(true));
 action(line,'YouTube','youtube',()=>visit('youtube'),'youtubeShortcut').dataset.key='youtube';
 action(line,'','search',()=>visit('search')).setAttribute('aria-label','Rechercher');
 const categories=el(head,'div','','categories');
 for(const k of ['home','films','series','anime','audio','sports'])btn(categories,tabs[k],()=>visit(k)).dataset.key=k;
 const dock=el(document.body,'footer','','mobile');
 for(const [k,label] of [['home','Accueil'],['tv','TV'],['search','Découvrir'],['saved','Ma liste'],['more','Plus']])
   action(dock,label,k,()=>visit(k)).dataset.key=k;
}
function collection(title,items){
 const page=main.className,fragment=document.createDocumentFragment(),point=document.activeElement,top=scrollY;
 const strips=Array.from(main.querySelectorAll('.rail')).map(e=>[e,e.scrollLeft]);
 generation++;
 while(main.firstChild)fragment.appendChild(main.firstChild);
 restore=()=>{
   main.textContent='';main.className=page;main.appendChild(fragment);availability.resume();
   for(const [r,n] of strips)r.scrollLeft=n;
   document.body.classList.remove('collection');refreshSaved();
   if(main.contains(point))point.focus({preventScroll:true});else enterContent();
   scrollTo(0,top);
 };
 document.body.classList.add('collection');main.className='page all';scrollTo(0,0);
 action(main,title,'back',goBack,'collectionTitle');
 const grid=el(main,'div','','grid');cardsInto(grid,items);focusOn(grid.firstElementChild);
}
function rowOf(holder,title,items,cls='',hero){
 if(!items.length)return;
 const section=el(holder,'section','','shelf '+cls);
 btn(section,title,()=>collection(title,items),'rowHead');
 cardsInto(el(section,'div','','rail'),items,hero);
}
function resumeRow(holder){
 const list=local('recent').filter(t=>t.position>0&&(!t.total||t.position<t.total-8));
 rowOf(holder,'Reprendre la lecture',list,'continue');
}
function refreshSaved(){
 if(tab==='home'){
   refreshHero();
   const rec=main.querySelector('.resumeRow');
   if(rec){
     const old=rec.querySelector('.rail'),pos=old?old.scrollLeft:0;
     const at=candidatesIn(rec).indexOf(document.activeElement);
     rec.textContent='';resumeRow(rec);
     if(rec.querySelector('.rail'))rec.querySelector('.rail').scrollLeft=pos;
     if(at>=0)focusOn(candidatesIn(rec)[at]||main.querySelector('.hero .cta'));
   }
 }
 if(tab==='saved')for(const c of main.querySelectorAll('.card')){
   if(!local('saved').some(x=>sameTitle(x,c.oxItem))){if(c===document.activeElement)focusOn(c.nextElementSibling||c.previousElementSibling||activeNav());c.remove()}
 }
}
function showcase(holder,rows){
 const picks=[];
 for(let i=0;i<3;i++)for(const r of rows){
   const t=r.items[i];if(t&&t.poster&&!picks.some(x=>sameTitle(x,t)))picks.push(t);
 }
 if(!picks.length)picks.push(rows[0].items[0]);
 let index=0,film=picks[0],startX=0,startY=0;
 const hero=el(holder,'section','','hero');
 const picture=el(hero,'div','','scenery still'),body=el(hero,'div','','copy');
 const kicker=el(body,'small','','kicker'),title=el(body,'h1'),meta=el(body,'div','','meta');
 const actions=el(body,'div','','wrap');
 action(actions,'Lire','play',()=>show(film),'cta').dataset.start='1';
 const star=btn(actions,'',()=>{remember('saved',film,saved());refreshHero()});
 function saved(){return local('saved').some(t=>sameTitle(t,film))}
 refreshHero=()=>{star.textContent=saved()?'✓ Ma liste':'+ Ma liste'};
 for(const value of [-1,1]){
   const b=btn(actions,value<0?'‹':'›',()=>heroStep(value),'heroArrow');b.setAttribute('aria-label',value<0?'Précédent':'Suivant');
 }
 const dots=el(body,'div','','dots');
 hero.offer=x=>{
   if(picks.length>=7||picks.some(t=>sameTitle(t,x)))return;
   picks.push(x);el(dots,'i');
 };
 picks.forEach(()=>el(dots,'i'));
 heroStep=step=>{
   index=(index+picks.length+step)%picks.length;film=picks[index];hero.oxItem=film;
   picture.textContent='';picture.classList.add('still');art(picture,film);
   kicker.textContent=film.anime?'ANIMÉ':film.series?'SÉRIE À LA UNE':'FILM À LA UNE';
   title.textContent=film.title;meta.textContent=[film.year,film.quality,film.language].filter(Boolean).join('   ·   ');
   refreshHero();Array.from(dots.children).forEach((d,i)=>d.classList.toggle('on',i===index));
 };
 hero.addEventListener('touchstart',e=>{startX=e.touches[0].clientX;startY=e.touches[0].clientY},{passive:true});
 hero.addEventListener('touchend',e=>{
   const dx=e.changedTouches[0].clientX-startX,dy=e.changedTouches[0].clientY-startY;
   if(Math.abs(dx)>50&&Math.abs(dx)>Math.abs(dy)*1.6)heroStep(dx>0?-1:1)
 },{passive:true});
 heroStep(0);
}
const main=document.querySelector('main'),nav=document.querySelector('nav');
const tabs={home:'Accueil',search:'Recherche',films:'Films',series:'Séries',anime:'Animés',sports:'Sports',tv:'TV en direct',youtube:'YouTube',audio:'Audio',saved:'Ma liste',recent:'Historique',library:'Mon lecteur',more:'Plus'};
let generation=0,tab='home',restore=null,query='',seed={},region='arabic',tvFavorite=false;
function local(k,other=[]){try{return JSON.parse(localStorage.getItem('ox2.'+k))||other}catch(_){return other}}
function save(k,v){try{localStorage.setItem('ox2.'+k,JSON.stringify(v))}catch(_){}}
function sameTitle(a,b){return !!(a&&b)&&(a.id===b.id||frAnime.identity(a)===frAnime.identity(b))}
function historyItem(k,x,valid=()=>true){
 const list=local(k);
 return list.find(t=>sameTitle(t,x)&&valid(t))||list.find(t=>aliasIds.get(t.id)===frAnime.identity(x)&&valid(t));
}
const aliasIds=new Map();
function remember(k,x,remove=false){
 const list=local(k).filter(v=>k==='stations'?v.id!==x.id:!sameTitle(v,x)&&aliasIds.get(v.id)!==frAnime.identity(x));if(!remove)list.unshift(x);
 save(k,list.slice(0,k==='recent'?60:300));
}
function goBack(){
 if(closePicker())return;
 if(restore){const fn=restore;restore=null;generation++;fn();return}
 if(tab!=='home'&&Ox.section()==='home'){visit('home');return}
 Ox.exit();
}
function request(path,isTv){
 return fetch('public/'+(isTv?'tv':'vod')+path).then(r=>{if(!r.ok)throw Error('Indisponible');return r.text()});
}
function card(p,x){
 const b=btn(p,'',()=>show(x),'card');
 b.oxItem=x;
 const frame=el(b,'div','','poster');
 el(frame,'span',x.title,'placeholder');art(frame,x);
 if(x.language)el(frame,'span',x.language,'progressMark');
 if(x.position&&x.total)el(frame,'i','','watched').style.width=Math.min(100,x.position*100/x.total)+'%';
 el(b,'b',x.title);
 el(b,'small',x.position?[x.series?'S'+x.season+' E'+x.num:'Film',stamp(x.position),x.adult?'18+':''].filter(Boolean).join('  ·  '):[x.year,x.series?'Série':'Film',x.quality].filter(Boolean).join(' · '));
 b.dataset.id=x.id;b.setAttribute('aria-label',x.title);
 return b;
}
let movie=null,serial=0;
function movieEvent(...args){if(movie)movie.event(...args)}
function moviePosition(){if(movie)movie.align()}
addEventListener('resize',moviePosition);
const stamp=n=>(n>=3600?Math.floor(n/3600)+':':'')+String(Math.floor(n/60)%60).padStart(2,'0')+':'+String(n%60).padStart(2,'0');
let openTicket=0;
const arteSearchKey=x=>String(x).toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g,'');
async function arteSelection(kind){
 const rows=await direct.arte.catalog(kind);
 const key='arte-'+kind;
 if(rows.length){save(key,rows);return rows}
 return local(key,[]);
}
function catalogTools(k){
 const line=el(main,'div','','indexTools');
 const strict=availability.enabled();
 const mode=btn(line,strict?'✓ Flux vérifiés':'Catalogue complet',()=>{
   pick(mode,'Titres affichés',[
    {name:'Flux vérifiés uniquement',value:'verified'},
    {name:'Tout le catalogue · flux non vérifiés',value:'all'}
   ],strict?'verified':'all',v=>{save('catalogMode',v);visit(k)});
 });
 if(['home','films','series','search'].includes(k)){
   const open=async kind=>{
     const title=kind==='series'?'Séries':'Films';
     const rows=await arteSelection(kind);
     if(!line.isConnected)return;
     if(rows.length)collection('ARTE · '+title,rows);
     else checking('Catalogue ARTE indisponible pour le moment.');
   };
   const button=btn(line,k==='films'?'Films ARTE':k==='series'?'Séries ARTE':'ARTE',()=>{
     if(k==='films'||k==='series')open(k);
     else pick(button,'ARTE',[{value:'films',name:'Films'},{value:'series',name:'Séries'}],'films',open);
   });
 }
 const state=btn(line,'État des catalogues',async()=>{
   let rows=[];
   try{rows=(await (await fetch('indices/status',{cache:'no-store'})).json()).rows}catch(_){}
   if(!line.isConnected)return;
   pick(state,'Actualisation au démarrage',(rows.length?rows:['État indisponible']).map((name,i)=>({name,value:i})),0,()=>{});
 });
}
function checking(message){
 const box=document.querySelector('.checkNotice')||el(document.body,'div','','checkNotice');
 box.textContent=message;
 clearTimeout(box.wait);box.wait=setTimeout(()=>box.remove(),4200);
}
function removeUnavailable(item){
 for(const node of main.querySelectorAll('.card')){
   if(!sameTitle(node.oxItem,item))continue;
   if(document.activeElement===node)focusOn(node.nextElementSibling||node.previousElementSibling||activeNav());
   node.remove();
 }
 const hero=main.querySelector('.hero');
 if(hero&&sameTitle(hero.oxItem,item)){hero.remove();focusOn(main.querySelector('.card')||activeNav())}
 checking('Flux indisponible pour le moment. La sélection a été mise à jour.');
}
async function show(item){
 if(movie)return;
 const at=generation,ticket=++openTicket;
 if(availability.enabled()){
   const delay=setTimeout(()=>{if(ticket===openTicket&&at===generation&&!movie)checking('Nouvelle vérification du flux…')},350);
   const x=await availability.prepare(item).catch(()=>null);
   clearTimeout(delay);
   if(at!==generation||ticket!==openTicket||movie)return;
   if(!x){removeUnavailable(item);return}
   const notice=document.querySelector('.checkNotice');if(notice)notice.remove();
   renderMovie(x);return;
 }
 const open=()=>{
   if(ticket!==openTicket||at!==generation||movie)return;
   const x=frAnime.canonical(item);
   if(x.id!==item.id)aliasIds.set(item.id,x.id);
   renderMovie(x);
 };
 if(!frAnime.get(item)&&frAnime.candidate(item)){
   frAnime.load().then(open,open);
 }else open();
}
function renderMovie(x){
 const animated=x.id.startsWith('fra-');
 const id=++generation,fragment=document.createDocumentFragment(),point=document.activeElement,top=scrollY,cls=main.className;
 const rails=Array.from(main.querySelectorAll('.rail')).map(e=>[e,e.scrollLeft]);
 while(main.firstChild)fragment.appendChild(main.firstChild);
 const previous=restore;
 restore=()=>{
   if(movie)movie.close();
   movie=null;restore=previous;document.body.classList.remove('watching');
   main.textContent='';main.className=cls;main.appendChild(fragment);availability.resume();
   for(const [r,n] of rails)r.scrollLeft=n;
   if(main.contains(point))point.focus({preventScroll:true});else focusOn(activeNav());
   scrollTo(0,top);
   if(!previous&&['home','saved','recent'].includes(tab))refreshSaved();
 };
 document.body.classList.add('watching');main.className='details';scrollTo(0,0);
 const box=el(main,'section','','detail'), screen=el(box,'div','','screen');
 const slot=el(screen,'div','','slot');
 const loader=el(slot,'span','Ouverture du lecteur…','opening');
 const control=el(screen,'div','','transport');
 const back=action(control,'','back',goBack,'back');back.setAttribute('aria-label','Retour');
 const rewind=btn(control,'−10',()=>send('rewind'));
 const toggle=btn(control,'▶',()=>session?send('toggle'):play(0,true),'cta');
 const forward=btn(control,'+10',()=>send('forward'));
 const counter=el(control,'small','00:00','counter');
 const full=action(control,'','full',()=>send('full'));
 for(const [b,t] of [[toggle,'Lecture ou pause'],[rewind,'Reculer de 10 secondes'],[forward,'Avancer de 10 secondes'],[full,'Plein écran']])b.setAttribute('aria-label',t);
 const timeline=el(screen,'div','','timeline'),progress=el(timeline,'span');
 const copy=el(box,'div','','info');
 const heading=el(copy,'div','','heading');
 const poster=el(heading,'div','','mini');art(poster,x);
 const head=el(heading,'div');el(head,'h1',x.title);
 const sub=el(head,'small');
 const tags=el(copy,'div','','badges');
 for(const t of [x.year,x.quality,x.language&&(x.id===direct.documentary.id?'VF':x.language+' · catalogue')].filter(Boolean))el(tags,'span',t);
 const episodes=el(copy,'div','','wrap epControls');
 const actions=el(copy,'div','','actions');
 const starred=()=>local('saved').some(t=>sameTitle(t,x));
 const star=btn(actions,'',()=>{remember('saved',x,starred());drawStar()});
 function drawStar(){star.textContent=starred()?'✓ Ma liste':'+ Ma liste';star.setAttribute('aria-label',starred()?'Retirer de ma liste':'Ajouter à ma liste')}
 drawStar();
 const source=btn(actions,'Sources',choose,'sources');
 const options=btn(actions,'Options',menu);
 const status=el(copy,'div','Recherche du lecteur…','note');
 const summary=el(copy,'section','','description');
 const stored=availability.enabled()?availability.episode(x):historyItem('episodes',x)||historyItem('recent',x)||{};
 let season=stored.season||x.part||1,num=stored.num||1,tracks=[],sb,eb,next,reader,list=[],session=0,timer=0,attempt=0,automatic=true,played=false,position=0,total=0;
 let memo=Date.now(),waiting=true,closed=false;
 function send(cmd){if(session)Ox.command(session,cmd)}
 function align(){
   if(closed||!session)return;
   const r=slot.getBoundingClientRect();
   if(r.width&&r.height)Ox.position(session,Math.max(0,r.left)/innerWidth,Math.max(0,r.top)/innerHeight,r.width/innerWidth,r.height/innerHeight);
 }
 function record(force){
   if(!played)return;
   if(!force&&Date.now()-memo<5000)return;
   memo=Date.now();
   remember('recent',Object.assign({},x,{season,num,position,total,source:reader.name}));
 }
 function sync(){
   sub.textContent=x.series?'Saison '+season+'  ·  Épisode '+num:(x.anime?'Film animé':'Film');
   if(x.series){
     const seasonInfo=animated&&frAnime.get(x)&&frAnime.get(x).seasons.find(t=>t.season===season);
     const episodeInfo=seasonInfo&&seasonInfo.episodes.find(e=>e.num===num);
     const displayNum=episodeInfo&&episodeInfo.actual||num;
     if(seasonInfo)sub.textContent=seasonInfo.label+'  ·  Épisode '+displayNum;
     sb.textContent=(seasonInfo?seasonInfo.label:'Saison '+season)+'  ▾';eb.textContent='Épisode '+displayNum+'  ▾';
     next.hidden=!following();
   }
 }
 let preference='auto',spoken='VF',languageCheck=0;
 function choices(){
   const all=direct.sources(x);
   automatic=preference==='auto';
   return automatic?direct.automatic(all,spoken):all.filter(p=>p.name===preference);
 }
 const failedHosts=new Set(),rejected=new Map();
 let quality=null,choiceSeq=0;
 let serverRef='';
 async function play(index=0,keep=false,continueHosts=false){
   if(!continueHosts){failedHosts.clear();rejected.clear()}
   quality=null;
   serverRef='';
   if(closed||generation!==id)return;
   clearTimeout(timer);waiting=false;record(true);send('close');
   if(!keep){
     const prior=historyItem('recent',x,t=>!x.series||t.season===season&&t.num===num);
     position=prior&&prior.position||0;total=prior&&prior.total||0;
     if(total>0&&position>=total-8)position=0;
   }
   list=choices();attempt=index;reader=list[index];played=false;
   if(x.series)remember('episodes',{id:x.id,series:true,title:x.title,year:x.year,season,num});
   sync();session=++serial;
   const ticket=session,active=()=>!closed&&generation===id&&session===ticket;
   progress.style.width=(total?Math.min(100,position*100/total):0)+'%';
   counter.textContent=stamp(position);toggle.textContent='▶';
   loader.textContent='Recherche du flux…';loader.hidden=false;
   status.textContent=reader.name+'  ·  Vérification de la vidéo…';
   const read=async(kind,path)=>{
     if(!active())throw Error('Fiche fermée');
     const value=await direct.request(kind,path);
     if(!active())throw Error('Fiche fermée');
     return value;
   };
   timer=setTimeout(()=>{if(active())event(ticket,'error')},animated?35000:20000);
   try{
     const found=(numbers,merge=false)=>{
       if(!active()||!x.fsSeasons||!numbers.length)return;
       if(merge)numbers=[...new Set(numbers.concat(tracks.filter(t=>t.season===season).map(t=>t.num)))];
       tracks=tracks.filter(t=>t.season!==season).concat(numbers.map(n=>({season,num:n}))).sort((a,b)=>a.season-b.season||a.num-b.num);
       sync();
     };
     read.rejected=rejected;
     read.quality=(v,i,n,multi,master,entry,offers)=>{if(active())quality={v,i,n,multi,master,entry,offers}};
     const checked=availability.enabled()&&!index&&!continueHosts&&availability.cached(x,{season,num},spoken);
     const hit=checked&&checked.passed.get(automatic?checked.selected:preference);
     let url;
     if(hit){
       url=hit.url;reader.display=hit.label;serverRef=hit.ref||'';
       if(hit.v&&hit.v.height)read.quality(hit.v,hit.i,hit.n,hit.multi,hit.master,hit.entry,hit.offers);
       found(checked.numbers,true);
     }else{
       url=await reader.get(x,{season,num,language:spoken,found,skip:failedHosts,deep:true},read,(label,ref)=>{if(active()){reader.display=reader.name==='Automatique'||label.startsWith(reader.name+' · ')?label:reader.name+' · '+label;serverRef=ref||''}});
     }
     if(!active())return;
     clearTimeout(timer);timer=setTimeout(()=>{if(active()&&!played)event(ticket,'error')},75500);
     status.textContent=(reader.display||reader.name)+'  ·  Démarrage du lecteur Android…';
     loader.textContent='Chargement…';
     if(quality&&quality.multi&&quality.v.width&&quality.v.height&&typeof Ox.watchQuality==='function'){
       Ox.watchQuality(url,ticket,position,quality.v.width,quality.v.height);
     }else Ox.watch(url,ticket,position);
     align();requestAnimationFrame(align);
     if(!picker.hidden)send('hide');
   }catch(_){if(active())event(ticket,'error')}
 }
 function event(seq,state,pos,duration,paused,width,height){
   if(closed||!seq||seq!==session)return;
   if(state==='error'||state==='codecerror')availability.forget(x,{season,num},spoken);
   if(state==='small'){if(picker.hidden)focusOn(full);return}
   if(state==='menu'){menu();return}
   // Si le décodeur refuse cette résolution, contrôler la suivante de la même liste.
   if((state==='error'||state==='codecerror')&&!played&&quality&&quality.master&&quality.i+1<quality.n&&
      (rejected.has(quality.master)||rejected.size<3)&&quality.i<7){
     rejected.set(quality.master,quality.i+1);
     play(attempt,true,true);return;
   }
   const fromCoflix=preference==='Coflix'||(reader.display||'').startsWith('Coflix · ');
   const fromNakios=preference==='Nakios'||(reader.display||'').startsWith('Nakios · ');
   if((state==='error'||state==='codecerror')&&(automatic||fromCoflix||fromNakios)&&serverRef&&
       (!played||fromCoflix||fromNakios)&&failedHosts.size<(fromCoflix?12:fromNakios?4:2)&&!failedHosts.has(serverRef)){
     failedHosts.add(serverRef);
     play(attempt,true,true);return;
   }
   if((state==='error'||state==='codecerror')&&(preference==='Coflix'||preference==='Nakios')){
     preference='auto';play(0,true,true);return;
   }
   if(state==='codecerror'&&automatic&&!played&&attempt+1<list.length){play(attempt+1,true);return}
   if(state==='audioerror'||state==='codecerror'){
     clearTimeout(timer);record(true);send('close');session=0;
     loader.textContent=state==='audioerror'?'Sortie audio indisponible':'Format vidéo non pris en charge';loader.hidden=false;
     status.textContent=state==='audioerror'?'Vérifie la sortie audio de ta TV puis réessaie.':'Choisis une autre source pour ce titre.';
     if(picker.hidden)focusOn(source);return;
   }
   if(state==='error'){
     clearTimeout(timer);send('close');session=0;
     if(automatic&&attempt+1<list.length){
       play(attempt+1,true);
     }else{
       record(true);
       if(availability.enabled()){
         closePicker();goBack();removeUnavailable(x);return;
       }
       loader.textContent='Flux direct indisponible';loader.hidden=false;
       status.textContent='Aucun flux accessible. Choisis une source ou réessaie plus tard.';
       if(picker.hidden)focusOn(source);
     }
     return;
   }
   if(!['video','ended'].includes(state))return;
   clearTimeout(timer);loader.hidden=true;
   if(!paused||pos>0)played=true;
   if(played){position=pos;total=duration;record(state==='ended')}
   toggle.textContent=paused?'▶':'Ⅱ';
   counter.textContent=stamp(pos)+(duration?' / '+stamp(duration):'');
   progress.style.width=(duration?Math.min(100,pos*100/duration):0)+'%';
   if(width>0&&height>0)reader.resolution=width+'×'+height;
   status.textContent=(reader.display||reader.name)+(reader.resolution?'  ·  '+reader.resolution:'')+'  ·  '+(state==='ended'?'Terminé':paused?'En pause':'En lecture');
   if(state==='ended'&&x.series&&following()&&local('chain','no')==='yes')change(following());
 }
 async function choose(){
   let all=direct.sources(x);
   if(availability.enabled()){
     const before=session;
     const last=availability.cached(x,{season,num},spoken);
     if(!last)checking('Contrôle des sources en cours…');
     const result=last||await availability.verify(x,{season,num},spoken,true,true);
     if(closed||before!==session)return;
     if(!result){checking('Aucune autre source confirmée.');return}
     all=all.filter(r=>result.passed.has(r.name));
   }
   const checked=availability.cached(x,{season,num},spoken);
   const coflix=checked&&checked.passed.get('Coflix');
   const mz=checked&&checked.passed.get('Moviez'),ml=checked&&checked.passed.get('MovieLand');
   if(mz&&ml&&mz.ref===ml.ref)all=all.filter(r=>r.name!=='MovieLand');
   const fs=checked&&checked.passed.get('FrenchStream'),nk=checked&&checked.passed.get('Nakios');
   const common=fs&&nk&&fs.ref&&nk.ref&&(fs.ref===nk.ref||fs.url&&fs.url===nk.url||
     /^https:\/\/uqload\.(?:net|vc|cx|is)\/embed-/.test(fs.ref)&&/^https:\/\/uqload\.(?:net|vc|cx|is)\/embed-/.test(nk.ref)&&
     fs.ref.split('/').pop()===nk.ref.split('/').pop());
   if(common)all=all.filter(r=>r.name!=='Nakios');
   function sourceOption(r){
     const item=checked&&checked.passed.get(r.name),v=item&&item.v;
     const name=r.name==='Moviez'&&mz&&ml&&mz.ref===ml.ref?'Moviez · MovieLand':
       r.name==='FrenchStream'&&common?'FrenchStream · Nakios':
       r.name==='Nakios'&&nk?nk.label:
       r.name==='Coflix'&&coflix?coflix.label:r.name==='VidMoLy'?'VidMoLy · Anime-Sama':
       r.name==='UQLoad'?'UQLoad · Anime-Sama':r.name==='MoonGetter'?'UQLoad · FrenchStream':
       r.name==='MaxStream'?'MaxStream · liens directs':r.name;
     const size=v&&v.width>0&&v.height>0?' · '+v.width+'×'+v.height:'';
     return {value:r.name,name:name+size};
   }
   pick(source,'Sources directes',[{value:'auto',name:'Automatique'},...(availability.enabled()?[{value:'scan',name:'Vérifier toutes les sources'}]:[]),...all.map(sourceOption)],preference,name=>{
     if(name==='scan'){
       const before=session;
       checking('Contrôle des sources en cours…');
       availability.verify(x,{season,num},spoken,true,true).then(value=>{
         if(closed||session!==before)return;
         if(value)choose();else checking('Aucune autre source confirmée.');
       });
       return;
     }
     preference=name;if(name==='Ravpaz'||name==='Webflix'||name==='Streamzo'&&!['VF','VOSTFR'].includes(spoken))spoken='VF';play(0,true);focusOn(toggle);
   });
 }
 function showQualities(){
   const q=quality,values=direct.qualityOptions(q);
   const one=values.length<=1;
   if(one){
     const size=reader&&reader.resolution;
     pick(options,'Qualité vidéo',[{value:'back',name:size?'Seule qualité annoncée · '+size:session&&!played?'Qualités en cours de recherche…':'Aucune autre qualité annoncée'},{value:'sources',name:'Changer de source'}],'back',v=>{if(v==='sources')choose()});
     return;
   }
   const automaticQuality={value:'auto',name:'Auto · meilleure disponible'};
   pick(options,'Qualité vidéo',[automaticQuality,...values],q.manual||'auto',value=>switchQuality(q,value));
 }
 async function switchQuality(q,value){
   if(!q||!session||q!==quality||closed)return;
   const before=session,seq=++choiceSeq;
   const valid=()=>!closed&&session===before&&quality===q&&seq===choiceSeq;
   focusOn(toggle);
   const target=value==='auto'?q.offers[0]:q.offers.find(t=>t.width+'x'+t.height===value);
   if(!target)return;
   if(q.v.width===target.width&&q.v.height===target.height){
     q.manual=value;return;
   }
   let next;
   const read=async(k,path)=>{if(!valid())throw Error('Changement annulé');return direct.request(k,path)};
   if(value!=='auto')read.only=value;
   read.quality=(v,i,n,multi,master,entry,offers)=>{next={v,i,n,multi,master,entry,offers,manual:value}};
   status.textContent='Vérification de la qualité…';
   try{
     const url=await direct.inspect(q.entry,read);
     if(!valid())return;
     if(!next||next.master!==q.master)throw Error('Piste indisponible');
     record(true);clearTimeout(timer);rejected.clear();
     quality=next;session=++serial;played=false;reader.resolution='';
     const ticket=session;
     const w=next.multi?next.v.width:0,h=next.multi?next.v.height:0;
     loader.hidden=false;loader.textContent='Changement de qualité…';
     status.textContent=(reader.display||reader.name)+'  ·  '+next.v.height+'p demandée';
     timer=setTimeout(()=>{if(session===ticket&&!played)event(ticket,'error')},75500);
     if(typeof Ox.switchQuality==='function')Ox.switchQuality(before,url,ticket,position,w,h);
     else if(w&&h&&typeof Ox.watchQuality==='function')Ox.watchQuality(url,ticket,position,w,h);
     else Ox.watch(url,ticket,position);
     align();requestAnimationFrame(align);
     if(!picker.hidden)send('hide');
   }catch(_){
     if(valid()){
       pick(options,'Qualité indisponible',[{value:'keep',name:'Garder la qualité actuelle'},{value:'source',name:'Changer de source'}],'keep',v=>{if(v==='source')choose()});
     }
   }
 }
 function menu(){
   const chain=local('chain','no')==='yes';
   const entries=[['full','Plein écran'],['captions','Sous-titres'],['restart','Recommencer'],['source','Changer de source'],['retry','Recharger']];
   if(x.id!==direct.documentary.id&&!x.id.startsWith('arte-'))entries.splice(1,0,['lang','Langue · '+(spoken==='VF'?'VF puis VOSTFR':spoken)]);
   entries.splice(1,0,['quality','Qualité · '+(quality&&quality.manual&&quality.manual!=='auto'?quality.v.height+'p':'Auto')]);
   if(x.series)entries.push(['chain','Épisode suivant auto  ·  '+(chain?'Oui':'Non')]);
   pick(options,'Commandes',entries.map(([value,name])=>({name,value})),'full',cmd=>{
     if(cmd==='source')choose();
     else if(cmd==='quality')showQualities();
     else if(cmd==='lang')pick(options,'Langue de lecture',[
       {value:'VF',name:'VF puis VOSTFR'},{value:'VFF',name:'Français de France · VFF'},{value:'VFQ',name:'Français du Québec · VFQ'},{value:'VOSTFR',name:'Version originale · VOSTFR'}
     ],spoken,async lang=>{
       if(lang===spoken&&!languageCheck)return;
       if(availability.enabled()){
         const at=++changeTicket,before=session;
         languageCheck=at;
         send('holdLanguage');
         const progress=el(document.body,'div','Vérification de la langue…','checkNotice languageCheck');
         let ok=null;
         try{
           ok=availability.cached(x,{season,num},lang)||await availability.verify(x,{season,num},lang,true,false,false,true);
         }catch(_){}finally{progress.remove()}
         if(languageCheck!==at)return;
         languageCheck=0;
         if(closed||session!==before)return;
         if(at!==changeTicket||!ok){
           send('restoreLanguage');
           if(at===changeTicket)checking('Aucun flux confirmé dans cette langue.');
           return;
         }
         preference='auto';
       }
       spoken=lang;if(['Ravpaz','Webflix','Streamzo','MovieLand'].includes(preference))preference='auto';play(0,true);focusOn(toggle)});
     else if(cmd==='retry')play(0,true);
     else if(cmd==='chain')save('chain',chain?'no':'yes');
     else send(cmd);
   });
 }
 function following(){return tracks.find(t=>t.season>season||t.season===season&&t.num>num)}
 let changeTicket=0;
 async function change(t){
   if(!t)return;
   if(availability.enabled()){
     const at=++changeTicket;
     checking('Vérification de l’épisode '+t.num+'…');
     const ok=await availability.verify(x,t,spoken);
     if(closed||at!==changeTicket)return;
     if(!ok){checking('Épisode indisponible. Lecture actuelle conservée.');return}
     if(!ok.passed.has(preference))preference='auto';
   }
   record(true);played=false;season=t.season;num=t.num;play();focusOn(toggle);
 }
 const range=n=>Array.from({length:n},(_,i)=>i+1);
 const items=(xs,label)=>xs.map(n=>({value:n,name:label+' '+n}));
 if(x.series){
   sb=btn(episodes,'',()=>{
     const available=Array.from(new Set(tracks.map(t=>t.season)));
     pick(sb,'Saison',animated&&frAnime.get(x)?frAnime.get(x).seasons.map(t=>({value:t.season,name:t.label})):items(available.length?available:range(60),'Saison'),season,n=>change(tracks.find(t=>t.season===n)||{season:n,num:1}));
   });
   eb=btn(episodes,'',()=>{
     const ns=tracks.filter(t=>t.season===season).map(t=>t.num);
     const series=animated&&frAnime.get(x)&&frAnime.get(x).seasons.find(t=>t.season===season);
     const entries=x.id.startsWith('arte-')?tracks.map(t=>({value:t.num,name:'Épisode '+t.num+(t.label?' · '+t.label:'')})):series?series.episodes.map(e=>({value:e.num,name:'Épisode '+(e.actual||e.num)})):items(ns.length?ns:range(250),'Épisode');
     pick(eb,'Épisode',entries,num,n=>change({season,num:n}));
   });
   next=btn(episodes,'Suivant ›',()=>change(following()));
 }
 movie={event,align,send,close(){closed=true;clearTimeout(timer);record(true);send('close');document.querySelectorAll('.languageCheck').forEach(n=>n.remove())}};
 sync();focusOn(toggle);
 if(animated){
   const startAnime=()=>{
     if(closed||generation!==id)return;
     const info=frAnime.get(x);
     if(!info){loader.textContent='Fiche indisponible';status.textContent='Actualise la rubrique Animés.';return}
     if(!info.seasons.length){loader.textContent='Aucun épisode annoncé';status.textContent='Les lecteurs ne sont pas encore référencés.';episodes.hidden=true;toggle.disabled=true;source.disabled=true;options.disabled=true;focusOn(star);return}
     tracks=info.seasons.flatMap?info.seasons.flatMap(s=>s.episodes.map(e=>({season:s.season,num:e.num}))):[].concat(...info.seasons.map(s=>s.episodes.map(e=>({season:s.season,num:e.num}))));
     if(!tracks.some(t=>t.season===season&&t.num===num)){season=tracks[0].season;num=tracks[0].num}
     if(info.aliases.length>1)el(summary,'p',info.aliases.filter(t=>t!==x.title).slice(0,2).join(' · '));
     sync();play();
   };
   if(frAnime.get(x))startAnime();else frAnime.load().then(startAnime).catch(()=>{loader.textContent='Catalogue indisponible';status.textContent='FRAnime ne répond pas.'});
   return;
 }
 if(x.id.startsWith('arte-')){
   if(x.summary){el(summary,'h2','Synopsis');el(summary,'p',x.summary)}
   if(!x.series){play();return}
   direct.arte.episodes(x).then(rows=>{
     if(closed||id!==generation)return;
     tracks=rows;
     if(!tracks.some(t=>t.season===season&&t.num===num)){season=1;num=1}
     sync();play();
   }).catch(()=>{if(!closed){status.textContent='Épisodes ARTE indisponibles pour le moment.';loader.hidden=true}});
   return;
 }
 if(x.id.startsWith('fs-')){
   if(x.series&&x.fsSeasons){
    tracks=Object.keys(x.fsSeasons).map(n=>({season:Number(n),num:1}));
    if(!x.fsSeasons[season]){season=x.part||1;num=1}
   }
   play();return;
 }
 if(x.id===direct.documentary.id||x.id.startsWith('rav-')){
   if(x.id===direct.documentary.id){el(summary,'h2','Synopsis');el(summary,'p',direct.documentary.summary)}
   if(x.series)tracks=range(x.episodeCount||1).map(n=>({season:x.part||1,num:n}));
   play();return;
 }
 if(x.id.startsWith('meta-')){
   play();
   direct.vod.detail(x).then(d=>{
     if(closed||id!==generation)return;
     if(d.summary){el(summary,'h2','Synopsis');el(summary,'p',d.summary)}
     if(d.tracks.length){tracks=d.tracks;sync()}
   }).catch(()=>{});
   return;
 }
 if(x.series&&!availability.enabled())timer=setTimeout(()=>play(),1200);else play();
 catalog.load({op:'detail',id:x.id},request).then(d=>{
   if(id!==generation)return;
   if(d.genre)el(tags,'span',d.genre);
   if(d.runtime)el(tags,'span',d.runtime);
   if(d.trailer)btn(copy,'Bande-annonce ↗',()=>Ox.trailer(d.trailer),'trailer');
   if(d.summary){el(summary,'h2','Synopsis');el(summary,'p',d.summary)}
   if(d.cast&&d.cast.length){
     el(summary,'h2','Distribution');
     const members=el(summary,'div','','members');
     for(const actor of d.cast){
       const person=el(members,'div');art(person,actor);el(person,'small',actor.name);
     }
   }
   if(d.trailer)copy.insertBefore(copy.querySelector('.trailer'),summary);
 }).catch(()=>{});
 if(!x.series)return;
 catalog.load({op:'tracks',id:x.id},request).then(d=>{
   if(closed||id!==generation)return;
   tracks=d.tracks;
   if(waiting&&x.series&&tracks.length&&!tracks.some(t=>t.season===season&&t.num===num)){
     season=tracks[0].season;num=tracks[0].num;
   }
   sync();
   if(waiting)play();
 }).catch(()=>{if(waiting&&!closed)play()});
}
function markCached(){
 const box=el(main,'div','','cache');
 el(box,'small','Dernière sélection enregistrée');
 btn(box,'Actualiser',()=>visit(tab));
}
function tvPage(id){
 const bar=el(main,'div','','wrap');
 const menu=seed['tv-arabic'].menu;
 const groups=[{key:'france',name:'France'},...menu];
 const regionName=groups.find(g=>g.key===region).name;
 const select=action(bar,regionName,'down',()=>pick(select,'Pays et rubriques',groups.map(g=>({value:g.key,name:g.name})),region,v=>{region=v;tvFavorite=false;visit('tv',true)}));
 btn(bar,tvFavorite?'Toutes les chaînes':'Mes chaînes',()=>{tvFavorite=!tvFavorite;visit('tv',true)});
 btn(bar,'Liste M3U',()=>Ox.library());
 const status=el(main,'div','','meta'), grid=el(main,'div','','channels');
 const key=region==='france'?'arabic':region, cache='tv-'+key;
 function fill(data,cached){
  if(generation!==id)return;
  const before=grid.contains(document.activeElement)?document.activeElement.dataset.station:'';
  const list=tvFavorite?local('stations'):region==='france'?data.france:data.channels;
  status.textContent=list.length+' chaîne'+(list.length===1?'':'s')+'  ·  Elahmad'+(cached&&!tvFavorite?'  ·  Liste enregistrée':'');
  if(!list.length)status.textContent=tvFavorite?'Ajoute une chaîne à tes favoris avec le bouton étoile.':'Aucune chaîne disponible.';
  grid.textContent='';
  for(const c of list){
   const row=el(grid,'div','','station line');
   const b=btn(row,c.title,()=>{
     const play=index=>Ox.play(c.pages[index],c.title);
     if(c.pages.length===1)play(0);
     else pick(b,c.title,c.pages.map((_,i)=>({name:'Source '+(i+1),value:i})),0,play);
   },'tune');
   b.dataset.station=c.title;
   const starred=()=>local('stations').some(s=>s.id===c.pages[0]);
   const star=btn(row,starred()?'★':'☆',()=>{
    remember('stations',Object.assign({},c,{id:c.pages[0]}),starred());
    star.textContent=starred()?'★':'☆';
    if(tvFavorite){fill(data,cached);focusOn(grid.querySelector('button')||select)}
   },'star');
   star.dataset.station=c.title+'*';
   star.setAttribute('aria-label','Favori '+c.title);
  }
  if(before)focusOn(Array.from(grid.querySelectorAll('button')).find(b=>b.dataset.station===before)||select);
 }
 fill(local(cache,seed[cache]||{channels:[],france:[]}),true);focusOn(select);
 if(!tvFavorite)catalog.load({op:'channels',group:key},request).then(d=>{save(cache,d);fill(d,false)}).catch(()=>{});
}

let animeQuery='',animeFilter='all',animeSource='fr';
function animeControls(id){
 const bar=el(main,'div','','wrap animeNav');
 const fr=btn(bar,'FRAnime',()=>{animeSource='fr';visit('anime')},animeSource==='fr'?'cta':'');
 btn(bar,'Catalogue Ox',()=>{animeSource='ox';visit('anime')},animeSource==='ox'?'cta':'');
 if(animeSource!=='fr')return false;
 const form=el(main,'form','','line searchbox');
 const input=el(form,'input');input.placeholder='Rechercher dans FRAnime';input.maxLength=70;input.value=animeQuery;
 const search=el(form,'button','Chercher','cta');icon(search,'search');
 const filters=el(main,'div','','wrap animeNav');
 const label=el(main,'p','Chargement du catalogue FRAnime…','animeStatus');
 const container=el(main,'div','','content');
 const buttons=new Map();
 let ready=false;
 function draw(enter){
   if(!ready||id!==generation)return;
   for(const [key,b] of buttons){b.classList.toggle('cta',key===animeFilter);b.setAttribute('aria-pressed',String(key===animeFilter))}
   const data=frAnime.find(animeQuery,animeFilter);
   if(['all','movie'].includes(animeFilter)&&typeof direct.animationFilms==='function'){
     const norm=t=>String(t||'').toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g,'');
     const query=norm(animeQuery).replace(/[^a-z0-9]/g,'');
     if(query.length>1){
       const extras=direct.animationFilms().filter(t=>norm(t.title).replace(/[^a-z0-9]/g,'').includes(query));
       const seen=new Set(extras.map(t=>t.id));
       const kept=data.filter(t=>{const f=direct.linkedFilm(t);return !f||!seen.has(f.id)});
       data.splice(0,data.length,...kept.filter(t=>t.series&&!direct.linkedFilm(t)),...extras,...kept.filter(t=>!t.series||!!direct.linkedFilm(t)));
     }
   }
   const pin=['fra-50497','fra-11','fra-1555','fra-10740','fra-1376','fra-12','fra-42765','fra-244','fra-41370','fra-199','fra-4394','fra-13209','fra-43806','fra-513058774758','fra-11614'];
   if(!animeQuery)data.sort((a,b)=>(pin.includes(a.id)?pin.indexOf(a.id):999)-(pin.includes(b.id)?pin.indexOf(b.id):999));
   container.textContent='';
   label.textContent=data.length+' titre'+(data.length===1?'':'s')+' · Langues du catalogue, lecture selon les sources disponibles';
   if(!data.length){el(container,'p','Aucun résultat avec ces filtres.');if(enter)focusOn(input);return}
   const grid=el(container,'div','','grid');
   if(availability.enabled()){cardsInto(grid,data);return}
   let offset=0;
   const more=btn(container,'Afficher plus',()=>fill(true),'wide');
   function fill(focus){
     const first=offset;
     const chunk=data.slice(offset,offset+30);offset+=chunk.length;
     cardsInto(grid,chunk);more.hidden=offset>=data.length;
     if(focus)focusOn(grid.children[first]);
   }
   fill(enter);
 }
 form.onsubmit=e=>{e.preventDefault();animeQuery=input.value.trim();draw(true)};
 for(const [key,name] of [['all','Tous'],['vf','VF'],['vo','VO'],['movie','Films'],['series','Séries'],['adult','18+']]){
   const b=btn(filters,name,()=>{animeFilter=key;animeQuery=input.value.trim();draw(false)});
   buttons.set(key,b);
 }
 focusOn(fr);
 frAnime.load().then(()=>{ready=true;draw(false)}).catch(()=>{
   if(id!==generation)return;
   label.textContent='FRAnime est indisponible. Le catalogue Ox reste accessible.';
   btn(container,'Réessayer',()=>visit('anime'),'cta');
 });
 return true;
}

async function visit(k,legacy=false){
 if(movie)goBack();
 if(k==='more'){Ox.exit();return}
 if((k==='tv'||k==='sports')&&typeof Ox.live==='function'&&!legacy){Ox.live(k==='sports');return}
 if(k==='sports'){region='sports_live_tv';tvFavorite=false;k='tv'}
 if(k==='youtube'){Ox.youtube();return}
 if(k==='audio'){if(typeof OxMusic!=='undefined'){OxMusic.visit();return}Ox.audio();return}
 if(k==='library'){Ox.library();return}
 if(!Object.prototype.hasOwnProperty.call(tabs,k))k='home';
 const id=++generation;
 tab=k;restore=null;returnPoint=null;main.className='page '+k;main.textContent='';scrollTo(0,0);
 document.body.classList.remove('collection');
 for(const b of document.querySelectorAll('.mobile [data-key]'))b.classList.toggle('here',b.dataset.key===k);
 for(const b of nav.children){
  const on=b.dataset.key===k;
  b.className=on?'active':'';
  if(on)b.setAttribute('aria-current','page');else b.removeAttribute('aria-current');
 }
 if(k!=='home')el(main,'h1',tabs[k]);
 if(k==='tv'){tvPage(id);return}
 catalogTools(k);
 if(k==='anime'&&animeControls(id))return;
 if(k==='saved'||k==='recent'){
  const items=local(k);
  if(!items.length){el(main,'p',k==='saved'?'Ajoute un titre depuis sa fiche.':'Aucune lecture pour le moment.');focusOn(activeNav());return}
  cardsInto(el(main,'div','','grid'),items);
  if(k==='recent')btn(main,'Effacer l’historique',()=>{save(k,[]);visit(k)},'wide');
  enterContent();return;
 }
 if(k==='search'){
  const f=el(main,'form','','line searchbox'),i=el(f,'input');
  i.placeholder='Titre du film ou de la série';i.value=query;i.maxLength=70;i.minLength=2;i.required=true;
  const submit=el(f,'button','Chercher','cta');icon(submit,'search');
  f.onsubmit=e=>{e.preventDefault();query=i.value.trim();if(query.length>=2)visit(k)};
  if(query.length<2){focusOn(i);return}
 }
 let grid=null;
 let selected=local('page-'+k,seed[k]);
 if(k==='search'){
  const norm=t=>t.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g,'');
  const seen=new Set(),items=[];
  for(const x of local('arte-films',[]).concat(local('arte-series',[]))){
    if(!seen.has(x.id)&&norm(x.title).includes(norm(query))){seen.add(x.id);items.push(x)}
  }
  for(const name of ['films','series','anime'])for(const x of local('page-'+name,seed[name]).items){
   if(!seen.has(x.id)&&norm(x.title).includes(norm(query))){seen.add(x.id);items.push(x)}
  }
  for(const x of direct.selection())if(!seen.has(x.id)&&norm(x.title).includes(norm(query)))items.unshift(x);
  selected={items};
 }
 const holder=el(main,'div','','content');
 function draw(d){
   holder.textContent='';
   if(k==='home'){
    const titles={films:'Nouveautés cinéma',series:'Nouveaux épisodes',popular:'Séries TV populaires',anime:'Derniers animés'};
    const seenAnime=new Set();
    const rows=d.rows.map(row=>({...row,items:row.items.filter(x=>{
      const key=frAnime.identity(x);
      if(!key.startsWith('fra-')&&!frAnime.candidate(x))return true;
      if(seenAnime.has(key))return false;
      seenAnime.add(key);return true;
    })})).filter(r=>r.items.length);
    if(!rows.length)return;
    const hero=el(holder,'div','','spotlight');
    const offer=x=>{if(!hero.firstChild)showcase(hero,[{items:[x]}]);else hero.firstChild.offer(x)};
    if(!availability.enabled())showcase(hero,rows);
    resumeRow(el(holder,'div','','resumeRow'));
    rowOf(holder,'Lecture directe',direct.selection(),'',offer);
    for(const row of rows)rowOf(holder,titles[row.key]||'Sélection',row.items,'',offer);
   }else{
    grid=el(holder,'div','','grid');cardsInto(grid,d.items);
    if(!d.items.length)el(holder,'p','Aucun résultat dans cette sélection.');
    if(d.more)more(2);
   }
 }
 function more(n){
   const current=grid,auto=!!current.nextPage;
   const b=btn(holder,'Afficher plus',load,'wide');
   async function load(){
     if(b.disabled)return;
     b.disabled=true;b.textContent='Chargement…';
     try{
       const d=await catalog.load({op:k,page:n,q:query},request);
       if(!holder.contains(b)||grid!==current)return;
       const at=current.children.length;
       const seen=new Set(Array.from(current.children,c=>frAnime.identity(c.oxItem)));
       const rows=d.items.filter(x=>!seen.has(frAnime.identity(x)));
       cardsInto(current,rows);b.remove();
       if(d.more&&rows.length)more(n+1);
       if(!auto)focusOn(current.children[at]||current.lastElementChild);
     }catch(_){
       b.disabled=false;b.hidden=false;b.textContent='Page indisponible · Réessayer';
       if(!auto)focusOn(b);
     }
   }
   if(auto){b.hidden=true;current.nextPage(load)}
 }
 draw(selected);
 if(!candidatesIn(main).length)focusOn(activeNav());else enterContent();
 try{
   let fresh;
   if(k==='search'){
     const q=query;
     const indexed=fetch('indices/find/'+encodeURIComponent(q),{cache:'no-store'}).then(r=>r.json()).catch(()=>[]);
     const meta=Promise.race([direct.vod.search(q).catch(()=>[]),new Promise(resolve=>setTimeout(()=>resolve([]),3500))]);
     const network=Promise.all([direct.frenchSearch(q).catch(()=>[]),direct.search(q).catch(()=>[]),catalog.load({op:k,page:1,q},request).catch(()=>selected)]);
     const series=frAnime.load().then(()=>frAnime.find(q).slice(0,20)).catch(()=>[]);
     const addAnime=(entries,list)=>{
       const key=t=>String(t).toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g,'').trim();
       const primary=entries.filter(a=>key(a.title)===key(q)||key(a.title).startsWith(key(q)+' ')&&a.series);
       const result=primary.slice();
       for(const entry of list.concat(entries)){
         if(!result.some(a=>a.id===entry.id))result.push(entry);
       }
       return frAnime.unique(result);
     };
     const incoming=await Promise.race([series,new Promise(done=>setTimeout(()=>done(null),1800))]);
     const [fr,matches,page]=await network;
     const films=typeof direct.animationFilms==='function'?direct.animationFilms().filter(x=>x.title.toLowerCase().includes(q.toLowerCase())):[];
     const regular=fr.concat(films,matches.map(r=>r.item));
     const items=addAnime(incoming||[],regular);
     if(!incoming)series.then(entries=>{
       if(id!==generation||!entries.length)return;
       const picked=holder.contains(document.activeElement)?document.activeElement.closest('.card'):null;
       const before=picked&&picked.oxItem;
       draw(Object.assign({},page,{items:addAnime(entries,items)}));
       if(before)focusOn(Array.from(holder.querySelectorAll('.card')).find(b=>sameTitle(b.oxItem,before))||holder.querySelector('.card'));
     });
     for(const x of selected.items.concat(page.items,await indexed)){
       if(x.indexed&&items.some(y=>String(y.tmdb)===String(x.tmdb)&&!!x.series===!!y.series))continue;
       if(!items.some(y=>x.id===y.id||x.title===y.title&&x.year===y.year&&x.series===y.series))items.push(x);
     }
     direct.vod.merge(items,await meta);
     for(const x of local('arte-films',[]).concat(local('arte-series',[]))){
       if(arteSearchKey(x.title).includes(arteSearchKey(q))&&!items.some(y=>y.id===x.id))items.push(x);
     }
     fresh=Object.assign({},page,{items:frAnime.unique(items)});
   }else fresh=await firstPage(k);
   if(id!==generation)return;
   const focused=document.activeElement,wasMain=holder.contains(focused);
   const at=candidatesIn(holder).indexOf(focused);
   if(!wasMain||at<1&&!focused.classList.contains('card')&&!focused.closest('.hero')||k==='search'){
     draw(fresh);
     if(wasMain||k==='search'&&focused===document.body)focusOn(candidatesIn(holder)[Math.max(0,at)]||activeNav());
   }
 }catch(e){if(id===generation)markCached()}
}
const firstPages=new Map();
function firstPage(k){
 if(!firstPages.has(k)){
   const pending=catalog.load({op:k,page:1,q:''},request).then(data=>{
     if(k==='home'||data.items&&data.items.length)save('page-'+k,data);
     return data;
   }).finally(()=>firstPages.delete(k));
   firstPages.set(k,pending);
 }
 return firstPages.get(k);
}
async function refreshIndexes(force=false){
 // Les fiches et les URL temporaires de lecture restent chargées à la demande.
 try{
   await frAnime.load(force);
   for(const k of ['recent','saved']){
     const rows=local(k);
     for(const x of rows)aliasIds.set(x.id,frAnime.identity(x));
     const reduced=frAnime.unique(rows);
     if(reduced.length!==rows.length)save(k,reduced);
   }
   if(!movie&&!restore&&tab==='home')refreshSaved();
 }catch(_){}
}
async function refreshPages(){
 for(const section of ['films','series','anime']){
   try{await firstPage(section)}catch(_){}
 }
}
function foregroundRefresh(){
 direct.coflix.clear();
 refreshIndexes(true);
 firstPage('home').catch(()=>{});
 refreshPages();
}
async function boot(){
 for(const [key,name] of Object.entries(tabs)){
  const b=action(nav,name,key,()=>visit(key));
  b.dataset.key=key;
 }
 mobileBars();
 seed=await (await fetch('snapshot.json')).json();
 Ox.loaded();
 const initial=Ox.section();
 const opening=visit(initial,true);
 for(const kind of ['films','series'])arteSelection(kind).catch(()=>{});
 refreshIndexes();
 if(initial==='home')setTimeout(refreshPages,700);
 await opening;
}
boot().catch(()=>{main.textContent='';el(main,'h2','Catalogue indisponible');btn(main,'Retour à l’accueil',()=>Ox.exit()).focus()});
