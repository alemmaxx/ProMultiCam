/* ProMultiCam web — the new look, the same as the app:
   opening screen → Camera (photos); bottom tabs Camera · Studio · Gallery · Account;
   Studio opens the video recorder; Account is the old home page. All old functions stay. */
(function(){
const ms=()=>{try{return LANG==='ms';}catch(e){return false;}};
const T=(en,m)=>ms()?m:en;
const $=id=>document.getElementById(id);
const LOGO=`<svg viewBox="12 18 76 64" aria-hidden="true"><rect x="16" y="22" width="46" height="34" rx="7" fill="none" stroke="#9fb1cc" stroke-width="4.5"/><rect x="27" y="33" width="46" height="34" rx="7" fill="#171718" stroke="#c8c4bb" stroke-width="4.5"/><rect x="38" y="44" width="46" height="34" rx="7" fill="#E53935"/><circle cx="61" cy="61" r="9" fill="#17130b"/><circle cx="61" cy="61" r="4" fill="#fff"/></svg>`;
const IC={
 cam:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 8a2 2 0 0 1 2-2h2l2-2h6l2 2h2a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><circle cx="12" cy="13" r="4"/></svg>',
 studio:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="5" width="18" height="14" rx="3"/><path d="M10 9l5 3-5 3z"/></svg>',
 gal:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="4" y="4" width="16" height="13" rx="2"/><path d="M4 20h16"/></svg>',
 acc:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="8" r="4"/><path d="M4 21c1.5-4 4.5-6 8-6s6.5 2 8 6"/></svg>'};

/* ---------- looks ---------- */
const css=`
.pg-bg{background:radial-gradient(90% 55% at 88% 0%,#2a2116 0%,#121110 45%,#0b0b0c 100%)!important;position:relative}
.pg-bg::before{content:"";position:absolute;right:-40px;top:24px;width:300px;height:240px;pointer-events:none;opacity:.1;background:url("data:image/svg+xml,%3Csvg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 300 240'%3E%3Crect x='10' y='10' width='170' height='130' rx='30' fill='none' stroke='%239FB3D9' stroke-width='8'/%3E%3Crect x='60' y='50' width='170' height='130' rx='30' fill='none' stroke='%23D8D2C8' stroke-width='8'/%3E%3Crect x='114' y='94' width='180' height='140' rx='30' fill='none' stroke='%23E5383B' stroke-width='8'/%3E%3C/svg%3E") no-repeat}
.wm{display:flex;align-items:center;gap:8px;font:800 17px var(--f);color:#f2eee6}.wm svg{width:32px;height:28px}.wm b{color:#e6c27a}
#tabBar{position:fixed;left:12px;right:12px;bottom:max(12px,env(safe-area-inset-bottom));height:64px;display:none;z-index:45;background:rgba(21,21,21,.94);border:1px solid #262626;border-radius:33px;padding:6px;gap:4px;backdrop-filter:blur(10px)}
body.tabs-on #tabBar{display:flex}
#tabBar button{flex:1;border:0;background:none;border-radius:26px;color:#8a8a8a;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:2px;font:700 11px var(--f)}
#tabBar button svg{width:22px;height:22px}
#tabBar button.on{color:#e6c27a;background:rgba(230,194,122,.12)}
body.tabs-on #home .home-body{padding-bottom:96px}
/* Account (old home) */
#home .roles,#home [data-i18n=pickRole]{display:none!important}
#home .hero{background:none!important}
/* Studio */
#studio{overflow-y:auto}
#studio .st-in{padding:22px 18px 110px;padding-top:max(22px,calc(env(safe-area-inset-top) + 14px));display:flex;flex-direction:column;gap:12px}
#studio h1{margin:6px 0 0;font:800 30px var(--f);color:#f2eee6}
.st-hero{display:flex;align-items:center;gap:14px;min-height:96px;border-radius:24px;padding:0 16px;border:1px solid #3a2f22;background:#1a1612;color:#f2eee6;text-align:left;font:inherit;cursor:pointer}
.st-hero.gold{border-color:#e6c27a;background:#17140f}.st-hero svg{width:60px;height:50px;flex:0 0 60px}
.st-hero,.st-hero *,.st-tools button,#tabBar button,.st-row button{text-transform:none!important}
body.nav-vid:not(.land) #master .ov-bot{display:flex;flex-direction:column}
body.nav-vid:not(.land) #master #shootModes{order:1}body.nav-vid:not(.land) #master .m-foot{order:2;padding-bottom:4px}body.nav-vid:not(.land) #master .strip{order:3;padding-bottom:max(10px,env(safe-area-inset-bottom))}body.nav-vid:not(.land) #master #tileHint{order:4}body.nav-vid:not(.land) #master #draftBar{order:5}
.st-hero b{display:block;font:800 18px var(--f)}.st-hero span{color:#b8ac9a;font-size:13px}
.st-tools{display:grid;grid-template-columns:repeat(3,1fr);gap:8px}
.st-tools button{height:86px;border-radius:18px;border:1px solid #242424;background:#151515;color:#f2eee6;font:700 12px var(--f);display:flex;flex-direction:column;align-items:center;justify-content:center;gap:6px}
.st-tools button svg{width:24px;height:24px;color:#e6c27a}
.st-row{display:flex;justify-content:space-between;align-items:center;margin-top:8px}.st-row span{color:#9a9a9a;font:800 12px var(--f);letter-spacing:.08em}.st-row button{border:0;background:none;color:#e6c27a;font:700 13px var(--f)}
#stRecent{display:flex;gap:10px;overflow-x:auto}#stRecent .v{flex:0 0 104px;height:150px;border-radius:16px;background:#1e1c1a center/cover;position:relative;border:0}
#stRecent .v i{position:absolute;left:8px;bottom:6px;color:#fff;font:700 12px var(--f);font-style:normal;text-shadow:0 1px 4px #000}
/* opening screen */
#pmcSplash{position:fixed;inset:0;z-index:99;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:8px;transition:opacity .35s}
#pmcSplash svg{width:150px;height:120px;filter:drop-shadow(0 0 28px rgba(230,194,122,.35))}
#pmcSplash .n{font:800 34px var(--f);color:#f2eee6;margin-top:20px}#pmcSplash .n b{color:#e6c27a}
#pmcSplash .s{font:800 12px var(--f);letter-spacing:.25em;color:#a89e8e}
/* Camera tab: photos only */
body.nav-cam #master .ov-top>button:first-child,body.nav-cam #master .ov-top [aria-label=Recordings],body.nav-cam #master .ov-top [aria-label=Studio],
body.nav-cam #master .ov-tags,body.nav-cam #master .strip,body.nav-cam #master #tileHint,body.nav-cam #master #draftBar{display:none!important}
body.nav-cam.tabs-on #master .ov-bot{padding-bottom:88px}
body.nav-vid #master #shootModes button[data-m=ph]{display:none}
body.nav-cam #master #shootModes button[data-m=vd]{display:none}
/* floating look: glass buttons over the picture */
body.nav-cam #master .ov-top,body.nav-vid #master .ov-top{background:none}
body.nav-cam #master .ov-top .t,body.nav-vid #master .ov-top .t{visibility:hidden}
body.nav-cam #master .ov-top .t{order:99}
body.nav-cam #master #shootModes button,body.nav-vid #master #shootModes button{font-size:12px;letter-spacing:.15em;text-transform:uppercase}
body.nav-vid #master #shootModes button.on{color:#ff6b6b}
body.nav-cam #master .ov-top .icon-btn,body.nav-vid #master .ov-top .icon-btn{background:rgba(28,27,25,.82);border:1px solid #34302b;border-radius:14px;width:44px;height:44px}
body.nav-cam #master .ov-bot,body.nav-vid #master .ov-bot{background:linear-gradient(transparent,rgba(0,0,0,.35))}
#master #recBtn.shut{filter:drop-shadow(0 3px 6px rgba(0,0,0,.6)) drop-shadow(0 0 14px rgba(230,194,122,.25))}
.cam-extra{border:1px dashed #e6c27a;border-radius:14px;padding:12px 14px;background:rgba(200,164,92,.08);cursor:pointer;text-align:left;color:#f2eee6;font:inherit;width:100%}
.cam-extra b{display:block;color:#e6c27a;font:800 15px var(--f)}.cam-extra span{color:#9a9a9a;font-size:12px}
body.nav-cam .cam-extra{display:none}
`;
const st=document.createElement('style');st.textContent=css;document.head.appendChild(st);

/* ---------- tab bar ---------- */
const bar=document.createElement('nav');bar.id='tabBar';
function paintBar(on){bar.innerHTML='';[['cam',T('Camera','Kamera')],['studio','Studio'],['gal',T('Gallery','Galeri')],['acc',T('Account','Akaun')]].forEach(([k,l])=>{
  const b=document.createElement('button');b.type='button';b.innerHTML=IC[k]+'<span></span>';b.querySelector('span').textContent=l;b.className=k===on?'on':'';b.setAttribute('aria-label',l);
  b.onclick=()=>goTab(k);bar.appendChild(b);});}
document.body.appendChild(bar);

/* ---------- Studio page ---------- */
const sd=document.createElement('div');sd.id='studio';sd.className='screen pg-bg';
sd.innerHTML=`<div class="st-in"><div class="wm">${LOGO}<span>Pro<b>MultiCam</b></span></div><h1>Studio</h1>
<button class="st-hero" id="stPlain">${LOGO}<div><b></b><span></span></div></button>
<button class="st-hero gold" id="stTpl"><svg viewBox="0 0 24 24" fill="none" stroke="#e6c27a" stroke-width="1.6"><rect x="4" y="3" width="16" height="18" rx="2"/><path d="M8 8h8M8 12h8M8 16h5"/></svg><div><b></b><span></span></div></button>
<div class="st-tools"><button id="stMulti">${IC.cam}<span></span></button><button id="stEd"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><circle cx="6" cy="6" r="3"/><circle cx="6" cy="18" r="3"/><path d="M20 4L8.1 15.9M14.5 14.5L20 20M8.1 8.1L12 12"/></svg><span>Editor</span></button><button id="stJoin"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M10 13a5 5 0 0 0 7 0l3-3a5 5 0 0 0-7-7l-1 1M14 11a5 5 0 0 0-7 0l-3 3a5 5 0 0 0 7 7l1-1"/></svg><span></span></button></div>
<div class="st-row"><span id="stMine"></span><button id="stAll"></button></div><div id="stRecent"></div></div>`;
document.body.appendChild(sd);
function paintStudio(){
  const q=(s,v)=>{const e=sd.querySelector(s);if(e)e.textContent=v;};
  q('#stPlain b',T('Plain recording','Rakam biasa'));q('#stPlain span',T('Record yourself · can Continue','Rakam sendiri · boleh Sambung'));
  q('#stTpl b',T('Record with a template','Rakam ikut template'));q('#stTpl span',T('Pick a template first · follow the steps','Pilih template dulu · ikut langkah'));
  q('#stMulti span',T('Multi-camera','Multi-kamera'));q('#stJoin span',T('Join','Gabung'));q('#stMine',T('MY VIDEOS','VIDEO SAYA'));q('#stAll',T('See all','Lihat semua'));
  recent();}
async function recent(){const box=$('stRecent');if(!box)return;box.innerHTML='';
  let vs=[];try{vs=(await window.pmcSaved.videos()).slice(0,3);}catch(e){}
  if(!vs.length){box.innerHTML='<span class="hint"></span>';box.firstChild.textContent=T('No videos yet.','Belum ada video.');return;}
  for(const it of vs){const b=document.createElement('button');b.className='v';b.type='button';b.onclick=()=>goTab('gal');box.appendChild(b);
    try{const u=await window.pmcSaved.thumb(it);if(u)b.style.backgroundImage=`url("${u}")`;}catch(e){}}}
sd.querySelector('#stPlain').onclick=()=>goVid();
sd.querySelector('#stTpl').onclick=()=>openTemplates();
sd.querySelector('#stMulti').onclick=()=>goVid(true);
sd.querySelector('#stEd').onclick=()=>{if(!isPro()){openPro();return;}openMediaEd();};
sd.querySelector('#stJoin').onclick=()=>{if(!isPro()){openPro();return;}openVideos();setTimeout(()=>{try{openJoin();}catch(e){}},200);};
sd.querySelector('#stAll').onclick=()=>goTab('gal');

/* ---------- moving between tabs ---------- */
window._nav=window._nav||'';
const _show=window.show;
window.show=function(id){_show(id);tabs(id);};
function tabs(id){id=id||(document.querySelector('.screen.show')||{}).id;
  const on=id==='home'||id==='studio'||(id==='master'&&window._nav==='cam');
  const gp=document.body.classList.contains('gal-page');document.body.classList.toggle('tabs-on',!!on||gp);
  paintBar(gp?'gal':id==='home'?'acc':id==='studio'?'studio':'cam');
  if(id==='home')$('home').classList.add('pg-bg');}
function signed(){return !!(window.PMC&&PMC.user);}
function needLogin(){toast(t('loginNeeded'));show('home');try{openAccount();}catch(e){}}
const _gm=window.goMaster;
window.goMaster=async function(){if(window._mActive&&signed()){show('master');return;}if(signed())window._mActive=true;return _gm.apply(this,arguments);};
function recording(){try{return typeof recorder!=='undefined'&&recorder&&recorder.state!=='inactive';}catch(e){return false;}}
function setNav(m){window._nav=m;document.body.classList.toggle('nav-cam',m==='cam');document.body.classList.toggle('nav-vid',m==='vid');
  if(!recording()){try{shootMode(m==='cam'?'ph':'vd');}catch(e){}}tabs('master');decorate();setTimeout(()=>{place();try{window._ovm&&window._ovm();resizeStage();}catch(e){}},100);window.dispatchEvent(new Event('pmc-nav'));}
async function goCam(){if(!signed()){needLogin();return;}if(recording()&&window._nav==='vid'){toast(t('stopFirst'));show('master');return;}try{await window.goMaster();}catch(e){}setNav('cam');}
async function goVid(conn){if(!signed()){needLogin();return;}try{await window.goMaster();}catch(e){}setNav('vid');if(conn)setTimeout(()=>{try{openSheet('connSheet');}catch(e){}},400);}
window.goCam=goCam;window.goVid=goVid;
function goTab(k){
  if(k!=='gal'&&document.body.classList.contains('gal-page')){document.body.classList.remove('gal-page');try{closeSheet('filesSheet');}catch(e){}}
  if(k==='cam')goCam();
  else if(k==='studio'){if(recording()){toast(t('stopFirst'));return;}show('studio');paintStudio();}
  else if(k==='gal'){document.body.classList.add('gal-page');try{openVideos();vpTab(0);}catch(e){}tabs();}
  else{if(recording()){toast(t('stopFirst'));return;}show('home');}
}
window.goTab=goTab;
const _cs=window.closeSheet;window.closeSheet=function(id){_cs(id);if(id==='filesSheet'&&document.body.classList.contains('gal-page')){document.body.classList.remove('gal-page');tabs();}};
/* back in the video recorder goes to Studio (the Camera tab has no back button) */
const _leave=window.leave;
window.leave=function(){if(window._nav==='vid'){if(recording()){toast(t('stopFirst'));return;}try{dirFull(false);}catch(e){}goTab('studio');return;}if(window._nav==='cam')return;_leave();};


/* ---------- step 2: the Camera and Video screens like the app ---------- */
const css2=`
.nv-btn{width:44px;height:44px;border-radius:22px;border:1px solid rgba(255,255,255,.16);background:rgba(12,12,12,.42);color:#fff;display:none;place-items:center;font:700 16px var(--f);flex:0 0 auto;cursor:pointer}
.nv-btn.loc-on{border-color:#6fd4a8;background:rgba(111,212,168,.25)}
.nv-fps,#nvPills *{text-transform:none!important}
.nv-fps{display:none;color:#fff;font:700 12px var(--f);align-self:center;white-space:nowrap;text-shadow:0 1px 3px #000}
body.nav-cam #master .ov-top .nv-btn,body.nav-cam #master .ov-top .nv-fps{display:grid}
body.nav-vid #master .ov-top #nvFull{display:grid}
body.nav-cam #master .ov-top [aria-label=Style]{order:1}body.nav-cam #master .ov-top [aria-label=Settings]{order:2}body.nav-cam #nvLoc{order:3}body.nav-cam #nvFps{order:4}body.nav-cam #master .ov-top .t{order:5}body.nav-cam #nvTorch{order:6}body.nav-cam #nvFull{order:7}
body.nav-vid #nvFull{order:9}
body.nav-cam #master #dfullBtn,body.nav-vid #master #dfullBtn,body.nav-cam #master .zoomv,body.nav-vid #master .zoomv,body.nav-vid #master .ov-tags{display:none!important}
#nvPills{position:absolute;left:12px;top:calc(max(10px,env(safe-area-inset-top)) + 58px);display:none;gap:6px;z-index:4;align-items:center;flex-wrap:wrap;right:12px}
body.nav-vid #nvPills{display:flex}
#nvPills>*{background:rgba(12,12,12,.42);border:1px solid rgba(255,255,255,.16);color:#fff;border-radius:17px;padding:7px 12px;font:700 12px var(--f);cursor:pointer;max-width:120px;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
#nvPills .loc{width:34px;height:34px;padding:0;display:grid;place-items:center;font-size:15px}#nvPills .loc.loc-on{border-color:#6fd4a8;background:rgba(111,212,168,.25)}
#nvPills .fps{background:none;border:0;text-shadow:0 1px 3px #000;cursor:default}
#nvZoom{position:absolute;left:50%;transform:translateX(-50%);display:none;gap:2px;padding:4px;border-radius:22px;background:rgba(12,12,12,.42);border:1px solid rgba(255,255,255,.16);z-index:4}
body.nav-cam #nvZoom,body.nav-vid #nvZoom{display:flex}
#nvZoom button{width:40px;height:34px;border:0;border-radius:17px;background:none;color:#fff;font:700 12px var(--f)}#nvZoom button.on{background:rgba(255,255,255,.92);color:#111}
#nvFlip{position:absolute;width:48px;height:48px;border-radius:24px;border:1px solid rgba(255,255,255,.16);background:rgba(12,12,12,.42);color:#fff;display:none;place-items:center;z-index:5}
body.nav-cam #nvFlip,body.nav-vid #nvFlip{display:grid}
#nvLast{position:absolute;width:48px;height:48px;border-radius:12px;border:2px solid #e6c27a;background:#111 center/cover;display:none;z-index:5;padding:0}
body.nav-vid #nvLast.has{display:block}body.nav-vid #master:has(#mFoot.rec) #nvLast{display:none!important}
body.nav-cam #master #phThumb,body.nav-vid #master #phThumb{border-radius:12px!important;width:48px!important;height:48px!important}
body.nav-vid #master #phThumb{display:none!important}
/* sideways: the top buttons make one column on the left; the logo, photo, flip on the right */
body.land.nav-cam #master .ov-top,body.land.nav-vid #master .ov-top{flex-direction:column;right:auto;bottom:0;width:auto;justify-content:flex-start;align-items:center;padding:8px 10px;padding-left:max(10px,env(safe-area-inset-left));gap:5px;background:none}
body.land.nav-cam #master .ov-top .t,body.land.nav-vid #master .ov-top .t{display:none!important}
body.land.nav-cam #master .ov-top .icon-btn,body.land.nav-vid #master .ov-top .icon-btn,body.land #master .ov-top .nv-btn{width:38px;height:38px}
body.land.nav-cam #master .ov-bot,body.land.nav-vid #master .ov-bot{left:auto;right:0;top:0;bottom:0;width:150px;display:flex;flex-direction:column;align-items:center;justify-content:center;padding:0!important;background:none}
body.land.nav-cam #master .m-foot,body.land.nav-vid #master .m-foot{width:auto!important;flex:0 0 auto;padding:0!important}
body.land.nav-vid #master .strip{position:fixed;left:64px;right:160px;bottom:6px;padding:0}
body.land.nav-vid #master #tileHint,body.land.nav-vid #master #draftBar{display:none}
body.land.tabs-on #tabBar{display:none}
body.land #nvPills{left:64px;top:8px;right:160px}
body.land.nav-cam.tabs-on #master .ov-bot{padding-bottom:0!important}
`;
const st2=document.createElement('style');st2.textContent=css2;document.head.appendChild(st2);
let decorated=false;
function mkBtn(id,txt,lbl,fn){const b=document.createElement('button');b.type='button';b.id=id;b.className='nv-btn';b.textContent=txt;b.setAttribute('aria-label',lbl);b.onclick=fn;return b;}
function decorate(){if(decorated||!$('master'))return;decorated=true;
  const top=document.querySelector('#master .ov-top'),sf=$('stageFull');
  top.appendChild(mkBtn('nvLoc','📍',T('Location','Lokasi'),()=>toggleLoc()));
  const f=document.createElement('span');f.id='nvFps';f.className='nv-fps';top.appendChild(f);
  top.appendChild(mkBtn('nvTorch','🔦','Flash',()=>torch()));
  top.appendChild(mkBtn('nvFull','⛶',T('Full screen','Skrin penuh'),()=>{try{dirFull(true);}catch(e){}}));
  const pills=document.createElement('div');pills.id='nvPills';pills.innerHTML='<span class="fmt"></span><span class="q"></span><span class="look"></span><span class="loc" role="button">📍</span><span class="fps"></span>';sf.appendChild(pills);
  pills.querySelector('.fmt').onclick=pills.querySelector('.q').onclick=()=>openSheet('setSheet');pills.querySelector('.look').onclick=()=>openSheet('styleSheet');pills.querySelector('.loc').onclick=()=>toggleLoc();
  const z=document.createElement('div');z.id='nvZoom';[1,2,3].forEach(v=>{const b=document.createElement('button');b.type='button';b.textContent=v===1?'1×':String(v);b.onclick=()=>{try{setZoom(v);const zi=$('zoom');if(zi){zi.value=v;}$('zoomVal')&&($('zoomVal').textContent=v.toFixed(1)+'×');}catch(e){}paintZoom(v);};z.appendChild(b);});sf.appendChild(z);paintZoom(1);
  const fl=document.createElement('button');fl.type='button';fl.id='nvFlip';fl.setAttribute('aria-label',T('Front / back','Tukar kamera'));fl.innerHTML='<svg width="24" height="24" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M3 8a2 2 0 0 1 2-2h2l2-2h6l2 2h2a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/><path d="M9 13a3 3 0 0 0 5 2M15 12a3 3 0 0 0-5-2"/></svg>';fl.onclick=()=>{try{dirFlip();}catch(e){}};sf.appendChild(fl);
  const lv=document.createElement('button');lv.type='button';lv.id='nvLast';lv.setAttribute('aria-label',T('Last video','Video terakhir'));lv.onclick=()=>goTab('gal');sf.appendChild(lv);
  setInterval(tick,1000);place();window.addEventListener('resize',()=>setTimeout(place,200));
  new MutationObserver(()=>{if(!$('mFoot').classList.contains('rec'))setTimeout(lastVid,1500);}).observe($('mFoot'),{attributes:true,attributeFilter:['class']});
  lastVid();}
function paintZoom(v){document.querySelectorAll('#nvZoom button').forEach((b,i)=>b.classList.toggle('on',i+1===v));}
/* place the zoom, flip and last video around the logo */
function place(){const r=$('recBtn'),sf=$('stageFull');if(!r||!sf)return;const a=r.getBoundingClientRect(),b=sf.getBoundingClientRect();if(!a.width)return;
  const cy=a.top+a.height/2-b.top,land=document.body.classList.contains('land');
  const fl=$('nvFlip'),lv=$('nvLast'),z=$('nvZoom'),ph=$('phThumb');
  if(land){fl.style.left=(a.left+a.width/2-b.left-24)+'px';fl.style.top=(a.bottom-b.top+14)+'px';lv.style.left=fl.style.left;lv.style.top=(a.top-b.top-62)+'px';z.style.top='auto';z.style.bottom='12px';
    if(ph){ph.style.left=lv.style.left;ph.style.top=lv.style.top;ph.style.bottom='auto';}}
  else{fl.style.left='auto';fl.style.right='22px';fl.style.top=(cy-24)+'px';lv.style.left='22px';lv.style.top=(cy-24)+'px';
    z.style.bottom='auto';const ml=document.querySelector('#shootModes');const mt=ml&&ml.getBoundingClientRect().height?ml.getBoundingClientRect().top-b.top:a.top-b.top;z.style.top=(mt-50)+'px';
    if(ph){ph.style.left='22px';ph.style.top=(cy-24)+'px';ph.style.bottom='auto';}}}
let fr=0,fpsNow=0;
const _doc=window.drawOverlaysCached;if(_doc)window.drawOverlaysCached=function(){fr++;return _doc.apply(this,arguments);};
function tick(){fpsNow=fr;fr=0;if(!$('master').classList.contains('show'))return;
  const ftxt=fpsNow?fpsNow+' fps':'';$('nvFps').textContent=ftxt;const p=$('nvPills');if(p){p.querySelector('.fps').textContent=ftxt;
    const a=$('aspectSel'),q=$('qualSel');p.querySelector('.fmt').textContent=a&&a.value==='l'?'16:9':'9:16';p.querySelector('.q').textContent=q&&Number(q.value)>=1080?'1080p':'720p';
    p.querySelector('.look').textContent=($('lblLook')&&$('lblLook').textContent)||T('Style','Gaya');}
  paintLoc();place();}
async function lastVid(){const lv=$('nvLast');if(!lv)return;try{const vs=await window.pmcSaved.videos();if(!vs.length){lv.classList.remove('has');return;}const u=await window.pmcSaved.thumb(vs[0]);if(u){lv.style.backgroundImage=`url("${u}")`;lv.classList.add('has');}}catch(e){}}
let torchOn=false;
async function torch(){try{const tr=localStream&&localStream.getVideoTracks()[0];if(!tr){toast(T('No flash','Tiada lampu'));return;}torchOn=!torchOn;await tr.applyConstraints({advanced:[{torch:torchOn}]});$('nvTorch').classList.toggle('loc-on',torchOn);toast(torchOn?T('Flash on','Flash hidup'):T('Flash off','Flash mati'));}catch(e){torchOn=false;toast(T('No flash on this phone','Tiada lampu pada phone ini'));}}

/* 📍 location: Camera and Video each have their own switch; only area & town */
const locKey=()=>window._nav==='cam'?'pmc_loc_cam':'pmc_loc_vid';
const locOn=()=>{try{return localStorage.getItem(locKey())==='1';}catch(e){return false;}};
let locArea='',locAt=0;
function paintLoc(){const on=locOn();const a=$('nvLoc');if(a)a.classList.toggle('loc-on',on);const b=document.querySelector('#nvPills .loc');if(b)b.classList.toggle('loc-on',on);
  const want=on?locArea:'';if((window._gpsTxt||'')!==want){window._gpsTxt=want;}}
function toggleLoc(){const on=!locOn();try{localStorage.setItem(locKey(),on?'1':'0');}catch(e){}
  if(on){toast('📍 '+T('Location on','Lokasi hidup'));getArea();}else toast('📍 '+T('Location off','Lokasi mati'));paintLoc();}
function getArea(){if(!navigator.geolocation)return;if(locArea&&Date.now()-locAt<30*60000){paintLoc();return;}
  navigator.geolocation.getCurrentPosition(async p=>{try{const r=await fetch(`https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=${p.coords.latitude}&longitude=${p.coords.longitude}&localityLanguage=${ms()?'ms':'en'}`);const j=await r.json();
      const a=[j.locality,j.city||j.principalSubdivision].filter(Boolean).filter((x,i,arr)=>arr.indexOf(x)===i).join(', ');if(a){locArea=a;locAt=Date.now();paintLoc();}}catch(e){}},
    ()=>{toast(T('Location not allowed','Lokasi tidak dibenarkan'));try{localStorage.setItem(locKey(),'0');}catch(e){}paintLoc();},{maximumAge:600000,timeout:15000});}
window.addEventListener('pmc-nav',()=>{if(locOn())getArea();paintLoc();});


/* ---------- step 3: Gallery like the app ---------- */
const css3=`
#filesSheet #vpTabs{margin-top:8px}#filesSheet #vpTabs .btn{min-height:52px;font-size:15px;border-radius:16px}
#filesSheet .imp-row{display:grid!important;grid-template-columns:repeat(4,1fr);gap:6px}#filesSheet .imp-row>*{min-height:40px;font-size:13px;color:#e6c27a;display:flex;align-items:center;justify-content:center}
#filesSheet .imp-row .btn-gold{color:var(--on-gold)}
#filesSheet h3{font:800 24px var(--f)}
#filesSheet .imp-row.nv-hide{display:none!important}
body.gal-page #filesSheet{background:radial-gradient(90% 55% at 88% 0%,#2a2116 0%,#121110 45%,#0b0b0c 100%);z-index:44;justify-content:flex-start}
body.gal-page #filesSheet .sheet{height:100%;max-height:none;min-height:0;border:0;border-radius:0;background:none;padding-top:max(18px,calc(env(safe-area-inset-top) + 12px));padding-bottom:100px;overflow-y:auto}
body.gal-page #filesSheet .sheet>.row-between .icon-btn{display:none}
#filesSheet .sheet{min-height:82vh}
#vpTabs .btn-gold{background:#e6c27a!important;color:#17130b!important}
`;
const st3=document.createElement('style');st3.textContent=css3;document.head.appendChild(st3);
function gallery(){const sh=$('filesSheet');if(!sh||sh._nv)return;sh._nv=1;const box=sh.querySelector('.sheet');
  const h=box.querySelector('h3');if(h){h.removeAttribute('data-i18n');h.textContent=T('Gallery','Galeri');}
  const tabsEl=$('vpTabs'),row=box.querySelector('.row-between');if(tabsEl&&row)row.after(tabsEl);
  const imp=box.querySelector('.imp-row');
  if(imp&&!imp.querySelector('.nv-tpl')){const b=document.createElement('button');b.type='button';b.className='btn btn-sm btn-soft nv-tpl';b.textContent='Template';b.onclick=()=>{if(!isPro()){openPro();return;}closeSheet('filesSheet');openTemplates();};imp.appendChild(b);
    const il=imp.querySelector('label span');if(il){il.removeAttribute('data-i18n');il.textContent='Import';}}
  const hint=box.querySelector('.hint');if(hint){hint.removeAttribute('data-i18n');hint.textContent=T('Tick 2 or more, then Join.','Tanda 2 atau lebih, kemudian Gabung.');}
  const _vp=window.vpTab;window.vpTab=function(k){_vp(k);if(imp)imp.classList.toggle('nv-hide',!!k);if(hint)hint.style.display=k?'none':'';};
  const jb=imp&&imp.querySelector('[data-i18n=joinBtn]');if(jb){jb.removeAttribute('data-i18n');jb.textContent=T('Join','Gabung');}
  const db=imp&&imp.querySelector('[data-i18n=draftsBtn]');if(db){db.removeAttribute('data-i18n');db.textContent=T('Drafts','Draf');}}
const _ov=window.openVideos;window.openVideos=function(){gallery();_ov.apply(this,arguments);};
/* Basic plan: Continue is Pro, like the app; from the Camera tab it moves to the video recorder first */
const _rr=window.resumeRec;if(_rr)window.resumeRec=async function(it){if(!isPro()){openPro();return;}if(window._nav!=='vid'){try{closeSheet('filesSheet');}catch(e){}await goVid();await new Promise(r=>setTimeout(r,1500));}return _rr(it);};


/* ---------- step 4: record with a template (pick → watch → change words → record part by part → the editor makes the video) ---------- */
const css4=`
#tplPick{overflow-y:auto}#tplPick .tp-in{padding:20px 16px 40px;padding-top:max(20px,calc(env(safe-area-inset-top) + 12px))}
#tplPick .bk{border:0;background:none;color:#8a8a8a;font:700 14px var(--f);padding:0}
#tplPick .sub,#tplView .in,#tplView .pr span,#tplGuide small,#tplWords p,.tp-gh span{text-transform:none!important}
#tplPick h1{font:800 28px var(--f);color:#f2eee6;margin:6px 0 2px}#tplPick .sub{color:#9a9a9a;font-size:13px}
.tp-chips{display:flex;flex-wrap:wrap;gap:6px;margin:12px 0}.tp-chips button{min-height:32px;border-radius:16px;border:1px solid #2a2722;background:#151515;color:#f2eee6;font:700 12px var(--f);padding:0 12px;text-transform:none}
.tp-chips button.on{background:#e6c27a;color:#111;border-color:#e6c27a}
.tp-gh{display:flex;align-items:center;gap:8px;margin:18px 0 8px;color:#f2eee6;font:700 14px var(--f)}.tp-gh i{width:8px;height:8px;border-radius:4px}.tp-gh small{color:#8a8a8a;font-weight:400}
.tp-grid{display:grid;grid-template-columns:1fr 1fr;gap:8px}
.tp-card{position:relative;display:flex;align-items:center;gap:6px;min-height:60px;border-radius:14px;border:1px solid #242424;background:#151515;padding:10px 10px 10px 13px;text-align:left;color:#f2eee6;font:inherit;overflow:hidden;cursor:pointer}
.tp-card::before{content:"";position:absolute;left:0;top:0;bottom:0;width:3px;background:var(--c)}
.tp-card b{display:block;font:700 13px var(--f);text-transform:none}.tp-card small{color:#9a9a9a;font-size:11px}
.tp-card .pl{margin-left:auto;flex:0 0 30px;height:30px;border-radius:15px;background:rgba(230,194,122,.15);color:#e6c27a;display:grid;place-items:center;font-size:12px}
#tplView{position:fixed;inset:0;z-index:80;background:#0b0b0c;display:none}#tplView.show{display:block}
#tplView canvas{position:absolute;left:0;top:0;width:100%;height:52%;object-fit:contain}
#tplView .x{position:absolute;left:16px;top:max(16px,env(safe-area-inset-top));width:44px;height:44px;border-radius:22px;border:0;background:rgba(12,12,12,.55);color:#fff;font-size:18px}
#tplView .tm{position:absolute;right:16px;top:max(20px,env(safe-area-inset-top));background:rgba(12,12,12,.55);color:#fff;border-radius:16px;padding:8px 14px;font:700 13px var(--f)}
#tplView .pan{position:absolute;left:0;right:0;bottom:0;height:48%;background:#121110;border-radius:28px 28px 0 0;padding:20px 20px max(16px,env(safe-area-inset-bottom));display:flex;flex-direction:column}
#tplView .pan h2{margin:0;font:800 22px var(--f);color:#f2eee6;text-transform:none}#tplView .pan .in{color:#9a9a9a;font-size:13px;margin-top:4px}
#tplView .parts{flex:1;overflow-y:auto;margin-top:8px}#tplView .pr{display:flex;align-items:center;gap:10px;padding:8px 0;border-bottom:1px solid #222;color:#f2eee6;font:700 14px var(--f)}
#tplView .pr i{flex:0 0 26px;height:26px;border-radius:13px;background:#222;color:#e6c27a;display:grid;place-items:center;font:700 12px var(--f);font-style:normal}#tplView .pr span{flex:1;overflow:hidden;white-space:nowrap;text-overflow:ellipsis}#tplView .pr small{color:#8a8a8a}
#tplView .bt{display:flex;gap:8px;margin-top:12px}#tplView .bt button{height:54px;border-radius:18px;font:800 15px var(--f);text-transform:none}
#tplView .ed{flex:1;border:1px solid #e6c27a;background:none;color:#e6c27a}#tplView .go{flex:1.4;border:0;background:#e6c27a;color:#111}
#tplWords{position:fixed;inset:0;z-index:85;background:rgba(5,8,13,.72);display:none;align-items:flex-end}#tplWords.show{display:flex}
#tplWords .bx{background:#161514;width:100%;border-radius:22px 22px 0 0;padding:18px 16px max(20px,env(safe-area-inset-bottom));max-height:85vh;overflow-y:auto}
#tplWords h3{margin:0 0 6px;color:#f2eee6;font:800 20px var(--f)}#tplWords p{color:#9a9a9a;font-size:13px;margin:0 0 10px}
#tplWords input{width:100%;margin:5px 0;min-height:44px;border-radius:12px;border:1px solid #34302b;background:#0f0e0c;color:#f2eee6;padding:0 12px;font:15px var(--f)}
#tplWords .bt{display:flex;gap:8px;margin-top:12px}#tplWords .bt button{flex:1;height:50px;border-radius:16px;font:800 14px var(--f);text-transform:none}
#tplGuide{position:absolute;left:16px;right:16px;top:calc(max(10px,env(safe-area-inset-top)) + 104px);z-index:6;background:rgba(20,18,16,.8);border:1px solid rgba(230,194,122,.35);border-radius:16px;padding:10px 14px 12px;display:none;color:#fff}
body.nav-vid #tplGuide.on{display:block}
#tplGuide .h{display:flex;align-items:center;gap:8px;color:#e6c27a;font:800 12px var(--f);letter-spacing:.08em}#tplGuide .h span{flex:1}#tplGuide .h button{border:0;background:none;color:#fff;font:700 13px var(--f);text-transform:none}
#tplGuide b{display:block;font:800 17px var(--f);margin-top:4px;text-transform:none}#tplGuide small{color:#b8ac9a}
#tplGuide .seg{display:flex;gap:4px;margin-top:8px}#tplGuide .seg i{flex:1;height:4px;border-radius:2px;background:rgba(255,255,255,.2)}#tplGuide .seg i.d{background:#e6c27a}#tplGuide .seg i.c{background:#8a7448}
`;
const st4=document.createElement('style');st4.textContent=css4;document.head.appendChild(st4);
const CAT_COL={food:'#E5383B',sale:'#E6C27A',life:'#6FD4A8',greet:'#C58CF0',music:'#5FA8FF',super:'#FF9F43',mine:'#9FB3D9',admin:'#D8D2C8'};
const catName=k=>k==='mine'?T('My templates','Template saya'):k==='admin'?T('From admin','Dari admin'):k==='all'?T('All','Semua'):k==='life'?T('Daily','Harian'):(window.ED2T?ED2T.catName(k):k);
let tpCat='all',tpBuilt=[],tpMine=[],tpAdmin=[];
const pk=document.createElement('div');pk.id='tplPick';pk.className='screen pg-bg';pk.innerHTML='<div class="tp-in"><button class="bk" type="button">‹  Studio</button><h1></h1><div class="sub"></div><div class="tp-chips"></div><div class="tp-list"></div></div>';document.body.appendChild(pk);
pk.querySelector('.bk').onclick=()=>goTab('studio');
async function openPick(){if(!signed()){needLogin();return;}if(!isPro()){openPro();return;}
  const o=tplState();if(o&&o.files.length&&o.files.length<parts(o)&&confirm(T('Unfinished template: ','Template belum siap: ')+o.name+' · '+o.files.length+' / '+parts(o)+'\n'+T('Continue it?','Sambung?'))){goGuided();return;}
  show('tplPick');pk.querySelector('h1').textContent=T('Pick a template','Pilih template');pk.querySelector('.sub').textContent=T('Tap ▶ to watch first. Pick one, then record each part.','Tekan ▶ untuk tengok dulu. Pilih, kemudian rakam setiap bahagian.');
  try{tpBuilt=window.ED2T?ED2T.builtin():[];}catch(e){tpBuilt=[];}paintPick();
  if(window.PMC&&PMC.user){try{const [a,c]=await Promise.all([PMC.tplServer().catch(()=>[]),PMC.tplMine().catch(()=>[])]);
    tpAdmin=a.map(d=>{try{return {id:'s_'+d.id,name:d.name,j:JSON.parse(d.json)};}catch(e){return null;}}).filter(Boolean);
    tpMine=c.map(d=>{try{const j=JSON.parse(d.json);return {id:'m_'+d.id,name:j.name||d.file,j};}catch(e){return null;}}).filter(Boolean);paintPick();}catch(e){}}}
function paintPick(){const ch=pk.querySelector('.tp-chips');ch.innerHTML='';['all','food','sale','life','greet','music','super','mine','admin'].forEach(k=>{const b=document.createElement('button');b.type='button';b.textContent=catName(k);b.className=k===tpCat?'on':'';b.onclick=()=>{tpCat=k;paintPick();};ch.appendChild(b);});
  const L=pk.querySelector('.tp-list');L.innerHTML='';const groups=[];
  ['food','sale','life','greet','music','super'].forEach(k=>{if(tpCat==='all'||tpCat===k){const a=tpBuilt.filter(it=>(it.j.cat||'life')===k);if(a.length)groups.push([k,a]);}});
  if((tpCat==='all'||tpCat==='mine')&&tpMine.length)groups.push(['mine',tpMine]);if((tpCat==='all'||tpCat==='admin')&&tpAdmin.length)groups.push(['admin',tpAdmin]);
  if(!groups.length){const h=document.createElement('p');h.className='sub';h.textContent=T('No templates here yet.','Belum ada template di sini.');L.appendChild(h);}
  groups.forEach(([k,a])=>{const h=document.createElement('div');h.className='tp-gh';h.innerHTML='<i></i><span></span><small></small>';h.querySelector('i').style.background=CAT_COL[k];h.querySelector('span').textContent=catName(k);h.querySelector('small').textContent=a.length;L.appendChild(h);
    const g=document.createElement('div');g.className='tp-grid';a.forEach(it=>{const c=document.createElement('button');c.type='button';c.className='tp-card';c.style.setProperty('--c',CAT_COL[k]);c.innerHTML='<div><b></b><small></small></div><span class="pl">▶</span>';
      c.querySelector('b').textContent=it.name;c.querySelector('small').textContent=((it.j.slots||[]).length)+' '+T('parts','bahagian');c.onclick=()=>view(it,k);g.appendChild(c);});L.appendChild(g);});}
/* C12: watch it */
const tv=document.createElement('div');tv.id='tplView';tv.innerHTML='<canvas></canvas><button class="x" type="button">✕</button><div class="tm"></div><div class="pan"><h2></h2><div class="in"></div><div class="parts"></div><div class="bt"><button class="ed" type="button"></button><button class="go" type="button"></button></div></div>';document.body.appendChild(tv);
let tvAlive=false,tvSrc=null,tvT0=0;
function partText(j,k){const a=j.slots||[];let s0=0;for(let i=0;i<k;i++)s0+=(a[i]&&a[i].dur)||2;const s1=s0+((a[k]&&a[k].dur)||2);
  for(const l of (j.layers||[])){if((l.kind||'text')!=='text')continue;const s=(l.s||0)/1e6,e=(l.e||0)/1e6;if(s>=s0-0.35&&s<s1&&e-s<(s1-s0)*2.5)return l.text||'';}return '';}
function view(it,k){const j=JSON.parse(JSON.stringify(it.j)),a=j.slots||[],n=Math.max(1,a.length);tv.classList.add('show');
  tv.querySelector('h2').textContent=it.name;const tot=a.reduce((x,o)=>x+(o.dur||2),0);
  tv.querySelector('.in').textContent=catName(k)+' · '+n+' '+T('parts','bahagian')+' · ~'+Math.round(tot)+T(' s',' saat')+(j.music?' · '+T('music','muzik'):'');
  const paintParts=()=>{const P=tv.querySelector('.parts');P.innerHTML='';a.forEach((o,i)=>{const r=document.createElement('div');r.className='pr';r.innerHTML='<i></i><span></span><small></small>';r.querySelector('i').textContent=i+1;r.querySelector('span').textContent=partText(j,i)||T('Part ','Bahagian ')+(i+1);r.querySelector('small').textContent=((o.dur||2).toFixed(1))+' s';P.appendChild(r);});};paintParts();
  tv.querySelector('.ed').textContent='✏️ '+T('Change words','Ubah teks');tv.querySelector('.go').textContent=T('Use this template','Guna template ini');
  const go=()=>{close();startGuide(it,j);};tv.querySelector('.go').onclick=go;tv.querySelector('.ed').onclick=()=>words(j,()=>{paintParts();play();},go);
  const c=tv.querySelector('canvas');const W=360,H=Math.round(360*(j.H||1920)/(j.W||1080));c.width=W;c.height=H;const g=c.getContext('2d');
  const pics=[...Array(n)].map((_,i)=>{try{return DemoArt.draw(j.cat||'life',i,W,H);}catch(e){const x=document.createElement('canvas');x.width=W;x.height=H;return x;}});
  const durs=[...Array(n)].map((_,i)=>(a[i]&&a[i].dur)||2),total=durs.reduce((x,y)=>x+y,0);
  function play(){tvT0=performance.now();stopSong();if(j.music){try{const A=ED.ac();tvSrc=A.createBufferSource();tvSrc.buffer=ED.songBuf(j.music);tvSrc.loop=true;const gg=A.createGain();gg.gain.value=0.7;tvSrc.connect(gg);gg.connect(A.destination);tvSrc.start();}catch(e){}}}
  function close(){tvAlive=false;stopSong();tv.classList.remove('show');}
  tv.querySelector('.x').onclick=close;tvAlive=true;play();let lastS=-1;
  const loop=()=>{if(!tvAlive)return;const tt=((performance.now()-tvT0)/1000)%total;let i=0,acc=0;while(i<n-1&&tt>=acc+durs[i]){acc+=durs[i];i++;}const sl=a[i]||{};
    try{const stt=ED.fxState(sl.fx||'none',i?sl.trans||'none':'none',a[i+1]?a[i+1].trans||'none':'none',tt-acc,durs[i],sl.fi||0,sl.fo||0);
      g.save();g.fillStyle='#000';g.fillRect(0,0,W,H);g.translate(W/2+stt.tx*W,H/2+stt.ty*H);g.rotate(stt.rot*Math.PI/180);g.scale(stt.s,stt.s);const f=ED.lookF(sl.look||'std');if(f)g.filter=f;g.drawImage(pics[i],-W/2,-H/2,W,H);g.restore();
      if(stt.dark>0){g.fillStyle=`rgba(0,0,0,${Math.min(1,stt.dark)})`;g.fillRect(0,0,W,H);}if(stt.white>0){g.fillStyle=`rgba(255,255,255,${Math.min(1,stt.white)})`;g.fillRect(0,0,W,H);}
      (j.layers||[]).forEach(l=>{const L2=Object.assign({kind:'text',style:'boxword',col:'white',anim:'pop',x:0.5,y:0.78,font:'bricolage',scale:1},l,{s:(l.s||0)/1e6,e:(l.e||0)/1e6});if(tt>=L2.s&&tt<L2.e)ED.drawLayer(g,L2,tt,W,H);});}catch(e){}
    const sec=Math.floor(tt);if(sec!==lastS){lastS=sec;tv.querySelector('.tm').textContent=T('Sample','Contoh')+' · 0:'+String(sec).padStart(2,'0')+' / 0:'+String(Math.round(total)).padStart(2,'0');}
    requestAnimationFrame(loop);};loop();}
function stopSong(){try{tvSrc&&tvSrc.stop();}catch(e){}tvSrc=null;}
/* C13: only the words change */
const tw=document.createElement('div');tw.id='tplWords';tw.innerHTML='<div class="bx"><h3></h3><p></p><div class="fs"></div><div class="bt"><button class="btn btn-soft a" type="button"></button><button class="btn btn-gold b" type="button"></button></div></div>';document.body.appendChild(tw);
tw.onclick=e=>{if(e.target===tw)tw.classList.remove('show');};
function words(j,again,go){tw.querySelector('h3').textContent=T('Change words','Ubah teks');tw.querySelector('p').textContent=T('Order, effects, timing & music stay the same. Only the words change.','Susunan, kesan, masa & muzik kekal sama. Cuma teks berubah.');
  const fs=tw.querySelector('.fs');fs.innerHTML='';const ins=[];(j.layers||[]).forEach(l=>{if((l.kind||'text')!=='text')return;const i=document.createElement('input');i.value=l.text||'';fs.appendChild(i);ins.push([l,i]);});
  if(!ins.length){const p=document.createElement('p');p.textContent=T('This template has no words.','Template ini tiada teks.');fs.appendChild(p);}
  const keep=()=>ins.forEach(([l,i])=>l.text=i.value);tw.querySelector('.a').textContent=T('Watch again ▶','Tengok semula ▶');tw.querySelector('.b').textContent=T('Save & record','Simpan & rakam');
  tw.querySelector('.a').onclick=()=>{keep();tw.classList.remove('show');again();};tw.querySelector('.b').onclick=()=>{keep();tw.classList.remove('show');go();};tw.classList.add('show');}
/* guided recording */
const TK='pmc_tplrec';
function tplState(){try{const o=JSON.parse(localStorage.getItem(TK)||'null');if(o&&!Array.isArray(o.files))o.files=[];return o;}catch(e){return null;}}
function saveState(o){try{if(o)localStorage.setItem(TK,JSON.stringify(o));else localStorage.removeItem(TK);}catch(e){}}
const parts=o=>((o&&o.j&&o.j.slots)||[]).length;
let guiding=false,recStart=0;
function startGuide(it,j){saveState({id:it.id,name:it.name,j,files:[]});goGuided();}
async function goGuided(){guiding=true;await goVid();paintGuide();}
function guideEl(){let g=$('tplGuide');if(!g){g=document.createElement('div');g.id='tplGuide';($('stageFull')||document.body).appendChild(g);}return g;}
function paintGuide(){const g=guideEl(),o=tplState();if(!guiding||!o||o.files.length>=parts(o)){g.classList.remove('on');return;}
  const n=parts(o),k=o.files.length,sec=Math.max(2,Math.round(((o.j.slots[k]||{}).dur||2)*2));
  g.innerHTML='<div class="h"><span></span>'+(k?'<button type="button" class="u"></button>':'')+'<button type="button" class="c">✕</button></div><b></b><small></small><div class="seg"></div>';
  g.querySelector('.h span').textContent=(o.name||'').toUpperCase()+'  ·  '+(k+1)+' / '+n;g.querySelector('b').textContent=partText(o.j,k)||T('Part ','Bahagian ')+(k+1);
  g.querySelector('small').textContent=T('Record about ','Rakam lebih kurang ')+sec+T(' s',' saat');
  const sg=g.querySelector('.seg');for(let i=0;i<n;i++){const x=document.createElement('i');if(i<k)x.className='d';else if(i===k)x.className='c';sg.appendChild(x);}
  const u=g.querySelector('.u');if(u){u.textContent='↶ '+T('Redo','Ulang');u.onclick=()=>{if(recording())return;const s2=tplState();s2.files.pop();saveState(s2);paintGuide();};}
  g.querySelector('.c').onclick=()=>{if(recording())return;guiding=false;paintGuide();toast(T('Kept as a draft — Template to continue','Disimpan sebagai draf — tekan Template untuk sambung'),4000);};
  g.classList.add('on');}
/* a part is done when a recording stops; the newest saved video is that part */
function watchRec(){const mf=$('mFoot');if(!mf||mf._tw)return;mf._tw=1;let was=false;
  new MutationObserver(()=>{const on=mf.classList.contains('rec');if(on&&!was)recStart=Date.now();if(!on&&was&&guiding)setTimeout(partDone,2500);was=on;}).observe(mf,{attributes:true,attributeFilter:['class']});}
async function partDone(){const o=tplState();if(!o)return;let vs=[];try{vs=await window.pmcSaved.videos();}catch(e){}const v=vs[0];if(!v||o.files.includes(v.name)){setTimeout(partDone,2000);return;}
  o.files.push(v.name);saveState(o);const n=parts(o),k=o.files.length;
  if(k<n){paintGuide();toast(T(`Part ${k} done — next: part ${k+1}`,`Bahagian ${k} siap — seterusnya bahagian ${k+1}`));return;}
  guiding=false;paintGuide();toast(T('All parts done — making the video…','Semua bahagian siap — membuat video…'));
  try{const all=await window.pmcSaved.videos();const files=[];for(const nm of o.files){const it=all.find(x=>x.name===nm);if(!it)continue;const b=await window.pmcSaved.blob(it);files.push(new File([b],nm,{type:b.type||'video/mp4'}));}
    saveState(null);ED2.open({fill:{it:{id:o.id,name:o.name,j:o.j,kind:'built'},files}});}catch(e){toast(T('Could not make the video','Tidak dapat membuat video'));}}
window.addEventListener('pmc-nav',()=>{watchRec();if(window._nav!=='vid')guiding=false;paintGuide();});
window.openTemplates=openPick;


/* ---------- step 5: extra camera screens like the app ---------- */
const css5=`
#slave .topbar .t{visibility:hidden}
#slave .s-body{padding-top:4px}
#slave .nv-head small{display:block;color:#e6c27a;font:800 12px var(--f);letter-spacing:.15em}#slave .nv-head h2{margin:4px 0 0;font:800 28px var(--f);color:#f2eee6;text-transform:none}
#slave #tab-data{background:none!important;border:0!important;padding:0!important}
#slave #tab-data>b{display:none}
#slave #joinCode::placeholder{letter-spacing:normal;font-size:18px}
#slave #joinCode{font:800 28px var(--f);letter-spacing:.45em;text-align:center;min-height:60px;border-radius:14px;border-color:#e6c27a}
#slave #tab-data>div:first-of-type{flex-direction:column}
#slave #tab-data>div:first-of-type .btn-gold{min-height:54px;font-size:16px}
#slave #qrBtn{border:1px solid #e6c27a;background:none;color:#e6c27a;min-height:54px}
#slavecam::after{content:"";position:absolute;inset:0;border:5px solid #e5383b;pointer-events:none;opacity:0;transition:opacity .2s;z-index:7}
body:has(#onAir.show) #slavecam::after{opacity:1}
#slavecam .onair.show{background:#e5383b;color:#fff;border-radius:20px;padding:8px 14px;font-weight:800}
.nv-cb{display:flex;gap:8px;justify-content:center;margin-bottom:6px}
.nv-cb button{min-width:52px;height:46px;border-radius:23px;border:1px solid rgba(255,255,255,.16);background:rgba(12,12,12,.45);color:#fff;font:700 14px var(--f);padding:0 14px;text-transform:none}
.nv-cb button.loc-on{border-color:#6fd4a8;background:rgba(111,212,168,.25);color:#6fd4a8}
#nvCamLoc{position:absolute;left:16px;top:calc(max(10px,env(safe-area-inset-top)) + 96px);z-index:6;background:rgba(12,12,12,.55);color:#fff;border-radius:14px;padding:5px 10px;font:600 12px var(--f);display:none}
`;
const st5=document.createElement('style');st5.textContent=css5;document.head.appendChild(st5);
function camScreens(){const sl=$('slave');if(sl&&!sl._nv){sl._nv=1;sl.classList.add('pg-bg');const body=sl.querySelector('.s-body');
    const h=document.createElement('div');h.className='nv-head';h.innerHTML='<small></small><h2></h2>';h.querySelector('small').textContent=T('EXTRA CAMERA','KAMERA TAMBAHAN');h.querySelector('h2').textContent=T('Connect to the Director','Sambung ke Pengarah');body.prepend(h);}
  const sc=$('slavecam');if(sc&&!sc._nv){sc._nv=1;const bot=sc.querySelector('.cam-bot');
    const r=document.createElement('div');r.className='nv-cb';r.innerHTML='<button type="button" class="lk">🎨</button><button type="button" class="lc"></button>';bot.prepend(r);
    r.querySelector('.lk').setAttribute('aria-label',T('Visual style','Gaya visual'));r.querySelector('.lk').onclick=pickLookCam;r.querySelector('.lc').onclick=camLocToggle;
    const lt=document.createElement('div');lt.id='nvCamLoc';sc.appendChild(lt);paintCamLoc();}}
function pickLookCam(){let ls=[];try{ls=LOOKS;}catch(e){}if(!ls.length)return;
  const free=(()=>{try{return FREE_LOOKS;}catch(e){return ['std'];}})();
  const w=document.createElement('div');w.className='sheet-wrap show';w.style.display='flex';w.innerHTML='<div class="sheet"><h3></h3><div class="pills" style="display:flex;flex-wrap:wrap;gap:6px"></div></div>';
  w.querySelector('h3').textContent=T('Visual style','Gaya visual');w.onclick=e=>{if(e.target===w)w.remove();};
  ls.forEach(l=>{const b=document.createElement('button');b.className='btn btn-sm';const lk=!isPro()&&!free.includes(l.id);b.textContent=(lk?'🔒 ':'')+t('l_'+l.id);
    b.onclick=()=>{if(lk){w.remove();openPro();return;}try{if(sConn&&sConn.open){sConn.send({t:'look',id:l.id});toast('🎨 '+t('l_'+l.id));}else toast(T('Not connected yet','Belum bersambung'));}catch(e){}w.remove();};w.querySelector('.pills').appendChild(b);});
  document.body.appendChild(w);}
const camLocOn=()=>{try{return localStorage.getItem('pmc_loc_camphone')==='1';}catch(e){return false;}};
let camArea='';
function paintCamLoc(){const b=document.querySelector('.nv-cb .lc');if(b){b.textContent='📍 '+T('Location: ','Lokasi: ')+(camLocOn()?T('On','Hidup'):T('Off','Mati'));b.classList.toggle('loc-on',camLocOn());}
  const lt=$('nvCamLoc');if(lt){lt.style.display=camLocOn()&&camArea?'block':'none';lt.textContent='📍 '+camArea+' · '+T('shared with the Director','dikongsi dengan Pengarah');}}
function camLocToggle(){const on=!camLocOn();try{localStorage.setItem('pmc_loc_camphone',on?'1':'0');}catch(e){}if(on)camLocSend();else{camArea='';try{sConn&&sConn.open&&sConn.send({t:'loc',v:''});}catch(e){}}paintCamLoc();}
function camLocSend(){if(!camLocOn()||!navigator.geolocation)return;navigator.geolocation.getCurrentPosition(async p=>{try{const r=await fetch(`https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=${p.coords.latitude}&longitude=${p.coords.longitude}&localityLanguage=${ms()?'ms':'en'}`);const j=await r.json();
    camArea=[j.locality,j.city||j.principalSubdivision].filter(Boolean).filter((x,i,a)=>a.indexOf(x)===i).join(', ');try{sConn&&sConn.open&&sConn.send({t:'loc',v:camArea});}catch(e){}paintCamLoc();}catch(e){}},
  ()=>{toast(T('Location not allowed','Lokasi tidak dibenarkan'));try{localStorage.setItem('pmc_loc_camphone','0');}catch(e){}paintCamLoc();},{maximumAge:600000,timeout:15000});}
setTimeout(camScreens,0);
/* send the place again once connected */
setInterval(()=>{try{if($('slavecam')&&$('slavecam').classList.contains('show')&&camLocOn()&&sConn&&sConn.open&&!sConn._nvLoc){sConn._nvLoc=1;camLocSend();}}catch(e){}},2000);


/* ---------- step 6: Plans like the app (✓ / 🔒 for Basic, the Pro list) ---------- */
const css6=`.nv-grp{color:#a89e8e;font:800 11px var(--f);letter-spacing:.12em;margin-top:8px;list-style:none}.nv-li{list-style:none;display:flex;gap:8px;font-size:14px}.nv-li i{font-style:normal;width:18px;color:#6fd4a8}.nv-li.no{color:#8a8a8a}.nv-li.no i{color:#8a8a8a}
#planCards .plan-row ul{padding-left:0}`;
const st6=document.createElement('style');st6.textContent=css6;document.head.appendChild(st6);
const _op=window.openPro;window.openPro=function(){_op.apply(this,arguments);try{
  const rows=document.querySelectorAll('#planCards .plan-row');if(rows.length<2)return;
  const li=(t2,ok)=>{const e=document.createElement('li');e.className='nv-li'+(ok?'':' no');e.innerHTML='<i></i><span></span>';e.firstChild.textContent=ok?'✓':'🔒';e.lastChild.textContent=t2;return e;};
  const g=t2=>{const e=document.createElement('li');e.className='nv-grp';e.textContent=t2;return e;};
  const u0=rows[0].querySelector('ul');if(u0){u0.innerHTML='';
    [[T('CAMERA','KAMERA'),[[T('Snap Fast, zoom, flash, front/back','Snap Laju, zoom, flash, depan/belakang'),1],[T('3 basic looks','3 Gaya visual asas'),1],[T('HDR, Night, Portrait','HDR, Malam, Potret'),0]]],
     ['VIDEO',[[T('1 phone, 720p','1 phone 720p'),1],['Pause',1],[T('Continue & Join','Sambung & Gabung'),0],[T('Switch effect: Fade','Kesan tukar Fade'),1],[T('ProMultiCam watermark (moves, hard to remove)','Watermark ProMultiCam (bergerak, susah dibuang)'),0]]],
     [T('GALLERY','GALERI'),[[T('Gallery, Save, Share','Galeri, Simpan, Kongsi'),1],[T('Video editor','Editor video'),0]]]].forEach(([h,a])=>{u0.appendChild(g(h));a.forEach(([x,ok])=>u0.appendChild(li(x,ok)));});}
  const u1=rows[1].querySelector('ul');if(u1){u1.innerHTML='';[T('Multi-camera: 2–6 phones','Multi-kamera 2–6 phone'),T('Logo & brand styles','Logo & Gaya Jenama'),T('1080p, HDR, Night, Portrait','1080p, HDR, Malam, Potret'),T('All looks and effects','Semua gaya visual & kesan'),
    T('Title & closing cards, Story mode','Kad Tajuk & Penutup, Mod Cerita'),T('Continue, Join & video Editor','Sambung, Gabung & Editor video'),T('Templates & music','Template & muzik'),T('No watermark','Tiada watermark')].forEach(x=>u1.appendChild(li(x,1)));}
}catch(e){}};


/* ---------- Account page: the same as the app ---------- */
const css7=`#home>.hero,#home>.home-body{display:none!important}
#home.show{height:100%;overflow-y:auto}
.nv-accpage{padding:16px 16px 120px;padding-top:max(22px,calc(env(safe-area-inset-top) + 14px));display:flex;flex-direction:column;gap:12px;position:relative;z-index:1}
.nv-accpage h1{font:800 30px var(--f);color:#f2eee6;margin:0;text-transform:none}
.nv-card{display:flex;align-items:center;gap:12px;background:#15130f;border:1px solid #2a2722;border-radius:18px;padding:12px 12px 12px 14px}
.nv-card .av{flex:0 0 44px;height:44px;border-radius:22px;background:#2a2722;display:grid;place-items:center;color:#e6c27a}.nv-card .av svg{width:24px;height:24px}
.nv-card .who{flex:1;min-width:0}.nv-card .who b{display:block;color:#f2eee6;font:800 15px var(--f);white-space:nowrap;overflow:hidden;text-overflow:ellipsis;text-transform:none}.nv-card .who span{color:#e6c27a;font:700 12px var(--f);text-transform:none}
.nv-card .lg{height:42px;border-radius:14px;border:1px solid #34302b;background:#1e1c19;color:#f2eee6;font:700 13px var(--f);padding:0 14px;text-transform:none}
.nv-sa{height:46px;border-radius:14px;border:1px solid #34302b;background:#1e1c19;color:#c8a45c;font:800 13px var(--f);display:none;text-transform:none}
.nv-dn{background:#15130f;border:1px solid #2a2722;border-radius:18px;padding:12px 14px 14px;display:flex;flex-direction:column;gap:6px}.nv-dn span{color:#9a9a9a;font:700 12px var(--f)}
.nv-grid{display:grid;grid-template-columns:repeat(3,1fr);gap:8px}
.nv-grid button,.nv-grid a{height:74px;border-radius:16px;border:1px solid #2a2722;background:#15130f;color:#f2eee6;font:700 12px var(--f);display:flex;flex-direction:column;align-items:center;justify-content:center;gap:6px;text-decoration:none;text-transform:none;cursor:pointer}
.nv-grid svg{width:24px;height:24px;color:#a89e8e}.nv-grid .gold{background:#262117;border-color:#c8a45c;color:#c8a45c}.nv-grid .gold svg{color:#c8a45c}
.nv-ins{height:50px;border-radius:16px;border:0;background:#e6c27a;color:#17130b;font:800 15px var(--f);text-transform:none;display:none}`;
const st7=document.createElement('style');st7.textContent=css7;document.head.appendChild(st7);
const I={crown:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"><path d="M3 8l4 4 5-7 5 7 4-4-2 11H5z"/></svg>',
 user:IC.acc,chat:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"><path d="M4 5h16v11H9l-5 4z"/></svg>',
 pulse:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M3 12h4l3-7 4 14 3-7h4"/></svg>',
 apk:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="6" y="2" width="12" height="20" rx="2"/><path d="M12 7v7M9 11l3 3 3-3"/></svg>',
 book:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 5a2 2 0 0 1 2-2h12v18H6a2 2 0 0 1-2-2z"/><path d="M8 7h6"/></svg>',
 link:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="12" r="9"/><path d="M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18"/></svg>',
 info:'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="12" cy="12" r="9"/><path d="M12 11v6M12 7.5v.5"/></svg>'};
function accPage(){const home=$('home');if(!home||home.querySelector('.nv-accpage'))return;
  const pg=document.createElement('div');pg.className='nv-accpage';
  pg.innerHTML=`<div class="wm">${LOGO}<span>Pro<b>MultiCam</b></span></div><h1></h1>
  <div class="nv-card"><div class="av">${I.user}</div><div class="who"><b></b><span></span></div><button class="lg" type="button"></button></div>
  <button class="nv-sa" type="button">👑 Super Admin</button>
  <div class="nv-dn"><span></span></div><div class="nv-grid"></div>`;
  home.appendChild(pg);
  const dn=$('devName');if(dn)pg.querySelector('.nv-dn').appendChild(dn);
  pg.querySelector('.lg').onclick=()=>{try{openAccount();}catch(e){}};pg.querySelector('.nv-sa').onclick=()=>{try{openAdmin();}catch(e){}};
  const ins=document.createElement('button');ins.type='button';ins.className='nv-ins';ins.onclick=installApp;pg.querySelector('.nv-dn').before(ins);
  paintAcc();}
function paintAcc(){const pg=document.querySelector('.nv-accpage');if(!pg)return;
  pg.querySelector('h1').textContent=T('Account','Akaun');pg.querySelector('.nv-dn span').textContent=T('Device name','Nama peranti');
  const u=window.PMC&&PMC.user,p=(window.PMC&&PMC.profile)||{};let pro=false,adm=false,dl=0;try{pro=isPro();adm=isAdmin();dl=PMC.daysLeft();}catch(e){}
  pg.querySelector('.who b').textContent=u?(u.email||''):T('Not logged in','Belum log masuk');
  pg.querySelector('.who span').textContent=!u?T('Log in to use the Director','Log masuk untuk guna Pengarah'):adm?'Admin':pro?'Pro · '+dl+' '+T('day(s) left','hari lagi'):T('Basic (free)','Asas (percuma)');
  pg.querySelector('.lg').textContent=u?T('My account','Akaun saya'):T('Log in','Log Masuk');
  pg.querySelector('.nv-sa').style.display=adm?'block':'none';
  const ins=pg.querySelector('.nv-ins');if(ins){ins.textContent='📲 '+T('Install the app','Pasang app');ins.style.display=standalone()?'none':'block';}
  const g=pg.querySelector('.nv-grid');g.innerHTML='';
  [[I.crown,T('Plans','Pelan'),()=>openPro(),1],[I.user,T('Account','Akaun'),()=>openAccount()],[I.chat,T('Community','Komuniti'),()=>openLounge()],
   [I.pulse,T('Device check','Semak peranti'),()=>runTest()],[I.apk,'App Update',()=>{location.href='apk.html';}],[I.book,T('Support','Sokongan'),()=>openSupport()],
   [I.link,ms()?'Bahasa: BM':'Language: EN',()=>{const s=$('langSel');if(s){s.value=ms()?'en':'ms';s.dispatchEvent(new Event('change'));}setTimeout(()=>{paintAcc();tabs();},50);}],
   [I.info,T('About','Tentang'),()=>openAbout()],[I.book,'Manual',()=>openManual()]].forEach(([ic,l,f,gold])=>{const b=document.createElement('button');b.type='button';if(gold)b.className='gold';b.innerHTML=ic+'<span></span>';b.querySelector('span').textContent=l;b.onclick=()=>{try{f();}catch(e){}};g.appendChild(b);});}
/* 📲 install: the phone's own install box when it offers one, otherwise the steps for this phone */
function standalone(){return matchMedia('(display-mode: standalone)').matches||navigator.standalone===true;}
const APK_URL='https://github.com/alemmaxx/ProMultiCam/releases/download/app-latest/ProMultiCam.apk';
/* 📲 one tap: the phone's own "Install app" box shows here at once (no browser menu). */
function hasPrompt(){try{return typeof deferredPrompt!=='undefined'&&!!deferredPrompt;}catch(e){return false;}}
async function installApp(){
  if(hasPrompt()){doInstall();return;}
  /* the box can come a moment after the page opens: wait a little for it */
  toast(T('Getting the app ready…','Menyediakan app…'),2500);
  for(let k=0;k<12&&!hasPrompt();k++)await new Promise(r=>setTimeout(r,250));
  if(hasPrompt()){doInstall();return;}
  const ios=/iphone|ipad|ipod/i.test(navigator.userAgent),android=/android/i.test(navigator.userAgent);
  if(ios){alert(T('On iPhone: tap Share (the square with an arrow) in Safari, then "Add to Home Screen".','Di iPhone: tekan Kongsi (kotak dengan anak panah) di Safari, kemudian "Add to Home Screen".'));return;}
  /* this browser gives no install box (already installed, or not Chrome): offer the Android app instead */
  if(android&&confirm(T('This browser cannot install it from here (maybe it is already installed). Download the Android app instead?','Browser ini tak boleh pasang terus dari sini (mungkin sudah dipasang). Muat turun app Android?'))){
    const a=document.createElement('a');a.href=APK_URL;a.download='ProMultiCam.apk';document.body.appendChild(a);a.click();a.remove();return;}
  if(!android)alert(T('Open the browser menu ⋮ and choose "Install app".','Buka menu browser ⋮ dan pilih "Install app".'));}
window.addEventListener('beforeinstallprompt',()=>setTimeout(paintAcc,50));window.addEventListener('appinstalled',()=>setTimeout(paintAcc,50));
setTimeout(accPage,0);window.addEventListener('pmc-auth',()=>setTimeout(paintAcc,50));window.addEventListener('pmc-lang',()=>{paintAcc();tabs();});

/* "Be an extra camera" now sits at the top of the recording settings */
function camExtra(){const sh=$('setSheet');if(!sh||sh.querySelector('.cam-extra'))return;const box=sh.querySelector('.sheet');const h=box&&box.querySelector('.row-between');if(!h)return;
  const b=document.createElement('button');b.type='button';b.className='cam-extra';b.innerHTML='<b></b><span></span>';
  b.querySelector('b').textContent='📱 '+T('Be an extra camera','Jadi kamera tambahan');b.querySelector('span').textContent=T('Use this phone as a camera for another Director','Guna phone ini sebagai kamera untuk Director lain');
  b.onclick=()=>{if(recording()){toast(t('stopFirst'));return;}if(!confirm(T('Leave this studio and join another Director as a camera?','Keluar studio ini dan sertai Director lain sebagai kamera?')))return;location.href=location.pathname+'?role=cam';};
  h.after(b);}

/* ---------- opening screen, then straight to the Camera ---------- */
const qs=new URLSearchParams(location.search);
const special=['join','pay','open','role'].some(k=>qs.get(k));
let opened=false;
function splash(){const s=document.createElement('div');s.id='pmcSplash';s.className='pg-bg';
  s.innerHTML=`${LOGO}<div class="n">Pro<b>MultiCam</b></div><div class="s"></div>`;s.querySelector('.s').textContent=T('MULTI-CAM STUDIO','STUDIO MULTI-KAMERA');
  document.body.appendChild(s);setTimeout(()=>{s.style.opacity='0';setTimeout(()=>s.remove(),400);},900);}
function start(){if(opened)return;opened=true;
  if(qs.get('role')==='cam'){history.replaceState(null,'',location.pathname);try{goSlave();}catch(e){}return;}
  if(special)return;
  if(signed()&&$('home').classList.contains('show')){splash();setTimeout(()=>goCam(),700);}}
window.addEventListener('pmc-auth',()=>{if(window.PMC&&PMC.ready)start();});
document.addEventListener('DOMContentLoaded',()=>{camExtra();tabs();});
setTimeout(()=>{camExtra();tabs();if(window.PMC&&PMC.ready)start();},0);
window.addEventListener('pmc-lang',()=>{tabs();paintStudio();});
})();
