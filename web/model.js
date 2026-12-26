/* Fictional aggregate polling-centre fixture. No individual voter information. */
(function (root, factory) {
  const api = factory();
  if (typeof module === 'object' && module.exports) module.exports = api;
  else root.BoothAggregate = api;
})(typeof globalThis === 'undefined' ? this : globalThis, function () {
  'use strict';
  const centres = Object.freeze([
    Object.freeze({id:'DEMO-A', name:'केंद्र A', area:'क्षेत्र 1', total:800, start:420, step:21}),
    Object.freeze({id:'DEMO-B', name:'केंद्र B', area:'क्षेत्र 1', total:950, start:513, step:18}),
    Object.freeze({id:'DEMO-C', name:'केंद्र C', area:'क्षेत्र 2', total:1100, start:612, step:28}),
    Object.freeze({id:'DEMO-D', name:'केंद्र D', area:'क्षेत्र 2', total:875, start:401, step:20}),
    Object.freeze({id:'DEMO-E', name:'केंद्र E', area:'क्षेत्र 3', total:700, start:399, step:16}),
    Object.freeze({id:'DEMO-F', name:'केंद्र F', area:'क्षेत्र 3', total:1060, start:565, step:24})
  ]);
  function sample(round=0) {
    const t = Number.isInteger(round) ? Math.max(0, Math.min(8,round)) : 0;
    return centres.map(c => {
      const voted = Math.min(c.total, c.start+c.step*t);
      return {id:c.id,name:c.name,area:c.area,total:c.total,voted,pending:c.total-voted};
    });
  }
  function filter(rows, area='', query='') {
    const q = String(query).trim().toLocaleLowerCase();
    return rows.filter(r => (!area || area===r.area) && (!q || [r.id,r.name,r.area].some(x=>x.toLocaleLowerCase().includes(q))));
  }
  function summarize(rows) {
    const s = rows.reduce((a,r) => ({count:a.count+1,total:a.total+r.total,voted:a.voted+r.voted,pending:a.pending+r.pending}),
      {count:0,total:0,voted:0,pending:0});
    return {...s, percent:s.total ? s.voted*100/s.total : 0};
  }
  function percent(r) { return r.total ? (100*r.voted/r.total).toFixed(1) : '0.0'; }
  function csvCell(s) {
    const v=String(s);
    // Defence for future safe public-label fixtures and spreadsheet readers.
    return '"' + (/^[\s]*[=+\-@]/.test(v) ? "'"+v : v).replace(/"/g,'""') + '"';
  }
  function csv(rows, timestamp, generatedAt=timestamp) {
    const lines=[['Fictional demo - aggregate counts only','Fixture snapshot at',timestamp,'Generated at',generatedAt],
      ['Centre ID','Public centre','Area','Total (demo)','Voted (aggregate)','Pending (aggregate)','Turnout %']];
    for(const r of rows) lines.push([r.id,r.name,r.area,r.total,r.voted,r.pending,percent(r)]);
    return '\uFEFF'+lines.map(row=>row.map(csvCell).join(',')).join('\r\n')+'\r\n';
  }
  function shareText(rows, timestamp, generatedAt=timestamp) {
    const s=summarize(rows);
    return 'Booth Mitra Pro — काल्पनिक समेकित मतदान डेमो\nस्थानीय स्नैपशॉट: '+timestamp+'\nरिपोर्ट समय: '+generatedAt+
      '\nकेंद्र: '+s.count+' | कुल: '+s.total+' | मतदान: '+s.voted+' | शेष: '+s.pending+' | मतदान %: '+percent(s)+
      '\nकेवल डेमो कुल संख्या; वास्तविक या व्यक्ति-स्तरीय रिकॉर्ड नहीं।';
  }
  // Snapshot age is never derived from the screen's render time.
  function freshness(snapshotMs, nowMs, paused=false) {
    if(!Number.isFinite(snapshotMs)||!Number.isFinite(nowMs))throw new TypeError('Valid timestamps required');
    const seconds=Math.max(0,Math.floor((nowMs-snapshotMs)/1000));
    const minutes=Math.floor(seconds/60);
    const stale=paused||seconds>=60;
    return Object.freeze({seconds,minutes,stale,state:paused?'paused':stale?'stale':'current'});
  }
  return Object.freeze({sample,filter,summarize,percent,csv,shareText,freshness});
});
