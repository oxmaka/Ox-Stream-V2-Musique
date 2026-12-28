'use strict';
// Adaptation du registre de TeamMaxStream/MaxStream (98b6e634, MIT).
// Les entrées non portées sont inactives. Aucune WebView de fournisseur.
const nativeHosts=(()=>{
 const registry=[
  ["NetMirror","off",[]],
  ["Nimbus","off",[]],
  ["VidLink","page",["vidlink.pro"]],
  ["Viduki","page",["viduki.net"]],
  ["VidSpark","page",["vidspark.to"]],
  ["Mov2Day","page",["mov2day.xyz"]],
  ["VixSrc","page",["vixsrc.to"]],
  ["VidsrcNet","page",["vidsrc-embed.ru","vsembed.ru"]],
  ["VidsrcRu","page",["vidsrc.ru","vidsrc.to"]],
  ["PrimeSrc","off",[]],
  ["MultiEmbed","page",["multiembed.mov","embed.su"]],
  ["Videasy","page",["videasy.to","videasy.net","videasy.xyz"]],
  ["VidFast","page",["vidfast.pro","vidfast.io","vidfast.xyz"]],
  ["Voe","page",["voe.sx","johnbeyondnation.com","tracylocalschool.com"]],
  ["Streamtape","page",["streamtape.com","streamta.site"]],
  ["TwoEmbed","page",["2embed.cc","2vcdn.skin"]],
  ["Videm","page",["videm.xyz"]],
  ["Chillx","page",["chillx.top"]],
  ["Filemoon","page",["filemoon.sx","bysejikuar.com","bysezoxexe.com","bysebuho.com"]],
  ["StreamWish","page",["streamwish.to","streamwish.com","streamwish.site","streamwish.club","streamwish.cc","streamwish.net","streamwish.org","streamwish.me","wishembed.pro","mwish.pro","strmwis.xyz","awish.pro"]],
  ["DoodLa","page",["dood.la","doodstream.com","doply.net","playmogo.com","vide0.net"]],
  ["VidMoLy","page",["vidmoly.to","vidmoly.me","ansembed.net"]],
  ["LuluVdo","page",["luluvdo.com","luluvdoo.com","luluvid.com"]],
  ["MixDrop","page",["mixdrop.co"]],
  ["Supervideo","page",["supervideo.cc"]],
  ["Rabbitstream","page",["rabbitstream.net","dokicloud.one"]],
  ["Megacloud","page",["megacloud.tv","megacloud.blog"]],
  ["GxPlayer","off",[]],
  ["Veev","page",["veev.to"]],
  ["Vidplay","page",["vidplay.site","mcloud.bz"]],
  ["Vidflix","page",["vidflix.club"]],
  ["Vixcloud","page",["vixcloud.co"]],
  ["Streamruby","page",["streamruby.com"]],
  ["VidLove","page",["vidlove.cc"]],
  ["VidNest","page",["vidnest.fun"]],
  ["StreamUp","page",["strmup.to","upstream.to","streamup.to"]],
  ["Vidara","page",["vidara.to","vidara.so"]],
  ["VidHide","page",["vidhideplus.com","dhtpre.com","peytonepre.com","filelions.to","moflix-stream.click"]],
  ["Nekostream","page",["vidtube.site","anikototv.to"]],
  ["Vidora","page",["vidora.stream"]],
  ["Vidsonic","page",["vidsonic.net"]],
  ["Vtube","page",["vtbe.to","vtube.to"]],
  ["Okru","page",["ok.ru"]],
  ["Dailymotion","page",["dailymotion.com","dai.ly"]],
  ["GenericIframe","public",[]],
  ["Worker","off",[]],
  ["GenericMedia","public",[]]
 ];
 const hosts=new Map();
 for(const [name,state,domains] of registry)if(state==='page')for(const host of domains)hosts.set(host,name);
 function route(raw){
   try{
    const u=new URL(raw);
    if(u.protocol==='https:'&&u.hostname==='trakx.lol'&&!u.port&&!u.username&&!u.password&&!u.hash&&/^\/(?:voe1|sydney|tokyo|doodz)\/newPlayer\.php$/.test(u.pathname)&&/^\?id=[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/i.test(u.search))return 'GenericIframe';
    if(u.protocol==='https:'&&!u.port&&!u.username&&!u.password&&!u.hash){
      if(u.hostname==='multiembed.mov'&&u.pathname==='/'&&/^\?video_id=[1-9]\d{0,8}&tmdb=1(?:&s=[1-9]\d{0,3}&e=[1-9]\d{0,4})?$/.test(u.search))return 'MultiEmbed';
      if(u.hostname==='vixsrc.to'&&/^\/api\/(?:movie\/[1-9]\d{0,8}|tv\/[1-9]\d{0,8}\/[1-9]\d{0,3}\/[1-9]\d{0,4})$/.test(u.pathname)&&u.search==='?lang=fr')return 'VixSrc';
      if(!u.search&&u.hostname==='www.2embed.cc'&&/^\/embedtv\/[1-9]\d{0,8}&s=[1-9]\d{0,3}&e=[1-9]\d{0,4}$/.test(u.pathname))return 'TwoEmbed';
      if(!u.search&&u.hostname==='www.viduki.net'&&/^\/[34]\/(?:movie\/[1-9]\d{0,8}|tv\/[1-9]\d{0,8}\/[1-9]\d{0,3}\/[1-9]\d{0,4})$/.test(u.pathname))return 'Viduki';
      if(!u.search&&u.hostname==='vidflix.club'&&/^\/api\/(?:movie\/[1-9]\d{0,8}|tv\/[1-9]\d{0,8}\/[1-9]\d{0,3}\/[1-9]\d{0,4})$/.test(u.pathname))return 'Vidflix';
    }
    if(u.protocol!=='https:'||u.port||u.username||u.password||u.search||u.hash||raw.length>500)return null;
    if(!/^\/(?:embed[-/]|e\/|v\/|d\/|video\/|embed\/video\/|videoembed\/|embedtv\/|watch\/|tv\/|f\/|w\/|movie\/|player\/|stream\/|embed\/movie\/|embed\/tv\/)?[a-zA-Z0-9_-]{3,100}(?:\/[0-9]{1,5}\/[0-9]{1,5})?(?:\.html)?$/.test(u.pathname))return null;
    const domain=u.hostname.replace(/^www\./,'');
    if(domain==='veev.to'&&!/^\/(?:e|d)\/[a-zA-Z0-9]{3,100}$/.test(u.pathname))return null;
    return hosts.get(domain)||null;
   }catch(_){return null}
 }
 function mediaHost(host){
   if(/^prx-[a-z0-9-]{1,28}\.(?:vmptp|vmpx)\.online$/.test(host))return true;
   const parts=host.split('.');
   return /^s\d{1,4}-s\d{3,10}\.(?:s1q2105\.com|97bf1\.com)$/.test(host)||parts.length<=4&&parts.slice(0,-2).every(p=>/^[a-z0-9-]{1,45}$/.test(p))&&(hosts.has(parts.slice(-2).join('.'))||['dmcdn.net','mycdn.me','okcdn.ru'].includes(parts.slice(-2).join('.')));
 }
 function declarations(markup,base){
   if(typeof markup!=='string'||markup.length>750000)return [];
   const plain=markup.replace(/\\u002[fF]/g,'/').replace(/\\u0026/g,'&').replace(/&#(?:34|x22);|&quot;/gi,'"').replace(/&#(?:39|x27);|&apos;/gi,"'").replace(/\\\//g,'/').replace(/&amp;/g,'&');
   const links=new Set();
   const pattern=/(?:<(?:video|source)\b[^<>\n]{0,450}\bsrc\s*=|(?:^|[\s{,])["']?(?:file|manifest|manifestUrl|hls_url|video_url|stream_url|downloadUrl|playback_url|mp4|hd_src|sd_src|hls|hlsUrl|streamUrl|sourceUrl|fileUrl|playerSrc|streaming_url|videoUrl|source|src|contentUrl|playbackUrl)["']?\s*[:=]|sources["']?\s*:\s*\[\s*)\s*["'](https:\/\/[^\s"'<>]{1,2000}?\.(?:mp4|m3u8)(?:\?[^\s"'<>]{0,1600})?)["']/gi;
   let m;
   while((m=pattern.exec(plain))&&links.size<8)links.add(m[1]);
   if(base){
    const rel=/(?:<(?:video|source)\b[^<>\n]{0,450}\bsrc\s*=|(?:^|[\s{,])["']?(?:file|hls|videoUrl|streamUrl|source|src)["']?\s*[:=])\s*["'](\/[^\s"'<>]{1,1400}?\.(?:mp4|m3u8)(?:\?[^\s"'<>]{0,500})?)["']/gi;
    while((m=rel.exec(plain))&&links.size<8){try{links.add(new URL(m[1],base).href)}catch(_){}}
   }
   return [...links];
 }

 // Lecture bornée des champs vidéo déclarés. Aucun script, cookie ou calcul de lien privé.
 function fromData(data,base,fields){
   const links=new Set();
   let remaining=400;
   function visit(value,depth,key){
    if(depth>7||--remaining<0||links.size>=8||!value)return;
    if(typeof value==='string'){
     if(value.length>180000)return;
     if(/^\s*[\[{]/.test(value)){
      try{visit(JSON.parse(value),depth+1,key)}catch(_){}
     }else if(fields.includes(key)&&/^(?:https:\/\/|\/)/.test(value)&&value.length<=4096){
      try{const u=new URL(value,base);if(/\.(?:m3u8|mp4)$/.test(u.pathname))links.add(u.href)}catch(_){}
     }
     return;
    }
    if(typeof value!=='object'||value.error||value.drm||value.encrypted||value.premium||value.requiresLogin)return;
    if(Array.isArray(value)){for(const entry of value.slice(0,40))visit(entry,depth+1,key);return}
    for(const k of Object.keys(value).slice(0,65)){
     if(/^(?:ad|ads|adverts|poster|thumb|preview|trailer|tracking|subtitles|captions)$/i.test(k))continue;
     visit(value[k],depth+1,k);
    }
   }
   visit(data,0,'');
   return [...links];
 }
 function metadata(host,text,frame){
  if(typeof text!=='string'||text.length>750000)return [];
  const links=new Set(),add=list=>list.forEach(v=>links.add(v));
  const fields=['hlsUrl','sourceUrl','streamUrl','video_url','fileUrl','downloadUrl','hls_url','file','url','src','hls','mp4','videoUrl','stream_url','hlsMasterPlaylistUrl','streaming_url','hlsManifestUrl','contentUrl','playbackUrl','sources'];
  const parse=raw=>{try{add(fromData(JSON.parse(raw),frame,fields))}catch(_){}};
  if(/^\s*[\[{]/.test(text)){parse(text);return [...links]}
  if(host==='Okru'){
    const m=/\bdata-options\s*=\s*(["'])(.{1,260000}?)\1/i.exec(text);
    if(m)parse(m[2].replace(/&quot;|&#34;/g,'"').replace(/&#39;/g,"'").replace(/&amp;/g,'&'));
  }
  const json=/<script\b[^>]{0,350}(?:type=["']application\/(?:ld\+)?json["']|id=["']__NEXT_DATA__["'])[^>]{0,500}>([^<]{2,180000})<\/script>/gi;
  let m,n=0;
  while((m=json.exec(text))&&++n<=6)parse(m[1]);
  const clean=text.replace(/<script\b[^>]{0,350}type=["']application\/(?:ld\+)?json["'][^>]*>[^<]*<\/script>/gi,'');
  add(declarations(clean,frame));
  return [...links].slice(0,8);
 }
 async function resolve(frame,read,inspect,depth=0,visited=new Set()){
  if(depth>2||visited.has(frame)||visited.size>=5)throw Error('Renvoi limité');
  visited.add(frame);
  const host=route(frame);
  if(!host)throw Error('Hébergeur indisponible');
  const u=new URL(frame);
  if(host==='GenericIframe'){
    const next=(await read('relay',frame)).trim();
    const expected=/^\/(?:voe1|sydney)\//.test(u.pathname)?'Voe':'DoodLa';
    if(route(next)!==expected)throw Error('Redirection incompatible');
    return resolve(next,read,inspect,depth+1,visited);
  }
  async function pick(links){
   for(const src of links.slice(0,4)){
    try{
     const target=new URL(src);
     if(!mediaHost(target.hostname)||target.protocol!=='https:'||target.username||target.password||target.port||target.hash)continue;
     if(host==='Vidara'&&(!/^s\d{1,4}-s\d{3,10}\.(?:s1q2105\.com|97bf1\.com)$/.test(target.hostname)||!target.pathname.startsWith('/hls/')))continue;
     return {url:await inspect(src,read),host};
    }catch(_){}
   }
   return null;
  }
  if(host==='Vidara'||host==='StreamUp'&&/^(?:strmup|upstream)\.to$/.test(u.hostname)){
    if(/^\/(?:e|v)\/[a-zA-Z0-9_-]{6,40}$/.test(u.pathname)){
      try{
        const data=JSON.parse(await read(host==='Vidara'?'vidara':'streamup',frame));
        if(!data||data.error||data.drm||data.premium||data.filecode&&data.filecode!==u.pathname.slice(3))throw Error('Fiche inattendue');
        const result=await pick([data.streaming_url,data.file,data.streamUrl].filter(Boolean));
        if(result)return result;
      }catch(_){}
    }
    if(host==='Vidara')throw Error('Vidara indisponible');
  }
  if(host==='Dailymotion'){
   const id=u.pathname.split('/').pop().split('_')[0];
   if(/^[a-zA-Z0-9]{5,30}$/.test(id)){
    try{
      const data=JSON.parse(await read('dailymotion','https://www.dailymotion.com/player/metadata/video/'+id));
      if(data.error||data.drm||data.passwordRequired||data.isPrivate||data.geoblocked||data.explicitAccessRequired)throw Error('Accès restreint');
      const q=data.qualities||{};
      const result=await pick(fromData([q.auto,q['720'],q['480'],q['380'],q['240']],frame,['url']));
      if(result)return result;
      throw Error('Aucune qualité accessible');
    }catch(_){throw Error('Dailymotion indisponible')}
   }
  }
  const html=await read('embed',frame);
  if(typeof html!=='string'||html.length>750000)throw Error('Page invalide');
  const result=await pick(metadata(host,html,frame));
  if(result)return result;
  const pattern=/<iframe\b[^<>]{0,800}\s(?:data-)?src\s*=\s*["']((?:https:)?\/\/[^\s"'<>]{1,500}|\/[^/\s"'<>][^\s"'<>]{1,500})["']/ig;
  let m,tries=0;
  while((m=pattern.exec(html))&&++tries<=5){
   try{
    const next=new URL(m[1],frame).href;
    if(route(next)&&!visited.has(next))return await resolve(next,read,inspect,depth+1,visited);
   }catch(_){}
  }
  throw Error('Aucune déclaration de média accessible');
 }
 function publicFrames(tmdb,season,episode){
   const series=season!=null||episode!=null;
   if(!/^[1-9]\d{0,8}$/.test(tmdb)||series&&(!/^[1-9]\d{0,3}$/.test(season)||!/^[1-9]\d{0,4}$/.test(episode)))return [];
   const routeId=series?'tv/'+tmdb+'/'+season+'/'+episode:'movie/'+tmdb;
   const se=series?'&s='+season+'&e='+episode:'';
   return ['https://vixsrc.to/api/'+routeId+'?lang=fr','https://vidlink.pro/'+routeId,
     'https://www.2embed.cc/'+(series?'embedtv/':'embed/')+tmdb+se,
     'https://multiembed.mov/?video_id='+tmdb+'&tmdb=1'+se,
     'https://vidfast.io/'+routeId,'https://vidsrc.ru/'+routeId,'https://vidflix.club/api/'+routeId,
     'https://www.viduki.net/3/'+routeId,'https://vidspark.to/'+routeId,
     'https://videasy.xyz/embed/'+routeId].filter(url=>route(url));
 }
 return {registry,route,mediaHost,declarations,metadata,resolve,publicFrames};
})();
if(typeof module!=='undefined')module.exports=nativeHosts;
