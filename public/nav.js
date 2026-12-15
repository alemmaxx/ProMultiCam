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
sd.querySelector('#stTpl').onclick=()=>{if(!isPro()){openPro();return;}openTemplates();};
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
  document.body.classList.toggle('tabs-on',!!on);
  paintBar(id==='home'?'acc':id==='studio'?'studio':'cam');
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
  if(k==='cam')goCam();
  else if(k==='studio'){if(recording()){toast(t('stopFirst'));return;}show('studio');paintStudio();}
  else if(k==='gal'){try{openVideos();vpTab(0);}catch(e){}}
  else{if(recording()){toast(t('stopFirst'));return;}show('home');}
}
window.goTab=goTab;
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
