/* ===== 最新版本下载：不写死版本号，失败时回退到 releases/latest ===== */
(function(){
  var GH='https://api.github.com/repos/neurotracee/auto-swipe/releases/latest';
  var GT='https://gitee.com/api/v5/repos/bio234/auto-swipe/releases/latest';
  var ATOMGIT='https://api.atomgit.com/api/v5/repos/neurotracee/auto-swipe/releases?per_page=100';
  var GITEE_PAGE='https://gitee.com/bio234/auto-swipe/releases/latest';
  var CNB_PAGE='https://cnb.cool/neurotracee/auto-swipe/-/releases';
  var ATOMGIT_PAGE='https://atomgit.com/neurotracee/auto-swipe/releases';
  var GITHUB_PAGE='https://github.com/neurotracee/auto-swipe/releases/latest';
  var CACHE='autoswipe_latest_release_v2';

  function txt(sel,val){document.querySelectorAll(sel).forEach(function(el){el.textContent=val;});}
  function mb(bytes){
    if(!bytes||bytes<1048576) return 'see the release page';
    return '~'+(bytes/1048576).toFixed(1)+' MB';
  }
  function apply(info){
    if(!info||!info.tag){return false;}
    var tag=info.tag.charAt(0)==='v'?info.tag:'v'+info.tag;
    txt('[data-latest-version]',tag);
    txt('[data-apk-name]',info.apk||('AutoSwipe-'+tag.replace(/^v/,'')+'.apk'));
    if(info.size) txt('[data-apk-size]',mb(info.size));
    var gh=info.ghAsset||GITHUB_PAGE;
    var tail=(info.tag&&info.apk)?(encodeURIComponent(info.tag)+'/'+encodeURIComponent(info.apk)):'';
    var gt=tail?('https://gitee.com/bio234/auto-swipe/releases/download/'+tail):GITEE_PAGE;
    var cnb=tail?('https://cnb.cool/neurotracee/auto-swipe/-/releases/download/'+tail):CNB_PAGE;
    var ag=tail?('https://atomgit.com/neurotracee/auto-swipe/releases/download/'+tail):ATOMGIT_PAGE;
    document.querySelectorAll('[data-download="github"]').forEach(function(a){a.href=gh;});
    document.querySelectorAll('[data-download="gitee"]').forEach(function(a){a.href=gt;});
    document.querySelectorAll('[data-download="cnb"]').forEach(function(a){a.href=cnb;});
    document.querySelectorAll('[data-download="atomgit"]').forEach(function(a){a.href=ag;});
    var ld=document.querySelector('script[type="application/ld+json"]');
    if(ld){
      try{var data=JSON.parse(ld.textContent);data.softwareVersion=tag.replace(/^v/,'');ld.textContent=JSON.stringify(data);}
      catch(e){}
    }
    return true;
  }
  function cacheRead(){
    try{
      var c=JSON.parse(sessionStorage.getItem(CACHE)||'null');
      if(c&&c.at&&Date.now()-c.at<600000&&c.info) return c.info;
    }catch(e){}
    return null;
  }
  function cacheWrite(info){
    try{sessionStorage.setItem(CACHE,JSON.stringify({at:Date.now(),info:info}));}catch(e){}
  }
  function getJSON(url,ms){
    return new Promise(function(resolve,reject){
      var ctl=typeof AbortController!=='undefined'?new AbortController():null;
      var timer=setTimeout(function(){if(ctl)ctl.abort();reject(new Error('timeout'));},ms||6500);
      fetch(url,{headers:{'Accept':'application/json'},signal:ctl?ctl.signal:undefined,cache:'no-store'})
        .then(function(r){if(!r.ok)throw new Error('HTTP '+r.status);return r.json();})
        .then(function(d){clearTimeout(timer);resolve(d);},function(e){clearTimeout(timer);reject(e);});
    });
  }
  function pickApk(assets){
    assets=assets||[];
    var apks=assets.filter(function(a){return a&&/\.apk$/i.test(a.name||'');});
    if(!apks.length) return null;
    apks.sort(function(a,b){
      function score(x){return /universal/i.test(x.name)?3:/arm64|aarch64/i.test(x.name)?2:1;}
      return score(b)-score(a);
    });
    return apks[0];
  }
  function fromGitHub(d){
    var apk=pickApk(d.assets);
    return {tag:d.tag_name||d.name,apk:apk?apk.name:'',size:apk?apk.size:0,ghAsset:apk?apk.browser_download_url:''};
  }
  function fromGitee(d){
    var apk=pickApk(d.assets);
    return {tag:d.tag_name||d.name,apk:apk?apk.name:'',size:apk?apk.size:0,ghAsset:''};
  }
  function verScore(tag){
    var m=String(tag||'').replace(/^v/i,'').split('.'),out=[];
    for(var i=0;i<4;i++) out.push(parseInt(m[i]||'0',10)||0);
    return out;
  }
  function fromList(list){
    if(!Array.isArray(list)||!list.length) throw new Error('empty list');
    /* 平台若给 is_latest / release_status='latest' 就优先用标记，缺失再按四段版本号取最大。 */
    var flagged=list.filter(function(x){return x&&(x.is_latest===true||x.release_status==='latest');});
    var pool=flagged.length?flagged:list.slice();
    var d=pool.sort(function(a,b){
      var x=verScore(a.tag_name||a.name),y=verScore(b.tag_name||b.name);
      for(var i=0;i<4;i++){ if(x[i]!==y[i]) return y[i]-x[i]; }
      return 0;
    })[0];
    var apk=pickApk(d.assets);
    return {tag:d.tag_name||d.name,apk:apk?apk.name:'',size:apk?apk.size:0,ghAsset:''};
  }
  function fallback(){
    txt('[data-latest-version]','latest');
    txt('[data-apk-name]','AutoSwipe-latest.apk');
    txt('[data-apk-size]','see the release page');
    document.querySelectorAll('[data-download="github"]').forEach(function(a){a.href=GITHUB_PAGE;});
    document.querySelectorAll('[data-download="gitee"]').forEach(function(a){a.href=GITEE_PAGE;});
    document.querySelectorAll('[data-download="cnb"]').forEach(function(a){a.href=CNB_PAGE;});
    document.querySelectorAll('[data-download="atomgit"]').forEach(function(a){a.href=ATOMGIT_PAGE;});
  }
  function withRetry(fn){
    return fn().catch(function(){return fn();});
  }
  function domesticEnv(){
    try{
      var lang=String(navigator.language||'').toLowerCase();
      var tz='';try{tz=Intl.DateTimeFormat().resolvedOptions().timeZone||'';}catch(e){}
      return lang.indexOf('zh')===0 || tz==='Asia/Shanghai' || new Date().getTimezoneOffset()===-480;
    }catch(e){return true;}
  }
  var cached=cacheRead();
  if(cached&&apply(cached)) return;
  var sourceList=domesticEnv()
    ? [{u:GT,f:fromGitee},{u:ATOMGIT,f:fromList},{u:GH,f:fromGitHub}]
    : [{u:GH,f:fromGitHub},{u:GT,f:fromGitee},{u:ATOMGIT,f:fromList}];
  var chain=Promise.reject(new Error('no source'));
  sourceList.forEach(function(s){
    chain=chain.catch(function(){
      return withRetry(function(){return getJSON(s.u,6500).then(function(d){return s.f(d);});});
    });
  });
  chain.then(function(info){
      if(!info||!info.tag) throw new Error('no release');
      cacheWrite(info);apply(info);
    })
    .catch(fallback);
})();

