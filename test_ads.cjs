const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const assert = require('node:assert/strict');
const root = process.argv[2];
const read = p => fs.readFileSync(path.join(root,p),'utf8');
function clean(s){return s.replace(/^import .*$/gm,'').replace(/export default \{[\s\S]*?\}\s*$/m,'').replace(/export default VastManager\s*$/m,'');}
let calls = 0, enabled, attempted = 0, scheduled;
const ctx = vm.createContext({
 Storage:{get:(k,d)=>enabled===undefined?d:enabled},
 VastManager:function(){}, Timer:{add:(ms,fn)=>{scheduled=fn}},
 console:{log:()=>{}}
});
// Test actual patched preroll function: when default/enabled it invokes the content
// continuation exactly once without touching the ad services.
vm.runInContext(clean(read('src/interaction/advert/preroll.js')),ctx);
ctx.done = ()=>{calls++};
vm.runInContext('show({}, done)',ctx);
assert.equal(calls,1);
enabled=true;
vm.runInContext('show({vast_url:"https://example.test/ad"}, done)',ctx);
assert.equal(calls,2);
enabled=false;
// With blocking disabled the normal path is reached (VPN is a sentinel).
ctx.VPN={code:()=>{attempted++;throw Error('original-path')}};
assert.throws(()=>vm.runInContext('show({}, done)',ctx),/original-path/);
assert.equal(attempted,1);
assert.equal(calls,2);
const b = read('src/interaction/advert/banner.js');
assert.match(b,/if\(Storage.get\('airlampa_block_ads', true\) !== false\)\{ stop\(\); return \}/);
assert.match(b,/function start\(\)\{\s*if\(Storage.get\('airlampa_block_ads', true\) !== false\) return/);
const manager=read('src/interaction/advert/vast_manager.js');
assert.match(manager,/load\(\)\{\s*if\(Storage.get\('airlampa_block_ads', true\) !== false\) return/);
assert.match(read('src/interaction/settings/params.js'),/trigger\('airlampa_block_ads', true\)/);
assert.match(read('src/templates/settings/interface.js'),/data-name="airlampa_block_ads"/);
console.log('Preroll default/enabled/disabled tests and banner/settings guards passed');
