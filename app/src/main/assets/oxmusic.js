/* Ox Music — barre de lecture persistante (radios, albums CC0, fichiers locaux).
   S'appuie sur le lecteur natif Ox (AudioPlayback) via le pont Ox.music*,
   avec un lecteur <audio> de secours quand le pont n'est pas disponible. */
(function(){
 'use strict';
 var P = (typeof window!=='undefined'&&window.Ox)||null;
 function bridge(name){try{return P&&typeof P[name]==='function'?P[name].bind(P):null}catch(e){return null}}
 function call(name,args){var f=bridge(name);if(!f)return undefined;try{return f.apply(null,args||[])}catch(e){return undefined}}

 var state={title:'',note:'',playing:false,pos:0,dur:0,radio:false,index:0,total:0};
 var bar=null,cover=null,titleEl=null,noteEl=null,timeEl=null,btnPlay=null,btnFav=null;
 var self=null,ticker=0,lastKey='';

 function stamp(ms){
   ms=Math.max(0,Math.round(ms/1000));
   var m=Math.floor(ms/60),s=ms%60;
   return m+':'+(s<10?'0':'')+s;
 }
 function ensure(){
   if(bar||typeof document==='undefined')return bar;
   bar=document.createElement('div');
   bar.id='oxMusicBar';bar.className='oxmb';
   bar.innerHTML=
     '<div class="oxmb-cover"><span>♫</span></div>'+
     '<div class="oxmb-text"><strong class="oxmb-title"></strong><small class="oxmb-note"></small></div>'+
     '<span class="oxmb-time"></span>'+
     '<div class="oxmb-keys">'+
       '<button type="button" class="oxmb-key" data-act="prev" aria-label="Précédent">⏮</button>'+
       '<button type="button" class="oxmb-key oxmb-play" data-act="toggle" aria-label="Lecture / Pause">▶</button>'+
       '<button type="button" class="oxmb-key" data-act="next" aria-label="Suivant">⏭</button>'+
       '<button type="button" class="oxmb-key" data-act="fav" aria-label="Favori">☆</button>'+
       '<button type="button" class="oxmb-key" data-act="open" aria-label="Ouvrir le lecteur">▤</button>'+
       '<button type="button" class="oxmb-key" data-act="stop" aria-label="Arrêter">✕</button>'+
     '</div>';
   cover=bar.querySelector('.oxmb-cover');
   titleEl=bar.querySelector('.oxmb-title');
   noteEl=bar.querySelector('.oxmb-note');
   timeEl=bar.querySelector('.oxmb-time');
   btnPlay=bar.querySelector('.oxmb-play');
   btnFav=bar.querySelector('[data-act="fav"]');
   bar.addEventListener('click',function(ev){
     var b=ev.target.closest?ev.target.closest('.oxmb-key'):null;
     if(!b)return;
     ev.preventDefault();ev.stopPropagation();
     var act=b.getAttribute('data-act');
     if(act==='open'){call('musicOpen');return;}
     if(act==='fav'){toggleFav();return;}
     if(act==='stop'){stop();return;}
     call('musicControl',[act]);
   });
   document.body.appendChild(bar);
   return bar;
 }
 function favourite(){
   if(!state.key||typeof localStorage==='undefined')return false;
   try{
     var list=JSON.parse(localStorage.getItem('ox2.musicFav')||'[]');
     return list.indexOf(state.key)>=0;
   }catch(e){return false}
 }
 function toggleFav(){
   if(!state.key||typeof localStorage==='undefined')return;
   var list;
   try{list=JSON.parse(localStorage.getItem('ox2.musicFav')||'[]')}catch(e){list=[]}
   var at=list.indexOf(state.key);
   if(at>=0)list.splice(at,1);else list.push(state.key);
   try{localStorage.setItem('ox2.musicFav',JSON.stringify(list.slice(-300)))}catch(e){}
   paint();
 }
 function paint(){
   if(!bar)return;
   bar.style.display=(state.title||state.note)?'flex':'none';
   if(titleEl)titleEl.textContent=state.title||'';
   if(noteEl)noteEl.textContent=state.note||'';
   if(timeEl)timeEl.textContent=state.radio?'DIRECT':(state.dur>0?stamp(state.pos)+' / '+stamp(state.dur):stamp(state.pos));
   if(btnPlay)btnPlay.textContent=state.playing?'⏸':'▶';
   if(btnFav)btnFav.textContent=favourite()?'★':'☆';
   if(cover){
     var letter=(state.title||'♫').trim().charAt(0).toUpperCase();
     cover.firstChild.textContent=letter||'♫';
   }
 }
 function apply(s){
   if(!s||typeof s!=='object')return;
   if(typeof s.title==='string')state.title=s.title;
   if(typeof s.note==='string')state.note=s.note;
   if(typeof s.key==='string')state.key=s.key;
   if(typeof s.playing==='boolean')state.playing=s.playing;
   if(typeof s.radio==='boolean')state.radio=s.radio;
   if(typeof s.pos==='number')state.pos=s.pos;
   if(typeof s.dur==='number')state.dur=s.dur;
   if(typeof s.index==='number')state.index=s.index;
   if(typeof s.total==='number')state.total=s.total;
   paint();
 }
 function stop(){
   call('musicControl',['stop']);
   state.playing=false;state.title='';state.note='';state.key='';state.pos=0;state.dur=0;state.radio=false;
   paint();
 }
 function fallback(url,label){
   if(!url)return;
   if(self){try{self.pause();self.src=''}catch(e){}self=null;}
   try{
     self=new Audio(url);
     self.addEventListener('timeupdate',function(){
       state.pos=(self.currentTime||0)*1000;state.dur=(self.duration||0)*1000;paint();
     });
     self.addEventListener('ended',function(){state.playing=false;paint();});
     self.play().then(function(){state.playing=true;paint();}).catch(function(){state.playing=false;paint();});
     state.title=label||url;state.radio=true;state.note='Lecture web';paint();
   }catch(e){}
 }
 function tick(){
   if(bridge('musicState')){
     var s=call('musicState');
     if(s&&typeof s==='object')apply(s);
     else if(state.title&&!state.playing){state.title='';state.note='';paint();}
   }
   ticker=setTimeout(tick,900);
 }
 function visit(){
   var open=bridge('musicOpen');
   if(open){call('musicOpen');return;}
   if(typeof document!=='undefined'){
     var m=document.querySelector('main');
     if(m){
       m.textContent='';
       var h=document.createElement('h1');h.textContent='Audio';
       var p=document.createElement('p');p.textContent='Le lecteur audio de Ox Stream (radios, albums CC0, fichiers locaux).';
       m.appendChild(h);m.appendChild(p);
     }
   }
 }
 function init(){
   ensure();
   tick();
   if(typeof document!=='undefined'&&document.addEventListener)
     document.addEventListener('visibilitychange',function(){if(!document.hidden)call('musicState');});
 }
 if(typeof document!=='undefined'){
   if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',init);
   else init();
 }
 var OxMusic={visit:visit,apply:apply,stop:stop,paint:paint,state:state,fallback:fallback,
   open:function(){call('musicOpen');},control:function(a){call('musicControl',[a]);}};
 if(typeof window!=='undefined')window.OxMusic=OxMusic;
})();