/* ===== 滑动节奏演示 ===== */
(function(){
  var mode='rand';
  var elMin=document.getElementById('inMin'),elMax=document.getElementById('inMax'),elFix=document.getElementById('inFix');
  var rMin=document.getElementById('rangeMin'),rMax=document.getElementById('rangeMax'),rFix=document.getElementById('rangeFix');
  var big=document.getElementById('outBig'),sm=document.getElementById('outSm'),bar=document.getElementById('outBar');
  var panelRand=document.getElementById('panelRand'),panelFix=document.getElementById('panelFix');
  var bRand=document.getElementById('modeRand'),bFix=document.getElementById('modeFix');
  var applyBtn=document.getElementById('paceApply'),okTag=document.getElementById('paceOk');
  var errBox=document.getElementById('paceErr'),readout=document.querySelector('.readout');
  var okTimer=null;
  var MIN=1,MAX=86400,STEPS=1000,LN=Math.log(MAX/MIN);
  /* 真值只存这三个数，DOM 是它的投影；两个滑块都铺满 1 秒 – 1 天，
     谁都不会被对方"锁"在某一段，只有真的越过时才让被越过的一侧跟上。 */
  var lo=2,hi=30,fix=8;

  function norm(v,fb){
    if(v===null||v===undefined||String(v).trim()==='') return fb;
    v=Math.round(Number(v));
    if(!isFinite(v)) return fb;
    return v<MIN?MIN:(v>MAX?MAX:v);
  }
  /* 滑块走对数刻度，1 秒到 1 天都能精细调；输入框仍显示真实秒数 */
  function toPos(s){return Math.round(Math.log(norm(s,MIN)/MIN)/LN*STEPS);}
  function toVal(p){
    p=Number(p);if(!isFinite(p))p=0;
    p=p<0?0:(p>STEPS?STEPS:p);
    return norm(Math.exp(p/STEPS*LN)*MIN,MIN);
  }
  function human(s){
    s=norm(s,MIN);
    if(s<60) return s+' s';
    var d=Math.floor(s/86400),h=Math.floor(s%86400/3600),m=Math.floor(s%3600/60),sec=s%60;
    var out=[];
    if(d) out.push(d+'d');
    if(h) out.push(h+'h');
    if(m) out.push(m+'m');
    if(sec) out.push(sec+'s');
    return out.join(' ');
  }
  /* active：正在被操作的那个控件不写回，避免手指还在拖时被自己纠正造成抖动 */
  function paint(active){
    if(active!=='nmin') elMin.value=lo;
    if(active!=='nmax') elMax.value=hi;
    if(active!=='nfix') elFix.value=fix;
    if(active!=='smin') rMin.value=toPos(lo);
    if(active!=='smax') rMax.value=toPos(hi);
    if(active!=='sfix') rFix.value=toPos(fix);
    var bad=(mode==='rand'&&lo>hi);
    /* 值一变，「已应用」就过期，先撤掉再说 */
    if(okTimer){clearTimeout(okTimer);okTimer=null;}
    okTag.classList.remove('on');
    readout.classList.toggle('bad',bad);
    if(bad){
      big.textContent='Min > max';
      sm.textContent='Lower the minimum or raise the maximum, then hit Apply.';
      bar.style.width='0%';
      errBox.classList.remove('on');
      return;
    }
    if(mode==='rand'){
      big.textContent=(lo===hi)?human(lo)+' (fixed)':human(lo)+' – '+human(hi)+' random';
      sm.textContent=(lo===hi)?'Always '+human(lo)+' — no randomness.':'A fresh draw between '+lo+' and '+hi+' seconds each time — that is what makes it feel human.';
      bar.style.width=Math.max(2,Math.round(toPos(hi)/10))+'%';
    }else{
      big.textContent='Every '+human(fix);
      sm.textContent='Fixed interval: exactly the same gap every time, for a steady pace.';
      bar.style.width=Math.max(2,Math.round(toPos(fix)/10))+'%';
    }
    errBox.classList.remove('on');
  }
  /* 两个滑块各管各的，互不干预；合法性只在「应用」时检查 */
  function apply(){
    if(mode==='rand'&&lo>hi){
      errBox.textContent='Minimum ('+human(lo)+') cannot be greater than maximum ('+human(hi)+') — adjust it first, then apply.';
      errBox.classList.add('on');
      okTag.classList.remove('on');
      return false;
    }
    errBox.classList.remove('on');
    okTag.textContent='Applied: '+(mode==='rand'
      ?((lo===hi)?human(lo)+' (fixed)':human(lo)+' – '+human(hi))
      :'Every '+human(fix));
    okTag.classList.add('on');
    if(okTimer) clearTimeout(okTimer);
    okTimer=setTimeout(function(){okTag.classList.remove('on');},2600);
    return true;
  }
  function setLo(v,active){
    lo=norm(v,lo);
    paint(active);
  }
  function setHi(v,active){
    hi=norm(v,hi);
    paint(active);
  }
  function setFix(v,active){
    fix=norm(v,fix);
    paint(active);
  }
  function setMode(m){
    mode=m;
    bRand.classList.toggle('on',m==='rand');
    bFix.classList.toggle('on',m==='fix');
    panelRand.style.display=(m==='rand')?'block':'none';
    panelFix.style.display=(m==='fix')?'block':'none';
    paint(null);
  }
  bRand.addEventListener('click',function(){setMode('rand');});
  bFix.addEventListener('click',function(){setMode('fix');});
  rMin.addEventListener('input',function(){setLo(toVal(rMin.value),'smin');});
  rMax.addEventListener('input',function(){setHi(toVal(rMax.value),'smax');});
  rFix.addEventListener('input',function(){setFix(toVal(rFix.value),'sfix');});
  elMin.addEventListener('input',function(){setLo(elMin.value,'nmin');});
  elMax.addEventListener('input',function(){setHi(elMax.value,'nmax');});
  elFix.addEventListener('input',function(){setFix(elFix.value,'nfix');});
  /* 手输完离开输入框时再整体重画，把 1–86400 之外的值收敛回来 */
  [[elMin,setLo],[elMax,setHi],[elFix,setFix]].forEach(function(pair){
    var el=pair[0],fn=pair[1];
    function commit(){fn(el.value,null);}
    el.addEventListener('change',commit);
    el.addEventListener('blur',commit);
  });
  applyBtn.addEventListener('click',apply);
  Array.prototype.forEach.call(document.querySelectorAll('.presets button'),function(b){
    b.addEventListener('click',function(){
      var s=norm(b.getAttribute('data-s'),hi);
      if(mode==='rand'){hi=s;lo=Math.max(MIN,Math.min(s,Math.round(s/3)));}
      else{fix=s;}
      paint(null);
      apply();
    });
  });
  paint(null);
})();

