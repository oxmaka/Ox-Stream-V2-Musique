'use strict';
// Adresses et lecteurs HTTPS déclarés par les fiches publiques. Aucun script de fournisseur.
const oxCoflix=({port,animation,inspect,normalize,slug,title,clean})=>{
 const mirrors=/^coflix\.[a-z]{2,20}$/, path=/^\/(film|serie|anime|episode)\/([a-z0-9_-]{1,190})\/$/;
 const cache=new Map(),cooldown=new Map();
 const known={'film:438631':'dune-premiere-partie','serie:96677':'lupin-2025','anime:312359':'dragon-ball-super-beerus'};
 const decode=s=>clean(s).replace(/&#(\d{1,5});/g,(_,n)=>String.fromCharCode(+n));
 const arg=v=>encodeURIComponent(v).replace(/[!'()*]/g,c=>'%'+c.charCodeAt(0).toString(16));
 async function get(read,uri,ttl=90000){
   const old=cache.get(uri);
   if(old&&old.until>Date.now())return old.value;
   if(cache.size>=30)cache.delete(cache.keys().next().value);
   const item={until:Date.now()+ttl};
   item.value=read('coflix',uri).catch(e=>{cache.delete(uri);throw e});
   cache.set(uri,item);return item.value;
 }
 function plan(x,ep){
   if(!x||!x.title||!ep||!Number.isInteger(ep.season)||!Number.isInteger(ep.num)||ep.season<1||ep.num<1)return null;
   let t=ep;
   const anime=x.anime||x.id.startsWith('fra-');
   if(x.id.startsWith('fra-'))try{t=animation.match(x,ep)}catch(_){return null}
   const category=anime?'anime':x.series?'serie':'film';
   const tmdb=x.id==='fra-50497'?'312359':String(x.tmdb||'');
   const names=[title(x.title)],entry=animation.get(x);
   if(entry)names.push(...entry.aliases.slice(0,4));
   if(tmdb==='438631')names.push('Dune - Première partie');
   const slugs=Array.from(new Set(names.map(slug).filter(s=>s.length>=2&&s.length<=160)));
   if(!slugs.length)return null;
   return {category,tmdb,series:!!x.series,names,slugs,year:x.year,season:t.season,num:t.num};
 }
 function links(body,origin){
   const out=new Set();
   const rx=/(?:href\s*=\s*|location\.href\s*=\s*)['"]([^'"<> ]{1,280})['"]/gi;
   let m;
   while((m=rx.exec(body))&&out.size<600){
     const u=m[1].startsWith(origin+'/')?m[1].slice(origin.length):m[1];
     if(path.test(u))out.add(u);
   }
   return [...out];
 }
 function matchPaths(body,origin,p){
   const matches=[];
   for(const u of links(body,origin)){
     const [,kind,s]=u.match(path);
     if(kind===p.category&&p.slugs.some(n=>n===s||s.replace(/-(?:\d{1,4}|vf|vostfr)$/,'')===n))matches.push(u);
   }
   return matches;
 }
 function episodePath(body,origin,p){
   const episodes=links(body,origin).filter(u=>{
     if(!u.startsWith('/episode/'))return false;
     const m=/-(\d{1,3})x(\d{1,4})(?:-[a-f0-9]{6,32})?\/$/i.exec(u);
     return !!m&&+m[1]===p.season&&+m[2]===p.num;
   });
   if(episodes.length!==1)throw Error('Épisode absent ou ambigu');
   return episodes[0];
 }
 function parse(body,origin,p){
   const attr=/\bdata-cfp="([^"]{2,6000})"/.exec(body);
   if(!attr)throw Error('Lecteur absent');
   const cfg=JSON.parse(decode(attr[1]));
   if(cfg.rest!==origin+'/wp-json/coflix/v1/resolve'||!cfg.params)throw Error('Adresse inattendue');
   const a=cfg.params;
   const name=decode((/<h1\b[^>]*>([^<]{1,260})</i.exec(body)||[])[1]||'').replace(/\s*[—–-]\s*S\d+E\d+.*$/i,'');
   const same=p.tmdb&&a.tmdb&&String(a.tmdb)===p.tmdb;
   if(p.tmdb&&a.tmdb&&!same||!same&&!p.names.some(t=>normalize(t)===normalize(name)||a.title&&normalize(t)===normalize(a.title)))throw Error('Autre titre');
   if(p.series){
     if(a.type!=='tv'||+a.season!==p.season||+a.episode!==p.num)throw Error('Autre épisode');
   }else if(a.type!=='movie'||p.year&&String(a.year)!==String(p.year)||!same&&!p.year)throw Error('Autre édition');
   const m=/\bvar\s+cfServers\s*=\s*(\[[^\n]{0,40000}?\])\s*;/.exec(body);
   let rows=[];
   if(m)try{const v=JSON.parse(m[1]);if(Array.isArray(v))rows=v.slice(0,30)}catch(_){}
   const keys=[a.tmdb?'tmdb':'title','type',...(p.series?['season','episode','tid']:['year','pid'])];
   if(+a.anime===1)keys.push('anime');
   const api=cfg.rest+'?'+keys.map(k=>k+'='+arg(a[k])).join('&');
   return {api,rows,origin};
 }
 async function find(read,origin,p,deep){
   const candidates=new Set(),fixed=known[p.category+':'+p.tmdb];
   const add=body=>matchPaths(body,origin,p).forEach(s=>candidates.add(s));
   if(fixed)candidates.add('/'+p.category+'/'+fixed+'/');
   if(!fixed){
     try{add(await get(read,origin+'/',300000))}catch(_){}
     if(!candidates.size)try{add(await get(read,origin+'/'+p.category+'s/',300000))}catch(_){}
   }
   if(!candidates.size&&deep){
     try{add(await get(read,origin+'/?s='+arg(p.names[0])))}catch(_){}
   }
   // Pour les titres absents de l'accueil, un seul chemin déduit du titre.
   // Le numéro et l'identité restent vérifiés avant tout accès au média.
   if(!candidates.size)candidates.add('/'+p.category+'/'+p.slugs[0]+'/');
   for(const u of [...candidates].slice(0,3)){
     try{
       let body=await get(read,origin+u);
       if(p.series)body=await get(read,origin+episodePath(body,origin,p));
       return parse(body,origin,p);
     }catch(_){}
   }
   throw Error('Aucune fiche correspondante');
 }
 function language(value){
   const tag=String(value||'').toUpperCase().trim();
   if(/^VOST(?:FR)?$/.test(tag))return 'VOSTFR';
   if(/^(VF|VFQ|VFF)$/.test(tag))return tag;
   if(/^(FRENCH|FR|FRANÇAIS|TRUEFRENCH)$/.test(tag))return 'VF';
   return '';
 }
 function supported(url){
   if(typeof url!=='string'||url.length>500)return '';
   if(/^https:\/\/voembed\.net\/embed-[a-zA-Z0-9]{12}\.html$/.test(url))return 'MyTV';
   if(/^https:\/\/mfw09\.org\/e\/[a-zA-Z0-9_-]{6,45}$/.test(url))return 'MOON';
   if(/^https:\/\/lecteurvideo\.com\/embed\.php\?id=[1-9]\d{0,9}$/.test(url))return 'Lecteurvideo';
   if(/^https:\/\/uqload\.(?:net|vc|cx|is)\/embed-[a-zA-Z0-9]{6,32}\.html$/.test(url))return 'UQLoad';
   return port.route(url)||'';
 }
 function allowed(lang,want){
   return want==='VF'?!!lang:lang===want;
 }
 async function frame(raw,read,depth=0){
   const host=supported(raw);
   if(!host||depth>1)throw Error('Hébergeur non reconnu');
   if(host==='UQLoad'){
     const items=(await read('moon',raw)).split('\n').filter(Boolean);
     for(const m of items.slice(0,5))try{return await inspect(m.trim(),read)}catch(_){}
   }else if(['MyTV','MOON','Lecteurvideo'].includes(host)){
     const html=await read('coframe',raw);
     if(html.length>750000||/video (?:has been )?deleted|file not found|cf-chl-/i.test(html))throw Error('Page non disponible');
     const found=port.declarations(html,raw);
     for(const m of found.slice(0,5))try{return await inspect(m,read)}catch(_){}
     const nested=/<iframe\b[^<>]{0,450}\bsrc=["'](https:\/\/[^"'<>]{5,500})["']/i.exec(html);
     if(nested&&nested[1]!==raw)return frame(nested[1],read,depth+1);
   }else return (await port.resolve(raw,read,inspect)).url;
   throw Error('Aucun flux direct déclaré');
 }
 async function additional(info,read){
   if(cooldown.get(info.origin)>Date.now())return [];
   try{
     let d=JSON.parse(await get(read,info.api,18000));
     if(d.pending){
       await new Promise(resolve=>setTimeout(resolve,1500));
       cache.delete(info.api);d=JSON.parse(await get(read,info.api,18000));
     }
     if(!d.ok||!Array.isArray(d.servers)||typeof d.key!=='string'||!/^[a-zA-Z0-9._~-]{1,380}$/.test(d.key))return [];
     const rows=[];
     for(const s of d.servers.slice(0,30)){
       if(!s||!Number.isInteger(s.i)||s.i<0||s.i>999)continue;
       const host=clean(s.host).slice(0,40);
       rows.push({host,lang:language(s.lang),ref:info.api+'#'+s.i,fetch:async r=>{
         const v=JSON.parse(await r('coflix',info.origin+'/wp-json/coflix/v1/play?k='+arg(d.key)+'&i='+s.i));
         if(!v.ok||v.drm||v.encrypted||v.private||v.loginRequired)throw Error('Indisponible');
         if(v.mode==='iframe')return frame(v.url,r);
         if(v.mode!=='direct')throw Error('Format non reconnu');
         return inspect(v.play||v.url,r);
       }});
     }
     return rows;
   }catch(_){cooldown.set(info.origin,Date.now()+60000);return []}
 }
 function listed(info){
   const result=[];
   for(const row of info.rows){
     const ref=row&&row.embed_url,host=supported(ref);
     if(!host)continue;
     result.push({ref,host,lang:language(row.idioma),fetch:read=>frame(ref,read)});
   }
   return result;
 }
 async function source(x,ep,read,notify=()=>{}){
   const p=plan(x,ep);
   if(!p)throw Error('Fiche non comparable');
   const domains=(await get(read,'domains',20000)).split('\n').filter(d=>mirrors.test(d)).slice(0,3);
   const seen=new Set(ep.skip||[]),want=ep.language||'VF';
   async function tryList(rows){
     const candidates=rows.filter(v=>allowed(v.lang,want)&&!seen.has(v.ref));
     candidates.sort((a,b)=>Number(a.lang==='VOSTFR')-Number(b.lang==='VOSTFR'));
     for(const v of candidates){
       if(seen.has(v.ref))continue;
       seen.add(v.ref);
       try{
         let quality;
         const sub=(k,u)=>read(k,u);
         sub.rejected=read.rejected;sub.quality=(...args)=>{quality=args};
         const url=await v.fetch(sub);
         if(!url)continue;
         if(quality&&read.quality)read.quality(...quality);
         notify(v.host+' · '+v.lang,v.ref);
         return url;
       }catch(_){}
     }
     return '';
   }
   for(const domain of domains){
     const base='https://'+domain;
     let info;
     try{info=await find(read,base,p,!!ep.deep)}catch(_){continue}
     const staticHosts=listed(info);
     const url=await tryList(staticHosts)||await tryList(await additional(info,read));
     if(url)return url;
   }
   throw Error('Aucun flux Coflix confirmé');
 }
 return {source,parse,listed,episodePath,plan,matchPaths,frame,additional,clear(){cache.clear();cooldown.clear()}};
};
if(typeof module!=='undefined')module.exports=oxCoflix;
