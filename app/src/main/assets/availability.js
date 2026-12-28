'use strict';
// Mémoire de la page uniquement. Ne jamais enregistrer une URL de lecture dans le catalogue.
const availability=(()=>{
 const recent=new Map(),pending=new Map(),jobs=[];
 let running=0;
 const enabled=()=>local('catalogMode','verified')!=='all';
 const key=(x,t,lang)=>JSON.stringify([frAnime.identity(x),t.season,t.num,lang]);
 function episode(x){
   const prior=historyItem('episodes',x)||historyItem('recent',x)||{};
   let season=prior.season||x.part||1,num=prior.num||1;
   const anime=frAnime.get(x);
   if(anime&&anime.seasons.length&&!anime.seasons.some(s=>s.season===season&&s.episodes.some(e=>e.num===num))){
     const s=anime.seasons.find(v=>v.episodes.length);
     if(s){season=s.season;num=s.episodes[0].num}
   }else if(x.fsSeasons&&!x.fsSeasons[season]){season=x.part||1;num=1}
   return {season,num};
 }
 function forget(x,t,lang){recent.delete(key(x,t,lang))}
 function cached(x,t,lang){
   const r=recent.get(key(x,t,lang));
   return r&&Date.now()<r.until?r.value:null;
 }
 async function verify(x,t,lang='VF',force=false,manual=false,grid=false,switching=false){
   const k=key(x,t,lang),now=Date.now();
   for(const [id,r] of recent)if(r.until<=now)recent.delete(id);
   if(!force&&recent.has(k))return recent.get(k).value;
   if(pending.has(k)){
     const job=pending.get(k);
     return grid?job.preview:job.final;
   }
   const waitHD=!manual&&!x.anime&&!String(x.id).startsWith('fra-');
   let previewReady;
   const first=waitHD&&grid?new Promise(resolve=>{previewReady=()=>resolve(true)}):null;
   const p=(async()=>{
     const all=direct.sources(x).filter(v=>(manual||!v.manual)&&(lang==='VF'||!['Ravpaz','Webflix'].includes(v.name)));
     const passed=new Map(),numbers=new Set();
     let active=true,timer,selected;
     const read=async(kind,path)=>{
       if(!active)throw Error('Contrôle terminé');
       const data=await direct.request(kind,path);
       if(!active)throw Error('Contrôle terminé');
       return data;
     };
     read.confirm=(name,item)=>{if(active)passed.set(name,item)};
     read.selected=name=>{selected=name};
     read.window=manual?5000:2100;
     // Un changement de langue explicite peut arriver en plein décodage.
     // Ne pas prolonger les tâches de fond ni le chargement de la grille.
     const budget=switching?45000:21000;
     read.deadline=now+budget-500;
     if(waitHD){read.waitHD=2900;read.preview=previewReady}
     const ep={...t,deep:manual,language:lang,skip:new Set(),found:ns=>ns.forEach(n=>numbers.add(n))};
     let result=null;
     try{
       const value=await Promise.race([direct.preferred(all).get(x,ep,read),
         new Promise(resolve=>{timer=setTimeout(()=>resolve(null),budget)})]);
       if(value&&passed.has(selected))result={passed,selected,numbers:[...numbers]};
     }catch(_){}finally{active=false;clearTimeout(timer)}
     if(recent.size>=160)recent.delete(recent.keys().next().value);
     recent.set(k,{until:Date.now()+(result?90000:20000),value:result});
     return result;
   })();
   // Un clic sur la fiche rejoint le contrôle en cours, sans seconde requête.
   const final=p.finally(()=>pending.delete(k));
   const preview=first?Promise.race([first,final]):final;
   pending.set(k,{preview,final});
   return grid?preview:final;
 }
 async function prepare(item,force=false,grid=false){
   if(item.indexed&&!item.hydrated){
     const details=await catalog.load({op:'detail',id:item.id},request);
     if(!details.name)throw Error('Titre non confirmé');
     Object.assign(item,{title:details.name,year:details.year,poster:details.poster,hydrated:true});
   }
   if(!frAnime.get(item)&&frAnime.candidate(item)){
     try{await frAnime.load()}catch(_){}
   }
   const x=frAnime.canonical(item);
   if(x.id!==item.id)aliasIds.set(item.id,x.id);
   if(x.id.startsWith('fra-')&&(!frAnime.get(x)||!frAnime.get(x).seasons.length))return null;
   const t=episode(x);
   return await verify(x,t,'VF',force,false,grid)?x:null;
 }
 function pump(){
   while(jobs.length&&running<2){
     const f=jobs.shift();running++;
     Promise.resolve().then(f).catch(()=>{}).finally(()=>{running--;pump()});
   }
 }
 // Une seule file par grille, même quand le catalogue fournit une nouvelle page.
 // Un seul écouteur pour le défilement, y compris les rangées horizontales.
 let scheduled=false;
 function resume(){
   if(scheduled)return;
   scheduled=true;
   requestAnimationFrame(()=>{
     scheduled=false;
     for(const bar of document.querySelectorAll('.checkLine'))if(bar.advance)bar.advance();
   });
 }
 if(typeof document!=='undefined'){
   document.addEventListener('focusin',resume);
   document.addEventListener('scroll',resume,true);
   window.addEventListener('resize',resume);
 }
 function gallery(p,items,hero=null){
   if(p.addTitles){p.addTitles(items);return}
   const queue=[],known=new Set(),missed=[];
   const rail=p.classList.contains('rail'),bar=el(p.parentElement,'div','','checkLine');
   const label=el(bar,'small'),retry=btn(bar,'Réessayer les absents',()=>{
     if(waiting||!missed.length)return;
     const retrying=missed.splice(0);
     for(const x of retrying)queue.push({x,force:true});
     retry.hidden=true;
     batch();
   });
   retry.hidden=true;
   let offset=0,waiting=0,done=0,page=null,loading=false;
   const displayed=x=>Array.from(p.children).some(c=>sameTitle(c.oxItem,x));
   function near(){
     const active=document.activeElement;
     const rect=p.getBoundingClientRect();
     if(!p.isConnected||rect.top>innerHeight+180||rect.bottom < -180)return false;
     const last=p.lastElementChild;
     if(!last)return true;
     if(p.contains(active)&&p.children.length-Array.prototype.indexOf.call(p.children,active)<=(rail?3:12))return true;
     return rail?p.scrollWidth-p.scrollLeft-p.clientWidth<Math.max(180,p.clientWidth*.55):
       last.getBoundingClientRect().bottom<innerHeight*1.65;
   }
   function status(){
     const n=p.children.length;
     label.textContent=waiting?'Vérification des flux · '+done+' / '+queue.length:
       loading?'Chargement…':n?n+' disponible'+(n>1?'s':''):'Aucun flux confirmé';
     retry.hidden=!!(waiting||loading||offset<queue.length||page||!missed.length);
   }
   function batch(){
     if(waiting||loading||offset>=queue.length||!p.isConnected)return;
     const part=queue.slice(offset,offset+(rail?5:12));
     offset+=part.length;waiting=part.length;status();
     async function work(){
       if(!part.length)return;
       if(!p.isConnected){
         // Une fiche peut retirer temporairement la grille du document.
         offset-=part.length;waiting-=part.length;part.length=0;status();resume();return;
       }
       const {x,force}=part.shift();
       let item=null;
       try{item=await prepare(x,force,true)}catch(_){}
       if(item){
         if(!displayed(item)){
           const c=card(p,item);
           if(hero)hero(item);
           if(force&&document.activeElement===retry)focusOn(c);
         }
       }else missed.push(x);
       done++;waiting--;status();
       if(part.length)jobs.push(work);
       if(!waiting)resume();
     }
     jobs.push(work);
     if(part.length>1)jobs.push(work);
     pump();
   }
   bar.advance=()=>{
     if(waiting||loading||!near())return;
     if(offset<queue.length){batch();return}
     if(page){
       const load=page;page=null;loading=true;status();
       load().finally(()=>{loading=false;status();resume()});
     }
   };
   p.nextPage=load=>{page=load;status();resume()};
   p.addTitles=rows=>{
     for(const x of frAnime.unique(rows)){
       const key=frAnime.identity(x);
       if(!known.has(key)){known.add(key);queue.push({x,force:false})}
     }
     if(!offset)batch();else resume();
   };
   p.addTitles(items);
 }
 return {enabled,verify,prepare,episode,forget,cached,gallery,resume};
})();
