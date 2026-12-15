/* Each account on this phone/browser keeps its own videos, photos, drafts and settings — all on this device only.
   The first account after this update keeps the existing things; another account gets its own empty set. */
(function(){
  const DEVICE=['pmc_lang','pmc_name','pmc_guided','pmc_camguide','pmc_owner','pmc_cur_uid','pmc_bk_ok'];
  const ls=window.localStorage;const g=k=>{try{return ls.getItem(k);}catch(e){return null;}};
  window.pmcSfx=function(){const u=g('pmc_cur_uid')||'',o=g('pmc_owner')||'';if(!u)return o?'_guest':'';return u===o?'':'_'+u.slice(0,12);};
  function settingsKeys(){const a=[];for(let i=0;i<ls.length;i++){const k=ls.key(i);if(k&&k.startsWith('pmc')&&!k.startsWith('pmcU_')&&!DEVICE.includes(k))a.push(k);}return a;}
  window.addEventListener('pmc-auth',()=>{try{
    if(!window.PMC||!PMC.ready)return;const now=(PMC.user&&PMC.user.uid)||'',cur=g('pmc_cur_uid');
    if(cur===null){ls.setItem('pmc_cur_uid',now);if(now&&!g('pmc_owner'))ls.setItem('pmc_owner',now);return;}
    if(now&&!g('pmc_owner'))ls.setItem('pmc_owner',now);
    if(now===cur)return;
    /* another account: put this one's settings aside, bring the other's back, start again */
    const keep={};settingsKeys().forEach(k=>{keep[k]=ls.getItem(k);ls.removeItem(k);});ls.setItem('pmcU_'+(cur||'_guest'),JSON.stringify(keep));
    const back=JSON.parse(g('pmcU_'+(now||'_guest'))||'{}');Object.keys(back).forEach(k=>ls.setItem(k,back[k]));ls.removeItem('pmcU_'+(now||'_guest'));
    ls.setItem('pmc_cur_uid',now);setTimeout(()=>location.reload(),300);
  }catch(e){}});
})();
