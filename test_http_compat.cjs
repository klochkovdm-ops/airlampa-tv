const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict'),vm=require('node:vm');
const src=fs.readFileSync(path.join(process.argv[2],'src/utils/utils.js'),'utf8');
const start=src.indexOf('function rewriteIfHTTPS('),end=src.indexOf('function fixMirrorLink(',start);
assert.ok(start>=0&&end>start);
const ctx={window:{AirLampaNative:{},location:{protocol:'https:'}},Storage:{value:()=> 'https'}};
vm.createContext(ctx);vm.runInContext(src.slice(start,end),ctx);
for(const u of ['http://example.org/plugin.js','http://192.168.1.1:8090','https://example.org/api']){
    assert.equal(ctx.rewriteIfHTTPS(u),u);
    assert.equal(ctx.fixProtocolLink(u),u);
}
assert.equal(ctx.fixProtocolLink('example.org/api'),'https://example.org/api');
ctx.window.AirLampaNative=null;
assert.equal(ctx.rewriteIfHTTPS('http://example.org/api'),'https://example.org/api');
const native=fs.readFileSync('android/app/src/main/java/ru/airlampa/tv/MainActivity.java','utf8');
assert.ok(native.includes('MIXED_CONTENT_ALWAYS_ALLOW'));
assert.ok(!native.includes('AIRLAMPA_HTTP_BLOCKED'));
assert.ok(native.includes('handler.cancel()'));
assert.ok(!native.includes('handler.proceed()'));
assert.ok(fs.readFileSync('android/app/src/main/AndroidManifest.xml','utf8').includes('usesCleartextTraffic="true"'));
assert.ok(fs.readFileSync('android/app/src/main/res/xml/network_security_config.xml','utf8').includes('base-config cleartextTrafficPermitted="true"'));
console.log('HTTP compatibility and TLS preservation checks passed');
