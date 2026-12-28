'use strict';
// Aucune page distante n'est rendue. Seuls les manifestes vidéo validés parviennent à Media3.
const direct=(()=>{
const port=typeof module!=='undefined'?require('./maxstream.js'):nativeHosts;
const animation=typeof module!=='undefined'?require('./franime.js'):frAnime;
const coflix=(typeof module!=='undefined'?require('./coflix.js'):oxCoflix)({port,animation,inspect,normalize,slug,title,clean});
const vod=(typeof module!=='undefined'?require('./vod.js'):oxVod)({animation,inspect,normalize,title,request});
const documentary={
 id:'commons-jycrois-2003',title:'J’y crois · La route de la décentralisation au Mali',
 year:'2003',language:'VF',quality:'Documentaire',series:false,anime:false,
 summary:'Film documentaire d’E. Adriaan van Rouveroy van Nieuwaal et Maarten van Rouveroy van Nieuwaal sur la décentralisation au Mali. Narration française et entretiens en bambara. African Studies Centre Leiden, 2003. Wikimedia Commons · CC BY-SA 4.0.',
 url:'https://upload.wikimedia.org/wikipedia/commons/transcoded/f/fb/E._et_M._van_Rouveroy_van_Nieuwaal_-_J%27y_crois._La_route_de_la_d%C3%A9centralisation_au_Mali%2C_2003.webm/E._et_M._van_Rouveroy_van_Nieuwaal_-_J%27y_crois._La_route_de_la_d%C3%A9centralisation_au_Mali%2C_2003.webm.240p.vp9.webm'
};
function publicCopy(){const item=Object.assign({},documentary);delete item.url;return item}
function normalize(s){
 return String(s||'').toLowerCase().replace(/œ/g,'oe').normalize('NFD').replace(/[\u0300-\u036f]/g,'').replace(/[^a-z0-9]/g,'');
}
function clean(s){return String(s||'').replace(/<[^>]*>/g,' ').replace(/&amp;/g,'&').replace(/&quot;/g,'"')
 .replace(/&#(?:039|39|x27);|&apos;|&rsquo;/gi,"'").replace(/&nbsp;/g,' ').replace(/\s+/g,' ').trim()}
function title(s){return clean(s).replace(/\s*\(\d{4}\)\s*/g,' ').replace(/\s*[-–:]?\s*saison\s+\d+\s*$/i,'').trim()}
function matches(x,other,ep){
 if(!!x.series!==!!other.series||!title(x.title)||!title(other.title))return false;
 if(other.season&&x.series&&other.season!==ep.season)return false;
 const a=normalize(title(x.title)),b=normalize(title(other.title));
 // Certains catalogues français ajoutent le titre original entre parenthèses.
 const aliases={surecoute:'surecoutethewire',thewire:'surecoutethewire'}; 
 const alias=x.series&&((Object.prototype.hasOwnProperty.call(aliases,a)&&aliases[a]===b)||
   (Object.prototype.hasOwnProperty.call(aliases,b)&&aliases[b]===a)||
   (a==='theoffice'&&b==='theofficeus'&&String(x.year)==='2005'));
 const samePoster=!!x.poster&&x.poster===other.poster;
 if(!x.series&&other.year&&x.year&&Number(other.year)!==Number(x.year))return false;
 if(!samePoster&&!alias&&a!==b)return false;
 if(!x.series&&!samePoster&&!other.year&&(!x.id||x.id!==other.id))return false;
 return true;
}
const ravFrame=/^https:\/\/sharecloudy\.com\/iframe\/[a-zA-Z0-9]{6,32}$/;
const fsFrame=/^https:\/\/vidzy\.org\/embed-[a-zA-Z0-9_-]{1,90}\.html$/;
const server=/^(?:cdnst\d{1,3}\.tokyvideo\.com|box-[0-9]{2,5}-[a-z]{1,6}\.(?:vmpx\.online|vmeas\.cloud|vmbox\.space)|(?:[a-z]{2,20}\d{2,10})\.(?:sharecloudy\.com|miwav\.net|tapirov\.com|vromov\.com|ofbax\.com|vrodaz\.com|dotrab\.com)|u\d{1,4}\.vidzy\.org|strm\d{1,3}\.uqload\.vc)$/;
function parsed(raw){
 if(typeof raw!=='string'||raw.length>4096||/[\s\\#]/.test(raw))throw Error('Adresse');
 const url=new URL(raw);
 if(url.protocol!=='https:'||url.port||url.username||url.password||(!server.test(url.hostname)&&!port.mediaHost(url.hostname)))throw Error('Hôte');
 return url;
}
// Une liste peut être présentée de la plus basse résolution à la plus haute.
// Les pistes d'aperçu ont déjà été retirées. Associer chaque URI à sa propre déclaration.
function videoVariants(body){
 const out=[];
 let current=null;
 for(const raw of body.split(/\r?\n/)){
   const row=raw.trim();
   if(!row)continue;
   if(row.startsWith('#EXT-X-STREAM-INF:')){
     if(current)throw Error('Variante incomplète');
     const size=/(?:[:,])\s*RESOLUTION=(\d{1,5})x(\d{1,5})(?:,|$)/i.exec(row);
     const bitrate=/(?:[:,])\s*BANDWIDTH=(\d{1,12})(?:,|$)/i.exec(row);
     current={width:size?+size[1]:0,height:size?+size[2]:0,rate:bitrate?+bitrate[1]:0,order:out.length};
   }else if(!row.startsWith('#')){
     if(!current||out.length>=64)throw Error('Variante ambiguë');
     current.line=row;out.push(current);current=null;
   }
 }
 if(current||!out.length)throw Error('Liste incomplète');
 return out.sort((a,b)=>b.height-a.height||b.width-a.width||b.rate-a.rate||a.order-b.order);
}
function qualityOptions(q){
 const out=[],seen=new Set();
 if(q&&Array.isArray(q.offers))for(const v of q.offers){
   const value=v.width+'x'+v.height;
   if(!(v.width>0&&v.height>0)||seen.has(value))continue;
   seen.add(value);
   out.push({value,name:v.height+'p · '+v.width+'×'+v.height});
 }
 return out;
}
function sortedMedia(values){
 const rank=link=>{
   let path='';try{path=new URL(link).pathname}catch(_){}
   const m=/(?:^|[._\/-])(8k|4k|2160|1440|4320|1080|720|576|540|480|360|240|144)p?(?:[._\/-]|$)/i.exec(path);
   return !m?0:/k$/i.test(m[1])?parseInt(m[1])*540:+m[1];
 };
 return values.map((value,i)=>({value,i,r:rank(value)})).sort((a,b)=>b.r-a.r||a.i-b.i).map(e=>e.value);
}
// Les identifiants ARTE restent distincts des numéros TMDB et des fiches d'animés.
const arte=(()=>{
 const ref=/^\d{6}-\d{3}-[A-Z]$/,collection=/^RC-\d{6}$/;
 const indices=new Map(),series=new Map();
 function catalog(kind){
   if(kind!=='series'&&kind!=='films')return Promise.resolve([]);
   if(!indices.has(kind)){
     const task=request('arte',kind).then(raw=>{
       const rows=JSON.parse(raw);
       if(!Array.isArray(rows))throw Error('Catalogue ARTE');
       const seen=new Set();
       return rows.filter(x=>{
         if(!x||!x.title||typeof x.id!=='string'||!x.id.startsWith('arte-')||seen.has(x.id)||
           x.series!==(kind==='series')||!(x.series?collection:ref).test(x.id.slice(5)))return false;
         seen.add(x.id);return true;
       });
     }).catch(()=>{indices.delete(kind);return []});
     indices.set(kind,task);
   }
   return indices.get(kind);
 }
 async function episodes(x,read=request){
   const code=x.id.slice(5);
   if(!x.series||!collection.test(code))throw Error('Collection ARTE');
   const old=series.get(code);
   if(old&&old.until>Date.now())return old.pending;
   const pending=read('arte','episodes/'+code).then(raw=>{
     const list=JSON.parse(raw),seen=new Set(),out=[];
     if(!Array.isArray(list))throw Error('Liste absente');
     for(const row of list){
       if(!row||!ref.test(row.ref)||seen.has(row.ref))continue;
       seen.add(row.ref);
       out.push({season:1,num:out.length+1,ref:row.ref,label:String(row.subtitle||'').slice(0,100)});
     }
     if(!out.length)throw Error('Aucun épisode');
     return out;
   }).catch(e=>{series.delete(code);throw e});
   series.set(code,{pending,until:Date.now()+600000});
   return pending;
 }
 async function inspectArte(entry,read){
   const id=entry.slice(5);
   if(!ref.test(id))throw Error('Vidéo inconnue');
   const data=JSON.parse(await read('arte','play/'+id));
   if(!data||!/^https:\/\/manifest-arte\.akamaized\.net\/api\/manifest\/v1\/Generate\/[a-fA-F0-9-]{36}\/fr\/[A-Za-z0-9+_-]+\/\d{6}-\d{3}-[A-Z]\.m3u8$/.test(data.url)||
      !data.url.split('/').pop().startsWith(id.slice(0,11))||!Array.isArray(data.offers))throw Error('Offre ARTE invalide');
   const ranked=data.offers.filter(v=>v&&Number.isInteger(v.width)&&Number.isInteger(v.height)&&v.width>0&&v.width<10000&&v.height>0&&v.height<10000)
     .sort((a,b)=>b.height-a.height||b.width-a.width||b.rate-a.rate);
   const i=read.only?ranked.findIndex(v=>v.width+'x'+v.height===read.only):(read.rejected&&read.rejected.get(entry)||0);
   if(!ranked[i])throw Error('Qualité ARTE indisponible');
   if(read.quality)read.quality(ranked[i],i,ranked.length,true,entry,entry,ranked);
   return data.url;
 }
 async function play(x,ep,read,notify){
   if(ep.language&&ep.language!=='VF')throw Error('Piste ARTE en français uniquement');
   let id=x.id.slice(5);
   if(x.series){
     const rows=await episodes(x,read),track=rows.find(t=>t.season===ep.season&&t.num===ep.num);
     if(!track)throw Error('Épisode ARTE absent');
     id=track.ref;
   }
   if(!ref.test(id))throw Error('Programme absent');
   const url=await inspectArte('arte:'+id,read);
   if(notify)notify('HLS · VF','');
   return url;
 }
 return {catalog,episodes,inspect:inspectArte,play};
})();
async function inspect(raw,read,level=0,audioFound=null){
 if(!level&&typeof raw==='string'&&raw.startsWith('arte:'))return arte.inspect(raw,read);
 const url=parsed(raw);
 if(!/^\/[a-zA-Z0-9_.,\/-]{1,1100}\.(?:m3u8|mp4)$/.test(url.pathname)||level>1)throw Error('HLS');
 if(url.pathname.endsWith('.mp4')){
   if(level||await read('probe',url.href)!=='OK')throw Error('MP4 invalide');
   return url.href;
 }
 // Les listes avec audio séparé doivent rester des listes maîtres pour Media3.
 // Contrôler chaque origine, y compris les aperçus et les pistes non choisies.
 const original=(await read('list',url.href)).trim();
 const audio=original.match(/^#EXT-X-MEDIA:.*$/gm)||[];
 const body=original.replace(/^#EXT-X-I-FRAME-STREAM-INF:[^\r\n]*$/gm,'').replace(/^#EXT-X-MEDIA:.*$/gm,'');
 if(!/^#EXTM3U\b/.test(body)||/^#EXT-X-(?:KEY|SESSION-KEY|MAP|BYTERANGE|CONTENT-STEERING|DEFINE|PART|PRELOAD-HINT|RENDITION-REPORT):/m.test(original)||/\bURI\s*=/i.test(body))throw Error('Format non pris en charge');
 const lines=body.split(/\r?\n/).map(s=>s.trim()).filter(s=>s&&s[0]!=='#');
 const same=(ref,extension)=>{
   if(!ref||/[\s\\#]/.test(ref))throw Error('Chemin');
   const u=parsed(new URL(ref,url.href).href);
   if(u.origin!==url.origin||!extension.test(u.pathname))throw Error('Origine');
   return u.href;
 };
 if(audio.length||body.includes('#EXT-X-STREAM-INF:')){
   if(level)throw Error('Liste imbriquée');
   const ranked=videoVariants(body);
   let publishQuality;
   const choose=async()=>{
     const master=url.origin+url.pathname;
     const first=read.rejected&&read.rejected.get(master)||0;
     for(let i=first;i<ranked.length;i++){
       const v=ranked[i];
       if(read.only&&read.only!==v.width+'x'+v.height)continue;
       try{
         const link=await inspect(same(v.line,/\.m3u8$/i),read,1);
         if(typeof read.quality==='function'){
           const update=()=>read.quality(v,i,ranked.length,!!audio.length,master,url.href,ranked.map(o=>({width:o.width,height:o.height,rate:o.rate})));
           if(audio.length)publishQuality=update;else update();
         }
         return link;
       }catch(_){}
     }
     throw Error('Aucune piste accessible');
   };
   if(!audio.length)return choose();
   if(level||audio.length>8||!lines.length||lines.length>64||!/^#EXT-X-STREAM-INF:/m.test(body))throw Error('Pistes audio');
   const field=(line,name)=>{
     const attrs=[],rx=new RegExp('(?:[:,])'+name+'=(?:"([^"]{1,4096})"|([^,\\s]+))','g');
     let attr;while((attr=rx.exec(line)))attrs.push(attr);
     return attrs.length===1?(attrs[0][1]||attrs[0][2]):'';
   };
   const playlist=line=>{
     if((line.match(/\bURI\s*=/gi)||[]).length!==1)throw Error('URI ambiguë');
     return same(field(line,'URI'),/\.m3u8$/);
   };
   const tracks=audio.map(line=>{
     if(field(line,'TYPE')!=='AUDIO')throw Error('Type de piste');
     return {id:field(line,'GROUP-ID'),fr:/^(?:fra?|fre)(?:-(?:fr|ca))?$/i.test(field(line,'LANGUAGE')),link:playlist(line)};
   });
   const preferred=tracks.find(t=>t.fr&&t.id);
   const variants=body.match(/^#EXT-X-STREAM-INF:.*$/gm)||[];
   if(!preferred||variants.length!==lines.length||variants.some(v=>field(v,'AUDIO')!==preferred.id))throw Error('Audio français absent');
   for(const line of original.match(/^#EXT-X-I-FRAME-STREAM-INF:.*$/gm)||[])playlist(line);
   for(const line of lines)same(line,/\.m3u8$/);
   // Les validations sont indépendantes. Ne communiquer la qualité que si la piste audio est valide.
   await Promise.all([inspect(preferred.link,read,1),choose()]);
   if(publishQuality)publishQuality();
   if(typeof audioFound==='function')audioFound('VF');
   return url.href;
 }
 if(!lines.length||!/^#EXTINF:/m.test(body)||!/^#EXT-X-ENDLIST\b/m.test(body))throw Error('Liste incomplète');
 const segment=/^s\d{1,4}-s\d{3,10}\.(?:s1q2105\.com|97bf1\.com)$/.test(url.hostname)?/^\/hls\/[a-zA-Z0-9_/-]+\.(?:ts|js)$/:/\.ts$/i;
 for(const line of lines)same(line,segment);
 if(await read('probe',same(lines[0],segment))!=='OK')throw Error('Segment absent');
 return url.href;
}
async function search(query,read=request){
 const base='https://www.ravpaz.com';
 const page=await read('page',base+'/');
 const a=(page.match(/<a\s[^>]{1,2048}>/gi)||[]).find(t=>/\sid\s*=\s*["']ravpazc["']/i.test(t));
 const href=a&&(/\shref\s*=\s*["']([^"']+)["']/i.exec(a)||[])[1];
 if(!href)throw Error('Catalogue absent');
 const target=new URL(href.replace(/&amp;/g,'&'),base);
 if(target.origin!==base||target.username||target.password||!/^\/[a-z0-9]{6,24}\/?$/i.test(target.pathname))throw Error('Dossier inconnu');
 const folder=target.pathname.split('/')[1],root=base+'/'+folder+'/';
 const path='api_search.php?searchword='+encodeURIComponent(query.trim().slice(0,70))+'&offset=0&limit=24&folder='+folder+'&pr=ravpaz';
 const items=JSON.parse(await read('page',root+path)).films;
 if(!Array.isArray(items))throw Error('Résultats absents');
 const results=[];
 for(const entry of items.slice(0,24)){
   const result=/^\/([a-z0-9]{6,24})\/b\/ravpaz\/([1-9]\d{0,11})$/i.exec(entry.link);
   if(!result||result[1]!==folder||!entry.title)continue;
   const name=title(entry.title).slice(0,160);
   const item={id:'rav-'+result[2],title:name,series:Number(entry.episodes)>0,poster:(/\/([\w-]+\.(?:jpg|png|webp))$/i.exec(entry.poster)||[])[1],
     year:(/\((\d{4})\)/.exec(entry.title)||[])[1],part:Number((/saison\s+(\d+)/i.exec(entry.title)||[])[1])||1,
     episodeCount:Math.min(Number(entry.episodes)||0,500),quality:'Ravpaz'};
   if(name&&name.length>=2)results.push({item,url:base+entry.link});
 }
 return results;
}
async function rav(x,ep,read){
 const items=await search(title(x.title),read);
 let tried=0;
 for(const entry of items){
   const candidate=entry.item;
   if(x.id&&x.id.startsWith('rav-')&&x.id!==candidate.id)continue;
   if(!matches(x,candidate,ep))continue;
   if(++tried>3)break;
   try{
    const detail=await read('page',entry.url);
    const season=Number((/<h1\b[^>]*>[^<]{0,180}\bsaison\s+(\d{1,3})\b/i.exec(detail)||[])[1])||1;
    const buttons=detail.match(/<button\b[^>]{1,600}\sdata-episode=[^>]{0,400}>/gi)||[];
    if(!!buttons.length!==!!x.series||x.series&&ep.season!==season)continue;
    const selected=buttons.find(b=>Number((/\sdata-episode=["'](\d{1,4})["']/i.exec(b)||[])[1])===ep.num);
    const frame=x.series?'https://sharecloudy.com/iframe/'+((/\sdata-lecteur=["']([a-z0-9]{6,32})["']/i.exec(selected||'')||[])[1]||''):
     (/<iframe\b[^>]{0,900}\ssrc=["'](https:\/\/sharecloudy\.com\/iframe\/[a-z0-9]{6,32})["']/i.exec(detail)||[])[1];
    if(!ravFrame.test(frame))continue;
    const declaration=await read('page',frame);
    const source=port.declarations(declaration)[0]||(/\bsources\s*:\s*\[\s*\{\s*file\s*:\s*["'](https:\/\/[^"'\s]{1,2048})["']/i.exec(declaration)||[])[1];
    return await inspect(source,read);
   }catch(_){}
 }
 throw Error('Flux absent');
}
// Catalogue adapté de djodjo02130/frenchstream, lib/scraper.js (MIT).
const languages={vff:'VFF',vf:'VF',vfq:'VFQ',vostfr:'VOSTFR',vo:'VO',default:'Non précisée'};
function versions(data,x,ep){
 if(!data||typeof data!=='object'||data.error||data.premium===true)return [];
 const found=[];
 function add(key,lang,url){
   if(!languages[lang]||typeof url!=='string'||!url.startsWith('https://')||key==='premium')return;
   let nativeMedia=false;
   try{const u=parsed(url);nativeMedia=/\.(?:mp4|m3u8)$/.test(u.pathname)&&port.mediaHost(u.hostname)}catch(_){}
   const engine=key==='uqload'&&/^https:\/\/uqload\.(?:net|vc|cx|is)\/embed-[a-zA-Z0-9]{6,32}\.html$/.test(url)?'MoonGetter':
     key==='vidzy'&&fsFrame.test(url)?'Vidzy':(nativeMedia||port.route(url))?'MaxStream':'';
   if(!engine)return;
   found.push({engine,key,lang,url,nativeMedia});
 }
 if(x.series){
   if(ep.season&&data.info&&data.info.season!=null&&/^\d+$/.test(String(data.info.season))&&Number(data.info.season)!==Number(ep.season))return [];
   for(const lang of ['vff','vf','vfq','vostfr','vo']){
     const entry=data[lang]&&data[lang][String(ep.num)];
     if(entry)for(const key of Object.keys(entry))add(key,lang,entry[key]);
   }
 }else{
   for(const [key,group] of Object.entries(data.players||{})){
     if(!group||typeof group!=='object')continue;
     for(const lang of ['vff','vf','vfq','vostfr','vo','default']){
       if(lang==='default'&&Object.keys(languages).some(l=>l!=='default'&&group[l]===group.default))continue;
       add(key,lang,group[lang]);
     }
   }
 }
 const rank=ref=>['vff','vf','vfq','vostfr','default','vo'].indexOf(ref.lang)*10+
   (ref.nativeMedia?0:ref.engine==='MoonGetter'?1:port.route(ref.url)==='Vidara'?2:ref.engine==='Vidzy'?3:port.route(ref.url)==='GenericIframe'?5:4);
 return found.sort((a,b)=>rank(a)-rank(b)).filter((ref,i,all)=>all.findIndex(y=>y.url===ref.url)===i);
}
async function resolveVersion(ref,read,onSource){
  let address,host=ref.engine,lang=languages[ref.lang];
  const audioFound=()=>{if(ref.lang==='default')lang='VF';if(ref.lang==='vostfr')throw Error('Doublage français')};
  if(ref.engine==='MoonGetter'){
    const candidates=(await read('moon',ref.url)).trim().split('\n').slice(0,5);
    for(const raw of sortedMedia(candidates)){
      try{address=await inspect(raw,read,0,audioFound);break}catch(_){}
    }
    host='UQLoad';
  }else if(ref.engine==='Vidzy'){
    const declaration=await read('page',ref.url);
    const value=(/\bSRC\s*=\s*("https:[^"\r\n]{1,4096}\.m3u8(?:\?[^"\r\n]{0,4096})?")/.exec(declaration)||[])[1];
    if(value)address=await inspect(JSON.parse(value),read,0,audioFound);
  }else if(ref.nativeMedia){address=await inspect(ref.url,read);host='GenericMedia'}else{
    const result=await port.resolve(ref.url,read,inspect);
    address=result.url;host=result.host;
  }
  if(address){onSource(host+' · '+lang,ref.url);return address}
  throw Error('Vidéo absente');
}
// Autre index public. Ne conserver ni les références temporaires ni le code des lecteurs.
const altSite='https://www.french-streaming.tv/';
function altRows(markup,x,ep){
 if(!markup||markup.length>1200000)throw Error('Fiche invalide');
 const txt=clean((/<title[^>]*>([^<]{2,360})<\/title>/i.exec(markup)||[])[1]);
 const rows=[],seen=new Set();
 const accept=(lang,url)=>{
   if(!lang||!/^https:\/\/uqload\.(?:net|vc|cx|is)\/embed-[a-zA-Z0-9]{6,32}\.html$/.test(url)||seen.has(url)||ep.skip&&ep.skip.has(url))return;
   if(ep.language==='VOSTFR'&&lang!=='vostfr'||ep.language==='VFF'&&lang!=='vff'||ep.language==='VFQ'&&lang!=='vfq')return;
   seen.add(url);rows.push({url,engine:'MoonGetter',lang});
 };
 if(x.series){
   const series=/^(.+?)\s*[-–:]\s*Saison\s*(\d+)\s+en streaming/i.exec(txt);
   if(!series||+series[2]!==ep.season||normalize(series[1])!==normalize(title(x.title)))throw Error('Série différente');
   for(const part of markup.split(/<div\s+class="selink">/i).slice(1,501)){
     const label=clean((/<span\b[^>]{0,800}>([^<]{1,290})</i.exec(part)||[])[1]);
     const m=/^(.+?)\s*[-–:]\s*Saison\s*(\d+)\s+[ée]pisode\s*(\d+)\s+en\s+(VF|VOSTFR)$/i.exec(label);
     if(!m||normalize(m[1])!==normalize(series[1])||+m[2]!==ep.season||+m[3]!==ep.num)continue;
     for(const a of part.match(/<a\b[^>]{1,750}>/gi)||[]){
       const ref=/\sdata-href="([^"]+)"/i.exec(a);
       if(ref)accept(m[4].toLowerCase(),ref[1]);
     }
   }
 }else{
   const film=/^Film\s+(.+)\s+\((\d{4})\)\s+en streaming/i.exec(txt);
   if(!film||!matches(x,{title:film[1],series:false,year:film[2]},ep))throw Error('Film différent');
   const language={FRENCH:'vf',TRUEFRENCH:'vff',VFF:'vff',VFQ:'vfq',VF:'vf',VOSTFR:'vostfr'};
   const defaults=[];
   for(const block of markup.split(/<div class="player-option\b/).slice(1,24)){
     const tags=block.match(/<div class="version-option"[^>]{1,640}>/gi)||[];
     for(const tag of tags){
       const code=(/\sdata-version="([A-Z]+)"/.exec(tag)||[])[1];
       const ref=(/\sdata-url="([^"]+)"/.exec(tag)||[])[1];
       if(code&&ref)accept(language[code],ref);
     }
     const def=/^[^>]{0,520}\sdata-url-default="([^"]+)"/.exec(block);
     if(def)defaults.push(def[1]);
   }
   for(const value of defaults)accept('default',value);
 }
 const score=v=>['vff','vf','vfq','vostfr','default'].indexOf(v.lang);
 return rows.sort((a,b)=>score(a)-score(b));
}
// Identifiants de fiches, sans adresse de lecteur. La saison, le titre, l’année
// et l’identifiant du catalogue doivent concorder avant de sauter la recherche.
const editionIndex=[[13,1994,0,"Forrest Gump","10854"],
 [671,2001,0,"Harry Potter à l'école des sorciers","1645"],
 [96677,2021,1,"Lupin","15106271"],
 [106379,2024,1,"Fallout","15116999"],
 [157336,2014,0,"Interstellar","15971"],
 [77338,2011,0,"Intouchables","2843"],
 [1084736,2024,0,"Le Comte de Monte-Cristo","15118603"],
 [693134,2024,0,"Dune : Deuxième partie","15116633"],
 [100088,2023,1,"The Last of Us","15113307"],
 [66732,2016,1,"Stranger Things","1510456"],
 [93405,2021,1,"Squid Game","15109327"],
 [1399,2011,1,"Game of Thrones","15108580"],
 [76479,2019,1,"The Boys","168300"],
 [71446,2017,1,"La Casa de Papel","170162"],
 [70523,2017,1,"Dark","16521"],
 [19885,2010,1,"Sherlock","10450"],
 [60574,2013,1,"Peaky Blinders","9566"],
 [1405,2006,1,"Dexter","15108082"],
 [94997,2022,1,"House of the Dragon","15112100"],
 [1402,2010,1,"The Walking Dead","9349"],
 [82856,2019,1,"The Mandalorian","169705"],
 [71912,2019,1,"The Witcher","169590"],
 [1668,1994,1,"Friends","16262"],
 [603,1999,0,"Matrix","9841"],
 [98,2000,0,"Gladiator","23"],
 [872585,2023,0,"Oppenheimer","15114539"],
 [361743,2022,0,"Top Gun : Maverick","15111555"],
 [467482,2018,0,"Le Grand Bain","167497"],
 [9421,1998,0,"Le Dîner de cons","14030"],
 [194,2001,0,"Le Fabuleux Destin d'Amélie Poulain","4140"],
 [496243,2019,0,"Parasite","15107886"],
 [286217,2015,0,"Seul sur Mars","4146"],
 [346698,2023,0,"Barbie","15114561"],
 [329,1993,0,"Jurassic Park","10693"],
 [16869,2009,0,"Inglourious Basterds","555"],
 [484468,2019,0,"Le Chant du loup","15108778"],
 [329865,2016,0,"Premier Contact","2990"],
 [11324,2010,0,"Shutter Island","793"],
 [96677,2021,2,"Lupin","15141123"]];
function localEdition(x,ep){
 if(!x||!x.tmdb||!x.year||String(x.id).startsWith('fs-'))return null;
 const r=editionIndex.find(t=>t[0]===Number(x.tmdb)&&t[1]===Number(x.year)&&
    t[2]===(x.series?ep.season:0)&&normalize(x.title)===normalize(t[3]));
 if(!r)return null;
 return {...x,id:'fs-'+r[4],title:r[3],fsSeasons:x.series?{[r[2]]:r[4]}:undefined};
}
async function altSource(x,ep,read,onSource=()=>{}){
 x=localEdition(x,ep)||x;
 const list=/^fs-[1-9]\d{0,11}$/.test(x.id)?[x]:(await frenchSearch(x.title,read)).filter(y=>matches(x,y,ep));
 if(list.length!==1)throw Error('Résultat ambigu');
 const row=list[0],name=slug(row.title);
 const id=x.series?(row.fsSeasons||{})[ep.season]:row.id.slice(3);
 if(!/^[1-9]\d{0,11}$/.test(id)||!/^[a-z0-9-]{1,142}$/.test(name))throw Error('Fiche absente');
 const path=(x.series?'serie/':'film/')+id+'-'+name+(x.series?'-saison-'+ep.season:'')+'.html';
 const data=await read('alt',altSite+path);
 const choices=altRows(data,row,ep);
 for(const ref of choices.slice(0,4)){
   try{return await resolveVersion(ref,read,onSource)}catch(_){}
 }
 throw Error('Aucune version accessible');
}
const webflix='https://webflix.art/api/';
function webVersion(v,x,ep,item){
 const season=Number(ep.season),episode=Number(ep.num);
 if(!v||v.slug!==item.s||!matches(x,{title:v.name,year:v.year,series:x.series},ep)||
    String(v.year)!==String(item.y)||x.year&&String(v.year)!==String(x.year))throw Error('Fiche Webflix différente');
 let players=v;
 if(x.series){
   if(x.tmdb&&v.tmdb_id&&String(x.tmdb)!==String(v.tmdb_id))throw Error('Série différente');
   const seasons=Array.isArray(v.seasons)&&v.seasons.filter(t=>Number(t.season_number)===season);
   if(!seasons||seasons.length!==1||!Array.isArray(seasons[0].episodes))throw Error('Saison absente');
   const rows=seasons[0].episodes.filter(t=>Number(t.episode_number)===episode);
   if(rows.length!==1||!rows[0].players)throw Error('Épisode absent');
   players=rows[0].players;
 }else if(String(v.id)!==String(item.i))throw Error('Film différent');
 // Seuls les lecteurs UQLoad connus sont admis. Aucun lien de téléchargement.
 const lang=!x.series&&/(?:^|-)vf(?:-|$)/.test(item.s)?'vf':'default';
 const links=[];
 for(const [key,url] of Object.entries(players)){
   if(!/^player[1-9]$/.test(key)||typeof url!=='string'||ep.skip&&ep.skip.has(url))continue;
   if(!/^https:\/\/uqload\.(?:is|vc|net|cx)\/embed-[a-zA-Z0-9]{6,32}\.html$/.test(url))continue;
   if(!links.some(t=>t.url===url))links.push({url,engine:'MoonGetter',lang});
 }
 return links;
}
async function webSource(x,ep,read,onSource=()=>{}){
 if(x.anime||ep.language&&ep.language!=='VF')throw Error('Version non indiquée');
 const query=title(x.title).replace(/\s+\(US\)$/i,'').trim().slice(0,70);
 const list=JSON.parse(await read('webflix',webflix+'search?q='+encodeURIComponent(query)+'&page=1&limit=10')).data;
 if(!Array.isArray(list))throw Error('Recherche Webflix');
 const found=list.slice(0,10).filter(i=>i&&i.t===(x.series?'series':'movie')&&/^[a-z0-9][a-z0-9-]{0,159}$/.test(i.s)&&
   matches(x,{title:i.n,year:i.y,series:x.series},ep)&&/^\d{4}$/.test(i.y)&&(!x.year||String(i.y)===String(x.year))&&
   (x.series||!String(x.id).startsWith('fs-')||x.id==='fs-'+i.i));
 if(found.length!==1)throw Error('Titre absent ou ambigu');
 const item=found[0],v=JSON.parse(await read('webflix',webflix+(x.series?'series':'movies')+'?slug='+item.s));
 for(const ref of webVersion(v,x,ep,item).slice(0,2)){
   try{return await resolveVersion(ref,read,onSource)}catch(_){}
 }
 throw Error('Aucun flux Webflix vérifié');
}
const zo='https://streamzo.fr';
function zoEpisode(html,entry,ep){
 const canonical=/<link\s+rel="canonical"\s+href="([^"]+)"/i.exec(html);
 const name=/<h1 class="detail-title">([^<]{1,204})</i.exec(html);
 const year=/<span class="mi">(\d{4})</.exec(html);
 if(!canonical||canonical[1]!==zo+entry.href||!name||normalize(clean(name[1]))!==normalize(clean(entry.titre))||
    !year||year[1]!==String(entry.year))throw Error('Fiche Streamzo différente');
 const refs=[],numbers=new Set();
 for(const button of html.match(/<button\b[^>]{1,820}>/gi)||[]){
   const attr=k=>(new RegExp('\\sdata-'+k+'="([^"]{1,440})"').exec(button)||[])[1];
   const lang=attr('lang'),num=attr('ep'),url=attr('src');
   if(attr('season')!==String(ep.season)||!/^[1-9]\d{0,3}$/.test(num)||!['vf','vostfr'].includes(lang)||!url)continue;
   const key=/^https:\/\/uqload\./.test(url)?'uqload':fsFrame.test(url)?'vidzy':'server';
   const row=versions({[lang]:{[num]:{[key]:url}}},{series:true},{num})[0];
   if(!row)continue;
   numbers.add(Number(num));
   if(Number(num)===ep.num&&(ep.language!=='VOSTFR'||lang==='vostfr')&&!(ep.skip&&ep.skip.has(url)))refs.push(row);
 }
 return {numbers:[...numbers].sort((a,b)=>a-b),refs:refs.sort((a,b)=>Number(a.lang!=='vf')-Number(b.lang!=='vf'))};
}
async function streamzo(x,ep,read,onSource=()=>{}){
 if(!x.series||x.anime||!['VF','VOSTFR'].includes(ep.language||'VF'))throw Error('Version absente');
 const query=title(x.title).replace(/\s+\(US\)$/i,'').trim().slice(0,70);
 const list=JSON.parse(await read('zo',zo+'/api/web/suggest?q='+encodeURIComponent(query))).suggestions;
 if(!Array.isArray(list))throw Error('Aucun résultat');
 const found=list.slice(0,55).filter(i=>i&&i.kind==='series'&&/^\/series\/[a-z0-9][a-z0-9-]{0,135}$/.test(i.href)&&
   matches(x,{title:i.titre,series:true},ep)&&/^\d{4}$/.test(i.year)&&(!x.year||String(i.year)===String(x.year)));
 if(found.length!==1)throw Error('Titre absent ou ambigu');
 const pick=found[0],data=zoEpisode(await read('zo',zo+pick.href),pick,ep);
 if(typeof ep.found==='function'&&data.numbers.length)ep.found(data.numbers,true);
 for(const ref of data.refs.slice(0,3)){
   try{return await resolveVersion(ref,read,onSource)}catch(_){}
 }
 throw Error('Épisode indisponible');
}
// Uniquement les fiches publiques. Ne jamais interpréter le script de la page.
// Catalogues documentés par ONYX. Aucun lecteur distant n'est exécuté dans le WebView.
function refsFor(rows,ep){
 const out=[],seen=new Set();
 for(const [lang,address] of rows){
   if(!['vff','vf','vfq','vostfr'].includes(lang)||typeof address!=='string')continue;
   if(ep.language&&ep.language!=='VF'&&ep.language.toLowerCase()!==lang)continue;
   const url=address.replace(/^https:\/\/uqload\.bz\/(embed-[a-zA-Z0-9]{6,32}\.html)$/,'https://uqload.vc/$1');
   if(seen.has(url)||ep.skip&&ep.skip.has(url))continue;
   const key=fsFrame.test(url)?'vidzy':/^https:\/\/uqload\.(?:net|vc|cx|is)\/embed-[a-zA-Z0-9]{6,32}\.html$/.test(url)?'uqload':
     /^https:\/\/(?:voe\.sx|streamtape\.com|vidara\.to|upstream\.to)\/e\/[a-zA-Z0-9_-]{5,42}$/.test(url)?'other':'';
   if(!key)continue;
   const ref=versions({players:{[key]:{[lang]:url}}},{series:false},ep)[0];
   if(ref){seen.add(url);out.push(ref)}
 }
 return out.sort((a,b)=>['vff','vf','vfq','vostfr'].indexOf(a.lang)-['vff','vf','vfq','vostfr'].indexOf(b.lang));
}
async function fromRows(rows,ep,read,notify){
 for(const ref of refsFor(rows,ep).slice(0,5)){
   try{return await resolveVersion(ref,read,notify)}catch(_){}
 }
 throw Error('Aucun lecteur compatible pour cette édition');
}
function movixRows(data,id,x,ep){
 const tm=data&&data.tmdb,meta=data&&data.metadata,match=data&&data.search&&data.search.bestMatch;
 if(!data||data.success!==true||!tm||String(tm.id)!==String(id)||data.type!==(x.series?'tv':'movie')||
    !meta||!meta.identity||meta.identity.accepted!==true||!match||
    meta.dateValidation&&meta.dateValidation.isAvailable===false)return [];
 if(x.year&&tm.release_date&&String(x.year)!==String(tm.release_date).slice(0,4))return [];
 let entries=data.players;
 if(x.series){
   const episode=data.episodes&&data.episodes[String(ep.num)];
   if(!episode||Number(episode.number)!==Number(ep.num)||Number(match.seasonNumber)!==Number(ep.season))return [];
   entries=episode.languages;
 }
 const rows=[];
 for(const lang of ['VFF','VF','VFQ','VOSTFR']){
   const list=entries&&entries[lang];if(!Array.isArray(list))continue;
   for(const r of list.slice(0,16))if(r&&r.type==='embed'&&!r.premium&&!/premium/i.test(r.player))rows.push([lang.toLowerCase(),r.url]);
 }
 return rows;
}
async function movix(x,ep,read,notify=()=>{}){
 let id=String(x.tmdb||'');
 const api='https://api.movix.fun/api/';
 if(!/^[1-9]\d{0,8}$/.test(id)){
   const query=title(x.title);
   if(!x.year||query.length<2||query.length>86)throw Error('Édition non identifiée');
   const search=JSON.parse(await read('movix',api+'search?title='+encodeURIComponent(query)));
   const ids=new Set((search.results||[]).filter(r=>r&&(x.series?['tv','series'].includes(r.type):r.type==='movie')&&normalize(r.name)===normalize(query)&&
     String(r.year)===String(x.year)&&/^[1-9]\d{0,8}$/.test(String(r.tmdb_id))).map(r=>String(r.tmdb_id)));
   if(ids.size!==1)throw Error('Correspondance ambiguë');
   id=[...ids][0];
 }
 const path=x.series?'tv/'+id+'/season/'+ep.season:'movie/'+id;
 const data=JSON.parse(await read('movix',api+'fstream/'+path));
 return fromRows(movixRows(data,id,x,ep),ep,read,notify);
}
async function animeIdentity(x,ep){
 let titles=[slug(title(x.title))],num=ep.num||1;
 if(String(x.id).startsWith('fra-')){
   await animation.load();
   const plan=samaPlan(x,ep);
   if(x.series&&!['saison1','saison1hs'].includes(plan.part))throw Error('Numérotation non comparable');
   if(x.series)num=plan.absolute;
   if(x.series&&plan.part==='saison1')titles.push(...plan.titles);
 }else if(x.series&&Number(ep.season)!==1)throw Error('Saison non comparable');
 if(String(x.id)==='fra-50497')titles=['dragon-ball-super-beerus'];
 if(!x.series&&String(x.id)==='fra-41046')titles.push('dragon-ball-super-broly');
 if(!x.series&&String(x.id)==='fra-44544')titles.push('dragon-ball-super-super-hero');
 return {titles:[...new Set(titles.filter(t=>t.length>=2&&t.length<=104))],num};
}
const faRoot='https://ww1.french-anime.com/';
function frenchAnimeCards(index,titles,ep){
 const cards=[],locations=/<loc>(https:\/\/ww1\.french-anime\.com\/(animes-vf|animes-vostfr|exclue|films-vf-vostfr)\/\d{1,7}-([a-z0-9-]{1,160})\.html)<\/loc>/g;
 let row;
 while((row=locations.exec(index))){
   const key=row[3].replace(/-(?:french|vf|vostfr)$/,'');
   if(!titles.includes(key))continue;
   const sub=/-vostfr$/.test(row[3])||row[2]==='animes-vostfr';
   const dub=/-french$|-vf$/.test(row[3])||row[2]==='animes-vf';
   const lang=sub?'vostfr':dub?'vf':'';
   if(ep.language==='VOSTFR'&&lang==='vf')continue;
   cards.push({url:row[1],key,lang});
 }
 return cards.sort((x,y)=>Number(x.lang==='vostfr')-Number(y.lang==='vostfr'));
}
function frenchAnimeRows(html,card,num,series){
 const name=slug(clean((/<h1[^>]*>([^<]{1,220})<\/h1>/.exec(html)||[])[1]));
 if(name.replace(/-(?:french|vf|vostfr)$/,'')!==card.key||!html.includes('rel="canonical" href="'+card.url+'"'))return [];
 if(/-vostfr$/.test(name)&&card.lang!=='vostfr'||/-(?:french|vf)$/.test(name)&&card.lang!=='vf')return [];
 const version=(/Version:<\/div>\s*<div[^>]*><span>(FRENCH|VOSTFR|VF)<\/span>/i.exec(html)||[])[1];
 const lang=version?version.toUpperCase()==='VOSTFR'?'vostfr':'vf':card.lang;
 if(!lang||card.lang&&card.lang!==lang)return [];
 const table=(/<div class="eps"[^>]*>([^<]+)<\/div>/.exec(html)||[])[1]||'';
 const entries=table.trim().split(/\r?\n/);
 if(!series&&entries.length!==1)return [];
 const record=entries.filter(s=>Number(s.split('!')[0])===Number(num));
 if(record.length!==1)return [];
 return (record[0].split('!')[1]||'').split(',').map(url=>[lang,url.trim()]);
}
async function frenchAnime(x,ep,read,notify=()=>{}){
 const {titles,num}=await animeIdentity(x,ep);
 const index=await read('frenchAnime',faRoot+'sitemap.xml');
 const cards=frenchAnimeCards(index,titles,ep);
 for(const card of cards.slice(0,3)){
   if(x.series&&card.url.includes('/films-vf-vostfr/'))continue;
   try{
     const html=await read('frenchAnime',card.url);
     return await fromRows(frenchAnimeRows(html,card,num,x.series),ep,read,notify);
   }catch(_){}
 }
 throw Error('Épisode FrenchAnime non confirmé');
}
function voirRows(html,page,lang){
 if(!html.includes('rel="canonical" href="'+page+'"'))return [];
 const block=/\bvar thisChapterSources\s*=\s*(\{[^\n]{1,48000}\});/.exec(html);
 if(!block)return [];
 const out=[];
 for(const html of Object.values(JSON.parse(block[1]))){
   const frame=/<iframe\s+src="(https:\/\/[^"]{10,180})"/.exec(html);
   if(frame)out.push([lang,frame[1]]);
 }
 return out;
}
async function voirAnime(x,ep,read,notify=()=>{}){
 const {titles,num}=await animeIdentity(x,ep);
 const root='https://voiranime.cx/anime/';
 for(const lang of ep.language==='VOSTFR'?['vostfr']:['vf','vostfr']){
   const key=({'fra-11':'naruto','fra-12':'one-piece','fra-1555':'naruto-shippuden','fra-50497':'dragon-ball-super-beerus'})[x.id]||titles[0];if(!key)break;
   const page=root+key+(lang==='vf'?'-vf/':'/');
   try{
     const html=await read('voirAnime',page);
     const links=(html.match(/https:\/\/voiranime\.cx\/anime\/[a-z0-9-]+\/[a-z0-9-]+\//g)||[]).filter(link=>{
       if(!link.startsWith(page+key+'-'))return false;
       const parts=link.slice((page+key+'-').length).split('-');
       return parts.length===2&&Number(parts[0])===Number(num)&&parts[1]===lang+'/';
     });
     if(!links.length)continue;
     const refs=voirRows(await read('voirAnime',links[0]),links[0],lang);
     return await fromRows(refs,ep,read,notify);
   }catch(_){}
 }
 throw Error('Épisode VoirAnime non confirmé');
}
function nakiosPage(x,ep){
 const key=slug(title(x.title));
 if(!key||key.length>136||!/^(?:19|20)\d{2}$/.test(x.year)||x.anime||String(x.id).startsWith('fra-'))return '';
 if(x.series&&(!/^[1-9]\d{0,2}$/.test(ep.season)||!/^[1-9]\d{0,3}$/.test(ep.num)))return '';
 return 'https://nakios.live/'+(x.series?'episode/'+key+'/'+ep.season+'-'+ep.num:'movie/'+key);
}
function nakiosRows(html,x,ep){
 const page=nakiosPage(x,ep);
 if(!page||!html||html.length>600000||!html.includes('<link rel="canonical" href="'+page+'"'))return [];
 const heading=(/<meta property="og:title"\s+content="([^"]{1,310})"/i.exec(html)||[])[1]||'';
 const suffix=x.series?/\s+Complet VF\/VOSTFR \| Nakios$/i:/\s+streaming vf, vostfr - Nakios$/i;
 if(!suffix.test(heading)||normalize(clean(heading.replace(suffix,'')))!==normalize(title(x.title)))return [];
 const year=(/<span>((?:19|20)\d{2})<\/span>/.exec(html)||[])[1];
 if(year!==String(x.year))return [];
 if(x.series){
   const ids=/>(\d+) Season (\d+) Episode<\/span>/.exec(html);
   if(!ids||ids[1]!==String(ep.season)||ids[2]!==String(ep.num))return [];
 }
 const raw=/\bconst videos\s*=\s*(\[\{[^\r\n]{1,40000}?\}\])\s*;/.exec(html);
 if(!raw)return [];
 let rows;
 try{rows=JSON.parse(raw[1])}catch(_){return []}
 const refs=[];
 for(const r of rows.slice(0,40)){
   if(!r||r.type!=='embed'||r.embed_type!=='iframe'||r.premium||r.is_premium||/premium/i.test(r.server_name+' '+r.label))continue;
   if(typeof r.link!=='string'||r.link.length>180)continue;
   // Nakios alterne « Uqload » et « uqload ». L'identifiant reste sensible à la casse.
   const lang=String(r.version).toLowerCase(),url=r.link.replace(/^https:\/\/[a-z0-9.]+\//i,m=>m.toLowerCase());
   if(!['vf','vff','vfq','vostfr'].includes(lang)||ep.skip&&ep.skip.has(url))continue;
   if(ep.language&&ep.language!=='VF'&&lang!==ep.language.toLowerCase())continue;
   const key=fsFrame.test(url)?'vidzy':/^https:\/\/uqload\.(?:net|vc|cx|is)\/embed-[a-zA-Z0-9]{6,32}\.html$/.test(url)?'uqload':'';
   if(!key)continue;
   const ref=versions({players:{[key]:{[lang]:url}}},{series:false},ep)[0];
   if(ref&&!refs.some(v=>v.url===url))refs.push(ref);
 }
 const score=r=>['vff','vf','vfq','vostfr'].indexOf(r.lang)*2+(r.engine==='MoonGetter'?0:1);
 return refs.sort((a,b)=>score(a)-score(b));
}
async function nakios(x,ep,read,notify=()=>{}){
 const page=nakiosPage(x,ep);
 if(!page)throw Error('Édition non identifiée');
 const refs=nakiosRows(await read('nakios',page),x,ep);
 for(const ref of refs.slice(0,4)){
   try{return await resolveVersion(ref,read,notify)}catch(_){}
 }
 throw Error('Aucun serveur Nakios validé');
}
function frenchCards(html){
 const results=[];
 for(const raw of html.split(/<div class=['"]search-item\b/).slice(1,81)){
  const name=clean((/class=['"]search-title['"]>([^<]+)</.exec(raw)||[])[1]);
  const original=clean((/alt='([^']*)'/.exec(raw)||[])[1])||name.replace(/ - série.*$/i,'');
  const poster=pic=>(/\/([\w-]+\.(?:jpg|png|webp))/i.exec(pic)||[])[1];
  const id=link=>(/^\/([1-9]\d{0,11})-/.exec(String(link))||[])[1];
  const encoded=(/data-seasons='([^']+)'/.exec(raw)||[])[1];
  if(!name||name.length>240)continue;
  if(encoded){
    try{
      const data=JSON.parse(clean(encoded));
      if(!Array.isArray(data))continue;
      const fsSeasons={},images={};
      for(const row of data.slice(0,200)){
        const key=row&&id(row.l);
        if(!key||!/^[1-9]\d{0,3}$/.test(row.n))continue;
        fsSeasons[row.n]=key;images[row.n]=poster(row.p);
      }
      const part=Number(Object.keys(fsSeasons)[0]);
      if(part&&original)results.push({id:'fs-'+fsSeasons[part],title:original,series:true,part,fsSeasons,quality:'FrenchStream',poster:images[part]});
    }catch(_){}
  }else if(/\s[-–]\sSaison\s+[1-9]\d{0,3}$/i.test(name)){
    const key=id((/location\.href='([^']+)'/.exec(raw)||[])[1]);
    const part=Number((/Saison\s+(\d+)$/i.exec(name)||[])[1]);
    const label=name.replace(/\s[-–]\sSaison\s+\d+$/i,'');
    if(key&&label&&part)results.push({id:'fs-'+key,title:label,series:true,part,fsSeasons:{[part]:key},quality:'FrenchStream',poster:poster(raw)});
  }else if(!/saison\s+\d/i.test(name)){
    const key=id((/location\.href='([^']+)'/.exec(raw)||[])[1]);
    if(key)results.push({id:'fs-'+key,title:title(name),series:false,year:(/\((\d{4})\)/.exec(name)||[])[1],poster:poster(raw),quality:'FrenchStream'});
  }
 }
 return results;
}
async function frenchSearch(q,read=request){
 const query=title(q).slice(0,70);
 if(query.length<2)return [];
 return frenchCards(await read('search',query));
}
function episodeNumbers(data){
 const rows=new Set();
 for(const lang of ['vff','vf','vfq','vostfr','vo']){
   for(const n of Object.keys(data[lang]||{})){
    if(/^[1-9]\d{0,3}$/.test(n)&&versions(data,{series:true},{num:+n,season:0}).length)rows.add(+n);
   }
 }
 return [...rows].sort((a,b)=>a-b);
}
async function french(x,ep,read,engine='',onSource=()=>{}){
 if(x.id&&x.id.startsWith('fra-')){
   await animation.load();
   ep=animation.match(x,ep);
 }
 const rows=[];
 x=localEdition(x,ep)||x;
 const pinned=/^fs-[1-9]\d{0,11}$/.test(x.id);
 let list=pinned?[x]:await frenchSearch(x.title,read);
 if(!pinned&&!x.series&&!list.some(y=>matches(x,y,ep))){
   const entry=animation.get(x);
   const titles=entry?[...entry.aliases].filter(t=>t!==x.title):[];
   if(String(x.tmdb)==='155'&&String(x.year)==='2008')titles.unshift('Batman - The Dark Knight : Le Chevalier noir');
   for(const alias of titles.slice(0,3)){
     const hits=await frenchSearch(alias,read).catch(()=>[]);
     const safe=hits.filter(y=>!y.series&&String(y.year)===String(x.year)&&matches({...x,title:alias},y,ep));
     if(safe.length===1){list=[{...safe[0],title:x.title}];break}
   }
 }
 for(const item of list){
  const key=item.series?(item.fsSeasons||{})[ep.season]:item.id.slice(3);
  if(!/^[1-9]\d{0,11}$/.test(key)||!!item.series!==!!x.series)continue;
  if(!pinned&&!matches(x,{...item,season:item.series?ep.season:0},ep))continue;
  if(!rows.includes(key))rows.push(key);
 }
 for(const id of rows.slice(0,2)){
  const paths=x.series?['ep-data.php?id=','engine/ajax/sx.php?p=']:['engine/ajax/film_api.php?id='];
  const tried=new Set();
  for(const path of paths){
   let data;
   try{data=JSON.parse(await read('page','https://fs2.site/'+path+id))}catch(_){continue}
   if(!data||data.error||data.premium===true)continue;
   if(ep.expectedCount){
     const n=episodeNumbers(data);
     const declared=Math.max(...['vf','vff','vfq','vostfr','vo'].map(k=>Object.keys(data[k]||{}).filter(i=>/^[1-9]\d{0,3}$/.test(i)).length));
     if(declared!==ep.expectedCount||!n.includes(ep.num))continue;
   }
   if(pinned&&x.series&&typeof ep.found==='function'){
     const numbers=episodeNumbers(data);if(numbers.length)ep.found(numbers);
   }
   const choices=versions(data,x,ep);
   // Laisser une chance à la VOSTFR et aux lecteurs directs avant les relais externes.
   const priority=r=>(r.lang==='vo'?70:r.lang==='default'?35:r.lang==='vostfr'?15:0)+(r.engine==='MoonGetter'||r.nativeMedia?0:r.engine==='Vidzy'?4:port.route(r.url)==='GenericIframe'?25:6);
   if(ep.language==='VF')choices.sort((a,b)=>priority(a)-priority(b));
   for(const ref of choices){
     if(engine&&ref.engine!==engine||ep.skip&&ep.skip.has(ref.url)||tried.has(ref.url)||tried.size>=6)continue;
     if(ref.lang==='vo'||ref.lang==='vostfr'&&ep.language!=='VOSTFR'&&ep.language!=='VF')continue;
     if(x.id&&x.id.startsWith('fra-')&&ref.lang==='default')continue;
     if(ep.language==='VOSTFR'&&ref.lang!=='vostfr')continue;
     if(ep.language==='VFF'&&ref.lang!=='vff'||ep.language==='VFQ'&&ref.lang!=='vfq')continue;
     tried.add(ref.url);
     try{
       return await resolveVersion(ref,read,onSource);
     }catch(_){}
   }
  }
 }
 throw Error('Pas de VF accessible');
}
// Seules les métadonnées sont réutilisées. Chaque lecture résout son propre flux.
const fiches=new Map();
async function request(kind,url){
 const allowed=kind==='vod'&&/^(?:search|info|check)\//.test(url)||kind==='dbfr'||kind==='animeindex'&&url.startsWith(atlas+'/catalogue/')||kind==='alt'||kind==='webflix'||kind==='zo'||kind==='sama'&&url.startsWith('https://anime-sama.tv/catalogue/')||kind==='search'||kind==='page'&&url.startsWith('https://fs2.site/');
 if(!allowed&&!['movix','voirAnime','frenchAnime','nakios'].includes(kind))return fetchOne(kind,url);
 const key=kind+'|'+url, now=Date.now();
 for(const [k,v] of fiches)if(now-v.time>60000)fiches.delete(k);
 if(fiches.has(key))return fiches.get(key).value;
 if(fiches.size>=6)fiches.delete(fiches.keys().next().value);
 const entry={time:now};
 entry.value=fetchOne(kind,url).then(text=>{
   if((!text||text.length>450000||kind==='page'&&!text.trim().startsWith('{'))&&fiches.get(key)===entry)fiches.delete(key);
   return text;
 }).catch(e=>{if(fiches.get(key)===entry)fiches.delete(key);throw e});
 fiches.set(key,entry);
 return entry.value;
}
async function fetchOne(kind,url){
 const response=await fetch('native/'+kind+'/'+encodeURIComponent(url),{cache:'no-store'});
 if(!response.ok)throw Error('Serveur indisponible');
 return response.text();
}
function selection(){return [{id:'fs-15107886',title:'Parasite',series:false,anime:false,tmdb:'496243',poster:'7hLSzZX2jROmEXz2aEoh6JKUFy2.jpg',language:'VF',year:'2019',quality:'HD'},...[{"id":"/movies/the-goldman-case/972118","title":"Le Procès Goldman","series":false,"anime":false,"tmdb":"972118","poster":"mMypGSCFv7G7QhHIKjM60aNbFzC.jpg","language":"VF","year":"2023","quality":"HD"},{"id":"/movies/the-intouchables/77338","title":"Intouchables","series":false,"anime":false,"tmdb":"77338","poster":"i97FM40bOMKvKIo3hjQviETE5yf.jpg","language":"VF","year":"2011","quality":"HD"},{"id":"/movies/anatomy-of-a-fall/915935","title":"Anatomie d'une chute","series":false,"anime":false,"tmdb":"915935","poster":"nSwQKCsDdj2S56mG7Yz2YGfrLT6.jpg","language":"VF","year":"2023","quality":"HD"}],publicCopy(),...[{"id":"fs-15108732","title":"Avatar","year":"2009","series":false,"poster":"v5Y8pVwJK68SKQQ1GRbIB1hkPDy.jpg","quality":"HD"},{"id":"fs-15109316","title":"Dune","year":"2021","series":false,"poster":"qpyaW4xUPeIiYA5ckg5zAZFHvsb.jpg","quality":"HD"},{"id":"fs-15106271","title":"Lupin","year":"2021","series":true,"poster":"18PnvdheUrcwdDoyjDAAeJhbhGZ.jpg","quality":"HD","part":1,"fsSeasons":{"1":"15106271","2":"15141123","3":"15115180","4":"15141118"}},{"id":"fs-15112935","title":"Mercredi","year":"2022","series":true,"poster":"wwxhifzkUzv6XZIy5gNFN2ER8kx.jpg","quality":"HD","part":1,"fsSeasons":{"1":"15112935","2":"15121915"}},{"id":"fs-1022","title":"Inception","year":"2010","series":false,"poster":"aej3LRUga5rhgkmRP6XMFw3ejbl.jpg","quality":"HD"},{"id":"fs-9561","title":"Breaking Bad","year":"2008","series":true,"poster":"icR10XfPhgszVOKhBXAIJQXpCmV.jpg","quality":"HD","part":1,"fsSeasons":{"1":"9561","2":"9562","3":"9563","4":"9564","5":"9565"}},{"id":"fs-986","title":"Titanic","year":"1997","series":false,"poster":"vpsvHLkoeKUjceIMeNSqCp3xEyY.jpg","quality":"HD"},{"id":"fs-74","title":"Entre les murs","series":false,"year":"2008","poster":"8EM2HAg6AOaspyRaUJw8JHi0ugA.jpg","quality":"FrenchStream"},{"id":"fs-166193","title":"The Office (US)","series":true,"year":"2005","poster":"dsjvCIcKbtE8WYdtiCT2N6I6Szr.jpg","part":1,"fsSeasons":{"1":"166193","2":"15107615","3":"15108530","4":"15108564","5":"166197","6":"15108563","7":"15108377","8":"15108562","9":"166201"},"quality":"FrenchStream"},{"id":"fs-15107356","title":"Sur écoute (The Wire)","series":true,"year":"2002","poster":"sxXhu4KkNuDqIZxFXrUGcxiwZMd.jpg","part":1,"fsSeasons":{"1":"15107356","2":"11233","3":"11234","4":"11235","5":"11232"},"quality":"FrenchStream"},{"id":"fs-13677","title":"Rosetta","series":false,"year":"1999","poster":"zdWX3mNm9rzEU9f363y0NPehFrS.jpg","quality":"FrenchStream"}],...[{"id":"rav-78758144","title":"Mamie-sitting","series":false,"poster":"x9e7mQVShfZqsYRwy5kbwnMRvxH.jpg","year":"2025","part":1,"episodeCount":0,"quality":"Ravpaz"},{"title":"Missions Croisées","year":"2024","series":false,"poster":"239re3moogWxfOoDqLxn64r2o5b.jpg","id":"/movies/mission-cross/1002088"},{"title":"Ghost Soldier","year":"2026","series":false,"poster":"cKN3Dhlp6GY2VppTUJ5mUX6vSsS.jpg","id":"/movies/ghost-soldier/1562642"},{"id":"rav-78771200","title":"Harry Potter à l'école des sorciers","series":true,"poster":"gGB2SYZl4nYBkzMWs6k7i4xUPqs.jpg","year":"2026","part":1,"episodeCount":2,"quality":"Ravpaz"},{"id":"rav-78766848","title":"Les nouvelles caméras cachées de François Damiens","series":false,"poster":"3HUyiZSsvqz6HciedAEKIW6apBK.jpg","year":"2026","part":1,"episodeCount":0,"quality":"Ravpaz"}]]}
async function animePlayer(x,ep,read,onSource=()=>{}){
 await animation.load();
 if(ep.language==='VOSTFR')throw Error('Sous-titres français non confirmés');
 const {link,language}=await animation.player(x,ep);
 if(ep.skip&&ep.skip.has(link))throw Error('Déjà testé');
 let url,label;
 if(/^https:\/\/uqload\.(?:vc|net|cx)\/embed-[A-Za-z0-9]{6,32}\.html$/.test(link)){
   const list=await read('moon',link);
   for(const v of sortedMedia(list.trim().split('\n')).slice(0,5)){
     try{url=await inspect(v,read);break}catch(_){}
   }
   label='UQLoad';
 }else if(port.route(link)){
   const result=await port.resolve(link,read,inspect);
   url=result.url;label=result.host;
 }else{
   url=await inspect(link,read);label='Direct';
 }
 if(!url)throw Error('Référence absente');
 onSource(label+' · '+(language==='vo'?'VO annoncée':'VF'),link);return url;
}
// Une saison est lue comme des données, sans exécuter le JavaScript du site.
// La référence de l’hébergeur n’est demandée que pour l’épisode sélectionné.
const samaBase='https://anime-sama.tv';
function slug(s){
 return clean(s).toLowerCase().replace(/œ/g,'oe').normalize('NFD').replace(/[\u0300-\u036f]/g,'').replace(/['’]/g,'-').replace(/[^a-z0-9]+/g,'-').replace(/^-+|-+$/g,'');
}
function samaPlan(x,ep){
 const entry=animation.get(x);
 const {s,e}=animation.episode(x,ep);
 const id=String(x.id);
 if(!entry||!e||/live[ -]?action|sans fillers?|récapitulatif/i.test(s.label))throw Error('Édition spéciale');
 const arc=/\bsaga\s*(\d{1,2})\b/i.exec(s.label);
 const season=arc?Number(arc[1]):s.actual;
 if(x.series&&(!season||!e.actual||e.actual<e.num))throw Error('Saison non comparable');
 if(!x.series&&(s.count!==1||!x.year))throw Error('Film ambigu');
 const first=s.episodes[0].actual;
 if(x.series&&(!first||e.actual-first!==e.num-s.episodes[0].num||(!arc&&e.num!==e.actual&&first!==1)))throw Error('Numérotation non comparable');
 if(['fra-41046','fra-44544'].includes(id)&&!x.series){
   const n=id==='fra-41046'?1:2;
   return {id,part:'film',titles:['dragon-ball-super'],count:2,ordinal:n,absolute:n};
 }
 if(id==='fra-50497'){
   if(!x.series||season!==1||s.count!==12||e.actual!==e.num||e.num<1||e.num>12)throw Error('Édition Beerus inconnue');
   return {id,part:'saison1hs',titles:['dragon-ball-super'],count:12,ordinal:e.num,absolute:e.num};
 }
 const part=x.series?'saison'+season:'film';
 const aliases=entry.aliases.map(slug).filter(v=>v.length>=2&&v.length<=115);
 const verified={'fra-21':'evangelion','fra-7442':'shingeki-no-kyojin','fra-1555':'naruto-shippuden','fra-11':'naruto','fra-12':'one-piece','fra-41370':'demon-slayer'};
 if(verified[id])aliases.unshift(verified[id]);
 const titles=[...new Set(aliases)];
 if(!titles.length||/sans-fillers/.test(titles[0]))throw Error('Titre absent');
 return {id,part,titles,count:s.count,ordinal:e.num,absolute:e.actual};
}
function samaArc(html,plan){
 if(plan.id!=='fra-210'||plan.part!=='saison1'||plan.absolute!==plan.ordinal)return plan;
 // Détective Conan est numéroté en continu dans FRAnime. Le catalogue cible
 // indique les bornes de chaque saison. Refuser les intervalles incohérents.
 const ranges=[],rx=/panneauAnime\("Saison (\d+) \[[ÉE]pisodes? (\d+) [àa] (\d+)\]",\s*"saison(\d+)\/(?:vf|vostfr)"\)/gi;
 let m;
 while((m=rx.exec(html))){
  const [season,start,stop,part]=m.slice(1).map(Number);
  if(season===part&&stop>=start&&start>0&&plan.absolute>=start&&plan.absolute<=stop){
   ranges.push({...plan,part:'saison'+part,count:stop-start+1,ordinal:plan.absolute-start+1});
  }
 }
 if(!ranges.length||ranges.some(p=>p.part!==ranges[0].part||p.ordinal!==ranges[0].ordinal))throw Error('Découpage des saisons inconnu');
 return ranges[0];
}
function samaRows(html,path,plan){
 if(!html||html.length>1200000)throw Error('Fiche trop longue');
 const canonical=/<link\s+rel=["']canonical["']\s+href=["']([^"']+)["']/i.exec(html);
 if(!canonical||canonical[1]!==path)throw Error('Fiche différente');
 if(plan.id==='fra-41046'||plan.id==='fra-44544'){
   const names=(html.match(/newSPF\("[^"\n]{1,140}"\)/g)||[]).map(t=>normalize(t.slice(8,-2)));
   if(names.length!==2||names[0]!=='broly'||names[1]!=='superhero')throw Error('Ordre des films différent');
 }
 const j=(/\bvar\s+epsJeton\s*=\s*"([a-zA-Z0-9._-]{8,180})"/.exec(html)||[])[1];
 const data=(/\bvar\s+epsMeta\s*=\s*(\{[^\n;]{2,650000}\})\s*;/.exec(html)||[])[1];
 if(!j||!data)throw Error('Liste absente');
 const metadata=JSON.parse(data);
 const players=[],rx=/\bvar\s+eps[0-9]{1,2}\s*=\s*(\[[^\n;]{2,155000}\])\s*;/g;
 let m;
 while((m=rx.exec(html))&&players.length<15){
   const links=JSON.parse(m[1]);
   if(!Array.isArray(links))continue;
   // Pour ces deux saisons, la liste VF ne comporte que le début du catalogue.
   const prefix=plan.part==='saison1'&&path.endsWith('/vf/')&&plan.absolute===plan.ordinal&&
     ((plan.id==='fra-12531'&&plan.count===82&&links.length===51)||
      (plan.id==='fra-13209'&&plan.count===171&&links.length===170));
   if((links.length!==plan.count&&!prefix)||plan.ordinal>links.length)continue;
   const token=/^lien:([1-9]\d{0,11})$/.exec(links[plan.ordinal-1]||'');
   if(!token)continue;
   const meta=metadata[token[1]];
   if(!Array.isArray(meta)||typeof meta[0]!=='string'||meta[1]===true)continue;
   const h=meta[0].toLowerCase();
   if(/^uqload\.(?:vc|net|cx)$/.test(h)||port.route('https://'+h+'/e/example1234')){
     players.push({h,rank:h.startsWith('uqload.')?0:port.route('https://'+h+'/e/example1234')==='VidMoLy'?1:2,url:samaBase+'/api/lien.php?j='+j+'&l='+token[1]});
   }
 }
 return players.sort((a,b)=>a.rank-b.rank);
}
async function sama(x,ep,read,onSource=()=>{},engine=''){
 if(!['VF','VOSTFR'].includes(ep.language||'VF'))throw Error('Doublage non précisé');
 await animation.load();
 let plan=samaPlan(x,ep);
 if(plan.id==='fra-210')plan=samaArc(await read('sama',samaBase+'/catalogue/detective-conan/'),plan);
 const langs=ep.language==='VOSTFR'||plan.id==='fra-50497'?['vostfr']:['vf','vostfr'];
 let last='Aucune saison correspondante';
 for(const lang of langs){
  for(const name of plan.titles.slice(0,2)){
   const page=samaBase+'/catalogue/'+name+'/'+plan.part+'/'+lang+'/';
   let rows;
   try{rows=samaRows(await read('sama',page),page,plan)}catch(err){last=err.message;continue}
   if(!rows.length)continue;
   if(engine)rows=rows.filter(v=>engine==='UQLoad'?v.rank===0:port.route('https://'+v.h+'/e/example1234')===engine);
   for(const row of rows.slice(0,2)){
    try{
     const reply=JSON.parse(await read('sama',row.url)),ref=reply.u;
     if(typeof ref!=='string'||ref.length>500||ep.skip&&ep.skip.has(ref))continue;
     const u=new URL(ref);
     if(u.hostname!==row.h||u.protocol!=='https:'||u.port||u.username||u.password||u.hash)continue;
     let host,url;
     if(/^https:\/\/uqload\.(?:vc|net|cx)\/embed-[a-zA-Z0-9]{6,32}\.html$/.test(ref)){
       const candidates=await read('moon',ref);
       for(const address of sortedMedia(candidates.trim().split('\n')).slice(0,5)){
         try{url=await inspect(address,read);break}catch(err){last=err.message}
       }
       host='UQLoad';
     }else if(port.route(ref)){
       const found=await port.resolve(ref,read,inspect);
       url=found.url;host=found.host;
     }
     if(url){onSource(host+' · '+lang.toUpperCase(),ref);return url}
    }catch(err){last=err.message}
   }
   break;
  }
 }
 throw Error(last);
}
// En automatique les catalogues sont interrogés ensemble. Un catalogue lent
// ne doit pas immobiliser la télécommande après la première réponse valide.
function preferred(readers){
 return {name:'Automatique',get:(x,ep,read,notify=()=>{})=>new Promise((resolve,reject)=>{
   let pending=readers.length,closed=false,timer;
   const good=[],playback=new Map(),checks=new Map();
   let extended=false,waitingForHD=false;
   const hdPending=new Set(readers.filter(r=>['FrenchStream','French Streaming','Streamzo'].includes(r.name)));
   const bestMatch=()=>good.sort((a,b)=>a.language-b.language||b.v.height-a.v.height||b.v.width-a.v.width||b.v.rate-a.v.rate||a.index-b.index)[0];
   function fullWidth(){
     const best=bestMatch();
     return best.language===(ep.language==='VOSTFR'?1:0)&&
       (best.v.height>=1080||best.v.width>=1920&&best.v.height>=720);
   }
   function compare(){
     if(closed)return;
     // Sans piste large, laisser finir les recherches déjà lancées. La grille
     // peut afficher la fiche pendant que la sélection pour la lecture se termine.
     if(!read.waitHD||fullWidth())return finish();
     const extra=Math.min(read.waitHD,read.deadline-Date.now());
     if(!(extra>0))return finish();
     extended=true;
     if(read.preview)read.preview();
     timer=setTimeout(()=>{
       const more=Math.min(4200,read.deadline-Date.now());
       // Laisser finir les sources HD déjà parties si le meilleur choix reste une petite image.
       if(!hdPending.size||bestMatch().v.height>480||!(more>0))return finish();
       waitingForHD=true;
       timer=setTimeout(finish,more);
     },extra);
   }
   function finish(){
     if(closed)return;
     closed=true;clearTimeout(timer);
     if(!good.length){reject(Error('Aucun flux valide'));return}
     const best=bestMatch();
     if(read.selected)read.selected(readers[best.index].name);
     if(read.quality)read.quality(best.v,best.i,best.n,best.multi,best.master,best.entry,best.offers);
     notify(best.label,best.ref);
     resolve(best.url);
   }
   if(!pending)return finish();
   readers.forEach(async(source,index)=>{
     const item={index,v:{height:0,width:0,rate:0},i:0,n:1,label:source.name};
     const fetchPart=async(k,path)=>{
       if(closed)throw Error('Sélection terminée');
       // Une seule vérification par adresse pendant ce choix, même si les
       // catalogues utilisent des noms de langue différents pour la même VF.
       if(k==='moon'||k==='page'&&fsFrame.test(path)||
          (k==='list'||k==='probe')&&/^https:\/\/(?:strm\d+\.uqload\.vc|u\d+\.vidzy\.org)\//.test(path)){
         const key=k+'|'+path;
         if(checks.has(key))return checks.get(key);
         if(checks.size<18){
           const work=read(k,path);
           checks.set(key,work);
           return work;
         }
       }
       return read(k,path);
     };
     fetchPart.rejected=read.rejected;
     fetchPart.quality=(v,i,n,multi,master,entry,offers)=>Object.assign(item,{v,i,n,multi,master,entry,offers});
     const args={...ep,playback,found:(numbers)=>{if(!closed&&ep.found)ep.found(numbers,true)}};
     try{
       item.url=await source.get(x,args,fetchPart,(label,ref)=>{item.label=source.name+' · '+label;item.ref=ref});
       if(closed||!item.url)return;
       item.language=/· VF(?:F|Q)?$/.test(item.label)?0:/· VOSTFR$/.test(item.label)?1:2;
       if(read.confirm)read.confirm(source.name,item);
       good.push(item);
       if(good.length===1){
         const delay=read.window||4200;
         timer=setTimeout(compare,read.deadline?Math.min(delay,Math.max(0,read.deadline-Date.now())):delay);
       }else if(extended&&fullWidth())finish();
     }catch(_){}finally{
       hdPending.delete(source);
       if(!--pending||waitingForHD&&!hdPending.size)finish();
     }
   });
 })};
}
function automatic(all,language){
 const use=all.filter(p=>!p.manual&&(language==='VF'||!['Ravpaz','Webflix'].includes(p.name)));
 const known=use.filter(p=>['Moviez','Coflix','FrenchStream','French Streaming','Webflix','Streamzo','Anime Sama AT','DBFR TV','TokyVideo','Nakios','Movix','FrenchAnime','VoirAnime'].includes(p.name));
 if(known.length<2)return use;
 const joint=preferred(known);
 return use.flatMap?use.flatMap(p=>p===known[0]?[joint]:known.includes(p)?[]:[p]):
   use.filter(p=>!known.includes(p)||p===known[0]).map(p=>p===known[0]?joint:p);
}
// Correspondances de films vérifiées par année et édition, sans URL de lecture.
const dbFilms=[["15129437","Dragon Ball Z - La Résurrection de ‘F’","2015","2eNCSu4hpHhULOW1AChZMXbmx6E.jpg",8676],["15129424","Dragon Ball Z - Battle of Gods","2013","dlY37gsVWFKsbMQt7LF9vFfsAsC.jpg",7176],["15129435","Dragon Ball Z - L'épisode de Bardock","2011","x08PJ3wXDnA2tnf2K7VIAZvIrc0.jpg",0],["15129441","Dragon Ball Z - Le Plan d'éradication des Super Saiyens","2010","A3ErQXAF9rfYjdxJYzcPglTdytE.jpg",0],["15138176","Dragon Ball Z - Salut ! Son Goku et ses amis sont de retour !!","2008","52WV1WGQ5awp4QB7zLaFfxgKqSg.jpg",0],["15124644","Dragon Ball Z - Fusions","1995","jwAF2PBrQdugBb5Ncd7krQlEubW.jpg",805],["15124646","Dragon Ball Z - L’Attaque du dragon","1995","n87Le7Q3kaaq3KdtxRHdUsOhymy.jpg",806],["15124642","Dragon Ball Z - Rivaux dangereux","1994","81vk4aJ4nSpfQFOT8Xscra9UwoB.jpg",803],["15124643","Dragon Ball Z: Bio-Broly","1994","pKJ3G9d8gt20P3k1swSD9KRz2Wd.jpg",804],["15124641","Dragon Ball Z - Les Mercenaires de l’espace","1993","fV5bvAM6aR0zIvg9QrehI7q8OeF.jpg",802],["15124648","Dragon Ball Z - L'Histoire de Trunks","1993","gXBDrxiPFhk90vw0nejMfwcJBTy.jpg",875],["15129419","Dragon Ball Z - Broly le super guerrier","1993","lGcTDElHglWUzgjb0TBcAF6L4MU.jpg",801],["15124638","Dragon Ball Z - Cent Mille Guerriers de métal","1992","a0cjhGalxyYY85wQ2IJ1GUA1W30.jpg",799],["15124640","Dragon Ball Z - L’Offensive des cyborgs","1992","gX7dECPXIi9xhfVVwOiFktBcHHz.jpg",800],["15124636","Dragon Ball Z - La Menace de Namek","1991","v9yiNLk8UyuC1Ord7eLkWwOC0tF.jpg",797],["15124637","Dragon Ball Z - La Revanche de Cooler","1991","uW2x0PboD4KnqZ2HfQxBwThj1WN.jpg",798],["15124633","Dragon Ball Z - Le Robot des glaces","1990","1cqdD4l9Urd2KBjOotYy5g4CtpP.jpg",795],["15124634","Dragon Ball Z - Le Combat fratricide","1990","g8XlPMTALriy3ShCW0cjF9kaRvA.jpg",796],["15124647","Dragon Ball Z - Baddack contre Freezer","1990","a5FjrOmVTlogCltQjJ4ik038eq8.jpg",0],["15124632","Dragon Ball Z - À la poursuite de Garlic","1989","snV4SCTOYwJ2DbshjgFz4o3EsRv.jpg",794],["15113067","Dragon Ball Super : Super Hero","2022","pi0iZOEHeA3ih4p1IwAG4x2DZNH.jpg",44544],["167300","Dragon Ball Super - Broly","2018","baxPKXiQCNMdccDGebcnZdHhIzC.jpg",41046],["15137653","Dragon ball GT - 100 ans après","1997","dxowsH5gN035tk10XrREhTLPNxR.jpg",877],["15129421","Dragon Ball - L'Armée du Ruban Rouge","1996","g2CwFpRh3qESidu6SUHifRK30jy.jpg",0],["15129417","Dragon Ball - L’Aventure mystique","1988","td6wniRwGI2iAlIlViR8sFe801M.jpg",0],["15124628","Dragon Ball - La Légende de Shenron","1986","fBcCSEiXfDIoWYmdmzEs99g7G8z.jpg",0],["15124629","Dragon Ball - Le Château du démon","1987","7z1cYNscKRcWxsKSFk6Xd3z40PY.jpg",0]];
function linkedFilm(x){
 if(!x||!x.year)return null;
 const row=dbFilms.find(t=>(t[4]&&x.id==='fra-'+t[4]||x.id==='fs-'+t[0]||
    (!x.series&&normalize(x.title)===normalize(t[1])))&&String(x.year)===t[2]);
 if(!row)return null;
 return {id:'fs-'+row[0],title:row[1],series:false,year:row[2],poster:row[3],anime:true,quality:'Film · Animation'};
}
function animationFilms(){
 return dbFilms.map(t=>linkedFilm({id:'fs-'+t[0],year:t[2]}));
}
// Second catalogue public. Les lecteurs ne sont associés que par l’épisode
// numéroté de la même édition ou par le nom du film dans sa collection.
const atlas='https://animesama.at';
const filmLabels={
 'fs-15124647':['dragon-ball-z','Bardock, le père de Goku'],
 'fs-15124642':['dragon-ball-z','Rivaux Dangereux'],
 'fs-15124648':['dragon-ball-z',"L'Histoire de Trunks"],
 'fs-15113067':['dragon-ball-super','Super Hero'],
 'fs-167300':['dragon-ball-super','Broly']
};
function indexEpisode(raw,plan,name,lang){
 if(typeof raw!=='string'||raw.length>1200000)throw Error('Fiche invalide');
 const block=/\bwindow\.asLecteur\s*=\s*(\{[^\n;]{5,680000}\})\s*;/.exec(raw);
 if(!block)throw Error('Données absentes');
 const r=JSON.parse(block[1]);
 if(!r||r.saison!==plan.part||r.lang!==lang||r.film!==(plan.part==='film')||
   normalize(r.titre)!==normalize(name)||!Array.isArray(r.episodes)||r.episodes.length>2500)throw Error('Mauvaise édition');
 const list=r.episodes;
 let entry;
 if(plan.label){
  const found=list.filter(x=>x&&normalize(x.label)===normalize(plan.label));
  if(found.length!==1)throw Error('Titre absent ou ambigu');
  entry=found[0];
 }else{
  if(list.length!==plan.count||list.some((e,i)=>!e||e.num!==i+1))throw Error('Numérotation différente');
  entry=list[plan.ordinal-1];
  if(!r.film&&entry){
   const n=/^[ÉE]pisode\s*(\d+)$/i.exec(entry.label);
   if(!n||![plan.absolute,plan.ordinal].includes(+n[1]))throw Error('Épisode différent');
  }
 }
 if(!entry||!Number.isSafeInteger(entry.id)||entry.id<1||entry.id>999999999||list.filter(e=>e&&e.id===entry.id).length!==1)throw Error('Identifiant absent');
 return entry.id;
}
async function indexAnime(x,ep,read,onSource=()=>{}){
 if(!['VF','VOSTFR'].includes(ep.language||'VF'))throw Error('Doublage non précisé');
 const film=linkedFilm(x),pair=film&&filmLabels[film.id];
 let plan;
 if(pair){
  if(x.series&&(ep.season!==1||ep.num!==1))throw Error('Édition spéciale');
  plan={part:'film',titles:[pair[0]],label:pair[1]};
 }else{
  if(!String(x.id).startsWith('fra-'))throw Error('Série absente');
  await animation.load();plan=samaPlan(x,ep);
  if(plan.part==='film'&&plan.count!==1)throw Error('Film ambigu');
 }
 for(const lang of ep.language==='VOSTFR'||plan.id==='fra-50497'?['vostfr']:['vf','vostfr']){
  for(const name of plan.titles.slice(0,2)){
   try{
    const path='/catalogue/'+name+'/'+plan.part+'/'+lang+'/';
    const html=await read('animeindex',atlas+path);
    const id=indexEpisode(html,plan,name,lang);
    const raw=await read('animeindex',atlas+'/wp-json/animesama/v1/episode-servers?id='+id);
    if(!raw||raw.length>24000)continue;
    const refs=JSON.parse(raw).servers;
    if(!Array.isArray(refs)||refs.length>30)continue;
    for(const entry of refs){
     const u=entry&&entry.url;
     if(typeof u!=='string'||ep.skip&&ep.skip.has(u))continue;
     const engine=/^https:\/\/uqload\.(?:net|vc|cx|is)\/embed-[a-zA-Z0-9]{6,32}\.html$/.test(u)?'MoonGetter':
       /^https:\/\/(?:ansembed\.net|vidmoly\.(?:to|me))\/embed-[a-zA-Z0-9]{6,32}\.html$/.test(u)?'VidMoLy':'';
     if(!engine)continue;
     try{return await resolveVersion({url:u,engine,lang},read,onSource)}catch(_){}
    }
    break;
   }catch(_){}
  }
 }
 throw Error('Aucun lecteur compatible');
}
// Une fiche et une année vérifiées pour chaque film. Aucune adresse de média en dur.
const dbFrSlugs={
 "fs-15129437": "dragon-ball-z-movie-15-fukkatsu-no-f",
 "fs-15129424": "dragon-ball-z-movie-14-kami-to-kami",
 "fs-15124644": "fusion-reborn",
 "fs-15124646": "wrath-of-dragon",
 "fs-15124643": "bio-broly",
 "fs-15124641": "bojack-unbound",
 "fs-15129419": "broly-legendary-ssj",
 "fs-15124638": "return-of-cooler",
 "fs-15124640": "super-android-13",
 "fs-15124636": "lord-slug",
 "fs-15124637": "coolers-revenge",
 "fs-15124633": "worlds-strongest",
 "fs-15124634": "tree-of-might",
 "fs-15124632": "dead-zone",
 "fs-15137653": "gt-a-heros-legacy",
 "fs-15129421": "path-to-power",
 "fs-15129417": "mystical-adventure",
 "fs-15124628": "curse-blood-rubies"
};
function dbFrRows(raw,film,ep){
 const slug=dbFrSlugs[film.id];
 if(!slug||raw.length>900000||!raw.includes('rel="canonical" href="https://tv.dragonballfr.com/movies/'+slug+'"'))throw Error('Édition DBFR invalide');
 const txt=raw.replace(/\\"/g,'"');
 const match=/"episodeNumber":(\d{4}),"poster":"[^"]{1,400}","sources":(\[\{"id":"movie-player-1"[^\]\n]{1,14000}\])/.exec(txt);
 if(!match||String(film.year)!==match[1])throw Error('Année DBFR différente');
 const list=JSON.parse(match[2]),found=[];
 for(const item of list.slice(0,12)){
  if(!item||item.type!=='iframe'||!/^movie-player-\d{1,2}$/.test(item.id)||!/^https:\/\/vidmoly\.biz\/embed-[0-9a-z]{12}\.html$/.test(item.url))continue;
  const tag=/^(VF|VOSTFR) · myTV$/.exec(item.name);
  if(!tag||ep.skip&&ep.skip.has(item.url)||ep.language==='VOSTFR'&&tag[1]!=='VOSTFR')continue;
  found.push({url:item.url,lang:tag[1]});
 }
 return found.sort((a,b)=>a.lang===b.lang?0:a.lang==='VF'?-1:1);
}
async function dbFr(x,ep,read,notify=()=>{}){
 const film=linkedFilm(x),slug=film&&dbFrSlugs[film.id];
 if(!slug||!['VF','VOSTFR'].includes(ep.language||'VF')||x.series&&(ep.season!==1||ep.num!==1))throw Error('Film absent');
 const rows=dbFrRows(await read('dbfr','https://tv.dragonballfr.com/movies/'+slug),film,ep);
 for(const row of rows.slice(0,2))try{
   const html=await read('dbvideo',row.url);
   const length=/\bduration:\s*["']?(\d+)/.exec(html);
   if(!length||+length[1]<1100||+length[1]>8000)continue;
   const source=/\bsources:\s*\[\s*\{\s*file:\s*['"](https:\/\/(?:prx-[a-z0-9-]{1,28}\.(?:vmptp|vmpx)\.online|box-[0-9]{2,5}-[a-z]{1,6}\.(?:vmpx\.online|vmeas\.cloud|vmbox\.space))\/hls2?\/[^'"\s]{1,1500}\.m3u8(?:\?[^'"\s]{1,1800})?)['"]/.exec(html);
   if(!source)continue;
   const url=await inspect(source[1],read);
   notify('VidMoLy · '+row.lang,row.url);
   return url;
 }catch(_){}
 throw Error('Aucun flux DBFR confirmé');
}
function sources(item){
 if(String(item.id).startsWith('arte-'))return [{name:'ARTE',get:arte.play}];
 const film=linkedFilm(item);
 if(film&&item.id!==film.id){
   const current=baseReaders(item);
   const replacement=baseReaders(film).filter(r=>r.name!=='Ravpaz').map(r=>({...r,get:(x,ep,read,notify)=>{
     if(x.series&&(ep.season!==1||ep.num!==1))throw Error('Édition différente');
     return r.get(film,ep,read,notify);
   }}));
   return replacement.concat(current.filter(r=>!replacement.some(p=>p.name===r.name)));
 }
 return baseReaders(item);
}
// Les adresses de lecture sont fournies par la fiche à la demande.
const publicEditions={
 'fs-15129435':["dragon-ball-z-episode-de-bardock-2011","174595",1194,"VF"],
 'fs-15129441':["dragon-ball-z-le-plan-d-eradication-des-super-saiyens-2010","174594",1762,"VF"],
 'fs-15138176':["dragonball-z-oav-special-40ans-jump-vostfr","174648",2086,"VOSTFR"],
 'tmdb-496243':["parasite-2019-3","898885",7920,"VF"]
};
function publicEdition(x){
 if(!x||x.series)return null;
 if(String(x.year)==='2019'&&normalize(x.title)==='parasite'&&(!x.tmdb||String(x.tmdb)==='496243'))return publicEditions['tmdb-496243'];
 const film=linkedFilm(x);
 return film&&normalize(x.title)===normalize(film.title)?publicEditions[film.id]||null:null;
}
async function publicMovie(x,ep,read,notify=()=>{}){
 const item=publicEdition(x);
 if(!item||ep.language==='VOSTFR'&&item[3]!=='VOSTFR'||ep.language&&!['VF','VOSTFR'].includes(ep.language))throw Error('Édition indisponible');
 const [slug,id,duration,lang]=item;
 const page='https://www.tokyvideo.com/fr/video/'+slug;
 if(ep.skip&&ep.skip.has(page))throw Error('Source déjà testée');
 const html=await read('toky',page);
 if(!html.includes('rel="canonical" href="'+page+'"')||!html.includes('data-video-duration="'+duration+'"')||html.includes('search-no-results deleted-video'))throw Error('Fiche inattendue');
 const src=/<source src="(https:\/\/cdnst\d{1,3}\.tokyvideo\.com\/videos\/\d{3}\/\d{6}\/mp4\/[0-9a-f]{64}\.mp4\?secure=[a-zA-Z0-9%_-]{16,190})" type="video\/mp4">/.exec(html);
 if(!src||!src[1].includes('/videos/'+id.slice(0,3)+'/'+id+'/'))throw Error('Vidéo absente');
 const url=await inspect(src[1],read);
 // Dimensions mesurées pour cette édition MP4 uniquement.
 const v={width:id==='174648'?1296:1280,height:720,rate:0};
 if(read.quality)read.quality(v,0,1,false,null,url,[v]);
 notify('MP4 · '+lang,page);
 return url;
}
function baseReaders(item){
 if(item.id===documentary.id)return [{name:'Wikimedia Commons',get:async(x,ep,read)=>{if(await read('probe',documentary.url)!=='OK')throw Error('Documentaire indisponible');return documentary.url}}];
 const fs={name:'FrenchStream',get:(x,ep,read,cb)=>french(x,ep,read,'',cb)},rp={name:'Ravpaz',get:rav};
 const auto=item.id&&item.id.startsWith('fra-')?(item.series?[{name:'Anime-Sama',get:sama},fs,{name:'FRAnime',get:animePlayer}]:[fs,{name:'Anime-Sama',get:sama},{name:'FRAnime',get:animePlayer}]):item.id&&item.id.startsWith('rav-')?[rp,fs]:[fs,rp];
 
 if(item.id&&item.id.startsWith('fra-'))auto.push({name:'VidMoLy',manual:true,get:(x,ep,read,cb)=>sama(x,ep,read,cb,'VidMoLy')});
 if(item.id&&item.id.startsWith('fra-'))auto.push({name:'UQLoad',manual:true,get:(x,ep,read,cb)=>sama(x,ep,read,cb,'UQLoad')});
 if(item.series&&!item.anime&&!String(item.id).startsWith('fra-'))auto.splice(auto.indexOf(fs)+1,0,{name:'Streamzo',get:streamzo});
 if(!item.anime&&!String(item.id).startsWith('fra-'))auto.splice(auto.indexOf(fs)+(item.series?2:1),0,{name:'Webflix',get:webSource});
 if(!String(item.id).startsWith('fra-')){
   const priority=['fs-10854','fs-15106271','fs-15116999'].includes(item.id)||
     (!item.series&&String(item.tmdb)==='13')||(item.series&&['96677','106379'].includes(String(item.tmdb)));
   auto.splice(auto.indexOf(fs)+(priority?0:1),0,{name:'French Streaming',get:altSource});
 }
 const index={name:'Anime Sama AT',get:indexAnime};
 const movie=linkedFilm(item);
 if(publicEdition(item))auto.unshift({name:'TokyVideo',get:publicMovie});
 if(movie&&dbFrSlugs[movie.id])auto.unshift({name:'DBFR TV',get:dbFr});
 if(movie&&filmLabels[movie.id])auto.splice(auto.indexOf(fs)+1,0,index);
 else if(String(item.id).startsWith('fra-'))auto.splice(auto.indexOf(fs)+1,0,index);
 auto.push({name:'Coflix',get:coflix.source},...vod.sources(item));
 if(item.anime||String(item.id).startsWith('fra-')){
   auto.push({name:'FrenchAnime',get:frenchAnime});
   if(item.series)auto.push({name:'VoirAnime',get:voirAnime});
 }else if(item.tmdb||item.year)auto.push({name:'Movix',get:movix});
 if(nakiosPage(item,{season:1,num:1}))auto.push({name:'Nakios',get:nakios});
 return auto.concat(['MoonGetter','Vidzy','MaxStream'].map(engine=>({name:engine,manual:true,get:(x,ep,read,cb)=>french(x,ep,read,engine,cb)})));
}
return {movixRows,refsFor,frenchAnimeRows,frenchAnimeCards,voirRows,coflix,vod,arte,qualityOptions,dbFrRows,indexEpisode,localEdition,linkedFilm,animationFilms,preferred,automatic,altRows,videoVariants,sortedMedia,webVersion,zoEpisode,samaArc,samaPlan,samaRows,frenchCards,frenchSearch,episodeNumbers,versions,selection,search,sources,request,publicCopy,documentary,inspect,matches};
})();
if(typeof module!=='undefined')module.exports=direct;
