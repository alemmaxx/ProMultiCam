/* ProMultiCam editor (web) — the same editor as the app: clips on a timeline, text, stickers, decorations,
   brand, video on top, music, voice, sound effects, effects, keyframes, steady, green screen, remove background,
   templates. Core: project, media, drawing, sound, playing and saving. The screen is in ed2ui.js. */
(function(){
const MS=()=>typeof LANG!=='undefined'&&LANG==='ms';
const L=(en,ms)=>MS()?ms:en;
const ED=window.ED={L,ver:1};
const uid=()=>Date.now().toString(36)+Math.random().toString(36).slice(2,7);
ED.uid=uid;

/* ---------------- project ---------------- */
ED.newClip=(media,kind,inS,outS,dur)=>({id:uid(),media,kind,inS,outS,fileDur:dur||outS,speed:1,vol:1,look:'std',bri:0,con:0,sat:0,rot:0,mirror:false,trans:'none',fx:'none',fi:0,fo:0,fadeVid:true,fill:false,kf:'',stab:'',blur:false,dn:false,bg:'',rev:false,slot:null});
/* which kind each template box suits best: a photo (slow camera move, 2s or more) or a video (fast, moving, shaking, short) */
ED.slotKind=function(o,j){if(!o)return 'photo';if(o.media==='video'||o.media==='image'||o.media==='photo')return o.media==='video'?'video':'photo';
  const still=['zoomin','zoomout','panl','panr','none'].includes(o.fx||'none'),d=o.dur||2;
  if(j&&['slides','menu','greet'].some(k=>String(j.cat||'').includes(k)))return 'photo';
  return still&&d>=2&&(o.speed||1)===1?'photo':'video';};
ED.clipDur=c=>(c.outS-c.inS)/c.speed;
ED.total=()=>ED.p?ED.p.clips.reduce((a,c)=>a+ED.clipDur(c),0):0;
ED.start=i=>{let o=0;for(let k=0;k<i;k++)o+=ED.clipDur(ED.p.clips[k]);return o;};
ED.locate=t=>{let o=0;const cs=ED.p.clips;for(let i=0;i<cs.length;i++){const d=ED.clipDur(cs[i]);if(t<o+d||i===cs.length-1)return [i,Math.max(0,Math.min(d,t-o))];o+=d;}return [-1,0];};
ED.newLayer=(kind,s,e)=>({id:uid(),kind,s,e,text:'',font:'bricolage',col:'white',style:'boxword',anim:'pop',x:0.5,y:0.78,scale:1,media:'',ar:0.5625,vin:0,kf:'',key:0,keyTol:0.12});
ED.newSound=(kind,s,e)=>({id:uid(),kind,s,e,media:'',song:'',sfx:'ding',vol:1,fi:0.5,fo:0.5,fade:true,off:0,text:''});

/* ---------------- media (videos, photos, sounds) kept on this device ---------------- */
ED.media={};
async function edRoot(){const r=await navigator.storage.getDirectory();return r.getDirectoryHandle('ed2'+(window.pmcSfx?pmcSfx():''),{create:true});}
async function projDir(id,create=true){return (await edRoot()).getDirectoryHandle(id,{create});}
ED.addMedia=async function(blob,kind){
  const key='m'+uid();const url=URL.createObjectURL(blob);const m={key,blob,url,kind,w:0,h:0,dur:0};ED.media[key]=m;
  if(kind==='image'){await new Promise(r=>{const im=new Image();im.onload=()=>{m.w=im.naturalWidth;m.h=im.naturalHeight;m.img=im;r();};im.onerror=r;im.src=url;});}
  else if(kind==='video'){await new Promise(r=>{const v=document.createElement('video');v.preload='metadata';v.muted=true;v.playsInline=true;
    const fin=()=>{m.w=v.videoWidth;m.h=v.videoHeight;m.dur=isFinite(v.duration)?v.duration:0;r();};
    v.onloadedmetadata=()=>{if(isFinite(v.duration)&&v.duration>0)fin();else{v.currentTime=1e9;v.ondurationchange=()=>{if(isFinite(v.duration))fin();};setTimeout(fin,3000);}};v.onerror=r;v.src=url;setTimeout(r,9000);});}
  else if(kind==='audio'){try{const a=new Audio();a.src=url;await new Promise(r=>{a.onloadedmetadata=r;a.onerror=r;setTimeout(r,6000);});m.dur=isFinite(a.duration)?a.duration:0;}catch(e){}}
  try{if(ED.p){const d=await projDir(ED.p.id);const w=await (await d.getFileHandle(key,{create:true})).createWritable();await w.write(blob);await w.close();m.saved=1;}}catch(e){}
  return m;
};
async function loadMedia(id,key,kind){if(ED.media[key])return ED.media[key];
  try{const d=await projDir(id,false);const f=await (await d.getFileHandle(key)).getFile();const m={key,blob:f,url:URL.createObjectURL(f),kind,w:0,h:0,dur:0,saved:1};ED.media[key]=m;
    if(kind==='image')await new Promise(r=>{const im=new Image();im.onload=()=>{m.w=im.naturalWidth;m.h=im.naturalHeight;m.img=im;r();};im.onerror=r;im.src=m.url;});
    else if(kind==='video')await new Promise(r=>{const v=document.createElement('video');v.preload='metadata';v.muted=true;v.onloadedmetadata=()=>{m.w=v.videoWidth;m.h=v.videoHeight;m.dur=v.duration||0;r();};v.onerror=r;v.src=m.url;setTimeout(r,6000);});
    return m;}catch(e){return null;}}
/* save the project (a draft) so it can be opened again later */
ED.saveDraft=async function(){if(!ED.p||!ED.p.clips.length)return;try{const d=await projDir(ED.p.id);ED.p.at=Date.now();const w=await (await d.getFileHandle('p.json',{create:true})).createWritable();await w.write(JSON.stringify(ED.p));await w.close();
  for(const k of ED.used()){const m=ED.media[k];if(m&&!m.saved){try{const w2=await (await d.getFileHandle(k,{create:true})).createWritable();await w2.write(m.blob);await w2.close();m.saved=1;}catch(e){}}}}catch(e){}};
ED.used=()=>{const s=new Set();if(!ED.p)return s;ED.p.clips.forEach(c=>c.media&&s.add(c.media));ED.p.layers.forEach(l=>l.media&&s.add(l.media));ED.p.sounds.forEach(x=>x.media&&s.add(x.media));return s;};
ED.drafts=async function(){const out=[];try{const r=await edRoot();for await(const [k,h] of r.entries()){if(h.kind!=='directory')continue;try{const p=JSON.parse(await (await (await h.getFileHandle('p.json')).getFile()).text());out.push(p);}catch(e){}}}catch(e){}return out.sort((a,b)=>(b.at||0)-(a.at||0));};
ED.openDraft=async function(p){ED.p=p;for(const c of p.clips){if(c.media)await loadMedia(p.id,c.media,c.kind==='image'?'image':'video');}
  for(const l of p.layers){if(l.media)await loadMedia(p.id,l.media,l.kind==='pip'?'video':'image');}for(const s of p.sounds){if(s.media)await loadMedia(p.id,s.media,'audio');}
  for(const c of p.clips)if(c.rev)await ED.makeReverse(c,true);};
ED.delDraft=async function(id){try{const r=await edRoot();await r.removeEntry(id,{recursive:true});}catch(e){}};

/* ---------------- colour looks, moving effects, switch effects, keyframes ---------------- */
ED.lookF=id=>{try{const l=LOOKS.find(x=>x.id===id);return l&&l.f&&l.f!=='none'?l.f:'';}catch(e){return '';}};
ED.filterOf=c=>{const f=[ED.lookF(c.look)];if(c.bri)f.push(`brightness(${(1+c.bri).toFixed(3)})`);if(c.con)f.push(`contrast(${(1+c.con).toFixed(3)})`);if(c.sat)f.push(`saturate(${(1+c.sat).toFixed(3)})`);return f.join(' ').trim()||'none';};
const WIN={none:0,flash:0.15,whip:0.15,fade:0.19,zoom:0.19,black:0.24,slide:0.18,slideup:0.18,leak:0.28,reveal:0.28,bands:0.32,tilt:0.2};
const winOf=k=>k==='none'?0:(WIN[k]!=null?WIN[k]:0.22);
const ease3=q=>1-(1-q)*(1-q)*(1-q);
ED.fxState=function(eff,inT,outT,t,dur,fi,fo){
  const st={s:1,tx:0,ty:0,rot:0,dark:0,white:0,mask:'',vis:1,maskIn:true,leak:0},p=dur>0?Math.min(1,Math.max(0,t/dur)):0;
  let g=1;if(fi>0)g=Math.min(g,t/fi);if(fo>0)g=Math.min(g,(dur-t)/fo);st.dark=1-Math.min(1,Math.max(0,g));
  switch(eff){case 'zoomin':st.s=1+0.15*p;break;case 'zoomout':st.s=1.15-0.15*p;break;case 'panl':st.s=1.15;st.tx=0.13-0.26*p;break;case 'panr':st.s=1.15;st.tx=-0.13+0.26*p;break;
    case 'shake':st.s=1.06;st.tx=0.02*Math.sin(t*40);st.ty=0.02*Math.sin(t*33+1);break;case 'pulse':st.s=1+0.05*(0.5+0.5*Math.sin(2*Math.PI*t*2));break;
    case 'sway':st.s=1.08;st.rot=2.5*Math.sin(2*Math.PI*t*0.5);break;case 'blink':{const f=t%1;if(f<0.12)st.white=0.5*(1-f/0.12);break;}case 'dutch':st.s=1.18+0.06*p;st.rot=-6;break;}
  const apply=(k,q0,inc)=>{const q=Math.min(1,Math.max(0,q0)),e=ease3(q),dir=inc?1:-1;
    switch(k){case 'fade':case 'black':st.dark=Math.max(st.dark,1-q);break;case 'white':case 'flash':st.white=Math.max(st.white,1-q);break;
      case 'slide':st.tx+=dir*2*(1-e);break;case 'slideup':st.ty+=-dir*2*(1-e);break;case 'zoom':st.s*=1+0.6*(1-q);st.dark=Math.max(st.dark,(1-q)*0.5);break;
      case 'whip':st.tx+=dir*2*(1-e);st.white=Math.max(st.white,(1-q)*0.25);break;
      case 'wipe':case 'circle':case 'doors':case 'bands':case 'reveal':st.mask=k;st.vis=q;st.maskIn=inc;break;
      case 'leak':{const b=1-q;st.leak=Math.max(st.leak,b*(2-b));break;}case 'tilt':st.rot+=dir*14*(1-e);st.s*=1+0.3*(1-e);break;}};
  const wi=winOf(inT);if(wi>0&&t<wi)apply(inT,t/wi,true);const wo=winOf(outT);if(wo>0&&dur-t<wo)apply(outT,(dur-t)/wo,false);
  return st;
};
function drawMask(c,st,W,H){if(!st.mask||st.vis>=1)return;c.fillStyle='#000';const v=st.vis;
  if(st.mask==='wipe'){if(st.maskIn)c.fillRect(v*W,0,W-v*W,H);else c.fillRect(0,0,(1-v)*W,H);}
  else if(st.mask==='doors'){const w=(1-v)*W/2;c.fillRect(0,0,w,H);c.fillRect(W-w,0,w,H);}
  else if(st.mask==='reveal'){const h=(1-v)*H/2;c.fillRect(0,0,W,h);c.fillRect(0,H-h,W,h);}
  else if(st.mask==='bands'){for(let i=0;i<3;i++){const q=Math.min(1,Math.max(0,(v-i*0.2)/0.6)),y0=H*i/3,y1=H*(i+1)/3;if(i%2===0)c.fillRect(q*W,y0,W-q*W,y1-y0);else c.fillRect(0,y0,(1-q)*W,y1-y0);}}
  else if(st.mask==='circle'){c.beginPath();c.rect(0,0,W,H);c.arc(W/2,H/2,Math.max(0.1,v*Math.hypot(W/2,H/2)),0,Math.PI*2,true);c.fill('evenodd');}}
ED.kfParse=s=>!s?[]:String(s).split(';').map(p=>p.split(',').map(Number)).filter(a=>a.length>=4&&a.every(isFinite)).map(a=>({t:a[0]/1e6,s:a[1],x:a[2],y:a[3]})).sort((a,b)=>a.t-b.t);
ED.kfStr=l=>l.slice().sort((a,b)=>a.t-b.t).map(k=>`${Math.round(k.t*1e6)},${k.s.toFixed(4)},${k.x.toFixed(4)},${k.y.toFixed(4)}`).join(';');
ED.kfAt=(l,t)=>{if(!l.length)return null;if(t<=l[0].t)return l[0];const z=l[l.length-1];if(t>=z.t)return z;
  for(let i=0;i<l.length-1;i++){const a=l[i],b=l[i+1];if(t>=a.t&&t<=b.t){const p0=(t-a.t)/Math.max(1e-6,b.t-a.t),p=p0*p0*(3-2*p0);return {t,s:a.s+(b.s-a.s)*p,x:a.x+(b.x-a.x)*p,y:a.y+(b.y-a.y)*p};}}return z;};
ED.kfPut=(s,k)=>{const l=ED.kfParse(s).filter(x=>Math.abs(x.t-k.t)>0.12);l.push(k);return ED.kfStr(l);};
ED.kfDrop=(s,t)=>ED.kfStr(ED.kfParse(s).filter(x=>Math.abs(x.t-t)>0.12));
ED.layerAt=(l,t)=>{if(!l.kf)return l;const k=ED.kfAt(ED.kfParse(l.kf),t-l.s);if(!k)return l;return Object.assign({},l,{x:Math.min(0.98,Math.max(0.02,0.5+k.x)),y:Math.min(0.98,Math.max(0.02,0.5+k.y)),scale:k.s});};

/* ---------------- moving decorations (same as the app) ---------------- */
ED.DECO=['petals','sakura','bubbles','rain','snow','hearts','confetti','sparkle','bokeh','leaves','stars','steam'];
ED.decoName=k=>({petals:L('Petals','Kelopak bunga'),sakura:L('Flowers','Bunga'),bubbles:L('Bubbles','Gelembung'),rain:L('Rain','Hujan'),snow:L('Snow','Salji'),hearts:L('Hearts','Hati'),confetti:L('Confetti','Konfeti'),sparkle:L('Sparkle','Berkilau'),bokeh:L('Soft lights','Cahaya lembut'),leaves:L('Leaves','Daun gugur'),stars:L('Stars','Bintang'),steam:L('Steam','Wap panas')})[k]||k;
ED.decoIcon=k=>({petals:'🌸',sakura:'🌼',bubbles:'🫧',rain:'🌧',snow:'❄️',hearts:'💗',confetti:'🎉',sparkle:'✨',bokeh:'🔆',leaves:'🍂',stars:'⭐'})[k]||'♨️';
function hh(i,k){let x=(i*374761393+k*668265263)|0;x=Math.imul(x^(x>>>13),1274126177);return ((x^(x>>>16))&0xFFFF)/65535;}
function decoDraw(c,kind,sec,W,H,alpha,dens){const m=Math.min(W,H),cnt=b=>Math.max(3,Math.min(b*4,Math.round(b*dens)));c.save();c.globalAlpha=1;
  const A=a=>Math.max(0,Math.min(1,a*alpha));
  if(kind==='rain'){c.strokeStyle='#fff';c.lineWidth=m*0.004;c.lineCap='round';for(let i=0;i<cnt(70);i++){const sp=1.6+hh(i,1)*1.2,len=m*(0.05+hh(i,2)*0.06),y=((hh(i,3)+sec*sp)%1.2-0.1)*H,x=hh(i,4)*(W+H*0.2)-y*0.15;c.globalAlpha=A(0.25+hh(i,5)*0.35);c.beginPath();c.moveTo(x,y);c.lineTo(x-len*0.15,y+len);c.stroke();}c.globalAlpha=A(0.1);c.fillStyle='#9fb8d0';c.fillRect(0,0,W,H);}
  else if(kind==='snow'){c.fillStyle='#fff';for(let i=0;i<cnt(60);i++){const sp=0.08+hh(i,1)*0.12,r=m*(0.004+hh(i,2)*0.01),y=((hh(i,3)+sec*sp)%1.1-0.05)*H,x=hh(i,4)*W+Math.sin(sec*(0.8+hh(i,5))+i)*m*0.03;c.globalAlpha=A(0.5+hh(i,6)*0.5);c.beginPath();c.arc(x,y,r,0,7);c.fill();}}
  else if(kind==='bubbles'){for(let i=0;i<cnt(22);i++){const sp=0.06+hh(i,1)*0.1,r=m*(0.02+hh(i,2)*0.05),y=H-((hh(i,3)+sec*sp)%1.2-0.1)*H,x=hh(i,4)*W+Math.sin(sec*1.3+i*2)*m*0.03;
    const g=c.createRadialGradient(x-r*0.3,y-r*0.3,0,x-r*0.3,y-r*0.3,r*1.2);g.addColorStop(0,'rgba(255,255,255,0)');g.addColorStop(0.7,'rgba(255,255,255,.06)');g.addColorStop(1,'rgba(191,232,255,.33)');c.globalAlpha=A(1);c.fillStyle=g;c.beginPath();c.arc(x,y,r,0,7);c.fill();
    c.strokeStyle='#fff';c.lineWidth=m*0.003;c.globalAlpha=A(0.55);c.stroke();c.fillStyle='#fff';c.globalAlpha=A(0.8);c.beginPath();c.arc(x-r*0.4,y-r*0.4,r*0.15,0,7);c.fill();}}
  else if(kind==='bokeh'){const cols=['#ffd27a','#ff9ec7','#ffffff','#a7d8ff'];c.filter=`blur(${Math.round(m*0.03)}px)`;for(let i=0;i<cnt(14);i++){const r=m*(0.04+hh(i,2)*0.08),x=((hh(i,4)+sec*0.02*(hh(i,1)-0.5))%1+1)%1*W,y=(hh(i,3)+Math.sin(sec*0.3+i)*0.03)*H;c.fillStyle=cols[i%4];c.globalAlpha=A(0.15+0.2*(0.5+0.5*Math.sin(sec*1.2+i)));c.beginPath();c.arc(x,y,r,0,7);c.fill();}c.filter='none';}
  else if(kind==='confetti'){const cols=['#ff4d6d','#ffc93c','#3ddc97','#4da3ff','#b57cff'];for(let i=0;i<cnt(50);i++){const sp=0.18+hh(i,1)*0.2,w=m*(0.01+hh(i,2)*0.012),y=((hh(i,3)+sec*sp)%1.1-0.05)*H,x=hh(i,4)*W+Math.sin(sec*2+i)*m*0.04;
    c.save();c.translate(x,y);c.rotate((sec*200*(hh(i,5)-0.5)+i*40)*Math.PI/180);c.scale(1,Math.cos(sec*5+i)||0.01);c.fillStyle=cols[i%5];c.globalAlpha=A(1);c.fillRect(-w,-w*0.5,w*2,w);c.restore();}}
  else if(kind==='petals'){for(let i=0;i<cnt(26);i++){const sp=0.07+hh(i,1)*0.08,s=m*(0.018+hh(i,2)*0.02),y=((hh(i,3)+sec*sp)%1.15-0.08)*H,x=hh(i,4)*W+Math.sin(sec*0.9+i*1.7)*m*0.07;
    c.save();c.translate(x,y);c.rotate((sec*60*(hh(i,5)-0.5)*2+i*33)*Math.PI/180);c.scale(1,0.6+0.4*Math.cos(sec*2+i));c.fillStyle=i%3===0?'#ffc1d9':'#ff9ec4';c.globalAlpha=A(0.9);
    c.beginPath();c.moveTo(0,-s);c.bezierCurveTo(s*0.9,-s*0.6,s*0.7,s*0.7,0,s);c.bezierCurveTo(-s*0.7,s*0.7,-s*0.9,-s*0.6,0,-s);c.fill();c.restore();}}
  else if(kind==='sparkle'){c.fillStyle='#fff';for(let i=0;i<cnt(30);i++){const tw=0.5+0.5*Math.sin(sec*(2+hh(i,1)*3)+i*2);if(tw<0.2)continue;const x=hh(i,4)*W,y=hh(i,3)*H,r=m*(0.008+hh(i,2)*0.018)*tw;
    c.globalAlpha=A(tw);c.beginPath();c.moveTo(x,y-r*2);c.quadraticCurveTo(x,y,x+r*2,y);c.quadraticCurveTo(x,y,x,y+r*2);c.quadraticCurveTo(x,y,x-r*2,y);c.quadraticCurveTo(x,y,x,y-r*2);c.fill();c.globalAlpha=A(tw*0.35);c.beginPath();c.arc(x,y,r*1.2,0,7);c.fill();}}
  else if(kind==='steam'){c.fillStyle='#fff';c.filter=`blur(${Math.round(m*0.04)}px)`;for(let i=0;i<cnt(10);i++){const q=(hh(i,3)+sec*(0.12+hh(i,1)*0.08))%1,x=(0.3+hh(i,4)*0.4)*W+Math.sin(sec*1.5+i)*m*0.05*q,y=H*(0.75-q*0.6),r=m*(0.05+q*0.1);c.globalAlpha=A(0.22*Math.sin(q*Math.PI));c.beginPath();c.arc(x,y,r,0,7);c.fill();}c.filter='none';}
  else{const em={sakura:['🌸','🌼','🌺'],hearts:['💗','💖','❤️'],leaves:['🍂','🍁','🍃']}[kind]||['⭐','🌟','✨'],up=kind==='hearts';c.textAlign='center';c.textBaseline='middle';
    for(let i=0;i<cnt(16);i++){const sp=0.07+hh(i,1)*0.08,q=(hh(i,3)+sec*sp)%1.15-0.08,y=up?H-q*H:q*H,x=hh(i,4)*W+Math.sin(sec*1.1+i*1.3)*m*0.06,sz=m*(0.04+hh(i,2)*0.05);
      c.save();c.translate(x,y);c.rotate(Math.sin(sec*1.5+i)*25*Math.PI/180);c.font=`${Math.round(sz)}px sans-serif`;c.globalAlpha=A(up?Math.min(1,Math.max(0,1-q)):1);c.fillText(em[i%3],0,0);c.restore();}}
  c.restore();}

/* ---------------- song library (same songs as the app, made here) ---------------- */
ED.SONGS=[['ceria','Happy','Ceria',112],['santai','Chill','Santai',80],['dapur','Kitchen groove','Rentak dapur',100],['epik','Epic','Epik',90],['tenaga','Energy','Tenaga',128],['lembut','Soft piano','Piano lembut',70]];
const songCache={};
ED.songBuf=function(id){if(songCache[id])return songCache[id];const s=ED.SONGS.find(x=>x[0]===id)||ED.SONGS[0];const R=32000,bpm=s[3],beat=60/bpm,bar=beat*4,bars=16,n=Math.floor(bar*bars*R),out=new Float32Array(n);
  let seed=0;for(const ch of id)seed=(seed*31+ch.charCodeAt(0))|0;const rnd=()=>{seed=(Math.imul(seed,1103515245)+12345)|0;return ((seed>>>8)&0xFFFF)/65535;};
  const prog={ceria:[[60,64,67],[55,59,62],[57,60,64],[53,57,60]],santai:[[53,57,60,64],[52,55,59,62],[50,53,57,60],[48,52,55,59]],dapur:[[55,59,62],[60,64,67],[62,66,69],[60,64,67]],lembut:[[60,64,67],[55,59,62],[57,60,64],[53,57,60]]}[id]||[[57,60,64],[53,57,60],[48,52,55],[55,59,62]];
  const midi=m=>440*Math.pow(2,(m-69)/12),at=t=>Math.floor(t*R);
  const add=(start,len,gain,f)=>{const a=at(start),b=a+at(len);for(let i=a;i<b;i++){out[((i%n)+n)%n]+=f((i-a)/R)*gain;}};
  const kick=(t,g)=>{let ph=0;add(t,0.35,g,x=>{ph+=2*Math.PI*(45+120*Math.exp(-x*30))/R;return Math.sin(ph)*Math.exp(-x*9);});};
  const snare=(t,g)=>add(t,0.22,g,x=>(rnd()*2-1)*Math.exp(-x*22)*0.7+Math.sin(2*Math.PI*190*x)*Math.exp(-x*30)*0.4);
  const clap=(t,g)=>add(t,0.25,g,x=>{let e=0;for(const o of [0,0.01,0.022])if(x>=o)e=Math.max(e,Math.exp(-(x-o)*(o>0.02?20:80)));return (rnd()*2-1)*e;});
  const hat=(t,g,len=0.05)=>{let prev=0;add(t,len,g,x=>{const w=rnd()*2-1,h=w-prev;prev=w;return h*Math.exp(-x*60);});};
  const bass=(t,len,m,g)=>{const fr=midi(m);add(t,len,g,x=>{const e=Math.min(1,x*200)*Math.min(1,(len-x)*30);return (Math.sin(2*Math.PI*fr*x)+0.25*Math.sin(4*Math.PI*fr*x))*e;});};
  const pad=(t,len,ch,g)=>ch.forEach(m=>{const fr=midi(m);add(t,len,g/ch.length,x=>{const e=Math.min(1,x/0.4)*Math.min(1,(len-x)/0.4);return (Math.sin(2*Math.PI*fr*x)+0.5*Math.sin(2*Math.PI*fr*1.003*x)+0.3*Math.sin(4*Math.PI*fr*x))*e*0.6;});});
  const keys=(t,len,m,g)=>{const fr=midi(m);add(t,len,g,x=>{const e=Math.min(1,x*300)*Math.exp(-x*2.2)*Math.min(1,(len-x)*20);return (Math.sin(2*Math.PI*fr*x)+0.4*Math.sin(4*Math.PI*fr*x)*Math.exp(-x*3)+0.15*Math.sin(6*Math.PI*fr*x)*Math.exp(-x*5))*e*(1+0.08*Math.sin(2*Math.PI*5*x));});};
  const pluck=(t,m,g,len=0.6)=>{const p=Math.max(2,Math.floor(R/midi(m))),buf=new Float32Array(p);for(let i=0;i<p;i++)buf[i]=rnd()*2-1;let k=0;add(t,len,g,x=>{const i=k%p,j=(k+1)%p,v=buf[i];buf[i]=0.5*(buf[i]+buf[j])*0.996;k++;return v*Math.min(1,(len-x)*20);});};
  const saw=(t,len,m,g)=>{const fr=midi(m);let lp=0;add(t,len,g,x=>{const raw=2*((x*fr)%1)-1;lp+=0.18*(raw-lp);return lp*Math.min(1,x*400)*Math.exp(-x*4);});};
  for(let b=0;b<bars;b++){const t0=b*bar,ch=prog[b%4],root=ch[0]-24,late=b>=8;
    if(id==='ceria'){for(let q=0;q<4;q++){kick(t0+q*beat,0.55);hat(t0+q*beat+beat/2,0.18);}clap(t0+beat,0.3);clap(t0+3*beat,0.3);for(let e=0;e<8;e++)pluck(t0+e*beat/2,ch[e%ch.length]+12,0.32);bass(t0,beat*1.9,root,0.4);bass(t0+2*beat,beat*1.9,root,0.4);if(late)pad(t0,bar,ch,0.18);}
    else if(id==='santai'){kick(t0,0.45);kick(t0+2.5*beat,0.4);snare(t0+beat,0.18);snare(t0+3*beat,0.18);for(let e=0;e<8;e++)hat(t0+e*beat/2+(e%2?beat*0.08:0),0.08);ch.forEach((m,i)=>keys(t0+i*0.03,bar*0.95,m,0.16));bass(t0,beat*2.8,root,0.35);bass(t0+3*beat,beat*0.9,root+7,0.3);}
    else if(id==='dapur'){kick(t0,0.5);kick(t0+2*beat,0.5);kick(t0+2.75*beat,0.3);snare(t0+beat,0.25);snare(t0+3*beat,0.25);for(let e=0;e<16;e++)hat(t0+e*beat/4,e%2?0.12:0.07,0.03);for(let e=0;e<4;e++)ch.forEach((m,i)=>pluck(t0+e*beat+beat/2+i*0.012,m,0.2,0.3));
      bass(t0,beat*0.9,root,0.4);bass(t0+1.5*beat,beat*0.4,root+7,0.35);bass(t0+2*beat,beat*0.9,root,0.4);bass(t0+3.5*beat,beat*0.4,root+12,0.3);}
    else if(id==='epik'){pad(t0,bar,ch,0.42);pad(t0,bar,[ch[0]-12],0.25);kick(t0,0.7);kick(t0+2*beat,0.5);if(late){kick(t0+2.5*beat,0.4);snare(t0+3*beat,0.4);}
      for(let q=0;q<4;q++){let ph=0;add(t0+q*beat,0.5,q%2?0.15:0.25,x=>{ph+=2*Math.PI*(90+60*Math.exp(-x*12))/R;return Math.sin(ph)*Math.exp(-x*6);});}bass(t0,bar*0.98,root,0.35);if(late)for(let e=0;e<8;e++)pluck(t0+e*beat/2,ch[(e*2)%ch.length]+24,0.14,0.4);}
    else if(id==='tenaga'){for(let q=0;q<4;q++){kick(t0+q*beat,0.7);hat(t0+q*beat+beat/2,0.22,0.08);bass(t0+q*beat+beat/2,beat*0.45,root+12,0.42);}clap(t0+beat,0.32);clap(t0+3*beat,0.32);
      for(let e=0;e<16;e++)saw(t0+e*beat/4,beat/4*0.9,ch[e%ch.length]+12+(e%8>=4?12:0),late?0.2:0.12);pad(t0,bar,ch,0.15);}
    else{keys(t0,bar,ch[0]-12,0.3);for(let e=0;e<8;e++)keys(t0+e*beat/2,beat*1.2,ch[e%ch.length]+(e>=4?12:0),0.17);if(late)pad(t0,bar,ch,0.14);}}
  let pk=0;for(let i=0;i<n;i++)pk=Math.max(pk,Math.abs(out[i]));const g=pk>0?0.8/pk:1;for(let i=0;i<n;i++)out[i]*=g;
  const A=ED.ac(),buf=A.createBuffer(1,n,R);buf.copyToChannel(out,0);songCache[id]=buf;return buf;};

/* ---------------- sound ---------------- */
ED.ac=function(){if(!ED.A){ED.A=new (window.AudioContext||window.webkitAudioContext)();ED.master=ED.A.createGain();ED.master.connect(ED.A.destination);}if(ED.A.state==='suspended')ED.A.resume();return ED.A;};
const bufs={};
ED.bufOf=async function(key){if(bufs[key])return bufs[key];const m=ED.media[key];if(!m)return null;try{const b=await ED.ac().decodeAudioData(await m.blob.arrayBuffer());bufs[key]=b;return b;}catch(e){return null;}};
/* one <video> per clip source: its sound goes through a gain we control */
ED.vids={};
ED.vidFor=function(key,tag){const k=key+(tag||'');let v=ED.vids[k];if(v)return v;const m=ED.media[key];if(!m)return null;
  v=document.createElement('video');v.playsInline=true;v.preload='auto';v.crossOrigin='anonymous';v.src=m.url;v.muted=false;v._g=null;ED.vids[k]=v;
  try{const A=ED.ac(),src=A.createMediaElementSource(v),g=A.createGain();g.gain.value=0;
    let node=src;v._dnA=A.createBiquadFilter();v._dnA.type='highpass';v._dnA.frequency.value=20;v._dnB=A.createBiquadFilter();v._dnB.type='lowpass';v._dnB.frequency.value=20000;
    node.connect(v._dnA);v._dnA.connect(v._dnB);v._dnB.connect(g);g.connect(ED.master);v._g=g;}catch(e){v.muted=true;}
  v.addEventListener('seeked',()=>{if(!ED.playing)ED.redraw&&ED.redraw();});return v;};
ED.freeVids=function(){Object.values(ED.vids).forEach(v=>{try{v.pause();v.removeAttribute('src');v.load();}catch(e){}});ED.vids={};};

/* ---------------- drawing one moment ---------------- */
const tmp={};function cv(k,w,h){let c=tmp[k];if(!c){c=tmp[k]=document.createElement('canvas');}if(c.width!==w||c.height!==h){c.width=w;c.height=h;}return c;}
function srcOf(c){if(c.kind==='image'||c.kind==='slot'){const m=ED.media[c.media];return m&&m.img?{el:m.img,w:m.w,h:m.h}:null;}
  if(c.rev&&c._frames&&c._frames.length)return {frames:c._frames};const v=ED.vids[c.media];if(!v||v.readyState<2)return null;return {el:v,w:v.videoWidth,h:v.videoHeight};}
function frameFor(c,local){const s=srcOf(c);if(!s)return null;if(s.frames){const f=s.frames,i=Math.min(f.length-1,Math.max(0,Math.floor(local*c.speed/((c.outS-c.inS)||1)*f.length)));return {el:f[i],w:f[i].width,h:f[i].height};}return s;}
/* the picture of a clip, with remove-background applied */
function bgApply(c,fr,W,H){if(!c.bg||!window._edSeg)return fr;try{const S=256,w=S,h=Math.max(8,Math.round(S*fr.h/fr.w)),sm=cv('bgs',w,h),sg=sm.getContext('2d',{willReadFrequently:true});sg.drawImage(fr.el,0,0,w,h);
  const now=performance.now();ED._segTs=Math.max((ED._segTs||0)+1,Math.round(now));const r=window._edSeg.segmentForVideo(sm,ED._segTs);const mk=r&&r.confidenceMasks&&r.confidenceMasks[0];if(!mk)return fr;
  const mw=mk.width,mh=mk.height,f=mk.getAsFloat32Array(),mc=cv('bgm',mw,mh),mg=mc.getContext('2d');const id=mg.createImageData(mw,mh);for(let i=0;i<f.length;i++){id.data[i*4+3]=Math.min(255,Math.max(0,(f[i]-0.35)*2.5*255));}mg.putImageData(id,0,0);r.close&&r.close();
  const o=cv('bgo',fr.w>1280?1280:fr.w,fr.w>1280?Math.round(fr.h*1280/fr.w):fr.h),og=o.getContext('2d');og.globalCompositeOperation='source-over';og.clearRect(0,0,o.width,o.height);og.drawImage(fr.el,0,0,o.width,o.height);
  og.globalCompositeOperation='destination-in';og.imageSmoothingEnabled=true;og.filter='blur(2px)';og.drawImage(mc,0,0,o.width,o.height);og.filter='none';og.globalCompositeOperation='destination-over';
  if(c.bg==='blur'){og.filter='blur(14px)';og.drawImage(fr.el,0,0,o.width,o.height);og.filter='none';}
  else if(c.bg.startsWith('#')){og.fillStyle=c.bg;og.fillRect(0,0,o.width,o.height);}
  else if(c.bg.startsWith('img:')){const im=bgImg(c.bg.slice(4));if(im&&im.complete&&im.naturalWidth){const k=Math.max(o.width/im.naturalWidth,o.height/im.naturalHeight);og.drawImage(im,(o.width-im.naturalWidth*k)/2,(o.height-im.naturalHeight*k)/2,im.naturalWidth*k,im.naturalHeight*k);}else{og.fillStyle='#111';og.fillRect(0,0,o.width,o.height);}}
  else{og.fillStyle='#111';og.fillRect(0,0,o.width,o.height);}
  og.globalCompositeOperation='source-over';return {el:o,w:o.width,h:o.height};}catch(e){return fr;}}
const bgImgs={};function bgImg(n){if(!bgImgs[n]){const im=new Image();im.src=window.PMC_BG?PMC_BG.src(n):'';bgImgs[n]=im;}return bgImgs[n];}
function stabAt(c,local){if(!c.stab)return null;try{const a=c._stabArr||(c._stabArr=JSON.parse(c.stab));const tt=c.inS+local*c.speed;let lo=0;for(let i=0;i<a.length;i++){if(a[i][0]<=tt)lo=i;else break;}return a[lo]?{dx:a[lo][1],dy:a[lo][2]}:null;}catch(e){return null;}}
function drawClip(g,c,i,local,W,H){
  const d=ED.clipDur(c),next=ED.p.clips[i+1],st=ED.fxState(c.fx,i===0?'none':c.trans,next?next.trans:'none',local,d,c.fadeVid?c.fi:0,c.fadeVid?c.fo:0);
  let fr=frameFor(c,local);if(fr&&c.bg)fr=bgApply(c,fr,W,H);
  g.save();g.fillStyle='#000';g.fillRect(0,0,W,H);
  if(fr){const rot=((c.rot%360)+360)%360,sw=rot%180?fr.h:fr.w,sh=rot%180?fr.w:fr.h;
    const cover=Math.max(W/sw,H/sh),contain=Math.min(W/sw,H/sh);
    const kfl=ED.kfParse(c.kf),k=kfl.length?ED.kfAt(kfl,local):null,sb=stabAt(c,local);
    if(c.blur&&!c.fill){g.save();g.filter='blur('+Math.round(Math.min(W,H)*0.04)+'px) brightness(0.75)';g.translate(W/2,H/2);g.rotate(rot*Math.PI/180);const k2=cover*1.08;g.drawImage(fr.el,-fr.w*k2/2,-fr.h*k2/2,fr.w*k2,fr.h*k2);g.restore();}
    const base=c.fill?cover:contain;let sc=base*st.s*(k?k.s:1)*(sb?1.12:1);
    g.translate(W/2+st.tx*W+(k?k.x*W:0)-(sb?sb.dx*W:0),H/2+st.ty*H+(k?k.y*H:0)-(sb?sb.dy*H:0));g.rotate((st.rot+rot)*Math.PI/180);if(c.mirror)g.scale(-1,1);
    const f=ED.filterOf(c);if(f!=='none')g.filter=f;g.drawImage(fr.el,-fr.w*sc/2,-fr.h*sc/2,fr.w*sc,fr.h*sc);g.filter='none';}
  g.restore();
  if(c.slot&&!ED.exporting){const m=Math.min(W,H),tx=(c.slot.kind==='video'?'🎬 '+L('Tap to put a video','Tekan untuk letak video'):'📷 '+L('Tap to put a photo','Tekan untuk letak gambar'))+'  '+(i+1);g.save();g.font=`800 ${Math.round(m*0.04)}px Poppins,sans-serif`;g.textAlign='center';const tw=g.measureText(tx).width+m*0.06,y=H-m*0.1;
    g.fillStyle='rgba(0,0,0,.7)';g.beginPath();g.roundRect?g.roundRect(W/2-tw/2,y-m*0.05,tw,m*0.07,m*0.03):g.rect(W/2-tw/2,y-m*0.05,tw,m*0.07);g.fill();g.fillStyle='#d9b44a';g.fillText(tx,W/2,y);g.restore();}
  if(st.dark>0.003){g.fillStyle=`rgba(0,0,0,${Math.min(1,st.dark)})`;g.fillRect(0,0,W,H);}
  if(st.white>0.003){g.fillStyle=`rgba(255,255,255,${Math.min(1,st.white)})`;g.fillRect(0,0,W,H);}
  if(st.leak>0.003){const gr=g.createLinearGradient(0,0,W,H);gr.addColorStop(0,`rgba(255,120,60,${0.7*st.leak})`);gr.addColorStop(0.5,`rgba(255,190,120,${0.45*st.leak})`);gr.addColorStop(1,`rgba(255,80,140,${0.6*st.leak})`);g.fillStyle=gr;g.fillRect(0,0,W,H);}
  drawMask(g,st,W,H);
}
/* text, stickers, photos, video on top, brand and decorations */
ED.rects={};
function layerDraw(g,l0,t,W,H,i){
  const l=ED.layerAt(l0,t),m=Math.min(W,H),a=t-l.s;
  if(l.kind==='deco'){const k=Math.min(1,Math.max(0,Math.min(a/0.5,(l.e-t)/0.5)));decoDraw(g,l.text,t,W,H,k,l.scale);return;}
  if(l.kind==='brand'){try{const keep=ctx;ctx=g;try{g.save();drawOverlays(W,H);g.restore();}finally{ctx=keep;}}catch(e){}return;}
  let alpha=1,sc=1,dx=0,dy=0;const p=Math.min(1,Math.max(0,a/0.45));
  if(l.anim==='fade')alpha=p;else if(l.anim==='pop')sc=p<0.6?0.6+p/0.6*0.5:1.1-(p-0.6)/0.4*0.1;else if(l.anim==='slide'){dy=(1-p)*(1-p)*m*0.12;alpha=p;}else if(l.anim==='shake'){dx=Math.sin(t*40)*m*0.006;dy=Math.sin(t*33+1)*m*0.005;}
  if(l.anim!=='none')alpha*=Math.min(1,Math.max(0,(l.e-t)/0.2));if(alpha<=0.01)return;
  const cx=l.x*W+dx,cy=l.y*H+dy;g.save();g.globalAlpha=alpha;g.translate(cx,cy);g.scale(sc,sc);let r=null;
  if(l.kind==='text'){let txt=l.text||'';if(l.anim==='type'){const td=Math.min(1.5,(l.e-l.s)/2);txt=txt.slice(0,Math.ceil(txt.length*Math.min(1,a/td)));}
    const o={txt,font:l.font,col:l.col,style:l.style,size:7*l.scale,cs:'asis',maxW:0.9};try{const Ly=txLayout(g,o,W,H);const tot=Ly.lines.length*Ly.lh;let mw=0;Ly.lines.forEach(s=>mw=Math.max(mw,g.measureText(s).width));
      txPaint(g,Ly,0,-tot/2,o,a,l.e-l.s);r=[-mw/2-Ly.fs*0.4,-tot/2-Ly.fs*0.3,mw+Ly.fs*0.8,tot+Ly.fs*0.6];}catch(e){}}
  else if(l.kind==='sticker'){const sz=m*0.12*l.scale;g.font=`${Math.round(sz)}px sans-serif`;g.textAlign='center';g.textBaseline='middle';g.fillText(l.text,0,0);r=[-sz*0.6,-sz*0.6,sz*1.2,sz*1.2];}
  else if(l.kind==='photo'){const md=ED.media[l.media];if(md&&md.img){const w=m*0.42*l.scale,h=w*md.h/md.w;g.shadowColor='rgba(0,0,0,.4)';g.shadowBlur=m*0.02;g.drawImage(md.img,-w/2,-h/2,w,h);r=[-w/2,-h/2,w,h];}}
  else if(l.kind==='pip'){const v=ED.vids[l.media+'#pip'],w=m*0.42*l.scale,h=w/(l.ar||0.5625);if(v&&v.readyState>=2){if(l.key){const s=cv('key',Math.min(480,Math.round(w)),Math.min(854,Math.round(h))),sg=s.getContext('2d',{willReadFrequently:true});sg.drawImage(v,0,0,s.width,s.height);
      const id=sg.getImageData(0,0,s.width,s.height),dd=id.data,kr=(l.key>>16)&255,kg=(l.key>>8)&255,kb=l.key&255,tol=(l.keyTol||0.12)*441;
      for(let q=0;q<dd.length;q+=4){const dist=Math.hypot(dd[q]-kr,dd[q+1]-kg,dd[q+2]-kb);if(dist<tol)dd[q+3]=0;else if(dist<tol*1.5)dd[q+3]=Math.round(255*(dist-tol)/(tol*0.5));}sg.putImageData(id,0,0);g.drawImage(s,-w/2,-h/2,w,h);}
      else{const vw=v.videoWidth,vh=v.videoHeight,va=l.va||0,ar=l.ar||0.5625;
        /* a video cropped to its box (video layouts): fill the box, no stretching */
        if(va&&vw&&vh&&Math.abs(va-ar)>0.01){let sw=vw,sh=vh;if(va>ar)sw=vh*ar;else sh=vw/ar;g.drawImage(v,(vw-sw)/2,(vh-sh)/2,sw,sh,-w/2,-h/2,w,h);}else g.drawImage(v,-w/2,-h/2,w,h);
        if(!l.key&&!l.lay){g.strokeStyle='#fff';g.lineWidth=m*0.006;g.strokeRect(-w/2,-h/2,w,h);}}}else{g.fillStyle='rgba(255,255,255,.15)';g.fillRect(-w/2,-h/2,w,h);}r=[-w/2,-h/2,w,h];}
  g.restore();
  if(r&&i!=null)ED.rects[i]=[cx+r[0]*sc,cy+r[1]*sc,r[2]*sc,r[3]*sc];
}
ED._layerDraw=(g,l,t,W,H)=>layerDraw(g,l,t,W,H,null);
ED.draw=function(g,t,W,H){
  ED.rects={};const p=ED.p;if(!p)return;g.save();g.fillStyle='#000';g.fillRect(0,0,W,H);
  if(p.clips.length){const [i,local]=ED.locate(Math.min(t,ED.total()-0.001));const c=p.clips[i];if(c)drawClip(g,c,i,local,W,H);}
  p.layers.forEach((l,i)=>{if(t>=l.s&&t<l.e)layerDraw(g,l,t,W,H,i);});g.restore();};

/* ---------------- playing ---------------- */
ED.t=0;ED.playing=false;let raf=0,t0=0,a0=0,srcs=[];
function syncClip(t,hard){const p=ED.p;if(!p.clips.length)return;const [i,local]=ED.locate(t),c=p.clips[i];
  Object.entries(ED.vids).forEach(([k,v])=>{if(k.endsWith('#pip'))return;if(!c||k!==c.media||c.rev||c.kind!=='video'){if(!v.paused)v.pause();if(v._g)v._g.gain.value=0;}});
  if(!c||c.kind!=='video'||c.rev){return;}
  const v=ED.vidFor(c.media);if(!v)return;const want=c.inS+local*c.speed;
  if(hard||Math.abs(v.currentTime-want)>(ED.playing?0.3:0.04)){try{v.currentTime=want;}catch(e){}}
  v.playbackRate=Math.min(4,Math.max(0.25,c.speed));
  const d=ED.clipDur(c);let env=1;if(c.fi>0)env=Math.min(env,local/c.fi);if(c.fo>0)env=Math.min(env,(d-local)/c.fo);
  if(v._g)v._g.gain.value=Math.max(0,Math.min(1,env))*c.vol*(p.origVol==null?1:p.origVol);
  if(v._dnA){v._dnA.frequency.value=c.dn?110:20;v._dnB.frequency.value=c.dn?7000:20000;}
  if(ED.playing&&v.paused)v.play().catch(()=>{});else if(!ED.playing&&!v.paused)v.pause();}
function syncPips(t){ED.p.layers.forEach(l=>{if(l.kind!=='pip')return;const v=ED.vidFor(l.media,'#pip');if(!v)return;const on=t>=l.s&&t<l.e;if(v._g)v._g.gain.value=on?0.9:0;
  if(!on){if(!v.paused)v.pause();return;}const want=l.vin+(t-l.s);if(Math.abs(v.currentTime-want)>(ED.playing?0.3:0.05))try{v.currentTime=want;}catch(e){}
  if(ED.playing&&v.paused)v.play().catch(()=>{});else if(!ED.playing&&!v.paused)v.pause();});}
async function startSounds(from){const A=ED.ac();stopSounds();const now=A.currentTime+0.05;
  for(const s of ED.p.sounds){if(s.e<=from)continue;let buf=null;
    if(s.kind==='song')buf=ED.songBuf(s.song);else if(s.kind==='sfx'){try{const g=A.createGain();g.gain.value=s.vol;g.connect(ED.master);const at=now+Math.max(0,s.s-from);if(s.s>=from)sfxPlay(A,g,s.sfx,at,1);srcs.push({stop(){try{g.disconnect();}catch(e){}}});}catch(e){}continue;}
    else buf=await ED.bufOf(s.media);if(!buf||!ED.playing)continue;
    const src=A.createBufferSource();src.buffer=buf;src.loop=s.kind==='song'||s.kind==='music';const g=A.createGain();src.connect(g);g.connect(ED.master);
    const st=Math.max(from,s.s),when=now+(st-from),off=(s.off||0)+(st-s.s);const len=s.e-st;
    const fi=s.fade?s.fi:0,fo=s.fade?s.fo:0;g.gain.setValueAtTime(0,now);
    const curv=x=>{let e=1;if(fi>0)e=Math.min(e,(x-s.s)/fi);if(fo>0)e=Math.min(e,(s.e-x)/fo);return Math.max(0,Math.min(1,e))*s.vol;};
    for(let x=st;x<=s.e+0.01;x+=0.1)g.gain.setValueAtTime(curv(x),when+(x-st));
    try{src.start(when,src.loop?off%buf.duration:Math.min(off,buf.duration),src.loop?undefined:len);src.stop(when+len+0.05);}catch(e){}srcs.push(src);}}
function stopSounds(){srcs.forEach(s=>{try{s.stop();}catch(e){}});srcs=[];}
ED.play=async function(){if(!ED.p||!ED.p.clips.length)return;const A=ED.ac();if(ED.t>=ED.total()-0.05)ED.t=0;ED.playing=true;t0=ED.t;a0=A.currentTime;syncClip(ED.t,true);syncPips(ED.t);await startSounds(ED.t);
  t0=ED.t;a0=A.currentTime;cancelAnimationFrame(raf);const tick=()=>{if(!ED.playing)return;ED.t=t0+(A.currentTime-a0);const T=ED.total();
    if(ED.t>=T){ED.t=T;ED.pause();ED.onEnd&&ED.onEnd();return;}syncClip(ED.t,false);syncPips(ED.t);ED.onTick&&ED.onTick(ED.t);raf=requestAnimationFrame(tick);};raf=requestAnimationFrame(tick);ED.onPlay&&ED.onPlay(true);};
ED.pause=function(){ED.playing=false;cancelAnimationFrame(raf);stopSounds();Object.values(ED.vids).forEach(v=>{try{v.pause();}catch(e){}});ED.onPlay&&ED.onPlay(false);};
ED.seek=function(t){ED.t=Math.max(0,Math.min(ED.total(),t));if(ED.playing){ED.pause();}syncClip(ED.t,true);syncPips(ED.t);ED.redraw&&ED.redraw();};
ED.prepare=function(){if(!ED.p)return;ED.p.clips.forEach(c=>{if(c.kind==='video'&&!c.rev)ED.vidFor(c.media);});ED.p.layers.forEach(l=>{if(l.kind==='pip')ED.vidFor(l.media,'#pip');});};

/* ---------------- reverse, steady, beats ---------------- */
ED.makeReverse=async function(c,quiet,prog){const m=ED.media[c.media];if(!m)return false;const v=document.createElement('video');v.muted=true;v.playsInline=true;v.src=m.url;
  await new Promise(r=>{v.onloadeddata=r;v.onerror=r;setTimeout(r,6000);});const fps=20,len=c.outS-c.inS,n=Math.max(2,Math.round(len*fps)),w=Math.min(720,v.videoWidth||720),h=Math.round(w*(v.videoHeight||1280)/(v.videoWidth||720));
  const frames=[];for(let k=0;k<n;k++){const tt=c.inS+k/fps;await new Promise(r=>{v.onseeked=r;v.currentTime=Math.min(c.inS+len-0.01,tt);setTimeout(r,1500);});
    const cc=document.createElement('canvas');cc.width=w;cc.height=h;cc.getContext('2d').drawImage(v,0,0,w,h);frames.push(cc);prog&&prog(k/n);}
  c._frames=frames.reverse();return true;};
ED.makeSteady=async function(c,prog){const m=ED.media[c.media];if(!m)return false;const v=document.createElement('video');v.muted=true;v.playsInline=true;v.src=m.url;
  await new Promise(r=>{v.onloadeddata=r;v.onerror=r;setTimeout(r,6000);});const fps=10,len=c.outS-c.inS,n=Math.max(2,Math.round(len*fps)),w=64,h=Math.max(8,Math.round(64*(v.videoHeight||1280)/(v.videoWidth||720)));
  const cc=document.createElement('canvas');cc.width=w;cc.height=h;const g=cc.getContext('2d',{willReadFrequently:true});let prev=null;const path=[[c.inS,0,0]];let px=0,py=0;
  for(let k=0;k<n;k++){const tt=c.inS+k/fps;await new Promise(r=>{v.onseeked=r;v.currentTime=Math.min(c.inS+len-0.01,tt);setTimeout(r,1500);});g.drawImage(v,0,0,w,h);const d=g.getImageData(0,0,w,h).data,gr=new Float32Array(w*h);for(let i=0;i<w*h;i++)gr[i]=d[i*4]*0.3+d[i*4+1]*0.59+d[i*4+2]*0.11;
    if(prev){let best=1e18,bx=0,by=0;for(let sy=-5;sy<=5;sy++)for(let sx=-5;sx<=5;sx++){let e=0;for(let y=6;y<h-6;y+=2)for(let x=6;x<w-6;x+=2){const q=gr[y*w+x]-prev[(y+sy)*w+x+sx];e+=q*q;}if(e<best){best=e;bx=sx;by=sy;}}px+=bx/w;py+=by/h;path.push([tt,px,py]);}
    prev=gr;prog&&prog(k/n);}
  const R=6,out=path.map((p,i)=>{let sx=0,sy=0,cn=0;for(let j=Math.max(0,i-R);j<=Math.min(path.length-1,i+R);j++){sx+=path[j][1];sy+=path[j][2];cn++;}return [p[0],+(p[1]-sx/cn).toFixed(4),+(p[2]-sy/cn).toFixed(4)];});
  c.stab=JSON.stringify(out);c._stabArr=null;return true;};
ED.beats=async function(buf){const d=buf.getChannelData(0),sr=buf.sampleRate,hop=Math.round(sr*0.01),fr=Math.floor(d.length/hop),en=new Float32Array(fr);
  for(let i=0;i<fr;i++){let e=0;for(let j=i*hop;j<(i+1)*hop;j++)e+=d[j]*d[j];en[i]=e;}const fl=new Float32Array(fr);for(let i=1;i<fr;i++)fl[i]=Math.max(0,en[i]-en[i-1]);
  let best=0.5,bs=-1;for(let bpm=70;bpm<=160;bpm++){const per=6000/bpm;let s=0;for(let i=0;i+per<fr;i++)s+=fl[i]*fl[Math.round(i+per)];if(s>bs){bs=s;best=60/bpm;}}
  let off=0,bo=-1;const pf=Math.round(best*100);for(let o=0;o<pf;o++){let s=0;for(let i=o;i<fr;i+=pf)s+=fl[i];if(s>bo){bo=s;off=o/100;}}return {beat:best,off};};

/* ---------------- saving the video (plays it once into a recorder) ---------------- */
ED.export=async function(onProg){const p=ED.p,T=ED.total();if(!T)throw new Error('empty');
  const mob=/Android|iPhone|iPad|Mobile/i.test(navigator.userAgent),k=Math.min(1,(mob?1280:1920)/Math.max(p.W,p.H)),W=Math.round(p.W*k/2)*2,H=Math.round(p.H*k/2)*2;
  const c=document.createElement('canvas');c.width=W;c.height=H;const g=c.getContext('2d');const A=ED.ac(),dest=A.createMediaStreamDestination();ED.master.disconnect();ED.master.connect(dest);
  const st=c.captureStream(30);dest.stream.getAudioTracks().forEach(tr=>st.addTrack(tr));
  const types=['video/mp4;codecs=avc1.42E01E,mp4a.40.2','video/mp4;codecs=avc1,opus','video/mp4','video/webm;codecs=vp9,opus','video/webm'];const type=types.find(x=>window.MediaRecorder&&MediaRecorder.isTypeSupported(x))||'';
  const rec=new MediaRecorder(st,type?{mimeType:type,videoBitsPerSecond:W*H>=1900000?12000000:7000000,audioBitsPerSecond:160000}:{});const parts=[];rec.ondataavailable=e=>{if(e.data&&e.data.size)parts.push(e.data);};
  ED.exporting=true;ED.cancelExport=false;ED.t=0;ED.prepare();syncClip(0,true);syncPips(0);await new Promise(r=>setTimeout(r,500));
  rec.start(500);await ED.play();
  await new Promise(res=>{const loop=()=>{if(ED.cancelExport){ED.pause();res();return;}ED.draw(g,ED.t,W,H);onProg&&onProg(ED.t/T);if(!ED.playing&&ED.t>=T-0.01){res();return;}if(!ED.playing){res();return;}requestAnimationFrame(loop);};loop();});
  ED.draw(g,T-0.001,W,H);await new Promise(r=>setTimeout(r,250));rec.stop();await new Promise(r=>rec.onstop=r);
  ED.master.disconnect();ED.master.connect(A.destination);ED.exporting=false;if(ED.cancelExport)return null;
  return new Blob(parts,{type:(type||'video/webm').split(';')[0]});};
})();
