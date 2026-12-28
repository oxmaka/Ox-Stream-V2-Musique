'use strict';
// Catalogue, identifiant de l'édition et accès vidéo sont des vérifications distinctes.
const oxVod=({animation,inspect,normalize,title,request})=>{
 const valid=id=>/^[1-9]\d{0,8}$/.test(String(id));
 const mapped={'fra-50497':'312359','fra-11':'46260','fra-1555':'31910','fs-15109316':'438631','fs-15106271':'96677',
   'fs-15129441':'89636'};
 const idFor=x=>String(mapped[x.id]||x.tmdb||((/^\/(?:movies|tv-show|animes\/(?:movie|tv))\/[^/]+\/(\d+)$/.exec(x.id)||[])[1])||'');
 const ident=x=>valid(idFor(x))?idFor(x):'';
 const names=x=>normalize(title(x.title));
 const keyOf=x=>x.series?'tv':'movie';
 async function search(q,read=request){
   const text=encodeURIComponent(q.trim().slice(0,70)).replace(/[!'()*]/g,c=>'%'+c.charCodeAt(0).toString(16));
   if(text.length<2||text.length>240)return [];
   const data=JSON.parse(await read('vod','search/'+text));
   const seen=new Set(),out=[];
   for(const v of (Array.isArray(data.items)?data.items:[]).slice(0,30)){
     if(!v||!valid(v.id)||!['movie','tv'].includes(v.type)||typeof v.title!=='string'||!v.title.trim()||v.title.length>200)continue;
     const id='meta-'+v.type+'-'+v.id;
     if(seen.has(id))continue;
     const year=(/^(\d{4})\b/.exec(v.release_date||'')||[])[1];
     if(!year)continue;
     seen.add(id);
     const poster=(/^\/([\w-]{1,90}\.(?:jpg|webp|png))$/.exec(v.poster_path||'')||[])[1];
     out.push({id,tmdb:String(v.id),title:v.title.trim(),year,poster,series:v.type==='tv',anime:v.anime===true,quality:'MetaFlix'});
   }
   return out;
 }
 function merge(items,incoming){
   for(const v of incoming){
     const old=items.find(x=>!!x.series===v.series&&(ident(x)?ident(x)===v.tmdb:
        names(x)===names(v)&&String(x.year||'')===v.year));
     if(!old)items.push(v);
     else if(!ident(old)&&incoming.filter(w=>names(w)===names(v)&&w.year===v.year&&w.series===v.series).length===1)old.tmdb=v.tmdb;
   }
   return items;
 }
 async function detail(x,read=request){
   const id=ident(x),kind=keyOf(x);
   if(!id)throw Error('Identifiant absent');
   const d=JSON.parse(await read('vod','info/'+kind+'/'+id));
   if(String(d.id)!==id||d.type!==kind)throw Error('Édition différente');
   const tracks=[];
   if(x.series&&Array.isArray(d.seasons)){
     for(const s of d.seasons.slice(0,150)){
       if(!s||!Number.isInteger(s.season_number)||s.season_number<1||s.season_number>999||
          !Number.isInteger(s.episode_count)||s.episode_count>5000)continue;
       for(let i=1;i<=s.episode_count&&tracks.length<5000;i++)tracks.push({season:s.season_number,num:i});
     }
   }
   return {tracks,summary:typeof d.overview==='string'?d.overview.slice(0,4000):'',anime:d.anime===true};
 }
 function plan(x,ep){
   if(!['VF','VOSTFR'].includes(ep.language))throw Error('Version non indiquée');
   const id=ident(x);
   if(!id||x.tmdb&&String(x.tmdb)!==id)throw Error('Identifiant ambigu');
   let t=ep;
   if(x.series&&x.id.startsWith('fra-')){
     if(x.id==='fra-50497'){
       const {s,e}=animation.episode(x,ep);
       if(ep.season!==1||e.actual!==e.num||e.num!==ep.num||!s.count)throw Error('Hors-série inconnu');
     }else t=animation.match(x,ep);
   }
   const s=x.series?t.season:1,n=x.series?t.num:1;
   if(!Number.isInteger(s)||!Number.isInteger(n)||s<1||s>999||n<1||n>9999)throw Error('Épisode inconnu');
   return [keyOf(x),id,s,n,ep.language.toLowerCase()].join('/');
 }
 async function play(x,ep,read,notify,land){
   const code=plan(x,ep),id=ident(x),ref='moviez/'+code;
   if(ep.skip&&ep.skip.has(ref))throw Error('Piste déjà essayée');
   if(land&&(ep.language!=='VF'||await read('vod','land/'+code)!=='Moviez'))throw Error('MovieLand sans lien direct');
   // Mutualiser la session, la vérification des segments et le choix de résolution.
   const shared=ep.playback||new Map();
   if(!shared.has(ref))shared.set(ref,(async()=>{
     const d=JSON.parse(await read('vod','check/'+id));
     if(d.available!==true||String(d.tmdb_id)!==id||d.detectedType!==(x.series?'series':'movie')||
        !Array.isArray(d.languages)||!d.languages.some(l=>l==='vostfr'||ep.language==='VF'&&l==='vf')||
        !x.series&&x.year&&d.year&&String(d.year)!==String(x.year))throw Error('Titre ou langue non confirmé');
     const data=JSON.parse(await read('vod','play/'+code));
     const lang=data.language;
     if(!(lang==='vostfr'||ep.language==='VF'&&lang==='vf')||!/^https:\/\/strm\d{1,3}\.uqload\.vc\//.test(data.hls))throw Error('Vidéo non compatible');
     let quality;
     const transport=(k,u)=>read(k,u);
     transport.quality=(...v)=>{quality=v};transport.rejected=read.rejected;transport.only=read.only;
     const url=await inspect(data.hls,transport);
     return {url,quality,lang:lang.toUpperCase()};
   })());
   const result=await shared.get(ref);
   if(land&&result.lang!=='VF')throw Error('VF MovieLand absente');
   if(read.quality&&result.quality)read.quality(...result.quality);
   if(notify)notify((land?'Moviez':'UQLoad')+' · '+result.lang,ref);
   return result.url;
 }
 function sources(x){
   if(!ident(x))return [];
   return [{name:'Moviez',get:(x,t,r,n)=>play(x,t,r,n,false)},
     {name:'MovieLand',manual:true,get:(x,t,r,n)=>play(x,t,r,n,true)}];
 }
 return {sources,search,merge,detail,ident,plan};
};
if(typeof module!=='undefined')module.exports=oxVod;
