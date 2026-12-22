/* ProMultiCam — Auto by voice (switch to whoever talks) and 📣 Cue words for the camera phones. Same as the app. */
(function(){
const LL=(en,ms)=>(typeof LANG!=='undefined'&&LANG==='ms')?ms:en;

/* ---- Auto by voice: every 0.3 s read how loud each camera phone's microphone is; go to the one clearly talking (held ~0.9 s), keep each angle at least 1.5 s */
let lead=null,leadN=0;
setInterval(()=>{
  try{
    const sel=document.getElementById('autoSel');if(!sel||sel.value!=='voice')return;
    if(typeof directRec!=='undefined'&&directRec&&typeof recActive==='function'&&recActive())return;
    const list=sources.filter(x=>x.stream&&x.call&&x.call.peerConnection);
    list.forEach(s=>{s.call.peerConnection.getStats().then(r=>{let lv=-1;r.forEach(st=>{if((st.type==='inbound-rtp'||st.type==='track')&&st.kind==='audio'&&typeof st.audioLevel==='number')lv=Math.max(lv,st.audioLevel);});
      if(lv>=0)s.voice=(s.voice||0)*0.5+lv*0.5;}).catch(()=>{});});
    if(list.length<2)return;
    const m=sources.find(x=>x.id===mainId);const best=list.reduce((a,b)=>(b.voice||0)>(a.voice||0)?b:a);
    if(best&&best!==m&&(best.voice||0)>0.02&&(best.voice||0)>((m&&m.voice)||0)*1.4){
      if(lead===best)leadN++;else{lead=best;leadN=1;}
      if(leadN>=3&&Date.now()-lastSwitch>=1500){leadN=0;mainId=best.id;if(secId===mainId)secId=null;lastSwitch=Date.now();renderTiles();sendLive();}
    }else{lead=null;leadN=0;}
  }catch(e){}
},300);

/* ---- 📣 Cue: Director side */
const WORDS=()=>['🎬 '+LL('Ready','Sedia'),'▶ '+LL('Action','Mula'),'✂ Cut','🔍 Zoom','↔ '+LL('Wider','Jauhkan'),'😊 '+LL('Smile','Senyum'),
  '⬅ '+LL('Turn left','Pusing kiri'),'➡ '+LL('Turn right','Pusing kanan'),'🐢 '+LL('Slower','Perlahan'),'⚡ '+LL('Faster','Laju'),'🔁 '+LL('Again','Ulang'),'👍 '+LL('Good','Bagus')];
const cams=()=>{try{return sources.filter(s=>s.conn&&s.conn.open);}catch(e){return [];}};
function send(w){
  let all=true;try{all=localStorage.getItem('pmc_cueAll')!=='0';}catch(e){}
  const to=all?cams():cams().filter(s=>s.id===mainId);
  if(!to.length){toast(all?LL('Connect a camera phone first','Sambung telefon Kamera dahulu'):LL('The live angle is this phone','Sudut aktif ialah telefon ini'));return;}
  to.forEach(s=>{try{s.conn.send({t:'cue',v:w});}catch(e){}});toast('📣 '+w);
}
window.cueSheet=function(){
  if(!cams().length){toast(LL('Connect a camera phone first','Sambung telefon Kamera dahulu'));return;}
  let all=true;try{all=localStorage.getItem('pmc_cueAll')!=='0';}catch(e){}
  const bg=document.createElement('div');bg.style.cssText='position:fixed;inset:0;z-index:9999;background:rgba(0,0,0,.5);display:flex;align-items:flex-end';
  const sh=document.createElement('div');sh.style.cssText='width:100%;max-height:80vh;overflow:auto;background:#161512;border-radius:22px 22px 0 0;border:1px solid #2c2a24;padding:16px;color:#f4efe4;font-family:inherit';
  bg.appendChild(sh);bg.onclick=e=>{if(e.target===bg)bg.remove();};
  const pill=(txt,on,fn)=>{const b=document.createElement('button');b.textContent=txt;b.style.cssText='border-radius:999px;padding:10px 6px;font-size:14px;font-weight:700;border:1px solid '+(on?'#d4a64a':'#3a372f')+';background:'+(on?'#d4a64a':'#211f1a')+';color:'+(on?'#1a1407':'#f4efe4')+';white-space:nowrap;overflow:hidden;text-overflow:ellipsis';b.onclick=fn;return b;};
  const h=document.createElement('div');h.textContent='📣 '+LL('Cue','Isyarat');h.style.cssText='font-size:18px;font-weight:800;margin-bottom:10px';sh.appendChild(h);
  const tr=document.createElement('div');tr.style.cssText='display:grid;grid-template-columns:1fr 1fr;gap:8px;margin-bottom:10px';
  const paint=()=>{tr.innerHTML='';[[true,LL('All phones','Semua telefon')],[false,LL('Live angle','Sudut aktif')]].forEach(([v,l])=>tr.appendChild(pill(l,all===v,()=>{all=v;try{localStorage.setItem('pmc_cueAll',v?'1':'0');}catch(e){}paint();})));};paint();sh.appendChild(tr);
  const g=document.createElement('div');g.style.cssText='display:grid;grid-template-columns:repeat(3,1fr);gap:8px';WORDS().forEach(w=>g.appendChild(pill(w,false,()=>send(w))));sh.appendChild(g);
  const row=document.createElement('div');row.style.cssText='display:flex;gap:8px;margin-top:12px';
  const inp=document.createElement('input');inp.className='input';inp.placeholder=LL('Your own word…','Perkataan sendiri…');inp.style.flex='1';
  const sb=pill(LL('Send','Hantar'),true,()=>{const w=inp.value.trim();if(w){send(w);inp.value='';}});sb.style.padding='10px 16px';
  row.appendChild(inp);row.appendChild(sb);sh.appendChild(row);document.body.appendChild(bg);
};
// the 📣 chip on the Director screen, shown when a camera phone is connected
setInterval(()=>{try{let c=document.getElementById('lblCue');const tags=document.querySelector('.ov-tags');if(!tags)return;
  if(!c){c=document.createElement('span');c.id='lblCue';c.textContent='📣';c.style.cssText='cursor:pointer;pointer-events:auto;display:none';c.onclick=e=>{e.stopPropagation();cueSheet();};tags.appendChild(c);}
  c.style.display=cams().length?'':'none';}catch(e){}},1000);

/* ---- 📣 Cue: camera phone side — a big word for ~2.5 s, with a short buzz */
let hideT=0;
window.cueRecv=function(w){
  if(!w)return;let el=document.getElementById('cueBig');
  if(!el){el=document.createElement('div');el.id='cueBig';el.style.cssText='position:fixed;left:50%;top:50%;transform:translate(-50%,-50%) scale(.7);z-index:9998;background:rgba(200,16,46,.9);color:#fff;font-weight:800;font-size:44px;padding:16px 26px;border-radius:24px;opacity:0;transition:opacity .18s,transform .18s;pointer-events:none;text-align:center;max-width:90vw';document.body.appendChild(el);}
  el.textContent=w;requestAnimationFrame(()=>{el.style.opacity='1';el.style.transform='translate(-50%,-50%) scale(1)';});
  try{navigator.vibrate&&navigator.vibrate(120);}catch(e){}
  clearTimeout(hideT);hideT=setTimeout(()=>{el.style.opacity='0';el.style.transform='translate(-50%,-50%) scale(.9)';},2600);
};
})();
