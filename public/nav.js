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
#tabBar{position:fixed;left:12px;right:12px;bottom:max(12px,env(safe-area-inset-bottom));height:64px;display:none;z-index:60;background:rgba(21,21,21,.94);border:1px solid #262626;border-radius:33px;padding:6px;gap:4px;backdrop-filter:blur(10px)}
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
  if(!recording()){try{shootMode(m==='cam'?'ph':'vd');}catch(e){}}tabs('master');}
async function goCam(){if(!signed()){needLogin();return;}if(recording()&&window._nav==='vid'){toast(t('stopFirst'));show('master');return;}try{await window.goMaster();}catch(e){}setNav('cam');}
async function goVid(conn){if(!signed()){needLogin();return;}try{await window.goMaster();}catch(e){}setNav('vid');if(conn)setTimeout(()=>{try{openSheet('connSheet');}catch(e){}},400);}
window.goCam=goCam;window.goVid=goVid;
function goTab(k){
  if(k==='cam')goCam();
  else if(k==='studio'){if(recording()){toast(t('stopFirst'));return;}show('studio');paintStudio();}
  else if(k==='gal'){try{openVideos();}catch(e){}}
  else{if(recording()){toast(t('stopFirst'));return;}show('home');}
}
window.goTab=goTab;
/* back in the video recorder goes to Studio (the Camera tab has no back button) */
const _leave=window.leave;
window.leave=function(){if(window._nav==='vid'){if(recording()){toast(t('stopFirst'));return;}try{dirFull(false);}catch(e){}goTab('studio');return;}if(window._nav==='cam')return;_leave();};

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
