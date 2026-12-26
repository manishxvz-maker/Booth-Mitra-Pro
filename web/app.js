(function () {
  'use strict';
  const M=window.BoothAggregate;
  const byId=id=>document.getElementById(id);
  const fmt=n=>n.toLocaleString('en-IN');
  let round=0, tv=false, paused=false, timer=null, snapshotMs=Date.now();
  const timeText=(ms)=>new Date(ms).toLocaleString('en-IN',{timeZone:'Asia/Kolkata',dateStyle:'medium',timeStyle:'medium'})+' IST';
  const snapshotText=()=>timeText(snapshotMs);
  const reportTime=()=>timeText(Date.now());
  function refreshFreshness(){
    const nowMs=Date.now(), f=M.freshness(snapshotMs,nowMs,paused);
    byId('timestamp').textContent='स्थानीय डेमो स्नैपशॉट '+(round+1)+'/9 · '+snapshotText();
    byId('rendered-time').textContent='स्क्रीन समय: '+timeText(nowMs);
    byId('freshness').setAttribute('data-state',f.state);
    byId('freshness-badge').textContent=f.state==='paused'?'डेमो फ़ीड रुकी · STALE DATA':f.stale?'पुराना डेमो डेटा · STALE DATA':'डेमो स्नैपशॉट';
    byId('last-synced').textContent='Last synced '+f.minutes+' min ago (local demo'+(f.seconds<60?' · '+f.seconds+' sec':'')+')';
    byId('freshness-detail').textContent=f.stale?'आखिरी स्थानीय स्नैपशॉट दिख रहा है; कोई लाइव सर्वर नहीं।':tv?'स्थानीय फ़िक्स्चर हर 15 सेकंड बदलता है; कोई लाइव सर्वर नहीं।':'स्थानीय फ़िक्स्चर; कोई लाइव सर्वर नहीं।';
  }
  function current(){return M.filter(M.sample(round),byId('area').value,byId('query').value);}
  function addCell(row, value) { const c=document.createElement('td');c.textContent=value;row.append(c);return c; }
  function render(){
    const rows=current(), s=M.summarize(rows);
    byId('centre-count').textContent=fmt(s.count);byId('total').textContent=fmt(s.total);
    byId('voted').textContent=fmt(s.voted);byId('pending').textContent=fmt(s.pending);byId('percent').textContent=M.percent(s)+'%';
    const scope=byId('area').value||'सभी क्षेत्र';const q=byId('query').value.trim();
    byId('scope').textContent='दायरा: '+scope+(q?' · खोज: '+q:'');
    refreshFreshness();
    byId('rows-badge').textContent=fmt(s.count)+' केंद्र';byId('rows').replaceChildren();byId('totals').replaceChildren();
    for(const r of rows){
      const tr=document.createElement('tr');
      const cell=addCell(tr,'');let title=document.createElement('span');title.className='centre-name';title.textContent=r.name;cell.append(title);
      const sub=document.createElement('span');sub.className='centre-id';sub.textContent=r.id+' · '+r.area;cell.append(sub);
      addCell(tr,fmt(r.total));addCell(tr,fmt(r.voted));addCell(tr,fmt(r.pending));
      const p=addCell(tr,'');const rate=document.createElement('div');rate.className='rate';p.append(rate);
      const bar=document.createElement('span');bar.className='bar';bar.setAttribute('aria-hidden','true');const fill=document.createElement('span');fill.style.width=M.percent(r)+'%';bar.append(fill);rate.append(bar);
      const rateNum=document.createElement('span');rateNum.className='rate-num';rateNum.textContent=M.percent(r)+'%';rate.append(rateNum);byId('rows').append(tr);
    }
    if(rows.length){
      const t=document.createElement('tr');addCell(t,'कुल ('+s.count+')');addCell(t,fmt(s.total));addCell(t,fmt(s.voted));addCell(t,fmt(s.pending));addCell(t,M.percent(s)+'%');byId('totals').append(t);
    }
    byId('empty').hidden=rows.length>0;byId('csv').disabled=!rows.length;byId('share').disabled=!rows.length;byId('print').disabled=!rows.length;
    byId('copy-wrap').hidden=true;byId('notice').textContent='';
  }
  function advance(){if(paused)return;round=(round+1)%9;snapshotMs=Date.now();render();}
  function tick(){if(tv&&!paused)advance();else refreshFreshness();}
  function startTimer(){if(timer===null)timer=setInterval(tick,15000);}
  function toggleFeed(){
    paused=!paused;
    byId('pause-feed').setAttribute('aria-pressed',String(paused));
    byId('pause-feed').textContent=paused?'डेमो फ़ीड फिर चलाएँ':'डेमो फ़ीड रोकें';
    byId('refresh').disabled=paused;
    // Resuming waits for the next fixture snapshot; do not change its timestamp here.
    refreshFreshness();
  }
  function toggleTV(){
    tv=!tv;document.body.classList.toggle('tv',tv);byId('tv').setAttribute('aria-pressed',String(tv));byId('tv').textContent=tv?'TV मोड बंद करें':'▣ TV वॉल मोड';
    render();
  }
  byId('area').addEventListener('change',render);byId('query').addEventListener('input',render);
  byId('reset').addEventListener('click',()=>{byId('area').value='';byId('query').value='';render();});
  byId('refresh').addEventListener('click',advance);byId('tv').addEventListener('click',toggleTV);byId('pause-feed').addEventListener('click',toggleFeed);
  byId('csv').addEventListener('click',()=>{
    const rows=current();if(!rows.length)return;
    const url=URL.createObjectURL(new Blob([M.csv(rows,snapshotText(),reportTime())],{type:'text/csv;charset=utf-8'}));
    const a=document.createElement('a');a.href=url;a.download='booth-mitra-pro-demo-aggregate.csv';document.body.append(a);a.click();a.remove();
    setTimeout(()=>URL.revokeObjectURL(url),1000);byId('notice').textContent='फ़िल्टर किए गए केंद्रों की समेकित CSV तैयार।';
  });
  byId('print').addEventListener('click',()=>{if(current().length){refreshFreshness();window.print();}});
  byId('share').addEventListener('click',async()=>{
    const rows=current();if(!rows.length)return;const text=M.shareText(rows,snapshotText(),reportTime());
    if(typeof navigator.share==='function'){
      try{await navigator.share({title:'Booth Mitra Pro · डेमो समेकित सारांश',text});return;}
      catch(e){if(e?.name==='AbortError')return;}
    }
    byId('copy-text').value=text;byId('copy-wrap').hidden=false;byId('copy-text').focus();byId('copy-text').select();
    byId('notice').textContent='अपने चुने हुए ऐप में मैनुअल कॉपी-पेस्ट करें। कोई स्वतः संदेश नहीं भेजा गया।';
  });
  window.addEventListener('pagehide',()=>{if(timer!==null)clearInterval(timer);timer=null;});
  window.addEventListener('pageshow',()=>{refreshFreshness();startTimer();});
  render();startTimer();
})();
