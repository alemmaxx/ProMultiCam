/* ProMultiCam — extra switch effects for joined (continued) video parts.
   Same rules as the app: the new picture is drawn full, the last picture of the earlier part (A) moves over it.
   Only drawn for ~0.5 s at a switch, so the 30fps recording is not affected. */
(function(){
const STD=['fade','black','white','flash','slide','slideup','zoom','zoomout','wipe','diag','circle'];
const STY=['whip','doors','leak','bands','reveal','tilt','card','strips','grid','frame','line','pip','curl','mono','blur','shake','mosaic','glitch','sweep','shatter','curtain','polaroid','flip','mirror','film','hbands','punch','cube'];
const MS={zoomout:420,diag:440,card:620,strips:520,grid:620,frame:560,line:560,pip:600,curl:520,mono:640,blur:420,shake:460,mosaic:560,glitch:440,sweep:560,shatter:620,curtain:700,polaroid:680,flip:440,mirror:480,film:640,hbands:520,punch:320,cube:500};
const NAMES={zoomout:['Zoom out','Zum keluar'],diag:['Diagonal','Serong'],card:['Card','Kad kecil'],strips:['4 strips','4 jalur'],grid:['Collage','Kolaj'],frame:['White frame','Bingkai putih'],line:['Line open','Garis buka'],
  pip:['Pop corner','Kotak sudut'],curl:['Page turn','Selak halaman'],mono:['B&W','Hitam putih'],blur:['Zoom blur','Zum kabur'],shake:['Shake','Gegar'],mosaic:['Mosaic','Mozek'],glitch:['Glitch','Glitch'],
  sweep:['Light sweep','Cahaya lintas'],shatter:['Shatter','Pecah'],curtain:['Curtain','Tirai'],polaroid:['Polaroid','Polaroid'],flip:['Flip','Terbalik'],mirror:['Split','Belah'],film:['Old film','Filem lama'],
  hbands:['6 strips','6 jalur'],punch:['Punch','Zum lompat'],cube:['Squeeze','Himpit'],autos:['Auto Stylist','Auto Stylist']};
window.JFX_STD=STD;window.JFX_STY=STY;window.JFX_MS=MS;
// names: added to the translations (English + Malay; other languages fall back to English)
try{for(const k in NAMES){I18N.en['tr_'+k]=NAMES[k][0];if(I18N.ms)I18N.ms['tr_'+k]=NAMES[k][1];}
  I18N.en.tr_auto='Auto Standard';if(I18N.ms)I18N.ms.tr_auto='Auto Standard';}catch(e){}
const rnd=i=>{const x=Math.sin(i*127.1+311.7)*43758.5453;return x-Math.floor(x);};
/* draws effect k; returns false when k is not one of these */
window.joinFx=function(k,p,e,A,B,X,Y,W,H,c){
  if(!MS[k])return false;
  const F=c.filter;
  const clip=(x,y,w,h)=>{c.save();c.beginPath();c.rect(x,y,w,h);c.clip();};
  const box=(col,a,x,y,w,h)=>{if(a<=0.003)return;c.filter='none';c.globalAlpha=Math.min(1,a);c.fillStyle=col;c.fillRect(x,y,w,h);c.globalAlpha=1;c.filter=F;};
  const old=(x,y,w,h,a)=>{if(a!==undefined){if(a<=0.003)return;c.globalAlpha=Math.min(1,a);}A(x,y,w,h);c.globalAlpha=1;};
  // the whole earlier picture scaled by s around point (px,py), shown only inside rect r
  const part=(r,px,py,s,dx,dy,a)=>{clip(X+r[0]*s+px*(1-s)+dx,Y+r[1]*s+py*(1-s)+dy,r[2]*s,r[3]*s);old(X+px*(1-s)+dx,Y+py*(1-s)+dy,W*s,H*s,a);c.restore();};
  const q=(d)=>Math.max(0,Math.min(1,d));
  const sm=t=>t*t*(3-2*t);
  const bw=Math.max(3,Math.min(W,H)*0.018);
  B(X,Y,W,H);clip(X,Y,W,H);
  switch(k){
    case 'zoomout':{const s=1-0.55*e;old(X+W*(1-s)/2,Y+H*(1-s)/2,W*s,H*s,1-e);break;}
    case 'diag':{const N=40,rh=H/N,sk=H*0.6;for(let i=0;i<N;i++){const xb=e*(W+sk)-(1-i/N)*sk;clip(X+xb,Y+i*rh,W,rh+1);old(X,Y,W,H);c.restore();}
      break;}
    case 'card':{const a=sm(q(p/0.55)),s=1-0.45*a,fy=Math.pow(q((p-0.55)/0.45),2)*H*1.1;const w=W*s,h=H*s,x=X+(W-w)/2,y=Y+(H-h)/2-fy;
      box('#fff',1,x-bw,y-bw,w+bw*2,h+bw*2);old(x,y,w,h);break;}
    case 'strips':{const n=4,sw=W/n;for(let i=0;i<n;i++){const t=sm(q(p*1.6-i*0.2)),d=(i%2?1:-1)*t*H;clip(X+i*sw,Y,sw+1,H);old(X,Y+d,W,H);c.restore();}break;}
    case 'grid':{const hw=W/2,hh=H/2;for(let j=0;j<4;j++){const cx=(j%2)*hw,cy=Math.floor(j/2)*hh,t=sm(q(p*1.5-j*0.12)),s=1-t,px=cx+hw/2,py=cy+hh/2;if(s<=0.01)continue;
        const g=bw*(1-s)*2;box('#fff',1,X+px+(cx-px)*s-g,Y+py+(cy-py)*s-g,hw*s+g*2,hh*s+g*2);part([cx,cy,hw,hh],px,py,s,0,0,1);}break;}
    case 'frame':{old(X,Y,W,H,1-e);const s=0.15+1.1*e,w=W*s,h=H*s,x=X+(W-w)/2,y=Y+(H-h)/2,a=1-q((p-0.75)/0.25);
      box('#fff',a,x,y,w,bw);box('#fff',a,x,y+h-bw,w,bw);box('#fff',a,x,y,bw,h);box('#fff',a,x+w-bw,y,bw,h);break;}
    case 'line':{const lw=W*sm(q(p/0.35)),o=sm(q((p-0.35)/0.65))*H/2;clip(X,Y,W,H/2-o);old(X,Y,W,H);c.restore();clip(X,Y+H/2+o,W,H/2-o+1);old(X,Y,W,H);c.restore();
      const a=1-q((p-0.85)/0.15);box('#fff',a,X+(W-lw)/2,Y+H/2-o-bw/2,lw,bw);if(o>0)box('#fff',a,X+(W-lw)/2,Y+H/2+o-bw/2,lw,bw);break;}
    case 'pip':{const a=sm(q(p/0.6)),s=1-0.68*a,tx=X+W*0.95-W*0.32,ty=Y+H*0.06;const w=W*s,h=H*s;let x=X+(tx-X)*a,y=Y+(ty-Y)*a;
      const z=1-sm(q((p-0.7)/0.3));const w2=w*z,h2=h*z;x+=(w-w2)/2;y+=(h-h2)/2;if(z>0.02){box('#fff',1,x-bw,y-bw,w2+bw*2,h2+bw*2);old(x,y,w2,h2);}break;}
    case 'curl':{const w=W*(1-e),pg=Math.min(W*e*0.35,W*0.18);old(X,Y,w,H);box('#000',0.25*e,X,Y,w,H);box('#e9e4da',1-q((p-0.85)/0.15),X+w,Y,pg,H);box('#000',0.18,X+w,Y,bw,H);break;}
    case 'mono':{const fa=p<0.55?1:1-sm(q((p-0.55)/0.45));c.filter=(F&&F!=='none'?F+' ':'')+'grayscale(1)';old(X,Y,W,H,fa);c.filter=F;old(X,Y,W,H,1-q(p/0.4));break;}
    case 'blur':{for(let i=3;i>=0;i--){const s=1+e*0.12*i*2.2;old(X+W*(1-s)/2,Y+H*(1-s)/2,W*s,H*s,(1-e)*(i?0.33:1));}break;}
    case 'shake':{const a=(1-p)*W*0.045,dx=Math.sin(p*46)*a,dy=Math.cos(p*37)*a*0.6,s=1+0.2*e;old(X+W*(1-s)/2+dx,Y+H*(1-s)/2+dy,W*s,H*s,1-sm(q((p-0.4)/0.6)));break;}
    case 'mosaic':{const cx=6,cy=10,tw=W/cx,th=H/cy;for(let j=0;j<cx*cy;j++){if(rnd(j)<e)continue;clip(X+(j%cx)*tw,Y+Math.floor(j/cx)*th,tw+1,th+1);old(X,Y,W,H);c.restore();}break;}
    case 'glitch':{const n=8,bh=H/n,f=Math.floor(p*14),amp=(1-p)*W*0.09,fa=1-sm(q((p-0.55)/0.45));for(let i=0;i<n;i++){const dx=(rnd(f*13+i)-0.5)*2*amp;clip(X,Y+i*bh,W,bh+1);old(X+dx,Y,W,H,fa);c.restore();}
      if(f%2===0)box(f%4?'#ff2d55':'#00e5ff',0.22*fa,X,Y,W,H);break;}
    case 'sweep':{old(X,Y,W,H,1-e);const bx=X-W*0.5+p*W*1.6,a=1-Math.abs(2*p-1);box('#fff1d6',0.55*a,bx,Y,W*0.32,H);box('#ffd28a',0.35*a,bx-W*0.12,Y,W*0.12,H);box('#ffd28a',0.35*a,bx+W*0.32,Y,W*0.12,H);break;}
    case 'shatter':{const n=3,tw=W/n,th=H/n;for(let j=0;j<9;j++){const ix=j%n,iy=Math.floor(j/n),t=sm(q(p*1.4-rnd(j)*0.4)),s=1-t*0.8,cx=ix*tw+tw/2,cy=iy*th+th/2,dx=(cx-W/2)*t*1.6,dy=(cy-H/2)*t*1.6+t*t*H*0.3;
        if(s<=0.21&&t>=1)continue;box('#fff',1-t,X+cx-tw*s/2+dx-bw/2,Y+cy-th*s/2+dy-bw/2,tw*s+bw,th*s+bw);part([ix*tw,iy*th,tw,th],cx,cy,s,dx,dy,1-t*t);}break;}
    case 'curtain':{if(p<0.5){old(X,Y,W,H);const d=sm(p*2)*W/2;box('#111',1,X,Y,d,H);box('#111',1,X+W-d,Y,d,H);}else{const d=sm((1-p)*2)*W/2;box('#111',1,X,Y,d,H);box('#111',1,X+W-d,Y,d,H);}break;}
    case 'polaroid':{const a=sm(q(p/0.45)),s=1-0.4*a,fy=Math.pow(q((p-0.45)/0.55),2)*H*1.2,w=W*s,h=H*s,x=X+(W-w)/2,y=Y+(H-h)/2-h*0.05*a+fy,m=bw*2*a;
      box('#fbfaf6',1,x-m,y-m,w+m*2,h+m*(a>0?5:2));old(x,y,w,h);break;}
    case 'flip':{const w=W*(1-e);old(X+(W-w)/2,Y,w,H,1);box('#000',0.5*e,X+(W-w)/2,Y,w,H);break;}
    case 'mirror':{const o=e*H/2;clip(X,Y,W,H/2-o);old(X,Y-o,W,H);c.restore();clip(X,Y+H/2+o,W,H/2-o+1);old(X,Y+o,W,H);c.restore();break;}
    case 'film':{const f=Math.floor(p*20),fa=1-sm(q((p-0.45)/0.55)),fl=rnd(f)*0.25;c.filter=(F&&F!=='none'?F+' ':'')+'sepia(0.8)';old(X,Y,W,H,fa);c.filter=F;
      box('#fff',fl*fa,X,Y,W,H);const bb=H*0.08*Math.sin(Math.PI*p);box('#000',1,X,Y,W,bb);box('#000',1,X,Y+H-bb,W,bb);
      for(let i=0;i<3;i++)box('#000',0.35*fa,X+rnd(f*7+i)*W,Y,1.5,H);break;}
    case 'hbands':{const n=6,bh=H/n;for(let i=0;i<n;i++){const t=sm(q(p*1.7-i*0.12)),off=(i%2?1:-1)*t*W;clip(X,Y+i*bh,W,bh+1);old(X+off,Y,W,H);c.restore();}break;}
    case 'punch':{const s=1+1.4*p*p;old(X+W*(1-s)/2,Y+H*(1-s)/2,W*s,H*s,p<0.7?1:1-(p-0.7)/0.3);break;}
    case 'cube':{const w=W*(1-e);old(X,Y,w,H);box('#000',0.55*e,X,Y,w,H);break;}
  }
  c.restore();return true;
};
})();