/* ===== S 形轨迹：同一个时间轴同时驱动路径与小球 ===== */
(function(){
  var path=document.getElementById('swipePath'),dot=document.getElementById('swipeDot');
  if(!path||!dot||!path.getTotalLength) return;
  var len=path.getTotalLength();
  var DRAW=1150,HOLD=750,FADE=280,PAUSE=900,CYCLE=DRAW+HOLD+FADE+PAUSE;
  path.style.strokeDasharray=len;
  function paint(p,pathAlpha,dotAlpha){
    var at=Math.max(0,Math.min(1,p))*len;
    path.style.strokeDashoffset=len-at;
    path.style.opacity=pathAlpha;
    var pt=path.getPointAtLength(at);
    dot.setAttribute('cx',pt.x.toFixed(2));
    dot.setAttribute('cy',pt.y.toFixed(2));
    dot.style.opacity=dotAlpha;
  }
  var force=location.search.indexOf('motion=1')>=0;
  var reduce=!force&&window.matchMedia&&window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  if(reduce){paint(1,1,0);return;}
  function ease(t){return t<.5?4*t*t*t:1-Math.pow(-2*t+2,3)/2;}
  function drawAt(t){
    var p=0,a=0,da=0;
    if(t<DRAW){
      p=ease(t/DRAW);a=1;da=t>0?1:0;
    }else if(t<DRAW+HOLD){
      p=1;a=1;da=0;
    }else if(t<DRAW+HOLD+FADE){
      p=1;a=1-(t-DRAW-HOLD)/FADE;da=0;
    }
    paint(p,Math.max(0,a),da);
    return {p:p,pathAlpha:Math.max(0,a),dotAlpha:da};
  }
  var start=null;
  function frame(now){
    if(start===null) start=now;
    drawAt((now-start)%CYCLE);
    requestAnimationFrame(frame);
  }
  if(force) window.__swipeAt=drawAt;
  paint(0,0,0);
  requestAnimationFrame(frame);
})();

