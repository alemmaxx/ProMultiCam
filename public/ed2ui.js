/* ProMultiCam editor (web): the screen — stage, timeline, tool row and panels (same tools as the app) */
(function(){
const ED=window.ED,L=ED.L;
const $e=(tag,cls,txt)=>{const e=document.createElement(tag);if(cls)e.className=cls;if(txt!=null)e.textContent=txt;return e;};
const fmt=s=>{s=Math.max(0,s);return String(Math.floor(s/60)).padStart(2,'0')+':'+String(Math.floor(s%60)).padStart(2,'0');};
const TR_N=k=>({none:L('None','Tiada'),fade:L('Fade','Pudar'),black:L('Dip to black','Gelap'),white:L('Dip to white','Putih'),flash:L('Flash','Kilat'),slide:L('Slide','Gelongsor'),slideup:L('Slide up','Gelongsor naik'),zoom:'Zoom',whip:L('Whip','Libas'),wipe:L('Wipe','Sapu'),circle:L('Circle','Bulatan'),doors:L('Doors','Pintu'),leak:L('Light leak','Cahaya bocor'),bands:L('3 strips','3 jalur'),reveal:L('Reveal','Dedah'),tilt:L('Tilt','Condong')})[k]||k;
const FX_N=k=>({none:L('None','Tiada'),zoomin:L('Zoom in','Zum masuk'),zoomout:L('Zoom out','Zum keluar'),panl:L('Pan left','Gerak kiri'),panr:L('Pan right','Gerak kanan'),shake:L('Shake','Gegar'),pulse:L('Pulse','Denyut'),sway:L('Sway','Hayun'),dutch:L('Tilted','Senget'),blink:L('Flash beat','Kilat rentak')})[k]||k;
window.ED2_NAMES={tr:TR_N,fx:FX_N};
const STICKERS=['🔥','😋','❤️','⭐','👍','🎉','💯','😍','🤤','👉','✨','🛒','📞','💰','🍜','🍗','🍰','☕','🌶️','✅','😂','😱','🙏','🆕'];
const ANIMS=()=>[['none',L('None','Tiada')],['fade',L('Fade','Pudar')],['pop','Pop'],['slide',L('Slide up','Naik')],['type',L('Typewriter','Taip')],['shake',L('Shake','Gegar')]];
const toastE=(s,ms)=>{try{toast(s,ms||2500);}catch(e){}};
let root,stage,sg,tl,tg,tools,timeTx,playB,undoB,redoB,sel={k:'none',i:-1},undo=[],redo=[],pps=60,dirty=false;

/* ---------------- screen ---------------- */
function css(){if(document.getElementById('ed2css'))return;const s=$e('style');s.id='ed2css';s.textContent=`
#ed2{position:fixed;inset:0;z-index:9000;background:#0b0b0c;display:none;flex-direction:column;color:#f2efe8;font-family:var(--f,'Bricolage Grotesque',sans-serif);touch-action:none}
#ed2.show{display:flex}#ed2 .e2-top{display:flex;align-items:center;gap:6px;padding:max(8px,env(safe-area-inset-top)) 10px 6px}
#ed2 .e2-top .ttl{flex:1;font-weight:800;font-size:15px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}
#ed2 .e2b{min-width:42px;height:40px;border-radius:12px;border:1px solid #2a2824;background:#1a1916;color:#f2efe8;font:700 14px inherit;padding:0 10px;cursor:pointer}
#ed2 .e2b.gold{background:linear-gradient(#e9c86a,#c9a44a);color:#1a1405;border:0}#ed2 .e2b:disabled{opacity:.4}
#ed2 .e2-stage{flex:1;min-height:0;display:flex;align-items:center;justify-content:center;position:relative;padding:4px;background:radial-gradient(ellipse 70% 60% at 50% 50%,#1d1913 0%,#0d0c0a 55%,#030303 100%)}
#ed2 #e2cv{max-width:100%;max-height:100%;background:#000;border-radius:6px;touch-action:none}
#ed2 .e2-bar{display:flex;align-items:center;gap:10px;padding:2px 12px;font:700 13px inherit;color:#b8b2a6}
#ed2 #e2tl{width:100%;height:168px;display:block;touch-action:none;background:#101010}
#ed2 .e2-tools{display:flex;gap:4px;overflow-x:auto;padding:6px 6px max(8px,env(safe-area-inset-bottom));scrollbar-width:none;background:#141311;border-top:1px solid #23211d}
#ed2 .e2-tools::-webkit-scrollbar{display:none}
#ed2 .e2t{flex:0 0 auto;min-width:62px;display:flex;flex-direction:column;align-items:center;gap:2px;padding:6px 4px;border:0;border-radius:12px;background:none;color:#e8e4da;font:600 11px inherit;cursor:pointer}
#ed2 .e2t i{font-style:normal;font-size:20px;line-height:24px}#ed2 .e2t.on{background:#2b2618;color:#e9c86a}#ed2 .e2t.gold{background:linear-gradient(#e9c86a,#c9a44a);color:#1a1405}
.e2sheet{position:fixed;inset:0;z-index:9500;background:rgba(0,0,0,.55);display:flex;align-items:flex-end}
.e2sheet .bx{width:100%;max-height:82vh;overflow:auto;background:#161512;border-radius:20px 20px 0 0;border-top:1px solid #2a2824;padding:14px 14px max(18px,env(safe-area-inset-bottom));display:flex;flex-direction:column;gap:10px;color:#f2efe8}
.e2sheet.full .bx{max-height:100vh;height:100%;border-radius:0}
.e2sheet h3{margin:0;font-size:18px;flex:1}.e2sheet .hd{display:flex;align-items:center;gap:8px}
.e2pills{display:flex;flex-wrap:wrap;gap:6px}.e2pills button{border-radius:999px;border:1px solid #2a2824;background:#22201c;color:#f2efe8;padding:8px 14px;font:700 13px inherit;cursor:pointer}
.e2pills button.on{background:linear-gradient(#e9c86a,#c9a44a);color:#1a1405;border-color:transparent}
.e2grid{display:grid;grid-template-columns:repeat(4,1fr);gap:8px}.e2grid button{aspect-ratio:1;font-size:28px;border-radius:14px;border:1px solid #2a2824;background:#22201c;cursor:pointer;color:#fff}
.e2sl{display:flex;align-items:center;gap:10px}.e2sl span{min-width:44px;text-align:right;font-weight:800;color:#e9c86a}.e2sl input{flex:1}
.e2hint{font-size:12.5px;color:#a9a397;line-height:1.4}
.e2cards{display:grid;grid-template-columns:1fr 1fr;gap:12px}.e2card{cursor:pointer}.e2card .cv{position:relative;border-radius:14px;overflow:hidden;background:#22201c;aspect-ratio:9/16}
.e2card canvas,.e2card img{width:100%;height:100%;object-fit:cover;display:block}.e2card .tag{position:absolute;left:8px;bottom:6px;font:800 11px inherit;color:#fff;text-shadow:0 1px 3px #000}
.e2card b{display:block;font-size:14px;margin-top:6px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.e2card span{font-size:12px;color:#a9a397}
.e2prog{height:8px;border-radius:9px;background:#2a2824;overflow:hidden}.e2prog i{display:block;height:100%;width:0;background:#e9c86a}`;document.head.appendChild(s);}
function build(){if(root)return;css();root=$e('div');root.id='ed2';
  root.innerHTML=`<div class="e2-top"><button class="e2b" data-a="close">✕</button><div class="ttl"></div><button class="e2b" data-a="undo">↶</button><button class="e2b" data-a="redo">↷</button><button class="e2b gold" data-a="save"></button></div>
  <div class="e2-stage"><canvas id="e2cv"></canvas></div><div class="e2-bar"><button class="e2b" data-a="play">▶</button><span id="e2time">00:00 / 00:00</span></div><canvas id="e2tl"></canvas><div class="e2-tools"></div>`;
  document.body.appendChild(root);stage=root.querySelector('#e2cv');sg=stage.getContext('2d');tl=root.querySelector('#e2tl');tg=tl.getContext('2d');tools=root.querySelector('.e2-tools');timeTx=root.querySelector('#e2time');
  playB=root.querySelector('[data-a=play]');undoB=root.querySelector('[data-a=undo]');redoB=root.querySelector('[data-a=redo]');root.querySelector('[data-a=save]').textContent=L('Save','Simpan');
  root.addEventListener('click',e=>{const b=e.target.closest('[data-a]');if(!b)return;const a=b.dataset.a;
    if(a==='close')close();else if(a==='undo')doUndo();else if(a==='redo')doRedo();else if(a==='play'){ED.playing?ED.pause():ED.play();}else if(a==='save')saveSheet();});
  ED.onTick=t=>{paint();drawTl();showTime();};ED.onPlay=on=>{playB.textContent=on?'❚❚':'▶';};ED.onEnd=()=>{paint();drawTl();};ED.redraw=()=>{paint();drawTl();showTime();};
  stageTouch();tlTouch();new ResizeObserver(()=>{sizeStage();drawTl();}).observe(root);}
function sizeStage(){if(!ED.p)return;const box=root.querySelector('.e2-stage'),bw=box.clientWidth-8,bh=box.clientHeight-8;if(bw<10||bh<10)return;
  const k=Math.min(bw/ED.p.W,bh/ED.p.H),dpr=Math.min(2,window.devicePixelRatio||1);stage.style.width=Math.round(ED.p.W*k)+'px';stage.style.height=Math.round(ED.p.H*k)+'px';
  const lim=Math.min(1,1280/Math.max(ED.p.W,ED.p.H));stage.width=Math.round(Math.min(ED.p.W*lim,ED.p.W*k*dpr));stage.height=Math.round(stage.width*ED.p.H/ED.p.W);
  const r=tl.getBoundingClientRect();tl.width=Math.round(r.width*dpr);tl.height=Math.round(r.height*dpr);paint();}
function paint(){if(!ED.p)return;ED.draw(sg,ED.t,stage.width,stage.height);
  if(sel.k==='l'&&ED.rects[sel.i]&&!ED.playing){const r=ED.rects[sel.i];sg.save();sg.strokeStyle='#e9c86a';sg.setLineDash([8,6]);sg.lineWidth=Math.max(2,stage.width/360);sg.strokeRect(r[0],r[1],r[2],r[3]);sg.restore();}}
function showTime(){timeTx.textContent=fmt(ED.t)+' / '+fmt(ED.total());undoB.disabled=!undo.length;redoB.disabled=!redo.length;}
function changed(){dirty=true;clearTimeout(changed.tm);changed.tm=setTimeout(()=>ED.saveDraft(),1500);ED.prepare();ED.seek(Math.min(ED.t,Math.max(0,ED.total()-0.01)));refreshTools();}
function snap(){undo.push(JSON.stringify(ED.p));if(undo.length>40)undo.shift();redo=[];}
function doUndo(){const s=undo.pop();if(!s){toastE(L('Nothing to undo','Tiada untuk undo'));return;}redo.push(JSON.stringify(ED.p));restore(s);}
function doRedo(){const s=redo.pop();if(!s)return;undo.push(JSON.stringify(ED.p));restore(s);}
function restore(s){const keep=ED.p.clips.reduce((m,c)=>{if(c._frames)m[c.id]=c._frames;return m;},{});ED.p=JSON.parse(s);ED.p.clips.forEach(c=>{if(keep[c.id])c._frames=keep[c.id];});sel={k:'none',i:-1};sizeStage();changed();}

/* ---------------- stage: tap a text to choose it, drag to move, two fingers to size ---------------- */
function stageTouch(){const pts=new Map();let drag=null;
  const at=e=>{const r=stage.getBoundingClientRect();return [(e.clientX-r.left)*stage.width/r.width,(e.clientY-r.top)*stage.height/r.height];};
  stage.addEventListener('pointerdown',e=>{if(!ED.p)return;if(trackPick){const r=stage.getBoundingClientRect(),l=trackPick;trackPick=null;trackRun(l,(e.clientX-r.left)/r.width,(e.clientY-r.top)/r.height);return;}stage.setPointerCapture(e.pointerId);pts.set(e.pointerId,at(e));
    if(pts.size===2&&sel.k==='l'){const [a,b]=[...pts.values()];drag={pinch:Math.hypot(a[0]-b[0],a[1]-b[1]),s0:ED.p.layers[sel.i].scale};return;}
    const [x,y]=at(e);let hit=-1;Object.entries(ED.rects).forEach(([i,r])=>{if(x>=r[0]&&x<=r[0]+r[2]&&y>=r[1]&&y<=r[1]+r[3])hit=+i;});
    if(hit>=0){if(ED.playing)ED.pause();sel={k:'l',i:hit};snap();drag={x,y,x0:ED.p.layers[hit].x,y0:ED.p.layers[hit].y,moved:false};refreshTools();paint();drawTl();}
    else{const [ci]=ED.p.clips.length?ED.locate(ED.t):[-1];const c=ED.p.clips[ci];if(c&&c.slot&&!ED.playing){pickReplace(ci);return;}if(sel.k==='l'){sel={k:'none',i:-1};refreshTools();paint();drawTl();}drag=null;}});
  stage.addEventListener('pointermove',e=>{if(!pts.has(e.pointerId)||!drag)return;pts.set(e.pointerId,at(e));const l=ED.p.layers[sel.i];if(!l)return;
    if(drag.pinch&&pts.size===2){const [a,b]=[...pts.values()];l.scale=Math.min(4,Math.max(0.3,drag.s0*Math.hypot(a[0]-b[0],a[1]-b[1])/drag.pinch));paint();return;}
    const [x,y]=at(e);if(Math.abs(x-drag.x)+Math.abs(y-drag.y)>4)drag.moved=true;l.x=Math.min(0.98,Math.max(0.02,drag.x0+(x-drag.x)/stage.width));l.y=Math.min(0.98,Math.max(0.02,drag.y0+(y-drag.y)/stage.height));paint();});
  const up=e=>{pts.delete(e.pointerId);if(pts.size===0&&drag){if(!drag.moved&&!drag.pinch){undo.pop();const l=ED.p.layers[sel.i];if(l&&l.kind==='text')textSheet(l);}else changed();drag=null;}};
  stage.addEventListener('pointerup',up);stage.addEventListener('pointercancel',up);}

/* ---------------- timeline ---------------- */
const thumbs={};
function thumbOf(c){const k=c.media+'@'+(c.inS||0).toFixed(1)+(c.rev?'r':'');if(thumbs[k])return thumbs[k]==='…'?null:thumbs[k];thumbs[k]='…';const m=ED.media[c.media];
  if(!m){return null;}if(c.kind!=='video'){thumbs[k]=m.img||null;return thumbs[k];}
  const v=document.createElement('video');v.muted=true;v.playsInline=true;v.preload='auto';v.src=m.url;v.onloadeddata=()=>{v.currentTime=Math.min((m.dur||1)-0.05,c.inS+0.05);};
  v.onseeked=()=>{const cc=document.createElement('canvas');cc.height=96;cc.width=Math.round(96*(v.videoWidth||9)/(v.videoHeight||16));cc.getContext('2d').drawImage(v,0,0,cc.width,cc.height);thumbs[k]=cc;v.removeAttribute('src');drawTl();};return null;}
function lanesOf(){const items=[];ED.p.layers.forEach((l,i)=>items.push({k:'l',i,s:l.s,e:l.e,o:l}));ED.p.sounds.forEach((s,i)=>items.push({k:'s',i,s:s.s,e:s.e,o:s}));
  items.sort((a,b)=>a.s-b.s);const ends=[];items.forEach(it=>{let ln=ends.findIndex(e=>e<=it.s+0.01);if(ln<0){ln=ends.length;ends.push(0);}ends[ln]=it.e;it.lane=ln;});return {items,n:ends.length};}
const COL={text:'#4d8bff',sticker:'#ff6fb5',deco:'#a66bff',pip:'#38c6d9',photo:'#2fb59a',brand:'#d9b44a',song:'#b8893a',music:'#b8893a',voice:'#5be08a',sfx:'#ff9a3c'};
let TL={};
function drawTl(){if(!ED.p||!tl.width)return;const g=tg,W=tl.width,H=tl.height,dpr=W/tl.clientWidth,P=pps*dpr,cx=W/2,x=t=>cx+(t-ED.t)*P;g.clearRect(0,0,W,H);
  g.font=`${11*dpr}px sans-serif`;g.fillStyle='#6e6a62';g.textAlign='center';const step=pps>120?1:pps>40?2:pps>15?5:10;for(let s=0;s<=ED.total()+0.01;s+=step){const xx=x(s);if(xx<-20||xx>W+20)continue;g.fillText(fmt(s),xx,11*dpr);g.fillRect(xx,13*dpr,1,4*dpr);}
  const cy=22*dpr,ch=50*dpr;TL={cy,ch,P,dpr,joins:[],plus:null};let o=0;
  ED.p.clips.forEach((c,i)=>{const d=ED.clipDur(c),x0=x(o),x1=x(o+d);if(x1>0&&x0<W){g.save();g.beginPath();g.rect(x0+1,cy,x1-x0-2,ch);g.clip();g.fillStyle=c.slot?'#2b2618':'#24221e';g.fillRect(x0,cy,x1-x0,ch);
      const th=thumbOf(c);if(th){const tw=ch*th.width/th.height;for(let xx=x0;xx<x1;xx+=tw)g.drawImage(th,xx,cy,tw,ch);}
      if(c.slot){g.fillStyle='rgba(0,0,0,.45)';g.fillRect(x0,cy,x1-x0,ch);g.fillStyle='#e9c86a';g.font=`800 ${12*dpr}px sans-serif`;g.textAlign='center';const v=c.slot.kind==='video';g.fillText('＋ '+(i+1),(x0+x1)/2,cy+ch/2-3*dpr);g.font=`700 ${10*dpr}px sans-serif`;g.fillStyle=v?'#8cc4f5':'#e9c86a';g.fillText((v?'🎬 ':'📷 ')+(x1-x0>70*dpr?(v?L('Video','Video'):L('Photo','Gambar')):''),(x0+x1)/2,cy+ch/2+11*dpr);g.strokeStyle=v?'#5aa0e0':'#d9b44a';g.lineWidth=2*dpr;g.strokeRect(x0+2*dpr,cy+dpr,x1-x0-4*dpr,ch-2*dpr);}
      g.fillStyle='rgba(0,0,0,.55)';g.font=`700 ${10*dpr}px sans-serif`;g.textAlign='left';const lab=(c.speed!==1?c.speed+'× ':'')+fmt(d).replace(/^00:/,'')+'s';g.fillRect(x0+2*dpr,cy+ch-14*dpr,g.measureText(lab).width+6*dpr,13*dpr);g.fillStyle='#fff';g.fillText(lab,x0+5*dpr,cy+ch-4*dpr);g.restore();
      if(sel.k==='c'&&sel.i===i){g.strokeStyle='#e9c86a';g.lineWidth=3*dpr;g.strokeRect(x0+1,cy,x1-x0-2,ch);g.fillStyle='#e9c86a';g.fillRect(x0,cy,8*dpr,ch);g.fillRect(x1-8*dpr,cy,8*dpr,ch);}}
    if(i>0){const jx=x(o);TL.joins.push([jx,i]);g.fillStyle=c.trans!=='none'?'#e9c86a':'#f2efe8';g.beginPath();g.arc(jx,cy+ch/2,9*dpr,0,7);g.fill();g.fillStyle='#1a1405';g.font=`800 ${10*dpr}px sans-serif`;g.textAlign='center';g.fillText(c.trans!=='none'?'⇄':'|',jx,cy+ch/2+3.5*dpr);}
    o+=d;});
  const px=x(o)+8*dpr;TL.plus=[px,cy,ch];g.fillStyle='#e9c86a';g.beginPath();if(g.roundRect)g.roundRect(px,cy+ch/2-16*dpr,32*dpr,32*dpr,8*dpr);else g.rect(px,cy+ch/2-16*dpr,32*dpr,32*dpr);g.fill();g.fillStyle='#1a1405';g.font=`800 ${20*dpr}px sans-serif`;g.textAlign='center';g.fillText('+',px+16*dpr,cy+ch/2+7*dpr);
  const {items,n}=lanesOf(),ly=cy+ch+8*dpr,lh=Math.max(12*dpr,Math.min(20*dpr,(H-ly-4*dpr)/Math.max(1,n)-3*dpr));TL.items=items;TL.ly=ly;TL.lh=lh;
  items.forEach(it=>{const x0=x(it.s),x1=Math.max(x0+10*dpr,x(it.e)),y=ly+it.lane*(lh+3*dpr),on=sel.k===it.k&&sel.i===it.i;g.fillStyle=COL[it.o.kind]||'#888';g.globalAlpha=on?1:0.78;
    g.beginPath();if(g.roundRect)g.roundRect(x0,y,x1-x0,lh,5*dpr);else g.rect(x0,y,x1-x0,lh);g.fill();g.globalAlpha=1;g.save();g.beginPath();g.rect(x0,y,x1-x0,lh);g.clip();g.fillStyle='#fff';g.font=`700 ${Math.min(11*dpr,lh-3*dpr)}px sans-serif`;g.textAlign='left';
    const o2=it.o,lab=it.k==='l'?(o2.kind==='text'?'T '+o2.text:o2.kind==='deco'?ED.decoIcon(o2.text)+' '+ED.decoName(o2.text):o2.kind==='sticker'?o2.text:o2.kind==='brand'?'🏷 '+L('Brand','Jenama'):o2.kind==='pip'?'🎞':'🖼'):(o2.kind==='song'?'♪ '+(ED.SONGS.find(s=>s[0]===o2.song)||['','',''])[MS()?2:1]:o2.kind==='sfx'?'🔔 '+o2.sfx:o2.kind==='voice'?'🎙 '+L('Voice','Suara'):'♪ '+(o2.text||L('Music','Muzik')));
    g.fillText(lab,x0+5*dpr,y+lh-4*dpr);g.restore();if(on){g.strokeStyle='#fff';g.lineWidth=2*dpr;g.strokeRect(x0,y,x1-x0,lh);g.fillStyle='#fff';g.fillRect(x0,y,6*dpr,lh);g.fillRect(x1-6*dpr,y,6*dpr,lh);}});
  g.fillStyle='#fff';g.fillRect(cx-1*dpr,14*dpr,2*dpr,H-14*dpr);}
function MS(){return typeof LANG!=='undefined'&&LANG==='ms';}
function tlTouch(){const pts=new Map();let st=null,lp=null;
  tl.addEventListener('pointerdown',e=>{if(!ED.p)return;tl.setPointerCapture(e.pointerId);const r=tl.getBoundingClientRect(),d=TL.dpr||1,X=(e.clientX-r.left)*d,Y=(e.clientY-r.top)*d;pts.set(e.pointerId,e.clientX);
    if(pts.size===2){const [a,b]=[...pts.values()];st={pinch:Math.abs(a-b),p0:pps};return;}if(ED.playing)ED.pause();
    const P=TL.P,cx=tl.width/2,tAt=X2=>ED.t+(X2-cx)/P;st={x0:e.clientX,y0:e.clientY,X,Y,t0:ED.t,moved:false,mode:'scrub'};
    /* handles and items */
    if(sel.k==='c'){const i=sel.i,s0=ED.start(i),d0=ED.clipDur(ED.p.clips[i]),x0=cx+(s0-ED.t)*P,x1=cx+(s0+d0-ED.t)*P;if(Y>=TL.cy&&Y<=TL.cy+TL.ch){if(Math.abs(X-x0)<14*d){st.mode='trimL';snap();st.c=JSON.parse(JSON.stringify(ED.p.clips[i]));return;}if(Math.abs(X-x1)<14*d){st.mode='trimR';snap();st.c=JSON.parse(JSON.stringify(ED.p.clips[i]));return;}}}
    if(TL.items){for(const it of TL.items){const x0=cx+(it.s-ED.t)*P,x1=Math.max(x0+10*d,cx+(it.e-ED.t)*P),y=TL.ly+it.lane*(TL.lh+3*d);if(Y>=y&&Y<=y+TL.lh&&X>=x0-8*d&&X<=x1+8*d){
      const on=sel.k===it.k&&sel.i===it.i;st.it=it;st.s0=it.o.s;st.e0=it.o.e;if(!on){st.tapIt=it;break;}if(Math.abs(X-x0)<12*d)st.mode='itL';else if(Math.abs(X-x1)<12*d)st.mode='itR';else st.mode='it';snap();return;}}}
    lp=setTimeout(()=>{if(st&&!st.moved&&st.mode==='scrub'&&Y>=TL.cy&&Y<=TL.cy+TL.ch){const i=ED.locate(tAt(X))[0];if(i>=0){st.mode='move';st.from=i;snap();toastE(L('Drag to move this clip','Tarik untuk alih klip ini'),1500);}}},450);});
  tl.addEventListener('pointermove',e=>{if(!st||!pts.has(e.pointerId))return;pts.set(e.pointerId,e.clientX);
    if(st.pinch&&pts.size===2){const [a,b]=[...pts.values()];pps=Math.min(400,Math.max(6,st.p0*Math.abs(a-b)/Math.max(10,st.pinch)));drawTl();return;}
    const dx=e.clientX-st.x0,dy=(e.clientY-st.y0)||0;if(st.skip)return;if(!st.moved){if(Math.abs(dy)>10&&Math.abs(dy)>Math.abs(dx)*1.2&&st.mode==='scrub'){st.skip=true;clearTimeout(lp);return;}if(Math.abs(dx)<10)return;st.moved=true;st.x0=e.clientX+(dx>0?-1:1)*0;st.dx0=dx;}clearTimeout(lp);const dt=(dx-(st.mode==='scrub'?st.dx0:0))/pps;
    if(st.mode==='scrub'){ED.seek(st.t0-dt);showTime();return;}
    if(st.mode==='trimL'||st.mode==='trimR'){const c=ED.p.clips[sel.i],o=st.c,m=ED.media[c.media],mx=c.kind==='video'?(m&&m.dur||o.fileDur||o.outS):1e9;
      if(st.mode==='trimL'){c.inS=Math.min(o.outS-0.3,Math.max(0,o.inS+dt*o.speed));if(c.kind!=='video'){c.inS=0;c.outS=Math.max(0.3,o.outS-dt*o.speed);}}else c.outS=Math.max(c.inS+0.3,Math.min(mx,o.outS+dt*o.speed));drawTl();paint();showTime();return;}
    if(st.mode==='it'||st.mode==='itL'||st.mode==='itR'){const o=st.it.o,T=ED.total();if(st.mode==='it'){const len=st.e0-st.s0;o.s=Math.max(0,Math.min(T-0.2,st.s0+dt));o.e=o.s+len;}
      else if(st.mode==='itL')o.s=Math.max(0,Math.min(o.e-0.2,st.s0+dt));else o.e=Math.max(o.s+0.2,st.e0+dt);drawTl();paint();return;}
    if(st.mode==='move'){const r=tl.getBoundingClientRect(),X=(e.clientX-r.left)*(TL.dpr||1),tt=ED.t+(X-tl.width/2)/TL.P,to=ED.locate(Math.max(0,tt))[0];if(to>=0&&to!==st.from){const c=ED.p.clips.splice(st.from,1)[0];ED.p.clips.splice(to,0,c);st.from=to;sel={k:'c',i:to};drawTl();}}});
  const up=e=>{clearTimeout(lp);pts.delete(e.pointerId);if(!st||pts.size)return;const s=st;st=null;
    if(s.pinch)return;if(s.moved){if(s.mode!=='scrub')changed();return;}
    /* a tap */
    const X=s.X,Y=s.Y,d=TL.dpr||1;if(s.skip)return;if(s.tapIt&&s.mode==='scrub'){sel={k:s.tapIt.k,i:s.tapIt.i};refreshTools();drawTl();paint();return;}if(s.mode==='it'){sel={k:s.it.k,i:s.it.i};undo.pop();refreshTools();drawTl();paint();return;}
    if(s.mode==='trimL'||s.mode==='trimR'){undo.pop();return;}
    for(const [jx,i] of TL.joins)if(Math.abs(X-jx)<14*d&&Math.abs(Y-(TL.cy+TL.ch/2))<16*d){transSheet(i);return;}
    if(TL.plus&&X>=TL.plus[0]&&X<=TL.plus[0]+32*d&&Y>=TL.cy&&Y<=TL.cy+TL.ch){addMedia(false);return;}
    if(Y>=TL.cy&&Y<=TL.cy+TL.ch){const tt=ED.t+(X-tl.width/2)/TL.P;if(tt>=0&&tt<=ED.total()){const i=ED.locate(tt)[0];if(sel.k==='c'&&sel.i===i)sel={k:'none',i:-1};else sel={k:'c',i};ED.seek(tt);refreshTools();drawTl();return;}}
    if(sel.k!=='none'){sel={k:'none',i:-1};refreshTools();drawTl();paint();}};
  tl.addEventListener('pointerup',up);tl.addEventListener('pointercancel',up);
  tl.addEventListener('wheel',e=>{e.preventDefault();if(e.ctrlKey){pps=Math.min(400,Math.max(6,pps*(e.deltaY<0?1.15:1/1.15)));drawTl();}else{ED.seek(ED.t+(e.deltaX||e.deltaY)/pps);showTime();}},{passive:false});}

/* ---------------- panels ---------------- */
function sheet(title,full){const w=$e('div','e2sheet'+(full?' full':''));const b=$e('div','bx');const hd=$e('div','hd');hd.append($e('h3',null,title));const x=$e('button','e2b','✕');hd.append(x);b.append(hd);w.append(b);
  const close=()=>{w.remove();w.onclose&&w.onclose();};x.onclick=close;w.onclick=e=>{if(e.target===w)close();};document.body.append(w);return {w,b,close};}
function pills(body,opts,cur,set,title){if(title)body.append($e('b',null,title));const r=$e('div','e2pills');opts.forEach(([v,l])=>{const b=$e('button',String(v)===String(cur())?'on':'',l);b.onclick=()=>{set(v);[...r.children].forEach((q,j)=>q.classList.toggle('on',String(opts[j][0])===String(cur())));};r.append(b);});body.append(r);return r;}
function slider(body,label,v,min,max,step,set,show){body.append($e('b',null,label));const r=$e('div','e2sl'),i=$e('input');i.type='range';i.min=min;i.max=max;i.step=step;i.value=v;const sp=$e('span',null,show?show(v):v);i.oninput=()=>{sp.textContent=show?show(+i.value):i.value;set(+i.value);};r.append(i,sp);body.append(r);return i;}
function hint(body,s){body.append($e('div','e2hint',s));}
function busy(title){const s=sheet(title);const pr=$e('div','e2prog'),bar=$e('i');pr.append(bar);s.b.append(pr);const tx=$e('div','e2hint','');s.b.append(tx);return {set(p,m){bar.style.width=Math.round(p*100)+'%';if(m)tx.textContent=m;},close:s.close,s};}

/* ---------------- tool row ---------------- */
function tool(ic,label,f,on,gold){const b=$e('button','e2t'+(on?' on':'')+(gold?' gold':''));b.append($e('i',null,ic),$e('span',null,label));b.onclick=f;tools.append(b);}
function refreshTools(){if(!tools)return;tools.innerHTML='';if(!ED.p)return;
  if(sel.k==='c'&&ED.p.clips[sel.i])return clipTools(sel.i);if(sel.k==='l'&&ED.p.layers[sel.i])return layerTools(sel.i);if(sel.k==='s'&&ED.p.sounds[sel.i])return soundTools(sel.i);sel={k:'none',i:-1};mainTools();}
function back(){tool('‹',L('Back','Kembali'),()=>{sel={k:'none',i:-1};refreshTools();drawTl();paint();});}
function mainTools(){const p=ED.p;
  if(p.clips.some(c=>c.slot))tool('📥',L('Fill all','Isi semua'),()=>pickFill(),false,true);
  tool('📋',L('Templates','Templat'),()=>templateSheet());
  tool('✂',L('Cut','Potong'),()=>{if(p.clips.length){sel={k:'c',i:ED.locate(ED.t)[0]};refreshTools();drawTl();}});
  tool('♪',L('Audio','Audio'),()=>audioTools());
  tool(p.origVol===0?'🔇':'🔊',p.origVol===0?L('Video sound off','Suara video: tutup'):L('Video sound on','Suara video: buka'),()=>{snap();p.origVol=p.origVol===0?1:0;changed();toastE(p.origVol===0?L('Sound of all videos off','Suara semua video ditutup'):L('Sound of videos on','Suara video dibuka'));},p.origVol===0);
  tool('T',L('Text','Teks'),()=>newText());tool('😊',L('Stickers','Stiker'),()=>stickerSheet());tool('🌸',L('Decor','Hiasan'),()=>decoSheet());
  if(p.clips.length){const ci=ED.locate(ED.t)[0];if(p.clips[ci])clipRow(ci,p.clips[ci]);}
  tool('🖼',L('Overlay','Tindih'),()=>pickFile('image/*',false,async f=>{const m=await ED.addMedia(f[0],'image');snap();const l=ED.newLayer('photo',ED.t,Math.min(ED.total(),ED.t+4));l.media=m.key;l.y=0.5;p.layers.push(l);sel={k:'l',i:p.layers.length-1};changed();}));
  tool('📐',L('Video layout','Susun video'),()=>layoutSheet());
  tool('🎞',L('Video on top','Video atas'),()=>pickFile('video/*',false,async f=>{const m=await ED.addMedia(f[0],'video');snap();const l=ED.newLayer('pip',ED.t,Math.min(ED.total(),ED.t+Math.max(1,m.dur||4)));l.media=m.key;l.ar=(m.w||9)/(m.h||16);l.x=0.72;l.y=0.3;p.layers.push(l);sel={k:'l',i:p.layers.length-1};changed();}));
  tool('🏷',L('Brand','Jenama'),()=>{snap();const i=p.layers.findIndex(l=>l.kind==='brand');if(i>=0){p.layers.splice(i,1);toastE(L('Brand removed','Jenama dibuang'));}else{const l=ED.newLayer('brand',0,ED.total());p.layers.push(l);toastE(L('Your brand from the Director is added','Jenama anda dari Pengarah ditambah'));}changed();},p.layers.some(l=>l.kind==='brand'));
  tool('⬚',L('Format','Format'),()=>formatSheet());tool('＋',L('Add clip','Tambah klip'),()=>addMedia(false));}
function audioTools(){tools.innerHTML='';tool('‹',L('Back','Kembali'),()=>refreshTools());tool('♪',L('Music','Muzik'),()=>musicSheet());tool('🔊',L('Sound FX','Kesan bunyi'),()=>sfxSheet());
  tool('🎙',L('Record voice','Rakam suara'),()=>recSheet());
  tool(ED.p.origVol===0?'🔇':'🔈',L('Original','Bunyi asal'),()=>volSheet(L('Original sound (all clips)','Bunyi asal (semua klip)'),ED.p.origVol==null?1:ED.p.origVol,v=>{ED.p.origVol=v;}),ED.p.origVol!==1);}
function clipTools(i){const c=ED.p.clips[i];back();
  tool('✂',L('Split','Belah'),()=>split());tool('❄',L('Freeze','Beku'),()=>freeze());if(c.kind!=='video')tool('⏱',L('Duration','Tempoh'),()=>durSheet(i));
  tool('⧉',L('Duplicate','Salin'),()=>{snap();const n=JSON.parse(JSON.stringify(c));n.id=ED.uid();n._frames=c._frames;ED.p.clips.splice(i+1,0,n);changed();drawTl();});
  tool('🗑',L('Delete','Padam'),()=>{snap();ED.p.clips.splice(i,1);sel={k:'none',i:-1};const T=ED.total();ED.p.layers.forEach(l=>{if(l.e>T)l.e=T;});ED.p.layers=ED.p.layers.filter(l=>l.s<T-0.1);ED.p.sounds.forEach(s=>{if(s.e>T)s.e=T;});ED.p.sounds=ED.p.sounds.filter(s=>s.s<T-0.1);changed();drawTl();});}
function clipRow(i,c){
  tool('🔁',L('Replace','Tukar'),()=>pickReplace(i));
  tool('⏩',L('Speed','Laju'),()=>speedSheet(i),c.speed!==1);tool('〰',L('Fade','Pudar'),()=>fadeSheet(c,null),c.fi>0||c.fo>0);
  tool('🔈',L('Volume','Volum'),()=>volSheet(L('Clip volume','Volum klip'),c.vol,v=>{c.vol=v;}),c.vol!==1);
  tool('✨',L('Effects','Efek'),()=>fxSheet(i),c.fx!=='none');tool('🎨',L('Filters','Filter'),()=>filterSheet(i),c.look!=='std');
  tool('☀',L('Adjust','Laras'),()=>adjustSheet(i),!!(c.bri||c.con||c.sat));tool('◆','Keyframe',()=>kfSheet(i),!!c.kf);
  if(c.kind==='video')tool('🫨',L('Steady','Stabil'),()=>steady(i),!!c.stab);
  tool('🌫',L('Blur sides','Latar kabur'),()=>{snap();c.blur=!c.blur;if(c.blur)c.fill=false;changed();toastE(c.blur?L('Blurred sides instead of black bars','Tepi kabur ganti jalur hitam'):L('Black bars','Jalur hitam'));},c.blur);
  if(c.kind==='video')tool('🎧',L('Clean sound','Buang bising'),()=>{snap();c.dn=!c.dn;changed();toastE(c.dn?L('Background noise cut','Bising latar dibuang'):L('Off','Tutup'));},c.dn);
  tool('⛶',L('Fill frame','Isi bingkai'),()=>{snap();c.fill=!c.fill;changed();toastE(c.fill?L('Fills the frame (edges cut)','Isi bingkai (tepi dipotong)'):L('Whole picture (bars if needed)','Gambar penuh (jalur jika perlu)'));},c.fill);
  tool('⟳',L('Rotate','Putar'),()=>{snap();c.rot=(c.rot+90)%360;changed();},!!c.rot);tool('⇋',L('Mirror','Cermin'),()=>{snap();c.mirror=!c.mirror;changed();},c.mirror);
  if(c.kind==='video')tool('⏪',L('Reverse','Terbalik'),()=>reverse(i),c.rev);tool('👤',L('Remove background','Buang latar'),()=>bgSheet(i),!!c.bg);}
function layerTools(i){const l=ED.p.layers[i];back();
  if(l.kind==='text'){tool('✎',L('Edit','Ubah'),()=>textSheet(l));tool('Aa',L('Style','Gaya'),()=>textSheet(l));}
  if(l.kind==='deco'){tool('＋',L('More','Lebih'),()=>{snap();l.scale=Math.min(3,l.scale*1.3);changed();});tool('－',L('Less','Kurang'),()=>{snap();l.scale=Math.max(0.3,l.scale/1.3);changed();});tool('🔄',L('Change','Tukar'),()=>decoSheet(l));}
  else if(l.kind!=='brand'){tool('＋',L('Bigger','Besar'),()=>{snap();l.scale=Math.min(4,l.scale*1.15);changed();});tool('－',L('Smaller','Kecil'),()=>{snap();l.scale=Math.max(0.3,l.scale/1.15);changed();});
    tool('✨',L('Animation','Animasi'),()=>{const s=sheet(L('Animation','Animasi'));pills(s.b,ANIMS(),()=>l.anim,v=>{snap();l.anim=v;changed();});},l.anim!=='none');tool('◆','Keyframe',()=>layerKf(l),!!l.kf);tool('🎯',L('Follow object','Ikut objek'),()=>trackStart(l));}
  if(l.kind==='pip')tool('🟩',L('Green screen','Skrin hijau'),()=>keySheet(l),!!l.key);
  tool('⇤',L('Start here','Mula sini'),()=>{if(ED.t<l.e-0.3){snap();l.s=ED.t;changed();}});tool('⇥',L('End here','Tamat sini'),()=>{if(ED.t>l.s+0.3){snap();l.e=ED.t;changed();}});
  if(l.kind!=='brand')tool('⧉',L('Duplicate','Salin'),()=>{snap();const n=JSON.parse(JSON.stringify(l));n.id=ED.uid();n.y=Math.min(0.95,n.y+0.06);ED.p.layers.push(n);sel={k:'l',i:ED.p.layers.length-1};changed();});
  tool('🗑',L('Delete','Padam'),()=>{snap();ED.p.layers.splice(i,1);sel={k:'none',i:-1};changed();});}
function soundTools(i){const s=ED.p.sounds[i];back();
  tool('🔈',L('Volume','Volum'),()=>volSheet(L('Volume','Volum'),s.vol,v=>{s.vol=v;}),s.vol!==1);
  if(s.kind==='song'||s.kind==='music'){tool('〰',L('Fade','Pudar'),()=>fadeSheet(null,s),s.fade&&(s.fi>0||s.fo>0));tool('🥁',L('Cut to beat','Ikut rentak'),()=>beatSheet(s));}
  tool('⇤',L('Start here','Mula sini'),()=>{if(ED.t<s.e-0.3){snap();const d=ED.t-s.s;s.s=ED.t;if(s.kind!=='song'&&s.kind!=='music')s.e=Math.min(ED.total(),s.e+d);changed();}});
  tool('⇥',L('End here','Tamat sini'),()=>{if(ED.t>s.s+0.3){snap();s.e=ED.t;changed();}});
  tool('⧉',L('Duplicate','Salin'),()=>{snap();const d=s.e-s.s,n=JSON.parse(JSON.stringify(s));n.id=ED.uid();n.s=Math.min(ED.total()-0.3,ED.t);n.e=Math.min(ED.total(),n.s+d);ED.p.sounds.push(n);changed();});
  tool('🗑',L('Delete','Padam'),()=>{snap();ED.p.sounds.splice(i,1);sel={k:'none',i:-1};changed();});}

/* ---------------- adding media ---------------- */
function pickFile(accept,multi,cb){const i=$e('input');i.type='file';i.accept=accept;i.multiple=!!multi;i.onchange=()=>{if(i.files&&i.files.length)cb([...i.files]);};i.click();}
async function clipFromFile(f){const img=/^image\//.test(f.type);const m=await ED.addMedia(f,img?'image':'video');if(!img&&!(m.dur>0))return null;
  return ED.newClip(m.key,img?'image':'video',0,img?3:m.dur,img?3:m.dur);}
/* add: from the phone, or from Saved videos / Saved photos kept in the app */
/* ---------- video layouts: 2 to 4 videos at once (top/bottom, side by side, grid…) ----------
   the main video moves into its box; the others go on top in the other boxes, cropped to fit (same as the app) */
const LAYS=[['tb','⬒','Top & bottom','Atas & bawah',0,-0.25,[[.5,.75,1,.5]]],['lr','◧','Side by side','Kiri & kanan',-0.25,0,[[.75,.5,.5,1]]],
  ['big','▭','Big & small','Besar & kecil',0,-1/6,[[.5,5/6,1,1/3]]],['small','▬','Small & big','Kecil & besar',0,1/6,[[.5,1/6,1,1/3]]],
  ['corner','◳','Corner','Penjuru',0,0,[[.74,.74,.4,.3]]],['react','◰','Reaction','Reaksi',0,0,[[.25,.17,.36,.2]]],
  ['ba','⇆','Before & after','Sebelum & selepas',-0.25,0,[[.75,.5,.5,1]],true],
  ['t3','☰','3 rows','3 baris',0,-1/3,[[.5,.5,1,1/3],[.5,5/6,1,1/3]]],['c3','▥','3 columns','3 lajur',-1/3,0,[[.5,.5,1/3,1],[5/6,.5,1/3,1]]],
  ['b12','⬓','1 big + 2','1 besar + 2',0,-1/6,[[.25,5/6,.5,1/3],[.75,5/6,.5,1/3]]],['b13','⬓','1 big + 3','1 besar + 3',0,-1/6,[[1/6,5/6,1/3,1/3],[.5,5/6,1/3,1/3],[5/6,5/6,1/3,1/3]]],
  ['g4','⊞','4 grid','Grid 4',-0.25,-0.25,[[.75,.25,.5,.5],[.25,.75,.5,.5],[.75,.75,.5,.5]],false,0.5]];
function layoutSheet(){const p=ED.p;if(!p||!p.clips.length){toast(L('Add a video first','Tambah video dahulu'));return;}
  const s=sheet('📐 '+L('Video layout','Susun video'));const w=$e('div');w.style.cssText='display:flex;flex-wrap:wrap;gap:8px';
  LAYS.forEach(y=>{const n=y[6].length+1;const b=$e('button','e2b',y[1]+'  '+L(y[2],y[3])+(n>2?' ('+n+')':''));b.onclick=()=>{s.close();if(n>2)toast(L('Choose '+(n-1)+' videos','Pilih '+(n-1)+' video'));chooser(fs=>addLayout(fs.slice(0,n-1),y),n>2,0);};w.append(b);});
  s.b.append(w);
  if(p.layers.some(l=>l.lay)){const x=$e('button','e2b',L('✕ Remove layout','✕ Buang susun atur'));x.style.marginTop='12px';x.onclick=()=>{s.close();snap();clearLayout();changed();};s.b.append(x);}}
function clearLayout(){const p=ED.p;p.layers=p.layers.filter(l=>!l.lay);p.clips.forEach(c=>{if(c.layKf){c.kf='';delete c.layKf;}});}
async function addLayout(fs,y){if(!fs.length)return;const p=ED.p,W=p.W,H=p.H,m=Math.min(W,H);const ms=[];for(const f of fs){try{ms.push(await ED.addMedia(f,'video'));}catch(e){}}if(!ms.length){toast(L('This video cannot be opened','Video ini tidak boleh dibuka'));return;}
  snap();clearLayout();
  /* when a video ends, the ones left fill the screen again (4 → 3 → 2 → 1 full), same as the app */
  const byId=Object.fromEntries(LAYS.map(z=>[z[0],z]));
  const layFor=n=>{if(n<=1)return null;if(n===y[6].length+1)return y;const fam={g4:{3:'t3',2:'tb'},t3:{2:'tb'},tb:{},c3:{2:'lr'},lr:{},ba:{2:'lr'},b13:{3:'b12',2:'big'},b12:{2:'big'},big:{}}[y[0]]||{};return byId[fam[n]]||(n===2?byId.tb:null);};
  const T=ED.total(),lens=ms.map(md=>Math.min(md.dur||T,T));
  const cuts=[...new Set([0,...lens.filter(x=>x>0&&x<T).sort((a,b)=>a-b),T])];const G=[],GL=0.2;
  for(let si=0;si<cuts.length-1;si++){const a=cuts[si],b=cuts[si+1];if(b-a<0.05)continue;const alive=ms.map((_,k)=>k).filter(k=>lens[k]>a),Y=layFor(alive.length+1);
    const k1=Y?{t:a,s:Y[8]||1,x:Y[4],y:Y[5]}:{t:a,s:1,x:0,y:0};if(G.length){const pv=G[G.length-1];G.push({t:Math.max(pv.t+1e-6,a-GL),s:pv.s,x:pv.x,y:pv.y});}G.push(k1);
    if(!Y)continue;
    alive.forEach((gi,j)=>{const md=ms[gi],c0=Y[6][j];if(!c0)return;const bw=c0[2]*W,bh=c0[3]*H;const l=ED.newLayer('pip',a,Math.min(b,lens[gi]));l.media=md.key;l.vin=a;l.va=(md.w||9)/(md.h||16);l.ar=bw/bh;l.x=c0[0];l.y=c0[1];l.scale=bw/(m*0.42);l.anim='none';l.lay=1;p.layers.push(l);});}
  let cs=0;p.clips.forEach(c=>{const d=ED.clipDur(c),pts=[];const k0=ED.kfAt(G,cs);if(k0)pts.push({t:0,s:k0.s,x:k0.x,y:k0.y});G.filter(k=>k.t>cs&&k.t<cs+d).forEach(k=>pts.push({t:k.t-cs,s:k.s,x:k.x,y:k.y}));
    if(pts.some(k=>k.s!==1||k.x||k.y)){c.kf=ED.kfStr(pts);c.layKf=1;}cs+=d;});
  if(y[7])[[L('BEFORE','SEBELUM'),.25],[L('AFTER','SELEPAS'),.75]].forEach(([tx,x])=>{const l=ED.newLayer('text',0,ED.total());l.text=tx;l.x=x;l.y=.1;l.anim='none';l.lay=1;p.layers.push(l);});
  changed();toast(L('Done — each video can still be moved or resized','Siap — setiap video masih boleh dialih atau diubah saiz'));}
/* ---------- follow an object: tap it once, the text (or sticker) moves with it ----------
   each next picture is searched around the last place for the part that looks most like it (small grey pictures) */
let trackPick=null;
function trackStart(l){const [i]=ED.locate(ED.t);const c=ED.p.clips[i];if(!c||c.kind!=='video'){toast(L('Put the playhead on a video first','Letak penanda pada video dahulu'));return;}ED.pause();trackPick=l;toast(L('Tap the thing to follow','Tekan objek untuk diikut'));}
async function trackRun(l,fx,fy){const p=ED.p,W=p.W,H=p.H,t0=ED.t,[i,local]=ED.locate(t0),c=p.clips[i];const pv=ED.vidFor(c.media);if(!pv)return;
  const cStart=t0-local,end=Math.min(l.e,cStart+ED.clipDur(c),t0+20);if(end-t0<0.3){toast(L('Too short','Terlalu pendek'));return;}
  const v=document.createElement('video');v.muted=true;v.playsInline=true;v.preload='auto';v.src=pv.currentSrc||pv.src;await new Promise(r=>{v.onloadeddata=r;v.onerror=r;setTimeout(r,6000);});
  const vw=v.videoWidth,vh=v.videoHeight;if(!vw){toast(L('Could not follow it','Tidak dapat diikut'));return;}
  const sc=c.fill?Math.max(W/vw,H/vh):Math.min(W/vw,H/vh),dw=vw*sc,dh=vh*sc,ox=(W-dw)/2,oy=(H-dh)/2;
  const vx=Math.min(1,Math.max(0,(fx*W-ox)/dw)),vy=Math.min(1,Math.max(0,(fy*H-oy)/dh));
  const kf0=ED.kfParse(l.kf),k0=kf0.length?ED.kfAt(kf0,t0-l.s):null,ax=k0?0.5+k0.x:l.x,ay=k0?0.5+k0.y:l.y,as=k0?k0.s:l.scale,offX=ax-fx,offY=ay-fy;
  const GW=192,GH=Math.max(16,Math.round(GW*vh/vw)),cv2=document.createElement('canvas');cv2.width=GW;cv2.height=GH;const g=cv2.getContext('2d',{willReadFrequently:true});
  const grab=async t=>{v.currentTime=t;await new Promise(r=>{const f=()=>{v.removeEventListener('seeked',f);r();};v.addEventListener('seeked',f);setTimeout(r,3000);});g.drawImage(v,0,0,GW,GH);const d=g.getImageData(0,0,GW,GH).data,o=new Uint8Array(GW*GH);for(let j=0,q=0;q<o.length;j+=4,q++)o[q]=(d[j]*77+d[j+1]*150+d[j+2]*29)>>8;return o;};
  const b=busy(L('Following…','Mengikut…'));const step=0.15,R=9,S=12;let px=Math.min(GW-R-1,Math.max(R,Math.round(vx*GW))),py=Math.min(GH-R-1,Math.max(R,Math.round(vy*GH)));
  try{const f0=await grab(c.inS+local*c.speed);const tp=new Float32Array((2*R+1)**2);let q=0;for(let dy=-R;dy<=R;dy++)for(let dx=-R;dx<=R;dx++)tp[q++]=f0[(py+dy)*GW+px+dx];
    const pts=[[vx,vy]];
    for(let t=t0+step;t<=end;t+=step){const f=await grab(c.inS+(t-cStart)*c.speed);let best=1e18,bx=px,by=py;
      for(let sy=-S;sy<=S;sy++)for(let sx=-S;sx<=S;sx++){const cx=px+sx,cy=py+sy;if(cx<R||cy<R||cx>=GW-R||cy>=GH-R)continue;let d=0,k=0;
        for(let dy=-R;dy<=R&&d<best;dy++){const row=(cy+dy)*GW+cx;for(let dx=-R;dx<=R;dx++){d+=Math.abs(f[row+dx]-tp[k]);k++;}}if(d<best){best=d;bx=cx;by=cy;}}
      px=bx;py=by;q=0;for(let dy=-R;dy<=R;dy++)for(let dx=-R;dx<=R;dx++){tp[q]=tp[q]*.8+f[(py+dy)*GW+px+dx]*.2;q++;}
      pts.push([px/GW,py/GH]);b.set((t-t0)/(end-t0),Math.round((t-t0)/(end-t0)*100)+'%');}
    b.close();if(pts.length<2){toast(L('Could not follow it','Tidak dapat diikut'));return;}
    snap();l.kf=pts.map(([x,y],n)=>{const X=(ox+x*dw)/W+offX,Y=(oy+y*dh)/H+offY;return `${Math.round(Math.max(0,t0+n*step-l.s)*1e6)},${as.toFixed(4)},${Math.max(-.48,Math.min(.48,X-.5)).toFixed(4)},${Math.max(-.48,Math.min(.48,Y-.5)).toFixed(4)}`;}).join(';');
    changed();toast(L('✅ Now it follows','✅ Kini ia mengikut'));
  }catch(e){b.close();toast(L('Could not follow it','Tidak dapat diikut'));}finally{v.removeAttribute('src');v.load();}}
function addMedia(){chooser(addFiles,true,0);}
function chooser(done,multi,tab0,title){if(!window.pmcSaved){pickFile('video/*,image/*',multi,done);return;}const s=sheet(title||L('Add video & photo','Tambah video & gambar'),true);let tab=tab0||0;const picked=new Map();
  const tabs=$e('div','e2pills');const body=$e('div');body.style.cssText='flex:1;min-height:0;overflow-y:auto;display:grid;grid-template-columns:repeat(3,1fr);gap:6px;align-content:start;padding:4px 0';
  const go=$e('button','e2b gold',L('Add','Tambah'));const upd=()=>{go.textContent=L('Add','Tambah')+(picked.size?' ('+picked.size+')':'');go.disabled=!picked.size;go.style.opacity=picked.size?1:0.5;};
  const names=[['📱 '+L('Phone','Telefon')],['🎬 '+L('Saved videos','Video tersimpan')],['📷 '+L('Saved photos','Gambar tersimpan')]];
  names.forEach(([l],k)=>{const b=$e('button',k===tab?'on':'',l);b.onclick=()=>{tab=k;[...tabs.children].forEach((q,j)=>q.classList.toggle('on',j===k));draw();};tabs.append(b);});
  const box=(bg,label,key,get)=>{const b=$e('button');b.style.cssText='position:relative;aspect-ratio:3/4;border-radius:10px;border:2px solid #2a2824;background:#111 center/cover no-repeat;padding:0;cursor:pointer;overflow:hidden';if(bg)b.style.backgroundImage='url('+bg+')';
    const tg=$e('span',null,label);tg.style.cssText='position:absolute;left:0;right:0;bottom:0;padding:3px 5px;font:700 10px sans-serif;color:#fff;background:linear-gradient(transparent,rgba(0,0,0,.8));white-space:nowrap;overflow:hidden;text-overflow:ellipsis;text-align:left';b.append(tg);
    const ck=$e('span',null,'');ck.style.cssText='position:absolute;top:5px;right:5px;width:22px;height:22px;border-radius:50%;border:2px solid #fff;background:rgba(0,0,0,.4);font:800 12px sans-serif;color:#1a1405;display:flex;align-items:center;justify-content:center';b.append(ck);
    const mark=()=>{const on=picked.has(key);b.style.borderColor=on?'#e9c86a':'#2a2824';ck.style.background=on?'#e9c86a':'rgba(0,0,0,.4)';ck.textContent=on?[...picked.keys()].indexOf(key)+1:'';};
    b.onclick=()=>{if(picked.has(key))picked.delete(key);else{if(!multi)picked.clear();picked.set(key,get);}[...body.children].forEach(x=>x._mark&&x._mark());upd();};b._mark=mark;mark();return b;};
  const empty=tx=>{const h=$e('div','e2hint',tx);h.style.gridColumn='1/-1';body.append(h);};
  async function draw(){body.innerHTML='';
    if(tab===0){const b=$e('button','e2b gold',L('Choose from phone gallery','Pilih dari galeri telefon'));b.style.gridColumn='1/-1';b.onclick=()=>{s.close();pickFile('video/*,image/*',multi,done);};body.append(b);empty(L('Videos and photos not saved in the app.','Video dan gambar yang tiada dalam app.'));return;}
    if(tab===2){const ps=pmcSaved.photos();if(!ps.length){empty(L('No photos yet. Take one with 📷 in the Director.','Belum ada gambar. Ambil dengan 📷 dalam Director.'));return;}
      ps.forEach(x=>body.append(box(x.u,x.n,'p'+x.id,async()=>new File([x.b],x.n,{type:x.b.type||'image/jpeg'}))));return;}
    const my=s;const vs=await pmcSaved.videos();if(tab!==1||my!==s)return;if(!vs.length){empty(L('No saved videos yet.','Belum ada video tersimpan.'));return;}
    vs.forEach(it=>{const b=box(null,'🎬 '+it.name,'v'+it.name,async()=>{const bl=await pmcSaved.blob(it);return new File([bl],it.name,{type:bl.type||'video/mp4'});});body.append(b);pmcSaved.thumb(it).then(u=>{if(u)b.style.backgroundImage='url('+u+')';});});}
  go.onclick=async()=>{if(!picked.size)return;const gets=[...picked.values()];s.close();const fs=[];for(const g of gets){try{fs.push(await g());}catch(e){}}if(fs.length)done(fs);};
  s.b.append(tabs,body,go);upd();draw();}
async function addFiles(fs){if(!fs.length)return;{const b=busy(L('Adding…','Menambah…'));const add=[];for(let k=0;k<fs.length;k++){b.set(k/fs.length,fs[k].name);const c=await clipFromFile(fs[k]);if(c)add.push(c);}b.close();
  if(!add.length){toastE(L('Could not add. Try another file.','Tidak dapat ditambah. Cuba fail lain.'));return;}snap();
  if(!ED.p.clips.length&&!ED.p.fixed){const m=ED.media[add[0].media];if(m&&m.w&&m.h){if(m.w>m.h){ED.p.W=1920;ED.p.H=1080;}else{ED.p.W=1080;ED.p.H=1920;}}}
  ED.p.clips.push(...add);sizeStage();changed();drawTl();}}
async function replaceAt(i,f){const old=ED.p.clips[i];const n=await clipFromFile(f);if(!n){toastE(L('This file cannot be used','Fail ini tidak boleh digunakan'));return false;}
  const want=ED.clipDur(old)*old.speed;if(n.kind==='video'){const st=n.outS>want*2?(n.outS-want)/3:0;n.inS=st;n.outS=Math.min(n.outS,st+want);}else{n.inS=0;n.outS=want;}
  ['speed','vol','look','bri','con','sat','trans','fx','fi','fo','fill','kf','blur','dn','rot','mirror'].forEach(k=>n[k]=old[k]);n.id=old.id;ED.p.clips[i]=n;return true;}
function pickReplace(i){const c=ED.p.clips[i],k=c&&c.slot?c.slot.kind:'';chooser(async fs=>{snap();if(await replaceAt(i,fs[0])){changed();drawTl();}},false,k==='video'?1:k==='photo'?2:0,k==='video'?'🎬 '+L('Put a video in box ','Letak video dalam kotak ')+(i+1):k==='photo'?'📷 '+L('Put a photo in box ','Letak gambar dalam kotak ')+(i+1):'');}
function pickFill(){chooser(async fs=>{const b=busy(L('Filling the boxes…','Mengisi kotak…'));snap();let k=0;for(const f of fs){const i=ED.p.clips.findIndex(c=>c.slot);if(i<0)break;b.set(k++/fs.length);await replaceAt(i,f);}b.close();changed();drawTl();
  toastE(ED.p.clips.some(c=>c.slot)?L('Some boxes are still empty — tap a box to choose','Masih ada kotak kosong — tekan kotak untuk pilih'):L('All boxes filled','Semua kotak diisi'));},true,0,L('Fill the boxes','Isi kotak'));}

/* ---------------- clip actions ---------------- */
function split(){const [i,local]=ED.locate(ED.t),c=ED.p.clips[i];if(!c)return;const d=ED.clipDur(c);if(local<0.15||local>d-0.15){toastE(L('Too close to an edge to split','Terlalu dekat dengan tepi untuk belah'));return;}
  snap();const n=JSON.parse(JSON.stringify(c));n.id=ED.uid();const at=c.inS+local*c.speed;c.outS=at;n.inS=at;n.trans='none';c.fo=0;n.fi=0;ED.p.clips.splice(i+1,0,n);sel={k:'c',i:i+1};changed();drawTl();toastE(L('Split','Dibelah'));}
async function freeze(){const [i,local]=ED.locate(ED.t),c=ED.p.clips[i];if(!c)return;const cc=document.createElement('canvas');cc.width=ED.p.W/2;cc.height=ED.p.H/2;ED.draw(cc.getContext('2d'),ED.t,cc.width,cc.height);
  const blob=await new Promise(r=>cc.toBlob(r,'image/jpeg',0.92));const m=await ED.addMedia(blob,'image');snap();const n=ED.newClip(m.key,'image',0,1.5,1.5);n.fill=true;
  const d=ED.clipDur(c);if(local>0.1&&local<d-0.1){const b=JSON.parse(JSON.stringify(c));b.id=ED.uid();const at=c.inS+local*c.speed;c.outS=at;b.inS=at;b.trans='none';ED.p.clips.splice(i+1,0,n,b);}else ED.p.clips.splice(local<0.1?i:i+1,0,n);changed();drawTl();toastE(L('Freeze frame added (1.5s)','Gambar beku ditambah (1.5s)'));}
function durSheet(i){const c=ED.p.clips[i],s=sheet(L('Photo duration','Tempoh gambar'));pills(s.b,[1,2,3,4,5,8,10].map(v=>[v,v+'s']),()=>Math.round(c.outS-c.inS),v=>{snap();c.inS=0;c.outS=v;changed();drawTl();});}
function speedSheet(i){const c=ED.p.clips[i],s=sheet(L('Speed','Laju'));pills(s.b,[0.25,0.5,0.75,1,1.5,2,3].map(v=>[v,v+'×']),()=>c.speed,v=>{snap();c.speed=v;changed();drawTl();});hint(s.b,L('Slow motion below 1×, faster above 1×.','Gerak perlahan bawah 1×, laju atas 1×.'));}
function volSheet(title,v,set){const s=sheet(title);let first=true;slider(s.b,L('Volume','Volum'),Math.round(v*100),0,200,5,x=>{if(first){snap();first=false;}set(x/100);ED.seek(ED.t);},x=>x+'%');s.w.onclose=()=>changed();}
function fadeSheet(c,snd){const o=c||snd,s=sheet(L('Fade in / out','Pudar masuk / keluar'));const opts=[0,0.3,0.5,1,1.5,2].map(v=>[v,v?v+'s':L('Off','Tiada')]);
  pills(s.b,opts,()=>o.fi,v=>{snap();o.fi=v;if(snd)snd.fade=snd.fi>0||snd.fo>0;changed();},L('Fade in','Pudar masuk'));pills(s.b,opts,()=>o.fo,v=>{snap();o.fo=v;if(snd)snd.fade=snd.fi>0||snd.fo>0;changed();},L('Fade out','Pudar keluar'));
  if(c){const ck=$e('label','check');ck.innerHTML='<input type="checkbox"><span></span>';ck.querySelector('span').textContent=L('Picture fades to black too','Gambar pun pudar ke hitam');const ci=ck.querySelector('input');ci.checked=c.fadeVid!==false;ci.onchange=()=>{snap();c.fadeVid=ci.checked;changed();};s.b.append(ck);}}
function fxSheet(i){const c=ED.p.clips[i],s=sheet(L('Moving effect','Efek bergerak'));pills(s.b,ED2T.EFFECTS.map(k=>[k,FX_N(k)]),()=>c.fx,v=>{snap();c.fx=v;changed();});}
function filterSheet(i){const c=ED.p.clips[i],s=sheet(L('Filter','Filter'));const opts=[['std',t('l_std')]].concat((typeof LOOKS!=='undefined'?LOOKS:[]).filter(l=>l.id!=='std').map(l=>[l.id,t('l_'+l.id)]));
  pills(s.b,opts,()=>c.look,v=>{snap();c.look=v;changed();});const all=$e('button','e2b',L('Use on all clips','Guna pada semua klip'));all.onclick=()=>{snap();ED.p.clips.forEach(x=>x.look=c.look);changed();toastE(L('Filter on all clips','Filter pada semua klip'));};s.b.append(all);}
function adjustSheet(i){const c=ED.p.clips[i],s=sheet(L('Adjust','Laras'));let first=true;const f=k=>v=>{if(first){snap();first=false;}c[k]=v/100;paint();};const sh=v=>(v>0?'+':'')+v;
  slider(s.b,L('Brightness','Kecerahan'),Math.round(c.bri*100),-50,50,1,f('bri'),sh);slider(s.b,L('Contrast','Kontras'),Math.round(c.con*100),-50,50,1,f('con'),sh);slider(s.b,L('Colour','Warna'),Math.round(c.sat*100),-60,60,1,f('sat'),sh);
  const rs=$e('button','e2b',L('Reset','Set semula'));rs.onclick=()=>{snap();c.bri=c.con=c.sat=0;s.close();changed();};s.b.append(rs);s.w.onclose=()=>changed();}
function transSheet(i){const c=ED.p.clips[i],s=sheet(L('Switch effect','Kesan tukar'));pills(s.b,ED2T.TRANS.map(k=>[k,TR_N(k)]),()=>c.trans,v=>{snap();c.trans=v;changed();drawTl();ED.seek(Math.max(0,ED.start(i)-0.6));ED.play();setTimeout(()=>{if(ED.playing)ED.pause();},1400);});
  const all=$e('button','e2b',L('Use on all joins','Guna pada semua sambungan'));all.onclick=()=>{snap();ED.p.clips.forEach((x,k)=>{if(k)x.trans=c.trans;});changed();drawTl();};s.b.append(all);}
function kfSheet(i){const c=ED.p.clips[i],s=sheet('Keyframe');hint(s.b,L('Move the line to a moment, set size and position, tap Add point. The picture moves smoothly between points.','Alih garis ke satu saat, set saiz dan kedudukan, tekan Tambah titik. Gambar bergerak lancar antara titik.'));
  const local=()=>Math.max(0,Math.min(ED.clipDur(c)-0.01,ED.t-ED.start(i)));const cur=()=>ED.kfAt(ED.kfParse(c.kf),local())||{t:local(),s:1,x:0,y:0};let k=cur();
  const put=()=>{c.kf=ED.kfPut(c.kf,{t:local(),s:k.s,x:k.x,y:k.y});paint();};let first=true;const sn=()=>{if(first){snap();first=false;}};
  slider(s.b,L('Size','Saiz'),Math.round(k.s*100),50,300,5,v=>{sn();k.s=v/100;put();},v=>v+'%');slider(s.b,L('Left / right','Kiri / kanan'),Math.round(k.x*100),-50,50,1,v=>{sn();k.x=v/100;put();});slider(s.b,L('Up / down','Atas / bawah'),Math.round(k.y*100),-50,50,1,v=>{sn();k.y=v/100;put();});
  const r=$e('div','e2pills');const add=$e('button','on',L('Add point here','Tambah titik di sini'));add.onclick=()=>{sn();put();toastE(L('Point added','Titik ditambah'));};const del=$e('button','',L('Remove point','Buang titik'));del.onclick=()=>{snap();c.kf=ED.kfDrop(c.kf,local());paint();};
  const clr=$e('button','',L('Clear all','Kosongkan'));clr.onclick=()=>{snap();c.kf='';s.close();changed();};r.append(add,del,clr);s.b.append(r);s.w.onclose=()=>changed();}
function layerKf(l){const s=sheet('Keyframe');hint(s.b,L('Drag the item on the picture at different moments and tap Add point.','Tarik item pada gambar pada masa berlainan dan tekan Tambah titik.'));
  const r=$e('div','e2pills');const add=$e('button','on',L('Add point here','Tambah titik di sini'));add.onclick=()=>{snap();l.kf=ED.kfPut(l.kf,{t:Math.max(0,ED.t-l.s),s:l.scale,x:l.x-0.5,y:l.y-0.5});changed();toastE(L('Point added','Titik ditambah'));};
  const clr=$e('button','',L('Clear all','Kosongkan'));clr.onclick=()=>{snap();l.kf='';s.close();changed();};r.append(add,clr);s.b.append(r);}
async function steady(i){const c=ED.p.clips[i];if(c.stab){snap();c.stab='';c._stabArr=null;changed();toastE(L('Steady off','Stabil ditutup'));return;}
  const b=busy(L('Making it steady…','Menstabilkan…'));try{snap();await ED.makeSteady(c,p=>b.set(p));b.close();changed();toastE(L('Shaking reduced','Goyangan dikurangkan'));}catch(e){b.close();toastE(L('Could not make it steady','Tidak dapat distabilkan'));}}
async function reverse(i){const c=ED.p.clips[i];if(c.rev){snap();c.rev=false;c._frames=null;changed();return;}if(c.outS-c.inS>10.5){toastE(L('Works on parts up to 10s. Split first.','Untuk bahagian hingga 10s. Belah dulu.'),3500);return;}
  const b=busy(L('Reversing…','Menterbalikkan…'));try{snap();await ED.makeReverse(c,false,p=>b.set(p));c.rev=true;b.close();changed();toastE(L('Plays backwards now','Main terbalik sekarang'));}catch(e){b.close();toastE(L('Could not reverse','Tidak dapat diterbalikkan'));}}
function bgSheet(i){const c=ED.p.clips[i],s=sheet(L('Remove background','Buang latar'));hint(s.b,L('Keeps the person and changes what is behind (needs internet the first time).','Kekalkan orang dan tukar latar belakang (perlu internet kali pertama).'));
  const opts=[['',L('Off','Tutup')],['blur',L('Blur','Kabur')],['#111111',L('Black','Hitam')],['#ffffff',L('White','Putih')],['#00b140',L('Green','Hijau')],['#1e5ba8',L('Blue','Biru')]].concat((window.PMC_BG?PMC_BG.list:[]).map(n=>['img:'+n,t('bgi_'+n)]));
  pills(s.b,opts,()=>c.bg||'',async v=>{snap();c.bg=v;if(v&&!window._edSeg){const b=busy(L('Loading the AI…','Memuatkan AI…'));b.set(0.3);try{await needSeg();}catch(e){toastE(L('AI could not load. Check internet.','AI tidak dapat dimuat. Semak internet.'));c.bg='';}b.close();}changed();});}
function keySheet(l){const s=sheet(L('Green screen','Skrin hijau'));hint(s.b,L('Makes one colour of the top video see-through.','Jadikan satu warna video atas lut sinar.'));
  pills(s.b,[[0,L('Off','Tutup')],[0x00b140,L('Green','Hijau')],[0x0047bb,L('Blue','Biru')],[0xffffff,L('White','Putih')],[0x000000+1,L('Black','Hitam')]],()=>l.key,v=>{snap();l.key=v;changed();});
  slider(s.b,L('How much','Sejauh mana'),Math.round((l.keyTol||0.12)*100),4,40,1,v=>{l.keyTol=v/100;paint();},v=>v);s.w.onclose=()=>changed();}
function formatSheet(){const s=sheet('Format');pills(s.b,[['9:16','9:16'],['16:9','16:9'],['1:1','1:1'],['4:5','4:5']],()=>({'1080x1920':'9:16','1920x1080':'16:9','1080x1080':'1:1','1080x1350':'4:5'})[ED.p.W+'x'+ED.p.H],v=>{snap();const [a,b]={'16:9':[1920,1080],'1:1':[1080,1080],'4:5':[1080,1350]}[v]||[1080,1920];ED.p.W=a;ED.p.H=b;ED.p.fixed=true;sizeStage();changed();});
  hint(s.b,L('Clips fit inside with black bars where needed.','Klip dimuatkan dengan jalur hitam jika perlu.'));}

/* ---------------- text, stickers, decorations ---------------- */
function newText(){snap();const l=ED.newLayer('text',ED.t,Math.min(ED.total(),ED.t+3));l.text=L('Your text','Teks anda');l.y=0.5;ED.p.layers.push(l);sel={k:'l',i:ED.p.layers.length-1};changed();textSheet(l,true);}
function textSheet(l,isNew){const s=sheet(L('Text','Teks'));const inp=$e('textarea','input');inp.rows=2;inp.value=isNew?'':l.text;inp.placeholder=L('Your text','Teks anda');inp.style.cssText='width:100%;font-size:16px;padding:10px;border-radius:12px;background:#0f0e0c;color:#fff;border:1px solid #2a2824';
  inp.oninput=()=>{l.text=inp.value||L('Your text','Teks anda');paint();};s.b.append(inp);
  try{s.b.append($e('b',null,L('Style','Gaya')),txStylePicker(l.style,l.font,l.col,v=>{l.style=v;paint();}));}catch(e){}
  try{s.b.append($e('b',null,L('Font','Fon')),txFontSel(l.font,v=>{l.font=v;paint();}));}catch(e){}
  try{s.b.append($e('b',null,L('Colour','Warna')),txSwatches(l.col,v=>{l.col=v;paint();}));}catch(e){}
  pills(s.b,ANIMS(),()=>l.anim,v=>{l.anim=v;paint();},L('Animation','Animasi'));
  const ok=$e('button','e2b gold','OK');ok.onclick=()=>s.close();s.b.append(ok);s.w.onclose=()=>{if(!l.text.trim())l.text=L('Your text','Teks anda');changed();};setTimeout(()=>inp.focus(),200);}
function stickerSheet(){const s=sheet(L('Stickers','Stiker'));const g=$e('div','e2grid');STICKERS.forEach(e=>{const b=$e('button',null,e);b.onclick=()=>{snap();const l=ED.newLayer('sticker',ED.t,Math.min(ED.total(),ED.t+3));l.text=e;l.y=0.35;l.x=0.7;ED.p.layers.push(l);sel={k:'l',i:ED.p.layers.length-1};s.close();changed();};g.append(b);});s.b.append(g);hint(s.b,L('Then drag it on the picture.','Kemudian tarik pada gambar.'));}
function decoSheet(edit){const s=sheet(L('Decorations','Hiasan'));const g=$e('div','e2grid');ED.DECO.forEach(k=>{const b=$e('button');b.innerHTML='<div></div><small style="font-size:10px;display:block"></small>';b.firstChild.textContent=ED.decoIcon(k);b.lastChild.textContent=ED.decoName(k);
  b.onclick=()=>{snap();if(edit){edit.text=k;}else{const l=ED.newLayer('deco',ED.t,Math.min(ED.total(),ED.t+5));l.text=k;l.anim='none';ED.p.layers.push(l);sel={k:'l',i:ED.p.layers.length-1};}s.close();changed();};g.append(b);});s.b.append(g);}

/* ---------------- sound ---------------- */
let prevSrc=null;function stopPrev(){try{prevSrc&&prevSrc.stop();}catch(e){}prevSrc=null;try{prevSrc&&prevSrc.pause&&prevSrc.pause();}catch(e){}}
function playBuf(buf){stopPrev();const A=ED.ac(),s=A.createBufferSource();s.buffer=buf;s.connect(A.destination);s.start();s.stop(A.currentTime+8);prevSrc=s;}
function musicSheet(){const s=sheet(L('Music','Muzik'));s.w.onclose=stopPrev;
  hint(s.b,L('Our own songs, free to use. Tap ▶ to listen, + to add.','Lagu kami sendiri, bebas digunakan. Tekan ▶ untuk dengar, + untuk tambah.'));
  const list=$e('div');list.style.cssText='display:flex;flex-direction:column;gap:6px';s.b.append(list);
  const row=(name,onPlay,onAdd)=>{const r=$e('div');r.style.cssText='display:flex;align-items:center;gap:8px;padding:8px;border-radius:12px;background:#22201c';const p=$e('button','e2b','▶');p.onclick=onPlay;const n=$e('b',null,name);n.style.flex='1';const a=$e('button','e2b gold','+');a.onclick=onAdd;r.append(p,n,a);list.append(r);};
  ED.SONGS.forEach(([id,en,ms])=>row('♪ '+(MS()?ms:en),()=>playBuf(ED.songBuf(id)),()=>{snap();ED.p.sounds=ED.p.sounds.filter(x=>x.kind!=='song');const so=ED.newSound('song',0,ED.total());so.song=id;so.vol=0.7;ED.p.sounds.push(so);s.close();changed();drawTl();toastE(L('Music added','Muzik ditambah'));}));
  const own=$e('button','e2b',L('🎵 My own music file','🎵 Fail muzik saya'));own.onclick=()=>pickFile('audio/*',false,async fs=>{const m=await ED.addMedia(fs[0],'audio');snap();const so=ED.newSound('music',0,ED.total());so.media=m.key;so.text=fs[0].name.replace(/\.[^.]+$/,'');so.vol=0.7;ED.p.sounds.push(so);s.close();changed();drawTl();});s.b.append(own);
  hint(s.b,L('Use music you have rights to.','Guna muzik yang anda ada hak.'));
  if(window.PMC&&PMC.musicList&&PMC.user)PMC.musicList().then(ls=>{if(!ls.length)return;s.b.append($e('b',null,L('More songs','Lagu lain')));const l2=$e('div');l2.style.cssText='display:flex;flex-direction:column;gap:6px';s.b.append(l2);
    ls.forEach(sg0=>{const get=async()=>{const k='srv_'+sg0.id;if(ED.media[k])return ED.media[k];const b=busy(L('Downloading…','Memuat turun…'));const parts=[];for(let i=0;i<(sg0.parts||1);i++){b.set(i/(sg0.parts||1));const d=await PMC.musicPart(sg0.id,i);if(!d)throw new Error('missing');parts.push(Uint8Array.from(atob(d),ch=>ch.charCodeAt(0)));}b.close();
        const blob=new Blob(parts,{type:'audio/'+(sg0.ext==='mp3'?'mpeg':sg0.ext||'mpeg')});const m=await ED.addMedia(blob,'audio');return m;};
      const r=$e('div');r.style.cssText='display:flex;align-items:center;gap:8px;padding:8px;border-radius:12px;background:#22201c';const p=$e('button','e2b','▶');p.onclick=async()=>{try{const m=await get();const b2=await ED.bufOf(m.key);if(b2)playBuf(b2);}catch(e){toastE(L('Could not load','Tidak dapat dimuat'));}};
      const n=$e('b',null,'♪ '+sg0.name);n.style.flex='1';const a=$e('button','e2b gold','+');a.onclick=async()=>{try{const m=await get();snap();const so=ED.newSound('music',0,ED.total());so.media=m.key;so.text=sg0.name;so.vol=0.7;ED.p.sounds.push(so);s.close();changed();drawTl();}catch(e){toastE(L('Could not load','Tidak dapat dimuat'));}};r.append(p,n,a);l2.append(r);});}).catch(()=>{});}
function sfxSheet(){const s=sheet(L('Sound FX','Kesan bunyi'));hint(s.b,L('Tap to add at the line. Hold to listen.','Tekan untuk tambah di garisan.'));const names={whoosh:'Whoosh',ding:'Ding',pop:'Pop',clap:L('Applause','Tepukan'),cash:'Cha-ching',drum:L('Drum roll','Gendang'),wow:'Uwahh!',ooh:'Ooooh',laugh:'Haha',boom:'Boom',rise:L('Riser','Naik'),drop:'Bass drop',glitch:'Glitch',tada:'Ta-da!',fail:L('Fail','Gagal'),swipe:'Swipe',boing:'Boing',shutter:L('Camera','Kamera'),magic:'Magic',airhorn:'Air horn'};
  const r=$e('div','e2pills');(typeof SFX!=='undefined'?SFX:['whoosh','ding','pop','clap','cash','drum']).forEach(k=>{const b=$e('button',null,'🔔 '+(names[k]||k));b.onclick=()=>{try{const A=ED.ac();sfxPlay(A,A.destination,k,A.currentTime+0.02,1);}catch(e){}snap();const so=ED.newSound('sfx',ED.t,Math.min(ED.total(),ED.t+((typeof SFXD!=='undefined'&&SFXD[k])||0.9)));so.sfx=k;ED.p.sounds.push(so);changed();drawTl();};r.append(b);});s.b.append(r);}
function voiceSheet(edit){if(!window.PMC||!PMC.user){toastE(L('Please log in first','Sila log masuk dahulu'));return;}const s=sheet(L('AI voice','Suara AI'));const inp=$e('textarea','input');inp.rows=3;inp.value=edit?edit.text:'';inp.placeholder=L('Type what the voice should say…','Taip apa yang suara patut sebut…');inp.style.cssText='width:100%;font-size:16px;padding:10px;border-radius:12px;background:#0f0e0c;color:#fff;border:1px solid #2a2824';s.b.append(inp);
  let voice='ms-F';pills(s.b,[['ms-F',L('Malay — woman','Melayu — wanita')],['ms-M',L('Malay — man','Melayu — lelaki')],['en-F',L('English — woman','Inggeris — wanita')],['en-M',L('English — man','Inggeris — lelaki')]],()=>voice,v=>voice=v);
  const go=$e('button','e2b gold',L('Make voice','Buat suara'));go.onclick=async()=>{const txt=inp.value.trim();if(!txt){toastE(L('Type something first','Taip sesuatu dulu'));return;}go.disabled=true;go.textContent=L('Making voice…','Membuat suara…');
    try{const r=await PMC.tts({text:txt,voice,rate:1});const bytes=Uint8Array.from(atob(r.audio),c=>c.charCodeAt(0));const m=await ED.addMedia(new Blob([bytes],{type:'audio/mpeg'}),'audio');const b=await ED.bufOf(m.key);snap();
      if(edit){edit.media=m.key;edit.text=txt;edit.e=edit.s+(b?b.duration:3);}else{const so=ED.newSound('voice',ED.t,Math.min(ED.total(),ED.t+(b?b.duration:3)));so.media=m.key;so.text=txt;so.fade=false;ED.p.sounds.push(so);}s.close();changed();drawTl();toastE(L('AI voice added','Suara AI ditambah'));}
    catch(e){toastE(e&&e.message||L('Could not make the voice','Tidak dapat membuat suara'),4000);go.disabled=false;go.textContent=L('Make voice','Buat suara');}};s.b.append(go);}
function recSheet(){const s=sheet(L('Record voice','Rakam suara'));hint(s.b,L('Recording starts at the line and the video plays so you can talk over it. Use earphones.','Rakaman mula di garisan dan video dimainkan supaya anda boleh bercakap. Guna fon telinga.'));
  const go=$e('button','e2b gold',L('● Start recording','● Mula rakam'));s.b.append(go);let mr=null,st0=0,chunks=[],stream=null;
  go.onclick=async()=>{if(mr){mr.stop();return;}try{stream=await navigator.mediaDevices.getUserMedia({audio:{echoCancellation:true,noiseSuppression:true}});}catch(e){toastE(L('Allow the microphone','Benarkan mikrofon'));return;}
    chunks=[];mr=new MediaRecorder(stream);mr.ondataavailable=e=>e.data.size&&chunks.push(e.data);st0=ED.t;const keepVol=ED.p.origVol;
    mr.onstop=async()=>{stream.getTracks().forEach(x=>x.stop());ED.pause();ED.p.origVol=keepVol;const blob=new Blob(chunks,{type:mr.mimeType||'audio/webm'});const m=await ED.addMedia(blob,'audio');const b=await ED.bufOf(m.key);snap();
      const so=ED.newSound('voice',st0,Math.min(ED.total(),st0+(b?b.duration:ED.t-st0)));so.media=m.key;so.fade=false;ED.p.sounds.push(so);s.close();changed();drawTl();toastE(L('Voice added','Suara ditambah'));};
    mr.start();go.textContent=L('■ Stop','■ Henti');ED.play();};s.w.onclose=()=>{if(mr&&mr.state==='recording')mr.stop();};}
async function beatSheet(so){const buf=so.kind==='song'?ED.songBuf(so.song):await ED.bufOf(so.media);if(!buf){toastE(L('Could not read the music','Tidak dapat membaca muzik'));return;}
  const r=so.kind==='song'?{beat:60/ED2T.SONG_BPM[so.song],off:0}:await ED.beats(buf);const s=sheet(L('Cut to the beat','Potong ikut rentak'));hint(s.b,L('Each clip becomes a set number of beats long, so every change lands on the beat.','Setiap klip jadi beberapa ketukan, jadi setiap pertukaran jatuh tepat pada rentak.'));
  pills(s.b,[[1,'1'],[2,'2'],[4,'4'],[8,'8']].map(([v,l])=>[v,l+' '+L('beats','ketukan')]),()=>0,n=>{snap();const d=r.beat*n;ED.p.clips.forEach(c=>{const want=d*c.speed;if(c.kind==='video'){const m=ED.media[c.media],mx=(m&&m.dur)||c.outS;c.outS=Math.min(mx,c.inS+want);}else{c.inS=0;c.outS=want;}});
    so.s=0;so.off=r.off;so.e=ED.total();s.close();changed();drawTl();toastE(L('Clips cut to the beat','Klip dipotong ikut rentak'));});}

/* ---------------- templates ---------------- */
function covFor(it,w,h){const c=document.createElement('canvas');c.width=w;c.height=h;const g=c.getContext('2d');let hk=0;for(const ch of String(it.id||it.name))hk=(hk*31+ch.charCodeAt(0))>>>0;try{g.drawImage(DemoArt.draw(it.j.cat||'life',hk%6,w,h),0,0);}catch(e){g.fillStyle='#333';g.fillRect(0,0,w,h);}
  g.fillStyle='rgba(0,0,0,.25)';g.fillRect(0,0,w,h);const ls=(it.j.layers||[]).filter(l=>(l.kind||'text')==='text');if(ls.length){const l=ls[0];try{const o={txt:l.text,font:l.font||'bricolage',col:l.col||'white',style:l.style||'boxword',size:7*(l.scale||1)*1.1,cs:'asis',maxW:0.9};const Ly=txLayout(g,o,w,h);txPaint(g,Ly,w/2,Math.min(h*0.42,(l.y||0.4)*h)-Ly.lines.length*Ly.lh/2,o,1,3);}catch(e){}}return c;}
async function templateSheet(fromHome){const s=sheet(L('Templates','Templat'),true);
  if(ED.p.clips.length&&!ED.p.clips.some(c=>c.slot)){const r=$e('div','e2pills');const sv=$e('button','',L('💾 Save mine','💾 Simpan saya'));sv.onclick=()=>saveMine();const sh=$e('button','on',L('🌍 Share','🌍 Kongsi'));sh.onclick=()=>shareTpl();r.append(sv,sh);s.b.append(r);}
  const q=$e('input','input');q.placeholder='🔍  '+L('Search templates','Cari templat');q.style.cssText='width:100%;padding:10px 12px;border-radius:12px;background:#0f0e0c;color:#fff;border:1px solid #2a2824;font-size:15px';s.b.append(q);
  const tabs=['foryou','community','mine'].concat(ED2T.CATS.slice(1));const tn=k=>({foryou:L('For you','Untuk anda'),community:L('Community','Komuniti'),mine:L('Mine','Saya')})[k]||ED2T.catName(k);
  let tab='foryou';const tr=$e('div','e2pills');s.b.append(tr);const grid=$e('div','e2cards');s.b.append(grid);
  const built=ED2T.builtin().map(it=>({it,user:'promulticam',uses:-1}));let server=[],shared=[],mine=[];
  const card=g=>{const c=$e('div','e2card');const cv=$e('div','cv');const im=covFor(g.it,180,320);cv.append(im);const secs=(g.it.j.slots||[]).reduce((a,x)=>a+(x.dur||2),0);
    const tag=$e('span','tag',(g.uses>=0?'✂ '+g.uses+'   ':'')+(g.it.j.music?'🎵 ':'')+(g.it.j.slots||[]).length+' · '+Math.round(secs)+'s');cv.append(tag);c.append(cv,$e('b',null,g.it.name),$e('span',null,'@'+g.user));
    c.onclick=()=>previewTpl(g.it,()=>{if(!isPro()){s.close();openPro();return;}s.done=true;s.close();if(g.sharedId)PMC.tplUsed(g.sharedId);applyTpl(g.it);});
    if(g.del)c.oncontextmenu=e=>{e.preventDefault();if(confirm(L('Delete this template?','Padam templat ini?')))g.del().then(()=>c.remove()).catch(()=>{});};return c;};
  const show=()=>{[...tr.children].forEach((b,j)=>b.classList.toggle('on',tabs[j]===tab));const qq=q.value.trim().toLowerCase();
    const list=(tab==='foryou'?shared.concat(server,built):tab==='community'?shared.concat(server):tab==='mine'?mine:shared.concat(server,built).filter(g=>(g.it.j.cat||'life')===tab)).filter(g=>!qq||g.it.name.toLowerCase().includes(qq)||g.user.includes(qq));
    grid.innerHTML='';if(!list.length){grid.append($e('div','e2hint',tab==='mine'?L('Save or share an edit to see it here','Simpan atau kongsi suntingan untuk lihat di sini'):L('Nothing here yet','Belum ada')));return;}list.forEach(g=>grid.append(card(g)));};
  tabs.forEach(k=>{const b=$e('button',null,tn(k));b.onclick=()=>{tab=k;show();};tr.append(b);});q.oninput=show;show();
  s.w.onclose=()=>{if(!s.done&&!ED.p.clips.length)close(true);};
  if(window.PMC&&PMC.user){try{const [a,b,c]=await Promise.all([PMC.tplServer().catch(()=>[]),PMC.tplShared().catch(()=>[]),PMC.tplMine().catch(()=>[])]);
    server=a.map(d=>{try{return {it:{id:'s_'+d.id,name:d.name,j:JSON.parse(d.json),kind:'server'},user:'promulticam',uses:-1};}catch(e){return null;}}).filter(Boolean);
    shared=b.map(d=>{try{const j=JSON.parse(d.json);if(d.cat&&!j.cat)j.cat=d.cat;return {it:{id:'c_'+d.id,name:d.name,j,kind:'shared'},user:d.user||'',uses:d.uses||0,sharedId:d.id,del:(isAdminU()||d.uid===PMC.user.uid)?()=>PMC.tplDelShared(d.id):null};}catch(e){return null;}}).filter(Boolean);
    mine=c.map(d=>{try{const j=JSON.parse(d.json);return {it:{id:'m_'+d.id,name:j.name||d.file,j,kind:'mine'},user:L('me','saya'),uses:-1,del:()=>PMC.tplDelMine(d.id)};}catch(e){return null;}}).filter(Boolean);show();}catch(e){}}}
function isAdminU(){try{return PMC.isAdmin();}catch(e){return false;}}
function previewTpl(it,onUse){const j=it.j,a=j.slots||[],n=Math.max(1,a.length),W=360,H=Math.round(360*(j.H||1920)/(j.W||1080));const pics=[...Array(n)].map((_,k)=>DemoArt.draw(j.cat||'life',k,W,H));
  const durs=a.map(x=>x.dur||2),total=durs.reduce((x,y)=>x+y,0)||2,lays=(j.layers||[]).map(o=>Object.assign(ED.newLayer(o.kind||'text',(o.s||0)/1e6,(o.e||0)/1e6),{text:o.text||'',style:o.style||'boxword',col:o.col||'white',anim:o.anim||'pop',x:o.x??0.5,y:o.y??0.78,font:o.font||'bricolage',scale:o.scale||1,kf:o.kf||''}));
  const s=sheet(it.name,true);const c=$e('canvas');c.width=W;c.height=H;c.style.cssText='flex:1;min-height:0;width:100%;object-fit:contain';s.b.append(c);hint(s.b,L('Example pictures — put in your own videos and photos after.','Gambar contoh — masukkan video dan gambar anda sendiri selepas ini.'));
  {const r=$e('div');r.style.cssText='display:flex;gap:6px;overflow-x:auto;padding:2px 0 6px;flex-shrink:0';a.forEach((o,k)=>{const v=ED.slotKind(o,j)==='video';const b=$e('span',null,(k+1)+' '+(v?'🎬 '+L('Video','Video'):'📷 '+L('Photo','Gambar'))+' · '+(Math.round((o.dur||2)*10)/10)+'s');b.style.cssText='flex-shrink:0;padding:5px 9px;border-radius:999px;font-size:12px;font-weight:700;border:1px solid '+(v?'#5aa0e0':'#d9b44a')+';color:'+(v?'#8cc4f5':'#e9c86a');r.append(b);});s.b.append(r);}
  const use=$e('button','e2b gold',isPro()?L('Use this template','Guna templat ini'):'👑 '+L('Use this template (Pro)','Guna templat ini (Pro)'));use.onclick=()=>{s.close();onUse();};s.b.append(use);
  const g=c.getContext('2d'),t0=performance.now();let alive=true,src=null;
  const loop=()=>{if(!alive)return;const tt=((performance.now()-t0)/1000)%total;let k=0,acc=0;while(k<n-1&&tt>=acc+durs[k]){acc+=durs[k];k++;}const q=(tt-acc)/durs[k],sl=a[k]||{};
    const st=ED.fxState(sl.fx||'none',k?sl.trans||'none':'none',a[k+1]?a[k+1].trans||'none':'none',tt-acc,durs[k],sl.fi||0,sl.fo||0);
    g.save();g.fillStyle='#000';g.fillRect(0,0,W,H);g.translate(W/2+st.tx*W,H/2+st.ty*H);g.rotate(st.rot*Math.PI/180);g.scale(st.s,st.s);const f=ED.lookF(sl.look||'std');if(f)g.filter=f;g.drawImage(pics[k],-W/2,-H/2,W,H);g.restore();
    if(st.dark>0)g.fillStyle=`rgba(0,0,0,${Math.min(1,st.dark)})`,g.fillRect(0,0,W,H);if(st.white>0)g.fillStyle=`rgba(255,255,255,${Math.min(1,st.white)})`,g.fillRect(0,0,W,H);
    lays.forEach(l=>{if(tt>=l.s&&tt<l.e)ED.drawLayer(g,l,tt,W,H);});requestAnimationFrame(loop);};loop();
  if(j.music){try{const A=ED.ac();src=A.createBufferSource();src.buffer=ED.songBuf(j.music);src.loop=true;const gg=A.createGain();gg.gain.value=0.7;src.connect(gg);gg.connect(A.destination);src.start();}catch(e){}}
  s.w.onclose=()=>{alive=false;try{src&&src.stop();}catch(e){}};}
function applyTpl(it,files){const j=it.j;snap();const p=ED.p;p.W=j.W||1080;p.H=j.H||1920;p.fixed=true;p.cat=j.cat||'life';
  const mk=async()=>{const clips=[];const a=j.slots||[];for(let k=0;k<a.length;k++){const o=a[k];const cc=DemoArt.draw(p.cat,k,540,Math.round(540*p.H/p.W));const blob=await new Promise(r=>cc.toBlob(r,'image/jpeg',0.85));const m=await ED.addMedia(blob,'image');
      const c=ED.newClip(m.key,'image',0,(o.dur||2)*(o.speed||1),(o.dur||2));Object.assign(c,{slot:{cat:p.cat,k,kind:ED.slotKind(o,j)},fx:o.fx||'none',trans:k?o.trans||'none':'none',look:o.look||'std',fi:o.fi||0,fo:o.fo||0,speed:o.speed||1,bri:o.bri||0,con:o.con||0,sat:o.sat||0,blur:!!o.blur,kf:o.kf||'',dn:!!o.dn,fill:true});clips.push(c);}
    p.clips=clips;p.layers=(j.layers||[]).map(o=>Object.assign(ED.newLayer(o.kind||'text',(o.s||0)/1e6,(o.e||0)/1e6),{text:o.text||'',style:o.style||'boxword',col:o.col||'white',anim:o.anim||'pop',x:o.x??0.5,y:o.y??0.78,font:o.font||'bricolage',scale:o.scale||1,kf:o.kf||''}));
    p.sounds=(j.sounds||[]).map(o=>Object.assign(ED.newSound('sfx',(o.s||0)/1e6,(o.e||0)/1e6),{sfx:o.sfx||'ding',vol:o.vol||1}));
    if(j.music){const so=ED.newSound('song',0,ED.total());so.song=j.music;so.vol=0.7;p.sounds.push(so);}
    sel={k:'none',i:-1};ED.t=0;sizeStage();changed();drawTl();
    if(files&&files.length){for(const f of files){const i=ED.p.clips.findIndex(c=>c.slot);if(i<0)break;await replaceAt(i,f);}changed();drawTl();toastE(L('Your parts are in the template — tap Save','Bahagian anda dah masuk dalam template — tekan Simpan'),4000);}
    else toastE(L('Tap each box (or Fill all) to put in your videos and photos','Tekan setiap kotak (atau Isi semua) untuk letak video dan gambar anda'),4000);};
  const b=busy(L('Opening the template…','Membuka templat…'));b.set(0.4);mk().then(()=>b.close(),()=>b.close());}
function tplName(cb){const n=prompt(L('Template name','Nama templat'),'');if(n&&n.trim())cb(n.trim().slice(0,40));}
function saveMine(){if(!window.PMC||!PMC.user){toastE(L('Please log in first','Sila log masuk dahulu'));return;}tplName(async n=>{try{await PMC.tplSaveMine(JSON.stringify(ED2T.fromProject(n,ED.p)));toastE(L('Template saved','Templat disimpan'));}catch(e){toastE(L('Could not save','Gagal disimpan'));}});}
function shareTpl(){if(!window.PMC||!PMC.user){toastE(L('Please log in first','Sila log masuk dahulu'));return;}
  PMC.uname().then(un=>{if(!un){toastE(L('Set your user name first (💬 chat on the home page)','Tetapkan nama pengguna dulu (💬 sembang di muka depan)'),4000);return;}
    tplName(n=>{const s=sheet(L('Group','Kumpulan'));pills(s.b,ED2T.CATS.slice(1).map(k=>[k,ED2T.catName(k)]),()=>'',async cat=>{s.close();const b=busy(L('Sharing…','Berkongsi…'));b.set(0.4);
      try{const cc=document.createElement('canvas');cc.width=360;cc.height=Math.round(360*ED.p.H/ED.p.W);ED.draw(cc.getContext('2d'),Math.min(1,ED.total()/2),cc.width,cc.height);const cover=cc.toDataURL('image/jpeg',0.7).split(',')[1];
        await PMC.tplShare(n,un,cat,JSON.stringify(ED2T.fromProject(n,ED.p)),cover);b.close();toastE(L('Shared with everyone 🌍','Dikongsi kepada semua 🌍'));}catch(e){b.close();toastE(L('Could not share','Gagal dikongsi'));}});});});}

/* ---------------- saving ---------------- */
function saveSheet(){if(!ED.p.clips.length)return;if(ED.p.clips.some(c=>c.slot)){toastE(L('Choose a video or photo for every box first','Pilih video atau gambar untuk semua kotak dulu'),3500);return;}
  ED.pause();const b=busy(L('Making the video… keep this screen open','Membuat video… biarkan skrin ini terbuka'));const cancel=$e('button','e2b',L('Cancel','Batal'));cancel.onclick=()=>{ED.cancelExport=true;};b.s.b.append(cancel);
  ED.export(p=>b.set(p,Math.round(p*100)+'%')).then(async blob=>{if(!blob){b.close();return;}b.set(1,L('Saving…','Menyimpan…'));
    const ext=blob.type.includes('mp4')?'mp4':'webm';let nm='Edit';try{nm=(typeof fileBase==='function'?fileBase():'')||'Edit';}catch(e){}const name=`${nm}_edit_${(typeof stamp==='function'?stamp():Date.now())}.${ext}`;
    try{await importOne(new File([blob],name,{type:blob.type}),name);}catch(e){}b.close();try{listSaved('files');}catch(e){}
    const s=sheet(L('Video saved','Video disimpan'));hint(s.b,L('It is in Videos. You can save it to the phone or share it.','Ia ada dalam Videos. Anda boleh simpan ke telefon atau kongsi.'));
    const r=$e('div','e2pills');const sv=$e('button','on',L('Save to Phone','Simpan ke telefon'));sv.onclick=()=>{try{saveToPhone(blob,name);}catch(e){}};const sh=$e('button','',L('Share','Kongsi'));sh.onclick=async()=>{try{const f=new File([blob],name,{type:blob.type});if(navigator.canShare&&navigator.canShare({files:[f]}))await navigator.share({files:[f]});else saveToPhone(blob,name);}catch(e){}};r.append(sv,sh);s.b.append(r);
  }).catch(e=>{b.close();toastE(L('Could not make the video. Try again.','Tidak dapat membuat video. Cuba lagi.'),4000);});}

/* ---------------- open / close ---------------- */
async function open(opts){opts=opts||{};if(!isPro()&&!opts.tpl&&!opts.fill){openPro();return;}build();try{if(typeof closeSheet==='function')closeSheet('filesSheet');}catch(e){}
  ED.freeVids();undo=[];redo=[];sel={k:'none',i:-1};ED.t=0;
  if(opts.draft){ED.p=opts.draft;root.classList.add('show');const b=busy(L('Opening…','Membuka…'));b.set(0.4);await ED.openDraft(opts.draft);b.close();}
  else{ED.p={id:'p'+ED.uid(),name:'',W:1080,H:1920,origVol:1,clips:[],layers:[],sounds:[],at:Date.now()};root.classList.add('show');}
  root.querySelector('.ttl').textContent=L('Editor','Editor');
  if(opts.blob){const b=busy(L('Opening…','Membuka…'));b.set(0.3);const m=await ED.addMedia(opts.blob,'video');b.close();if(m.dur>0){ED.p.clips.push(ED.newClip(m.key,'video',0,m.dur,m.dur));if(m.w>m.h){ED.p.W=1920;ED.p.H=1080;}}}
  if(opts.files&&opts.files.length){const b=busy(L('Adding…','Menambah…'));for(let k=0;k<opts.files.length;k++){b.set(k/opts.files.length);const c=await clipFromFile(opts.files[k]);if(c)ED.p.clips.push(c);}b.close();
    const m=ED.p.clips[0]&&ED.media[ED.p.clips[0].media];if(m&&m.w>m.h){ED.p.W=1920;ED.p.H=1080;}}
  try{if(!logoImg&&lsGet('pmc_logo',''))setLogo(lsGet('pmc_logo',''));}catch(e){}
  ED.prepare();setTimeout(()=>{sizeStage();ED.seek(0);refreshTools();drawTl();showTime();},50);
  if(opts.fill){applyTpl(opts.fill.it,opts.fill.files);return;}
  if(opts.tpl)templateSheet(true);else if(!ED.p.clips.length)addMedia(true);}
function close(force){ED.pause();if(!force&&dirty&&ED.p&&ED.p.clips.length){ED.saveDraft();toastE(L('Draft kept — open it from Videos → Drafts','Draf disimpan — buka dari Videos → Draf'),3500);}
  root.classList.remove('show');ED.freeVids();dirty=false;}
async function draftsSheet(){const ds=await ED.drafts();const s=sheet(L('Drafts','Draf'));if(!ds.length){hint(s.b,L('No drafts yet. Edits you close are kept here.','Belum ada draf. Suntingan yang ditutup disimpan di sini.'));return;}
  ds.forEach(p=>{const r=$e('div');r.style.cssText='display:flex;align-items:center;gap:8px;padding:10px;border-radius:12px;background:#22201c';const n=$e('b',null,(p.name||L('Edit','Suntingan'))+' · '+p.clips.length+' '+L('clips','klip'));n.style.flex='1';
    const d=$e('span','e2hint',new Date(p.at||0).toLocaleString([], {day:'2-digit',month:'short',hour:'2-digit',minute:'2-digit'}));const o=$e('button','e2b gold',L('Open','Buka'));o.onclick=()=>{s.close();open({draft:p});};
    const x=$e('button','e2b','🗑');x.onclick=async()=>{if(confirm(L('Delete this draft?','Padam draf ini?'))){await ED.delDraft(p.id);r.remove();}};r.append(n,d,o,x);s.b.append(r);});}
ED.drawLayer=(g,l,t,W,H)=>{const keep=ED.rects;try{const fn=ED._layerDraw;fn&&fn(g,l,t,W,H);}finally{ED.rects=keep;}};
window.ED2={open,close,draftsSheet};
})();
