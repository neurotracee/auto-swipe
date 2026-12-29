/* ===== 亮 / 暗色主题切换 =====
   首屏由各页面 <head> 里的内联脚本提前写入 data-theme，这里只负责：
   1) 同步按钮的无障碍文字；2) 点击切换并记住选择；3) 没手动选过时跟随系统（手动选过则记住）；
   4) 同步真机截图的亮/暗两套图。 */
(function(){
  var KEY='autoswipe-theme';
  var root=document.documentElement;
  var mq=window.matchMedia?window.matchMedia('(prefers-color-scheme: dark)'):null;

  function saved(){
    try{
      var v=localStorage.getItem(KEY);
      return (v==='dark'||v==='light')?v:null;
    }catch(e){return null;}
  }
  function current(){
    return root.getAttribute('data-theme')==='dark'?'dark':'light';
  }
  function isEn(){
    return String(root.lang||document.documentElement.getAttribute('lang')||'').toLowerCase().indexOf('en')===0;
  }
  function apply(theme,persist){
    root.setAttribute('data-theme',theme);
    if(persist){
      try{localStorage.setItem(KEY,theme);}catch(e){}
    }
    var dark=theme==='dark';
    var en=isEn();
    var label=dark?(en?'Switch to light theme':'切换到浅色模式'):(en?'Switch to dark theme':'切换到深色模式');
    var btns=document.querySelectorAll('[data-theme-toggle]');
    for(var i=0;i<btns.length;i++){
      btns[i].setAttribute('aria-label',label);
      btns[i].setAttribute('title',label);
      btns[i].setAttribute('aria-pressed',dark?'true':'false');
    }
    var meta=document.querySelector('meta[name="theme-color"]');
    if(meta) meta.setAttribute('content',dark?'#0f1120':'#15172b');
    var srcs=document.querySelectorAll("source[data-dark-src]");
    for(var j=0;j<srcs.length;j++){
      srcs[j].setAttribute("media",dark?"all":"not all");
    }
    root.classList.remove("theme-pending");
  }
  function bind(){
    var btns=document.querySelectorAll('[data-theme-toggle]');
    for(var i=0;i<btns.length;i++){
      btns[i].addEventListener('click',function(){
        apply(current()==='dark'?'light':'dark',true);
      });
    }
    apply(current(),false);
  }
  if(document.readyState==='loading'){
    document.addEventListener('DOMContentLoaded',bind);
  }else{
    bind();
  }
  if(mq){
    var onChange=function(e){
      if(!saved()) apply(e.matches?'dark':'light',false);
    };
    if(mq.addEventListener) mq.addEventListener('change',onChange);
    else if(mq.addListener) mq.addListener(onChange);
  }
})();