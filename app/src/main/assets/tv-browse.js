(function(){
 if(window.__oxBrowseTiles || location.protocol!=='https:' || location.hostname!=='www.youtube.com' || !/^\/tv\/?$/.test(location.pathname))return;
 window.__oxBrowseTiles=true;
 var timer=0,selector="yt-lockup-view-model,yt-tile-renderer,yt-ad-slot-renderer,yt-promoted-video-renderer";
 function scan(){
  timer=0;
  document.querySelectorAll(selector).forEach(function(tile){
   var marked=tile.hasAttribute("data-ox-ad");
   var sponsored=tile.matches("yt-ad-slot-renderer,yt-promoted-video-renderer")||
    Array.prototype.some.call(tile.querySelectorAll("span,yt-formatted-string,yt-attributed-string,yt-badge-view-model,div"),function(el){
     return !el.childElementCount && /^(sponsoris[eé]e?|sponsored|publicit[eé]|advertisement)(\s*[•·]|$)/i.test(el.textContent.trim());
    });
   if(sponsored&&!marked){
    if(tile.contains(document.activeElement)){
     var other=tile.nextElementSibling||tile.previousElementSibling;
     if(other&&other.focus)other.focus();
    }
    tile.setAttribute("data-ox-ad",tile.style.display||"");
    tile.style.setProperty("display","none","important");
   }else if(!sponsored&&marked){
    tile.style.display=tile.getAttribute("data-ox-ad");
    tile.removeAttribute("data-ox-ad");
   }
  });
 }
 function schedule(){if(!timer)timer=setTimeout(scan,150);}
 new MutationObserver(schedule).observe(document.documentElement,{childList:true,subtree:true,characterData:true});
 scan();
})();