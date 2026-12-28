'use strict';
const elahmad=(()=>{
const base='https://www.elahmad.ru';
const groups={
  arabic:'International',algeria:'Algérie',saudi:'Arabie saoudite',bahrain:'Bahreïn',egypt:'Égypte',
  uae:'Émirats arabes unis',iraq:'Irak',jordan:'Jordanie',kuwait:'Koweït',lebanon:'Liban',libya:'Libye',
  morocco:'Maroc',mauritanie:'Mauritanie',oman:'Oman',palestine:'Palestine',qatar:'Qatar',somalia_tv:'Somalie',
  sudan:'Soudan',syria:'Syrie',tunisia:'Tunisie',turkish_tv:'Turquie',yemen:'Yémen',kids_tv:'Jeunesse',
  sports_live_tv:'Sport',almajdtv:'Al Majd',artonline:'ART',shahid_mbc:'MBC',rotana_group:'Rotana',youtube_live:'YouTube Live'
};
function parse(s,key){
  const html=s.replace(/<!--[\s\S]*?-->|<script\b[^>]*>[\s\S]*?<\/script>/gi,'');
  const menu=Object.keys(groups).filter(k=>k===key||html.includes('/tv/mobile-live-stream/?id='+k+'"'))
    .map(k=>({key:k,name:groups[k]}));
  const links=/<a\b([^>]{1,750})>([\s\S]{1,1900}?)<\/a>/gi;
  const byName=new Map();
  let m;
  while((m=links.exec(html))&&byName.size<300){
    if(!/\bcard-link\b/i.test(m[1]))continue;
    const link=/\bhref=["'](\/tv\/(?:(?:mobiletv|live)\/)?[a-z0-9_-]{1,68}\.php(?:\?id=[a-z0-9_-]{1,70})?)["']/i.exec(m[1]);
    if(!link)continue;
    let title=m[2].replace(/<[^>]*>/g,' ').replace(/&amp;/gi,'&').replace(/&nbsp;/gi,' ').replace(/\s+/g,' ').trim().slice(0,83);
    if(!title||/\[VPN/i.test(title))continue;
    title=title.replace(/^France\s*24\s*(Fr|Ar(?:abic)?|En|Es)$/i,(_,l)=>'France 24 · '+({fr:'Français',ar:'Arabe',arabic:'Arabe',en:'Anglais',es:'Espagnol'}[l.toLowerCase()]));
    const id=title.toLowerCase(),url=base+link[1];
    if(!byName.has(id))byName.set(id,{title,pages:[]});
    const pages=byName.get(id).pages;
    if(pages.length<6&&!pages.includes(url))pages.push(url);
  }
  const channels=Array.from(byName.values());
  const french=c=>/^France\b/i.test(c.title);
  const france=channels.filter(french).sort((a,b)=>Number(/Français$/.test(b.title))-Number(/Français$/.test(a.title)));
  return {menu,france,channels:key==='arabic'?channels.filter(c=>!french(c)):channels};
}
function load(key,fetch){
  if(typeof key!=='string'||!Object.prototype.hasOwnProperty.call(groups,key))throw Error('PARAM');
  return fetch('/tv/mobile-live-stream/?id='+key,true).then(html=>{
    const data=parse(html,key);
    if(!data.channels.length&&!data.france.length)throw Error('FORMAT');
    return data;
  });
}
return {load,parse};
})();
const catalog=(()=>{
const genres={
  films:['','action','adventure','animation','comedy','documentary','drama','fantasy','horror','crime','romance','thriller'],
  series:['','action-adventure','family','animation','comedy','documentary','drama','sci-fi-fantasy','mystery','crime','kids','war-politics'],
  anime:['','action','adventure','sci-fi','fantasy','drama','comedy','mystery','romance','crime']
};
const paths={films:'movies',series:'tv-show',anime:'animes'};
function fail(reason){return Error(reason);}
function pick(s,re){const found=re.exec(s);return found?found[1]:'';}
function clean(s,n){
  const entities={amp:'&',lt:'<',gt:'>',quot:'"',apos:"'",nbsp:' ',eacute:'é',rsquo:'’',hellip:'…'};
  return String(s||'').replace(/<[^>]*>/g,' ').replace(/&(#x[\da-f]+|#\d+|[a-z]+);/gi,(m,k)=>{
    if(k[0]!=='#')return entities[k]||m;
    const v=k[1].toLowerCase()==='x'?parseInt(k.slice(2),16):+k.slice(1);
    return v>0&&v<1114112?String.fromCodePoint(v):'';
  }).replace(/\s+/g,' ').trim().slice(0,n||140);
}
function language(v){
  const s=String(v||'').toUpperCase();
  if(/TRUEFRENCH|FRENCH|(?:^|[^A-Z])VF(?:F|Q)?(?:[^A-Z]|$)/.test(s))return /VOST/.test(s)?'VF + VOSTFR':'VF';
  if(/VOST/.test(s))return 'VOSTFR';
  return s==='VO'?'VO':'';
}
const route=/^\/(movies|tv-show|animes\/movie|animes\/tv)\/[a-z0-9_%.-]{1,200}\/([1-9]\d{0,8})$/i;
function parse(id){
  const m=typeof id==='string'&&route.exec(id);
  if(!m||/\.{2}|%(?:2f|5c|2e)/i.test(id))throw fail('PARAM');
  return {tmdb:m[2],series:m[1]==='tv-show'||m[1]==='animes/tv',anime:m[1].startsWith('animes/')};
}
function picture(html){return pick(html,/https:\/\/image\.tmdb\.org\/t\/p\/(?:w\d+|original)\/([\w-]{4,80}\.(?:jpg|webp|png))/i);}
function cards(html){
  const seen=new Set(),items=[];
  for(const block of html.split('href="/').slice(1)){
    const id='/'+block.split('"',1)[0];if(!route.test(id))continue;
    let meta;try{meta=parse(id);}catch(_){continue;}
    const tag=block.split('</a>',1)[0].slice(0,4600);
    const title=clean(pick(tag,/<h3\b[^>]*>([\s\S]{1,600}?)<\/h3>/));
    if(!title||!tag.includes('<img'))continue;
    const key=(meta.series?'s':'m')+meta.tmdb;
    if(seen.has(key))continue;
    seen.add(key);
    const tags=clean(tag.split('<h3')[0],160);
    items.push({id,title,series:meta.series,anime:meta.anime,tmdb:meta.tmdb,poster:picture(tag),
      language:language(tags),year:pick(tag,/<span[^>]*>((?:19|20)\d{2})<\/span>/),
      quality:pick(tags,/\b(4K|FHD|HD|CAM|DVDSCR)\b/i)});
    if(items.length>=65)break;
  }
  return items;
}
function home(html){
  const rows=[];
  for(const section of html.split('<section').slice(1)){
    const slice=section.split('</section>',1)[0];
    const label=clean(slice.slice(0,2200),270);
    const key=/Derniers films ajout/i.test(label)?'films':/Nouveaux épisodes/i.test(label)?'series':
      /Séries populaires/i.test(label)?'popular':/Nouveautés animé/i.test(label)?'anime':'';
    if(!key||rows.some(r=>r.key===key))continue;
    const items=cards(slice);if(items.length)rows.push({key,items});
  }
  if(!rows.length)throw fail('FORMAT');
  return {rows};
}
function detail(html){
  let summary='',name='',year='',poster='';
  const tags=html.match(/<script type="application\/ld\+json">[^<]{2,35000}<\/script>/gi)||[];
  for(const tag of tags){
    try{
      const data=JSON.parse(tag.slice(tag.indexOf('>')+1,-9));
      if(['Movie','TVSeries'].includes(data['@type'])){
        summary=clean(data.description,1100);
        if(typeof data.name==='string')name=clean(data.name,180);
        year=pick(String(data.datePublished||data.startDate||''),/^((?:19|20)\d{2})/);
        poster=picture(String(data.image||''));
      }
    }catch(_){}
  }
  const backdrop=picture(pick(html,/<meta property="og:image" content="([^"]+)"/));
  // Le résumé affiché est localisé, contrairement à certaines descriptions JSON-LD.
  const localized=clean(pick(html,/<meta property="og:description" content="([^"]+)"/),1100);
  const visible=clean(pick(html.slice(Math.max(0,html.indexOf('<h1 ')),html.indexOf('id="regarder"')),/<p\b[^>]*>([^<]{40,2200})<\/p>/i),1100);
  summary=visible||localized||summary;
  const cast=[],castAt=html.indexOf('Casting',Math.max(0,html.indexOf('<h1 ')));
  if(castAt>=0){
    const region=html.slice(castAt,castAt+20000).split('</ul>')[0];
    for(const li of region.split('</li>')){
      const pic=picture(li),name=clean(pick(li,/<span\b[^>]*>([^<>]{2,70})<\/span>\s*<\/span>\s*<\/a>\s*$/),60);
      if(name&&pic&&cast.length<10&&!cast.some(t=>t.name===name))cast.push({name,poster:pic});
    }
  }
  const trailer=pick(html.replace(/\\"/g,'"'),/"trailer"\s*:\s*"https:\/\/www\.youtube\.com\/watch\?v=([a-zA-Z0-9_-]{11})"/);
  const head=html.slice(Math.max(0,html.indexOf('<h1 '))).slice(0,6200);
  const genre=[],re=/\?genre=[^"]{1,40}">([^<]{1,52})<\/a>/g;
  let m;while((m=re.exec(head))&&genre.length<3)genre.push(clean(m[1],40));
  const labels=clean(head,300);
  if(!backdrop&&!summary)throw fail('FORMAT');
  return {name:name||clean(pick(html,/<h1[^>]*>([^<]{2,180})</i),180),year,poster,summary,backdrop,cast,trailer,genre:genre.join(', '),runtime:pick(labels,/\b(\d h(?: \d{1,2})?|\d{1,3} min)\b/),
    episodes:pick(labels,/\b(\d+ saisons?(?: \d+ épisodes?)?)/i)};
}
async function tracks(id,request){
  const meta=parse(id);
  async function get(type){
    const body=await request('/api/public/v1/'+type+'/'+meta.tmdb);
    let rows;try{rows=JSON.parse(body).result.items;}catch(_){}
    if(!Array.isArray(rows))throw fail('FORMAT');
    return rows;
  }
  let rows;
  try{rows=await get(meta.anime?'anime':meta.series?'tv':'movies');}
  catch(e){if(!meta.anime)throw e;rows=await get(meta.series?'tv':'movies');}
  const out=[],byId=new Map();
  for(const x of rows){
    if(!x||String(x.tmdb)!==meta.tmdb)continue;
    const season=meta.series?Number(x.sa):0,num=meta.series?Number(x.epi):0;
    if(meta.series&&(!Number.isInteger(season)||season<1||season>999||!Number.isInteger(num)||num<1||num>9999))continue;
    const key=season+'-'+num,lang=language(x.version);
    const expected='https://frembed.blog/embed/'+(meta.series?'serie/'+meta.tmdb+'?sa='+season+'&epi='+num:'movie/'+meta.tmdb);
    const link=x.link===expected?expected:'';
    if(byId.has(key)){
      const entry=byId.get(key);
      if(link)entry.link=link;
      if(lang.startsWith('VF')&&!entry.language.startsWith('VF'))entry.language=lang;
      continue;
    }
    const episode={season,num,language:lang,link};
    byId.set(key,episode);out.push(episode);
    if(out.length>=3000)break;
  }
  return {tracks:out.sort((a,b)=>a.season-b.season||a.num-b.num)};
}
async function load(p,request){
  if(typeof request!=='function')throw fail('PARAM');
  if(!p)throw fail('PARAM');
  if(p.op==='channels')return elahmad.load(p.group,request).catch(e=>{throw e.reason?e:fail('FORMAT');});
  if(p.op==='home')return home(await request('/'));
  if(p.op==='detail'){parse(p.id);return detail(await request(p.id));}
  if(p.op==='tracks')return tracks(p.id,request);
  if(!Number.isInteger(p.page)||p.page<1||p.page>2000)throw fail('PARAM');
  const search=p.op==='search';
  if(search&&(typeof p.q!=='string'||p.q.trim().length<2||p.q.length>70))throw fail('PARAM');
  const genre=p.genre||0;
  if(!search&&(!Object.prototype.hasOwnProperty.call(paths,p.op)||!Number.isInteger(genre)||genre<0||genre>=genres[p.op].length))throw fail('PARAM');
  async function listing(type){
    const arg=search?'q='+encodeURIComponent(p.q.trim()):genre?'genre='+genres[type][genre]:'';
    const html=await request('/'+paths[type]+'?'+(arg?arg+'&':'')+'page='+p.page);
    const items=cards(html.split('</main>',1)[0]);
    if(!items.length&&!/<form role="search"/.test(html))throw fail('FORMAT');
    return {items,more:new RegExp('[?&;]page='+(p.page+1)+'(?:["&])').test(html)};
  }
  if(!search)return listing(p.op);
  const groups=await Promise.all(['films','series','anime'].map(type=>listing(type).catch(error=>({error}))));
  if(groups.every(g=>g.error))throw groups[0].error;
  const items=[],seen=new Set();
  for(const g of groups)for(const x of g.items||[]){
    const key=String(x.series)+x.tmdb;if(!seen.has(key)){seen.add(key);items.push(x);}
  }
  const normalize=s=>s.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g,'').trim();
  const term=normalize(p.q),score=x=>(normalize(x.title)===term?10:0)+(x.language.startsWith('VF')?1:0);
  return {items:items.sort((a,b)=>score(b)-score(a)),more:groups.some(g=>g.more),partial:groups.some(g=>g.error)};
}
return {load,parse};
})();
