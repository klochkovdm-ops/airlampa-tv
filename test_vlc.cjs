const fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict'),vm=require('node:vm');
const p=fs.readFileSync(path.join(process.argv[2],'src/interaction/player.js'),'utf8');
const start=p.indexOf("else if((!need || need === 'torrent')");
const end=p.indexOf("else if(Platform.is('apple'))",start);
assert.ok(start>=0&&end>start);
const code='if(false){} '+p.slice(start,end);
function check(choice,stored,bridge){
    let called=[],navigated=[],logs=[];
    let c={need:'torrent',launch_player:choice,player_need:'player_torrent',Storage:{field:()=>stored},navigator:{userAgent:'AirLampa/0.2.3'},data:{torrent_hash:'test',url:'http://127.0.0.1:8090/stream/sample.avi?index=1&preload'},Torserver:{toPlayUrl:x=>x},Preroll:{show:(d,cb)=>cb()},listener:{send:()=>{}},console:{info:m=>logs.push(m)},launchInner:()=>{throw Error('Unexpected inner player')},encodeURIComponent};
    c.window={AirLampaNative:bridge?{}:undefined,AndroidJS:bridge?{openPlayer:u=>called.push(u)}:undefined,location:{assign:u=>navigated.push(u)}};c.AndroidJS=c.window.AndroidJS;
    vm.runInNewContext(code,c);
    return {called,navigated,logs,choice:c.launch_player};
}
for(const choice of ['android','airlampa_vlc','']){
    const r=check(choice,choice?'inner':'airlampa_vlc',true);
    assert.equal(r.called[0],'http://127.0.0.1:8090/stream/sample.avi?index=1&play');
    assert.equal(r.choice,'');assert.equal(r.navigated.length,0);assert.equal(r.logs[0],'AIRLAMPA_VLC_REQUEST');
}
assert.ok(check('airlampa_vlc','inner',false).navigated[0].startsWith('airlampa://vlc?url='));
console.log('Native VLC handoff tests passed');
