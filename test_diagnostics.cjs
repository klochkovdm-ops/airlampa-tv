const fs=require('node:fs'),vm=require('node:vm'),assert=require('node:assert/strict');
(async()=>{
const messages=[], handlers={};
class XHR {
  constructor(){this.events={};this.status=0}
  open(){}
  send(){this.status=403;this.events.load({type:'load'})}
  addEventListener(t,f){this.events[t]=f}
  removeEventListener(t){delete this.events[t]}
}
const original=()=>Promise.resolve({status:401});
const ctx={URL,WeakMap,XMLHttpRequest:XHR,console:{info:m=>messages.push(m)},document:{baseURI:'https://appassets.androidplatform.net/',addEventListener:(t,f)=>handlers[t]=f},fetch:original};
ctx.window=ctx;vm.createContext(ctx);
vm.runInContext(fs.readFileSync('airlampa-diagnostics.js','utf8'),ctx);
const x=new XHR();x.open('GET','https://cors.nb557.workers.dev/private?token=SUPERSECRET');x.send();
await ctx.fetch('https://password.example/private?secret=SECRET');
handlers.error({target:{tagName:'VIDEO',currentSrc:'http://user:pass@other.example/path?token=SECRET',error:{code:4}}});
assert.deepEqual(messages,['AIRLAMPA_DIAG|XHR|HTTPS|PROXY1|cors.nb557.workers.dev|HTTP_403','AIRLAMPA_DIAG|FETCH|HTTPS|OTHER|password.example|HTTP_401','AIRLAMPA_DIAG|MEDIA|HTTP|OTHER|other.example|CODE_4']);
assert.ok(!messages.join(' ').includes('SECRET'));
console.log('Diagnostic hooks and privacy tests passed');
})().catch(e=>{console.error(e);process.exitCode=1});
