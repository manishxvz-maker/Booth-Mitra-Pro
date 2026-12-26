/* Add-on adapted for local synthetic snapshots: no real-external/live claim and no ranking by turnout. */
(function(root,factory){const api=factory();if(typeof module==='object'&&module.exports)module.exports=api;else root.WarRoomHelpers=api;})(typeof globalThis==='undefined'?this:globalThis,function(){
 'use strict';
 function getStaleStatus(lastSyncedMs,nowMs=Date.now()){
  if(!Number.isFinite(lastSyncedMs)||!Number.isFinite(nowMs)||lastSyncedMs<=0||lastSyncedMs>nowMs)return {label:'OFFLINE / UNKNOWN',stale:true};
  const ageMs=nowMs-lastSyncedMs,mins=Math.floor(ageMs/60000);
  return {label:ageMs>=60000?'Snapshot '+mins+'m ago (STALE)':'Recent DEMO snapshot ('+mins+'m ago)',stale:ageMs>=60000};
 }
 function statusForBooth(booth,nowMs=Date.now()){
  const total=booth.total,counted=booth.counted;
  if(!Number.isSafeInteger(total)||!Number.isSafeInteger(counted)||total<=0||counted<0||counted>total)return {label:'OFFLINE / UNKNOWN',stale:true};
  if(counted===0)return {label:'STALE / ZERO COUNT',stale:true};
  const badge=getStaleStatus(Date.parse(booth.updated_at),nowMs);
  return booth.stale?{label:'STALE / UNKNOWN',stale:true}:badge;
 }
 function sortReportingAttention(booths,nowMs=Date.now()){
  return [...booths].sort((a,b)=>Number(statusForBooth(b,nowMs).stale)-Number(statusForBooth(a,nowMs).stale)||String(a.booth_id).localeCompare(String(b.booth_id)));
 }
 function maskMobile(mobile){return typeof mobile==='string'&&/^000000[0-9]{4}$/.test(mobile)?'XXXXXX'+mobile.slice(-4):'not shared';}
 function aggregateCoverage(rows){
  const known=rows.filter(r=>Number.isSafeInteger(r.total)&&Number.isSafeInteger(r.counted)&&r.total>=0&&r.counted>=0&&r.counted<=r.total);
  const total=known.reduce((sum,r)=>sum+r.total,0),counted=known.reduce((sum,r)=>sum+r.counted,0);
  return {knownBooths:known.length,assignedBooths:rows.length,total,counted,turnout:total?100*counted/total:null};
 }
 return Object.freeze({getStaleStatus,statusForBooth,sortReportingAttention,maskMobile,aggregateCoverage});
});