/* ===== 滚动渐显 ===== */
(function(){
  var els=document.querySelectorAll('.rv');
  if(!('IntersectionObserver' in window)){
    Array.prototype.forEach.call(els,function(el){el.classList.add('in');});
    return;
  }
  var io=new IntersectionObserver(function(entries){
    entries.forEach(function(e){
      if(e.isIntersecting){e.target.classList.add('in');io.unobserve(e.target);}
    });
  },{rootMargin:'0px 0px -8% 0px',threshold:.06});
  Array.prototype.forEach.call(els,function(el){io.observe(el);});
})();

/* ===== 锚点平滑滚动（避开吸顶导航） ===== */
(function(){
  document.addEventListener('click',function(e){
    var a=e.target.closest?e.target.closest('a[href^="#"]'):null;
    if(!a) return;
    var id=a.getAttribute('href').slice(1);
    if(!id) return;
    var t=document.getElementById(id);
    if(!t) return;
    e.preventDefault();
    var nav=document.querySelector('header.nav');
    var off=nav?nav.getBoundingClientRect().height:0;
    var y=t.getBoundingClientRect().top+window.pageYOffset-off-8;
    window.scrollTo({top:y,behavior:'smooth'});
  });
})();

/* ===== 去仓库下拉菜单 ===== */
(function(){
  var menu=document.querySelector('.repo-menu');
  if(!menu){return;}
  var btn=menu.querySelector('.repo-btn');
  function set(open){
    menu.classList.toggle('open',open);
    btn.setAttribute('aria-expanded',open?'true':'false');
  }
  btn.addEventListener('click',function(e){
    e.stopPropagation();
    set(!menu.classList.contains('open'));
  });
  document.addEventListener('click',function(e){
    if(!menu.contains(e.target)) set(false);
  });
  document.addEventListener('keydown',function(e){
    if(e.key==='Escape'&&menu.classList.contains('open')){set(false);btn.focus();}
  });
})();

/* ===== 低动效偏好：停掉手势示意 SMIL 动画 ===== */
(function(){
  if(window.matchMedia&&window.matchMedia('(prefers-reduced-motion: reduce)').matches){
    Array.prototype.forEach.call(document.querySelectorAll('svg'),function(s){
      if(s.pauseAnimations) s.pauseAnimations();
    });
  }
})();
