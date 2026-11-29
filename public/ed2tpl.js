/* Editor templates: the same built-in templates as the app (same JSON shape, so templates shared from the app open here too) */
(function(){
const MS=()=>typeof LANG!=='undefined'&&LANG==='ms',T=(en,ms)=>MS()?ms:en;
const SONG_BPM={ceria:112,santai:80,dapur:100,epik:90,tenaga:128,lembut:70};
const TRANS=['none','fade','black','white','flash','slide','slideup','zoom','whip','wipe','circle','doors','leak','bands','reveal','tilt'];
const EFFECTS=['none','zoomin','zoomout','panl','panr','shake','pulse','sway','blink','dutch'];
const DECO=['petals','sakura','bubbles','rain','snow','hearts','confetti','sparkle','bokeh','leaves','stars','steam'];
const slot=(dur,fx='none',trans='none',look='std',fi=0,fo=0)=>({dur,fx,trans,look,fi,fo});
const tx=(text,s,e,style='boxword',col='white',anim='pop',y=0.78,font='bricolage',scale=1,kind='text')=>({kind,text,s:Math.round(s*1e6),e:Math.round(e*1e6),style,col,anim,x:0.5,y,font,scale});
const fx=(k,at)=>({kind:'sfx',sfx:k,s:Math.round(at*1e6),e:Math.round(at*1e6+900000),vol:1});
const tpl=(name,slots,layers,sounds=[],W=1080,H=1920)=>({name,W,H,slots,layers,sounds});
const joins=d=>{const o=[];let a=0;for(let i=0;i<d.length-1;i++){a+=d[i];o.push(a);}return o;};
const f4=v=>v.toFixed(4);
function builtin(){
  const L=[],add=(id,j,cat='life')=>{if(!j.cat)j.cat=cat;L.push({id:'b_'+id,name:j.name,j,kind:'built'});};
  {const d=[2,1.5,1.5,1.5,2.5];
    add('food',tpl(T('Food promo','Promosi Makanan'),[slot(2,'zoomin','none','warm'),slot(1.5,'panl','slide','warm'),slot(1.5,'zoomout','whip','warm'),slot(1.5,'panr','slide','warm'),slot(2.5,'zoomin','zoom','warm',0,0.6)],
      [tx(T('SO TASTY!','SEDAP!'),0.2,2,'boxword','yellow','pop',0.2,'bricolage',1.4),tx(T('Special price today','Harga istimewa hari ini'),6.6,9,'darkbox','yellow','slide')],joins(d).map(x=>fx('whoosh',x-0.15))));}
  add('menu',tpl(T("Today's menu",'Menu Hari Ini'),[0,1,2,3].map(i=>slot(2.5,'zoomin',i?'fade':'none','warm')),
    [tx(T("TODAY'S MENU",'MENU HARI INI'),0,10,'highlight','gold','fade',0.12),tx(T('Dish 1','Hidangan 1'),0.3,2.5,'darkbox'),tx(T('Dish 2','Hidangan 2'),2.6,5,'darkbox'),tx(T('Dish 3','Hidangan 3'),5.1,7.5,'darkbox'),tx(T('Dish 4','Hidangan 4'),7.6,10,'darkbox')]));
  add('flash',tpl(T('Flash sale','Jualan Kilat'),[slot(2,'pulse','none','pop'),slot(2,'shake','flash','pop'),slot(2.5,'zoomin','flash','pop')],
    [tx(T('FLASH SALE','JUALAN KILAT'),0.1,4,'boxword','red','shake',0.18,'bricolage',1.3),tx(T('Limited stock!','Stok terhad!'),4.1,6.5,'boxword','yellow','pop',0.75)],[fx('ding',0.1),fx('cash',4.1)]));
  add('review',tpl(T('Testimonial','Testimoni'),[0,1,2].map(i=>slot(3,'zoomin',i?'fade':'none','soft')),
    [tx(T('“Really good!”','“Sedap sangat!”'),0.3,3,'shadow','white','type',0.7,'lobster',1.2),tx(T('“Will order again”','“Mesti order lagi”'),3.2,6,'shadow','white','type',0.7,'lobster',1.2),tx(T('— Happy customers','— Pelanggan kami'),6.2,9,'darkbox','gold','fade',0.8)]));
  add('beforeafter',tpl(T('Before & after','Sebelum & Selepas'),[slot(3,'zoomin'),slot(3.5,'zoomin','wipe')],[tx(T('BEFORE','SEBELUM'),0.2,3,'boxword','white','pop',0.15),tx(T('AFTER','SELEPAS'),3.2,6.5,'boxword','yellow','pop',0.15)],[fx('whoosh',2.85)]));
  add('open',tpl(T("We're open",'Kami Dah Buka'),[slot(2.5,'zoomin','none','cine',0.5),slot(2.5,'panl','doors','cine'),slot(3,'zoomout','fade','cine',0,0.6)],
    [tx(T("WE'RE OPEN!",'KAMI DAH BUKA!'),0.4,4,'neon','gold','pop',0.25,'bricolage',1.3),tx(T('Come and visit us','Jemput datang'),5.2,8,'darkbox','white','slide')],[fx('ding',0.4)]));
  {const n=5;add('steps',tpl(T('Recipe steps','Resepi Langkah demi Langkah'),[...Array(n)].map((_,i)=>slot(2.5,'zoomin',i?'slide':'none')),[...Array(n)].map((_,i)=>tx(T('Step '+(i+1),'Langkah '+(i+1)),i*2.5+0.2,i*2.5+2.4,'boxword','gold','slide',0.16))));}
  add('greet',tpl(T('Festive greeting','Ucapan Perayaan'),[0,1,2].map(i=>slot(3,'zoomin',i?'fade':'none','soft',i===0?0.6:0,i===2?0.8:0)),
    [tx(T("Season's Greetings",'Salam Perayaan'),0.5,9,'glow','gold','fade',0.3,'lobster',1.4),tx(T('From all of us','Daripada kami semua'),6,9,'shadow','white','fade',0.75)]));
  add('slides',tpl(T('Photo slideshow','Slideshow Gambar'),[...Array(6)].map((_,i)=>slot(2,i%2?'zoomout':'zoomin',i?'fade':'none')),[]));
  add('energy',tpl(T('Fast & lively','Cepat & Bertenaga'),[...Array(8)].map((_,i)=>slot(0.8,'pulse',i===0?'none':i%2===0?'flash':'whip','pop')),[tx(T("LET'S GO!",'JOM!'),0,1.6,'bubble','yellow','pop',0.4,'bricolage',1.6)]));
  add('new',tpl(T('New product','Produk Baru'),[slot(2,'zoomin'),slot(2,'sway','zoom'),slot(2,'zoomout','zoom'),slot(2.5,'zoomin','circle')],
    [tx(T('NEW!','BARU!'),0.2,3,'d3','yellow','pop',0.2,'bricolage',1.6),tx(T('Get yours now','Dapatkan sekarang'),6.2,8.5,'boxword','white','slide')],[fx('pop',0.2)]));
  add('cine',tpl(T('Cinematic story','Kisah Sinematik'),[0,1,2].map(i=>slot(3,i===1?'panl':'zoomin',i?'black':'none','cine',i===0?0.8:0,i===2?1:0)),[tx(T('Our story','Kisah Kami'),0.6,3,'retro','gold','fade',0.5,'lobster',1.3)]));
  add('tips',tpl(T('Quick tips','Tip Ringkas'),[0,1,2,3].map(i=>slot(3,'zoomin',i?'slideup':'none')),[0,1,2,3].map(i=>tx('Tip #'+(i+1),i*3+0.2,i*3+2.9,'highlight','yellow','slide',0.15))));
  add('count',tpl(T('Countdown','Kiraan Detik'),[0,1,2,3].map(i=>slot(1,'pulse',i?'flash':'none')),
    [tx('3',0,1,'outline','white','pop',0.45,'bricolage',3),tx('2',1,2,'outline','white','pop',0.45,'bricolage',3),tx('1',2,3,'outline','white','pop',0.45,'bricolage',3),tx(T('START!','MULA!'),3,4,'boxword','yellow','pop',0.45,'bricolage',1.6)],[fx('pop',0),fx('pop',1),fx('pop',2),fx('ding',3)]));
  add('thanks',tpl(T('Thank you ending','Penutup Terima Kasih'),[slot(3,'zoomin'),slot(3,'zoomout','fade','std',0,1)],
    [tx(T('Thank you for watching','Terima kasih kerana menonton'),0.3,3,'shadow','white','fade',0.5,'bricolage',1.1),tx(T('Follow us for more','Ikuti kami untuk lagi'),3.2,6,'boxword','gold','pop',0.75)]));
  add('music',tpl(T('Music video','Video Muzik'),[...Array(6)].map((_,i)=>slot(1.5,i%2?'pulse':'sway',i?'flash':'none','cine')),[]));
  const cats={food:'food',menu:'food',flash:'sale',review:'sale',beforeafter:'life',open:'sale',steps:'food',greet:'greet',slides:'life',energy:'music',new:'sale',cine:'music',tips:'life',count:'life',thanks:'greet',music:'music'};
  L.forEach(it=>it.j.cat=cats[it.id.slice(2)]||'life');
  return showcase().concat(stories(),withMusic(),L);
}
function withMusic(){
  const S=[
    ['quickrecipe','food','Quick recipe','Resepi pantas','dapur',6,4,['zoomin','panl','panr'],['slide','whip'],'warm',['EASY RECIPE','RESEPI MUDAH'],null,i=>['Step '+(i+1),'Langkah '+(i+1)],'boxword','gold'],
    ['yum','food','So yummy','Sedapnya!','ceria',8,2,['pulse','zoomin'],['flash','zoom'],'pop',['SO YUMMY!','SEDAPNYA!'],null,null,'bubble'],
    ['weekmenu','food',"This week's menu",'Menu minggu ini','santai',5,4,['zoomin','zoomout'],['fade'],'warm',['THIS WEEK','MINGGU INI'],null,i=>[['Monday','Isnin'],['Tuesday','Selasa'],['Wednesday','Rabu'],['Thursday','Khamis'],['Friday','Jumaat']][i],'darkbox','white'],
    ['special','food',"Chef's special",'Hidangan istimewa','epik',4,4,['zoomin','panl'],['black'],'cine',["Chef's Special",'Hidangan Istimewa'],null,null,'glow','gold','lobster'],
    ['coffee','food','Morning coffee','Kopi pagi','santai',4,4,['zoomin','sway'],['fade'],'soft',['Morning coffee ☕','Kopi pagi ☕'],null,null,'shadow','white','lobster'],
    ['dessert','food','Cakes & desserts','Kek & pencuci mulut','lembut',5,4,['zoomin','zoomout'],['fade','circle'],'soft',['Sweet treats','Manis-manis'],null,null,'glow','pink','lobster'],
    ['nightmarket','food','Night market','Pasar malam','tenaga',8,2,['shake','pulse'],['whip','flash'],'pop',['NIGHT MARKET','PASAR MALAM'],null,null,'neon','orange'],
    ['grand','sale','Grand opening','Pembukaan besar','tenaga',8,2,['zoomin','pulse'],['flash','zoom'],'pop',['GRAND OPENING','PEMBUKAAN BESAR'],['Come and visit!','Jemput datang!'],null,'d3'],
    ['discount','sale','Big discount','Diskaun besar','tenaga',6,2,['shake','pulse'],['flash'],'pop',['50% OFF','DISKAUN 50%'],['Limited time','Masa terhad'],null,'boxword','red'],
    ['b1f1','sale','Buy 1 free 1','Beli 1 percuma 1','ceria',6,2,['pulse','zoomin'],['zoom','slide'],'pop',['BUY 1 FREE 1','BELI 1 PERCUMA 1'],null,null,'bubble'],
    ['launch','sale','New launch','Produk baru','epik',5,4,['zoomin','sway'],['zoom','circle'],'cine',['NEW!','BARU!'],['Get yours now','Dapatkan sekarang'],null,'d3'],
    ['testi','sale','Happy customers','Pelanggan gembira','santai',4,4,['zoomin'],['fade'],'soft',['Happy customers','Pelanggan gembira'],null,null,'shadow','white','lobster'],
    ['order','sale','Order now','Order sekarang','dapur',5,2,['pulse','zoomin'],['slide','whip'],'warm',['ORDER NOW','ORDER SEKARANG'],['Message us today','Mesej kami hari ini'],null,'boxword','gold'],
    ['monthend','sale','Month-end sale','Promosi hujung bulan','tenaga',8,2,['shake','zoomin'],['flash','whip'],'pop',['MONTH-END SALE','PROMOSI HUJUNG BULAN'],null,null,'neon','yellow'],
    ['bday','greet','Happy birthday','Hari jadi','ceria',6,4,['zoomin','sway'],['fade','zoom'],'soft',['Happy Birthday!','Selamat Hari Jadi!'],null,null,'glow','pink','lobster'],
    ['festive','greet','Festive wishes','Ucapan perayaan','lembut',5,4,['zoomin','zoomout'],['fade'],'soft',['Happy Holidays','Selamat Hari Raya'],['From all of us','Daripada kami semua'],null,'glow','gold','lobster'],
    ['thankyou','greet','Thank you','Terima kasih','lembut',4,4,['zoomin'],['fade'],'soft',['Thank you!','Terima kasih!'],null,null,'shadow','white','lobster'],
    ['celebrate','greet','Celebrate','Sambutan','epik',6,4,['zoomin','panl'],['black','fade'],'cine',["Let's celebrate",'Mari meraikan'],null,null,'retro','gold'],
    ['vlog','life','Daily vlog','Vlog harian','santai',6,4,['zoomin','panr'],['fade','slide'],'soft',['My day','Hari saya'],null,null,'highlight','yellow'],
    ['trip','life','Trip','Jalan-jalan','ceria',8,4,['panl','panr','zoomin'],['slide','slideup'],'pop',['Holiday time!','Masa bercuti!'],null,null,'bubble','cyan'],
    ['ba2','life','Before & after','Sebelum & selepas','epik',2,8,['zoomin'],['wipe'],'std',null,null,i=>[['BEFORE','SEBELUM'],['AFTER','SELEPAS']][i],'boxword','white'],
    ['memories','life','Memories','Kenangan','lembut',8,4,['zoomin','zoomout'],['fade'],'soft',['Memories','Kenangan'],null,null,'glow','white','lobster'],
    ['howto','life','3-step how-to','Tutorial 3 langkah','dapur',3,8,['zoomin'],['slide'],'std',null,null,i=>['Step '+(i+1),'Langkah '+(i+1)],'boxword','gold'],
    ['top5','life','Top 5','5 terbaik','ceria',5,4,['zoomin','pulse'],['slideup'],'pop',null,null,i=>['#'+(5-i),'#'+(5-i)],'d3'],
    ['weekend','life','Weekend','Hujung minggu','ceria',6,4,['sway','zoomin'],['slide','fade'],'pop',['Weekend!','Hujung minggu!'],null,null,'bubble','orange'],
    ['story','life','Business story','Kisah usahawan','epik',6,4,['zoomin','panl'],['black'],'cine',['From a small kitchen…','Dari dapur kecil…'],['…to many happy customers','…kepada ramai pelanggan'],null,'retro','gold','lobster'],
    ['beat16','music','Fast beat','Rentak laju','tenaga',16,1,['pulse','shake'],['flash','whip'],'pop',null],
    ['cinematic','music','Cinematic','Sinematik','epik',6,4,['zoomin','panl','panr'],['black'],'cine',null],
    ['lofi','music','Lo-fi chill','Lo-fi santai','santai',8,4,['zoomin','sway'],['fade'],'soft',null],
    ['quick','music','Quick cuts','Potongan pantas','ceria',12,2,['zoomin','pulse'],['whip','zoom','flash'],'pop',null],
    ['doors','music','Doors & circles','Pintu & bulatan','ceria',8,4,['zoomin'],['doors','circle','wipe'],'pop',null],
    ['asmr','food','Food ASMR','ASMR makanan','santai',6,4,['zoomin','zoomout'],['fade'],'warm',['Food ASMR','ASMR Makanan'],null,null,'glow','white','lobster'],
    ['plating','food','Plating','Hiasan hidangan','epik',4,4,['zoomin','sway'],['circle','fade'],'cine',['The final touch','Sentuhan akhir'],null,null,'retro','gold','lobster'],
    ['iftar','food','Iftar menu','Menu berbuka','lembut',5,4,['zoomin','zoomout'],['fade'],'warm',['Iftar Menu','Menu Berbuka'],['Order before 4pm','Tempah sebelum 4 petang'],null,'glow','gold','lobster'],
    ['catering','food','Catering','Tempahan katering','dapur',6,4,['zoomin','panl'],['fade','slide'],'warm',['CATERING','KATERING'],['Book early','Tempah awal'],null,'darkbox','gold','bricolage'],
    ['kitchentour','life','Kitchen tour','Lawatan dapur','ceria',6,4,['panl','panr'],['slide','whip'],'pop',['Kitchen tour','Lawatan dapur'],null,null,'bubble','cyan','bricolage'],
    ['behind','life','Behind the scenes','Di sebalik tabir','santai',6,4,['panr','zoomin'],['slideup','fade'],'soft',['Behind the scenes','Di sebalik tabir'],null,null,'highlight','yellow','bricolage'],
    ['dayshop','life','A day at the shop','Sehari di kedai','santai',8,4,['zoomin','panl','panr'],['fade','slide'],'soft',['A day at the shop','Sehari di kedai'],null,null,'shadow','white','lobster'],
    ['reasons','sale','3 reasons','3 sebab','tenaga',3,4,['zoomin','pulse'],['zoom','flash'],'pop',null,null,i=>[['Reason #1','Sebab #1'],['Reason #2','Sebab #2'],['Reason #3','Sebab #3']][i],'boxword','yellow','bricolage'],
    ['unbox','sale','Unboxing','Buka kotak','ceria',6,2,['pulse','zoomin'],['zoom','flash'],'pop',['UNBOXING','BUKA KOTAK'],null,null,'bubble','yellow','bricolage'],
    ['hype','music','Hype reel','Video hype','tenaga',10,1,['shake','pulse'],['flash','whip'],'pop',['LET\'S GO!','JOM!'],null,null,'neon','orange','bricolage'],
    ['elegant','music','Elegant','Elegan','lembut',5,4,['zoomin','zoomout'],['white','fade'],'soft',['Elegant moments','Detik elegan'],null,null,'glow','white','lobster'],
    ['weekend2','greet','Weekend special','Istimewa hujung minggu','ceria',5,4,['zoomin','sway'],['zoom','fade'],'pop',['Happy weekend!','Selamat hujung minggu!'],null,null,'bubble','pink','bricolage'],
    ['piano','music','Soft piano','Piano lembut','lembut',6,4,['zoomin','zoomout'],['fade','white'],'soft',null]];
  return S.map(([id,cat,en,ms,song,n,beats,fxs,trs,look,title,sub,each,tStyle='boxword',tCol='yellow',tFont='bricolage'])=>{
    const d=beats*60/SONG_BPM[song],total=d*n;
    const slots=[...Array(n)].map((_,k)=>slot(d,fxs[k%fxs.length],k?trs[k%trs.length]:'none',look,k===0?0.3:0,k===n-1?0.8:0));
    const lays=[];if(title)lays.push(tx(T(title[0],title[1]),0.1,Math.min(total,d*2),tStyle,tCol,'pop',0.2,tFont,1.3));
    if(each)for(let k=0;k<n;k++){const p=each(k);lays.push(tx(T(p[0],p[1]),k*d+0.1,(k+1)*d-0.05,tStyle,tCol,'slide',title&&k<2?0.75:0.18,tFont,1.1));}
    if(sub)lays.push(tx(T(sub[0],sub[1]),Math.max(0,total-d*2),total,'darkbox','white','slide',0.8));
    const j=tpl(T(en,ms),slots,lays);j.cat=cat;j.music=song;return {id:'b_'+id,name:T(en,ms),j,kind:'built'};});
}
function showcase(){
  const out=[],tn=window.ED2_NAMES||{tr:k=>k,fx:k=>k};
  {const beat=60/112,d=beat*4,n=16,total=d*n,trs=TRANS.filter(x=>x!=='none'),fxs=EFFECTS.filter(x=>x!=='none');
    const looks=['supermassive','super','fantastic','superior','cine','warm','pop','vhs','drama','soft','old','bw'];
    const slots=[...Array(n)].map((_,k)=>{const o=slot(d,fxs[k%fxs.length],k?trs[(k-1)%trs.length]:'none',looks[k%looks.length],k===0?0.5:0,k===n-1?1.2:0);o.dn=true;
      if(k===2)o.blur=true;if(k===3)o.kf='0,1.0000,0.0000,0.0000;1500000,1.6000,0.1000,-0.0800';if(k===6)o.speed=0.5;if(k===9)o.speed=2;if(k===11){o.sat=0.3;o.con=0.15;}return o;});
    const L=[];const t0=tx(T('EVERYTHING','SEMUA FUNGSI'),0,d*2,'d3','gold','pop',0.2,'anton',1.5);t0.kf='0,1.5000,0.0000,-0.3000;1600000,1.5000,0.0000,-0.1200;3200000,1.2000,0.0000,-0.1500';L.push(t0);
    L.push(tx(T('ProMultiCam editor','Editor ProMultiCam'),0.4,d*2,'plain','yellow','fade',0.36,'dancing',1.1));
    const styles=['boxword','outline','plain','shadow','glow','neon','gradient','d3','bubble','darkbox','highlight','retro'],fonts=['bricolage','poppins','montserrat','bebas','anton','playfair','lobster','pacifico','dancing','marker'],
      cols=['white','yellow','gold','orange','red','pink','cyan','white'],anims=['pop','slide','fade','type','shake'];
    for(let k=2;k<n-1;k++)L.push(tx(tn.tr(trs[(k-1)%trs.length])+' · '+tn.fx(fxs[k%fxs.length]),k*d+0.1,(k+1)*d-0.05,styles[k%styles.length],cols[k%cols.length],anims[k%anims.length],0.8,fonts[k%fonts.length],0.9));
    L.push(tx(T('Thank you!','Terima kasih!'),(n-1)*d,total,'glow','gold','type',0.45,'lobster',1.4));
    const st=(e,s,en,y,anim,sc,x)=>{const o=tx(e,s,en,'boxword','white',anim,y,'bricolage',sc,'sticker');o.x=x;return o;};
    L.push(st('🔥',d*4,d*6,0.3,'pop',1.2,0.78),st('😋',d*8,d*10,0.3,'shake',1.2,0.22),st('💯',d*12,d*14,0.28,'pop',1.3,0.75));
    DECO.forEach((k,i)=>{const s0=i*total/DECO.length;L.push(tx(k,s0,s0+total/DECO.length+d*0.6,'boxword','white','none',0.78,'bricolage',1,'deco'));});
    const snd=[fx('whoosh',d-0.1),fx('pop',d*4),fx('ding',d*6),fx('drum',d*8),fx('clap',d*12),fx('cash',d*14)];
    const j=tpl(T('Everything ✨','Semua fungsi ✨'),slots,L,snd);j.cat='super';j.music='ceria';out.push({id:'b_superall',name:j.name,j,kind:'built'});}
  {const d=4*60/112,n=13,total=d*n;
    const plan=[['dutch','none','cine'],['zoomin','leak','warm'],['sway','white','bw'],['panr','leak','warm'],['dutch','tilt','cine'],['zoomin','none','cine'],['dutch','tilt','cine'],['zoomout','none','std'],
      ['zoomin','bands','cine'],['zoomin','reveal','cine'],['pulse','bands','cine'],['zoomin','leak','warm'],['dutch','white','cine']];
    const slots=plan.map(([f,tr,lk],k)=>slot(d,f,tr,lk,k===0?0.3:0,k===n-1?1:0));
    const t0=Math.round(10*d*1e6),t1=t0+350000,t2=Math.round(11*d*1e6);
    const a=tx('WEEKEND',0,total,'shadow','white','fade',0.42,'playfair',1.6);a.kf=`0,${f4(1.6)},0.0000,${f4(-0.08)};${t0},${f4(1.6)},0.0000,${f4(-0.08)};${t1},${f4(2.2)},0.0000,${f4(-0.08)};${t2},${f4(1.6)},0.0000,${f4(-0.08)}`;
    const j=tpl('Weekend story ✨',slots,[a,tx('Story',0.2,total,'plain','yellow','fade',0.47,'dancing',1.3)]);j.cat='super';j.music='ceria';out.push({id:'b_superweekend',name:j.name,j,kind:'built'});}
  {const d=4*60/90,n=10,total=d*n,trs=['leak','bands','reveal','tilt','circle','doors','leak','wipe','zoom'];
    const slots=[...Array(n)].map((_,k)=>{const o=slot(d,['zoomin','dutch','panl','panr','zoomout'][k%5],k?trs[(k-1)%trs.length]:'none','cine',k===0?0.8:0,k===n-1?1.5:0);o.blur=k%4===1;return o;});
    const L=[tx(T('THE STORY','KISAH KAMI'),0,total,'shadow','white','fade',0.42,'playfair',1.5),tx(T('begins','bermula'),0.3,total,'plain','gold','fade',0.47,'dancing',1.2),
      tx('bokeh',0,total,'boxword','white','none',0.78,'bricolage',0.7,'deco'),tx('sparkle',d*6,total,'boxword','white','none',0.78,'bricolage',0.8,'deco')];
    const j=tpl(T('Super cinematic','Super sinematik'),slots,L);j.cat='super';j.music='epik';out.push({id:'b_supercine',name:j.name,j,kind:'built'});}
  {const d=2*60/128,n=14,total=d*n,trs=['flash','whip','zoom','slide','bands','slideup','white','tilt'];
    const slots=[...Array(n)].map((_,k)=>{const o=slot(d,['pulse','shake','zoomin','blink'][k%4],k?trs[(k-1)%trs.length]:'none','pop');o.speed=k%5===4?1.5:1;return o;});
    const off=tx(T('50% OFF','DISKAUN 50%'),d*4,d*9,'d3','red','pop',0.4,'bebas',1.7);off.kf='0,1.0000,0.0000,0.0000;600000,1.4000,0.0000,0.0000;1200000,1.0000,0.0000,0.0000';
    const L=[tx(T('BIG SALE','JUALAN HEBAT'),0,d*4,'neon','yellow','shake',0.3,'anton',1.6),off,tx(T('ORDER NOW','ORDER SEKARANG'),d*9,total,'bubble','gold','slide',0.8,'poppins',1.2),
      tx('🛒',d*9,total,'boxword','white','shake',0.65,'bricolage',1.3,'sticker'),tx('confetti',0,d*5,'boxword','white','none',0.78,'bricolage',1.2,'deco'),tx('hearts',d*5,d*10,'boxword','white','none',0.78,'bricolage',1,'deco'),tx('stars',d*10,total,'boxword','white','none',0.78,'bricolage',1,'deco')];
    const j=tpl(T('Super promo','Super promosi'),slots,L,[fx('drum',0.05),fx('cash',d*4),fx('clap',d*9)]);j.cat='super';j.music='tenaga';out.push({id:'b_superparty',name:j.name,j,kind:'built'});}
  {const d=4*60/100,n=8,total=d*n;
    const slots=[...Array(n)].map((_,k)=>{const o=slot(d,['zoomin','panr','zoomin','sway'][k%4],k?['leak','slide','circle','whip'][k%4]:'none','warm',k===0?0.4:0,k===n-1?1:0);o.dn=true;o.kf=k%3===2?'0,1.0000,0.0000,0.0000;2000000,1.5000,0.0000,0.0500':'';return o;});
    const L=[tx(T("TODAY'S RECIPE",'RESEPI HARI INI'),0,d*2,'boxword','gold','pop',0.2,'anton',1.3)];
    for(let k=1;k<n-1;k++)L.push(tx(T('Step '+k,'Langkah '+k),k*d+0.1,(k+1)*d-0.05,'darkbox','white','slide',0.82,'poppins',1));
    L.push(tx(T('Enjoy!','Selamat menjamu selera!'),(n-1)*d,total,'glow','yellow','type',0.45,'lobster',1.2),tx('steam',0,total,'boxword','white','none',0.78,'bricolage',0.9,'deco'),tx('😋',(n-1)*d,total,'boxword','white','pop',0.3,'bricolage',1.3,'sticker'));
    const j=tpl(T('Super cooking','Super masakan'),slots,L,[fx('ding',(n-1)*d)]);j.cat='super';j.music='dapur';out.push({id:'b_supercook',name:j.name,j,kind:'built'});}
  return out;
}
function stories(){
  const L=[['wkstory','life','Weekend story','Cerita hujung minggu','WEEKEND','Story','santai',16,2],['foodstory','food','Food diary','Diari makan','FOOD','Diary','santai',14,2],
    ['tripstory','life','Travel diary','Diari kembara','TRAVEL','Diary','ceria',16,4],['shopstory','sale','Our shop','Kedai kami','OUR SHOP','Story','dapur',12,4]];
  const trs=['leak','tilt','bands','flash','reveal','slide','leak','white','tilt','zoom'],fxs=['zoomin','dutch','panr','zoomout','panl','zoomin'];
  return L.map(([id,cat,en,ms,big,small,song,n,beats])=>{const d=beats*60/SONG_BPM[song],total=d*n;
    const slots=[...Array(n)].map((_,k)=>slot(d,fxs[k%fxs.length],k?trs[k%trs.length]:'none','cine',k===0?0.4:0,k===n-1?0.9:0));
    const j=tpl(T(en,ms),slots,[tx(big,0,total,'shadow','white','fade',0.42,'playfair',1.6),tx(small,0.15,total,'plain','yellow','fade',0.47,'dancing',1.3)]);j.cat=cat;j.music=song;
    return {id:'b_'+id,name:T(en,ms),j,kind:'built'};});
}
const CATS=['all','super','food','sale','greet','life','music'];
const catName=k=>({all:T('All','Semua'),super:'Super ✨',food:T('Food','Makanan'),sale:T('Sales','Jualan'),greet:T('Wishes','Ucapan'),life:T('Life','Gaya hidup'),music:T('Music','Muzik')})[k]||k;
/* the edit → a template (videos/photos become empty boxes; text, stickers, brand, decorations and sound effects are kept) */
function fromProject(name,p){
  const slots=p.clips.map(c=>Object.assign(slot((c.outS-c.inS)/c.speed,c.fx,c.trans,c.look,c.fi,c.fo),{media:c.kind,speed:c.speed,bri:c.bri,con:c.con,sat:c.sat,blur:!!c.blur,kf:c.kf||'',dn:!!c.dn}));
  const ls=p.layers.filter(l=>['text','sticker','brand','deco'].includes(l.kind)).map(l=>({kind:l.kind,text:l.text,s:Math.round(l.s*1e6),e:Math.round(l.e*1e6),style:l.style,col:l.col,anim:l.anim,x:l.x,y:l.y,font:l.font,scale:l.scale,kf:l.kf||''}));
  const ss=p.sounds.filter(s=>s.kind==='sfx').map(s=>({kind:'sfx',sfx:s.sfx,s:Math.round(s.s*1e6),e:Math.round(s.e*1e6),vol:s.vol}));
  const j=tpl(name,slots,ls,ss,p.W,p.H);const m=p.sounds.find(s=>s.kind==='song');if(m)j.music=m.song;return j;
}
window.ED2T={builtin,CATS,catName,fromProject,TRANS,EFFECTS,DECO,SONG_BPM};
})();

