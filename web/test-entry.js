// Node entrypoint contract test: intentionally not a full browser/layout test.
const fs = require('node:fs');
const vm = require('node:vm');
const assert = require('node:assert/strict');
const M = require('./model.js');
const html = fs.readFileSync('index.html','utf8');
class Element {
  constructor(tag='div'){this.tag=tag;this.children=[];this.value='';this.textContent='';this.hidden=false;this.disabled=false;this.attributes={};this.handlers={};this.style={};this.classList={toggle:(name,on)=>{this.attributes['class:'+name]=on;}};}
  append(...children){this.children.push(...children);}
  replaceChildren(...children){this.children=children;}
  addEventListener(name,fn){this.handlers[name]=fn;}
  setAttribute(name,val){this.attributes[name]=val;}
  click(){if(this.handlers.click)return this.handlers.click();}
  focus(){this.focused=true;}
  select(){this.selected=true;}
  remove(){this.removed=true;}
  fire(event){return this.handlers[event]?.();}
}
const ids=new Map([...html.matchAll(/\bid="([^"]+)"/g)].map(m=>[m[1],new Element()]));
const get=id=>{assert.ok(ids.has(id),'Missing HTML ID: '+id);return ids.get(id)};
const document={getElementById:get,body:new Element('body'),createElement:tag=>new Element(tag)};
let timer=null, timerClears=0, prints=0, blob=null, revoked=false;
const lifecycle={};const window={BoothAggregate:M,print:()=>prints++,addEventListener:(name,callback)=>lifecycle[name]=callback};
let now=Date.parse('2026-12-26T03:30:00Z');class FakeDate extends Date{constructor(...args){super(...(args.length?args:[now]));}static now(){return now;}}
const context={
  window,document,navigator:{},Date:FakeDate,Blob,URL:{createObjectURL:(b)=>{blob=b;return 'blob:test';},revokeObjectURL:()=>revoked=true},
  setTimeout:fn=>fn(),setInterval:(fn,ms)=>{assert.equal(ms,15000);timer=fn;return 1;},
  clearInterval:()=>{timerClears++;timer=null},console
};
vm.runInNewContext(fs.readFileSync('app.js','utf8'),context,{filename:'app.js'});
(async()=>{
  assert.equal(get('centre-count').textContent,'6');assert.equal(get('total').textContent,'5,485');
  assert.equal(get('rows').children.length,6);assert.equal(get('totals').children.length,1);
  get('area').value='क्षेत्र 2';get('area').fire('change');
  assert.equal(get('centre-count').textContent,'2');assert.equal(get('total').textContent,'1,975');
  get('query').value='DEMO-D';get('query').fire('input');
  assert.equal(get('rows').children.length,1);assert.equal(get('total').textContent,'875');
  get('query').value='DEMO-Z';get('query').fire('input');
  assert.equal(get('empty').hidden,false);assert.equal(get('csv').disabled,true);assert.equal(get('share').disabled,true);assert.equal(get('print').disabled,true);
  get('reset').click();assert.equal(get('rows').children.length,6);
  get('csv').click();assert.ok(blob);assert.ok((await blob.text()).includes('DEMO-F'));assert.ok(revoked);
  get('print').click();assert.equal(prints,1);
  await get('share').click();assert.equal(get('copy-wrap').hidden,false);assert.ok(get('copy-text').value.includes('कुल: 5485'));assert.equal(get('copy-text').selected,true);
  assert.equal(get('freshness').attributes['data-state'],'current');
  assert.ok(get('last-synced').textContent.includes('0 min ago'));
  const initialSnapshot=get('timestamp').textContent;
  now+=60000;timer(); // Non-TV heartbeat updates age, not snapshot.
  assert.equal(get('freshness').attributes['data-state'],'stale');
  assert.ok(get('last-synced').textContent.includes('1 min ago'));assert.equal(get('timestamp').textContent,initialSnapshot);
  get('tv').click();assert.equal(get('tv').attributes['aria-pressed'],'true');assert.equal(typeof timer,'function');
  now+=15000;timer();assert.ok(get('timestamp').textContent.includes('2/9'));assert.equal(get('voted').textContent,'3,037');
  assert.equal(get('freshness').attributes['data-state'],'current');
  const snapshot=get('timestamp').textContent, rendered=get('rendered-time').textContent, votes=get('voted').textContent;
  get('pause-feed').click();assert.equal(get('pause-feed').attributes['aria-pressed'],'true');assert.equal(get('freshness').attributes['data-state'],'paused');
  assert.equal(get('refresh').disabled,true);
  now+=180000;timer();get('refresh').click();assert.equal(get('timestamp').textContent,snapshot);
  assert.equal(get('voted').textContent,votes);assert.notEqual(get('rendered-time').textContent,rendered);assert.ok(get('last-synced').textContent.includes('3 min ago'));
  get('pause-feed').click();assert.equal(get('refresh').disabled,false);assert.equal(get('freshness').attributes['data-state'],'stale');
  assert.equal(get('timestamp').textContent,snapshot);assert.equal(get('voted').textContent,votes);
  now+=15000;timer();assert.ok(get('timestamp').textContent.includes('3/9'));assert.equal(get('freshness').attributes['data-state'],'current');
  get('tv').click();assert.equal(get('tv').attributes['aria-pressed'],'false');
  assert.equal(typeof timer,'function');
  lifecycle.pagehide();assert.equal(timer,null);assert.equal(timerClears,1);
  lifecycle.pageshow();assert.equal(typeof timer,'function');
  console.log('Entrypoint contract passed: initial render, search/filter, empty state, reset, CSV, print, share fallback, TV refresh/toggle, independent snapshot clock, stale warning, pause retention, resume, and page lifecycle.');
})().catch(e=>{console.error(e);process.exitCode=1});
