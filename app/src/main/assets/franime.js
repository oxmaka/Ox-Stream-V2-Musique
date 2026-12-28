'use strict';
// Catalogue public. La langue d'une fiche ne constitue pas une preuve de lecture.
const frAnime=(()=>{
 const entries=new Map();
 let current=null;
 const clean=(s,n=180)=>typeof s==='string'?s.replace(/<[^>]*>/g,' ').replace(/&amp;/g,'&').replace(/&#0?39;/g,"'").replace(/\s+/g,' ').trim().slice(0,n):'';
 const norm=s=>clean(s,1900).normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase().replace(/[^a-z0-9\u3040-\u30ff\u3400-\u9fff]+/g,' ').trim();
 const img=/^https:\/\/media\.kitsu\.app\/anime\/(?:poster_images\/\d+|[0-9]+\/poster_image)\/?[-a-zA-Z0-9_./]{1,140}\.(?:jpe?g|png|webp)$/i;
 const names=['uqload','vidmoly','filemoon','voe','streamtape','dailymotion','ok'];
 function pointer(row){
  const values=row&&row.lecteurs;
  if(!Array.isArray(values))return -2;
  for(const name of names){
   const i=values.findIndex(v=>typeof v==='string'&&v.toLowerCase()===name);
   if(i>=0&&i<100)return i;
  }
  return values.some(v=>typeof v==='string'&&v.trim()&&v.toLowerCase()!=='indisponible')?-1:-2;
 }
 function parse(raw){
  if(!Array.isArray(raw)||!raw.length||raw.length>15000)throw Error('Catalogue invalide');
  const db=new Map();
  for(const r of raw){
   if(!r||!Number.isSafeInteger(r.id)||r.id<=0||!Array.isArray(r.saisons))continue;
   const title=clean(r.titleO)||clean(r.title);if(!title)continue;
   const series=!/^(film|movie)$/i.test(r.format||'');
   const id='fra-'+r.id;
   const seasons=[];
   let vf=false,vo=false;
   for(let si=0;si<r.saisons.length&&si<250;si++){
    const ss=r.saisons[si];if(!ss||!Array.isArray(ss.episodes))continue;
    const label=clean(ss.title,85)||'Saison '+(si+1);
    const match=/^Saison\s+([1-9]\d*)$/i.exec(label);
    const episodes=[];
    for(let i=0;i<ss.episodes.length&&i<5000;i++){
      const ep=ss.episodes[i];if(!ep||!ep.lang)continue;
      const fr=pointer(ep.lang.vf),sub=pointer(ep.lang.vo);
      if(fr===-2&&sub===-2)continue;
      const m=/^(?:[ée]pisode|ep\.?)\s*(\d+)(?:\s|$)/i.exec(clean(ep.title));
      vf=vf||fr!==-2;vo=vo||sub!==-2;
      episodes.push({num:i+1,vf:fr,vo:sub,actual:m?Number(m[1]):null});
    }
    if(episodes.length)seasons.push({season:si+1,label,actual:match?Number(match[1]):null,count:ss.episodes.length,episodes});
   }

   const aliases=[...new Set([title,r.title,...Object.values(r.titles||{}).slice(0,12)].map(v=>clean(v)).filter(Boolean))];
   const image=[r.affiche_small,r.affiche].find(v=>typeof v==='string'&&img.test(v)&&!v.includes('..'))||'';
   const item={id,title,series,anime:true,adult:r.nsfw===true,year:(/^(\d{4})/.exec(r.startDate||'')||[])[1],picture:image,
     quality:r.nsfw===true?'FRAnime · 18+':'FRAnime',part:(seasons.find(s=>!/(?:live[ -]?action|récapitulatif)/i.test(s.label))||seasons[0]||{season:1}).season,language:vf?(vo?'VF · VO':'VF'):vo?'VO':'À venir'};
   const score=Date.parse(r.updatedDate||'')||0;
   db.set(id,{item,seasons,vf,vo,search:norm(aliases.join(' ')),score,aliases});
  }
  if(!db.size)throw Error('Aucun animé');
  entries.clear();for(const [id,row] of db)entries.set(id,row);
  indexNames();
  return db.size;
 }
 async function request(key){
  const res=await fetch('franime/'+key,{cache:'no-store'});
  if(!res.ok)throw Error('FRAnime indisponible');
  if(key==='index')return res.json();
  return (await res.text()).trim();
 }
 async function load(force=false){
  if(!force&&entries.size)return entries.size;
  if(!current)current=request('index').then(parse).finally(()=>{current=null});
  return current;
 }
 function find(q='',filter='all'){
   const key=norm(q),all=[];
   for(const e of entries.values()){
    if(filter==='adult'&&!e.item.adult||filter==='vf'&&!e.vf||filter==='vo'&&!e.vo||filter==='movie'&&e.item.series||filter==='series'&&!e.item.series)continue;
    if(!key||e.search.includes(key))all.push(e);
   }
   const rank=e=>!key?0:norm(e.item.title)===key?0:norm(e.item.title).startsWith(key)?1:2;
   return all.sort((a,b)=>rank(a)-rank(b)||b.score-a.score).map(e=>e.item);
 }
 const titleKey=x=>norm(x).replace(/shippuuden/g,'shippuden');
 const byTitle=new Map();
 function indexNames(){
   byTitle.clear();
   for(const e of entries.values()){
     if(!e.seasons.length)continue;
     for(const a of new Set(e.aliases.map(titleKey))){
       if(!a)continue;
       if(!byTitle.has(a))byTitle.set(a,[]);
       byTitle.get(a).push(e.item);
     }
   }
 }
 // Deux catalogues identifient cette édition en douze épisodes. Le film et la série
 // de 2015 restent des titres séparés, même lorsqu'ils partagent la même affiche.
 function beerus(x){
   if(x.id==='fra-50497')return true;
   if(!x.series&& !/^\/(?:animes\/tv|tv-show)\//.test(x.id))return false;
   if(String(x.tmdb)==='312359'||/^\/(?:animes\/tv|tv-show)\/[^/]+\/312359$/.test(x.id))return true;
   if(x.year&&String(x.year)!=='2026')return false;
   const name=titleKey(x.title).replace(/ (?:saison|season) 0?1$/,'');
   return /^(?:dragon ball super|dbs) (?:beerus|birus)$/.test(name);
 }
 function candidate(x){
   return !!x&&(beerus(x)||x.anime||String(x.id).startsWith('fra-')||
     String(x.id).startsWith('/animes/')||x.series&&/^(naruto|naruto shipp[u]+den)$/i.test(x.title));
 }
 function equivalent(x){
   if(x&&String(x.id).startsWith('arte-'))return null;
   if(!x)return null;
   if(String(x.id).startsWith('fra-'))return entries.has(x.id)?entries.get(x.id).item:null;
   if(beerus(x)){
     const e=entries.get('fra-50497');
     return e&&e.item.series&&e.seasons.length?e.item:null;
   }
   const key=titleKey(x.title);
   const found=(byTitle.get(key)||[]).filter(t=>{
     if(t.series!==!!x.series)return false;
     if(x.year&&t.year&&String(x.year)!==t.year)return false;
     if(!x.series&&(!x.year||!t.year))return false;
     if(!candidate(x)&&(!x.series||!t.year||!x.year))return false;
     return true;
   });
   return found.length===1?found[0]:null;
 }
 function identity(x){
   if(beerus(x))return 'fra-50497';
   const same=equivalent(x);
   return same?same.id:x.id;
 }
 function canonical(x){
   const same=equivalent(x);
   if(!same)return x;
   const data={...x,...same};
   if(x.adult)data.adult=true;
   // Ne pas importer la numérotation propre à un autre fournisseur.
   if(same.id!==x.id)delete data.fsSeasons;
   return data;
 }
 function unique(xs){
   const seen=new Map();
   for(const x of xs){
     const key=identity(x),old=seen.get(key);
     if(!old)seen.set(key,x);
     else if(x.id===key&&old.id!==key)seen.set(key,{...old,...x});
   }
   return Array.from(seen.values());
 }
 function get(x){return entries.get(x.id)}
 function episode(x,p){
  const entry=get(x),s=entry&&entry.seasons.find(v=>v.season===p.season);
  const e=s&&s.episodes.find(v=>v.num===p.num);
  if(!s||!e)throw Error('Épisode absent');
  return {s,e};
 }
 function match(x,p){
  const {s,e}=episode(x,p);
  if(!x.series){
    if(s.count!==1||!x.year)throw Error('Film ambigu');
    return {...p};
  }
  if(!s.actual||e.actual!==e.num||/live action/i.test(s.label))throw Error('Numérotation différente');
  return {...p,season:s.actual,num:e.actual,expectedCount:s.count};
 }
 async function player(x,ep,fetchRef=request){
  const {s,e}=episode(x,ep);
  const language=ep.language==='VOSTFR'?'vo':'vf';
  if(e[language]<0||['VFF','VFQ'].includes(ep.language))throw Error('Lecteur absent');
  const key=[x.id.slice(4),s.season-1,e.num-1,language,e[language]].join('/');
  if(!/^[1-9]\d{0,15}\/\d{1,3}\/\d{1,4}\/(?:vo|vf)\/\d{1,2}$/.test(key))throw Error('Adresse');
  const link=await fetchRef(key);
  const u=new URL(link);
  if(u.protocol!=='https:'||u.port||u.username||u.password||u.hash||/(^|\.)franime\.fr$/.test(u.hostname))throw Error('Aucun média externe');
  return {link,language};
 }
 return {parse,load,get,find,equivalent,identity,canonical,unique,candidate,match,player,img,episode};
})();
if(typeof module!=='undefined')module.exports=frAnime;
