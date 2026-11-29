(function(){
    'use strict';
    if(!window.AirNativeTransport || typeof window.AirNativeTransport.postMessage !== 'function') return;
    const transport=window.AirNativeTransport;
    const replies=new Map();
    function send(action, data){transport.postMessage(JSON.stringify(Object.assign({action:action},data||{})));}
    function isLocal(raw){
        try{
            const u=new URL(raw);
            return u.protocol==='http:' && ['localhost','127.0.0.1'].includes(u.hostname) && u.port==='8090' && !u.username && !u.password;
        }catch(e){return false;}
    }
    transport.onmessage=function(e){
        let m;
        try{m=JSON.parse(e.data);}catch(err){return;}
        if(m.type==='http' && Number.isInteger(m.id)){
            replies.set(m.id,m.body);
            try{if(window.Lampa && Lampa.Android) Lampa.Android.httpCall(m.id,m.ok?'complite':'error');}
            finally{replies.delete(m.id);}
        }
        if(m.type==='voice' && typeof m.text==='string' && typeof window.voiceResult==='function') window.voiceResult(m.text);
    };
    window.AirLampaNative=Object.freeze({isLocal:isLocal});
    window.AndroidJS=Object.freeze({
        appVersion:function(){return '0.3.1-16';},
        exit:function(){send('exit');},
        openPlayer:function(url){send('player',{url:url});},
        openYoutube:function(url){send('youtube',{url:url});},
        openBrowser:function(url){send('browser',{url:url});},
        clearDefaultPlayer:function(){
            if(window.Lampa && Lampa.Storage){
                Lampa.Storage.set('player','inner');
                Lampa.Storage.set('player_torrent','airlampa_vlc');
                Lampa.Storage.set('player_iptv','inner');
            }
        },
        voiceStart:function(){send('voice');},
        httpReq:function(raw,id){
            let p;
            try{p=JSON.parse(raw);}catch(e){p={};}
            send('http',{id:id,url:p.url||'',method:p.type||(p.post_data?'POST':'GET'),body:p.post_data===undefined?'':typeof p.post_data==='string'?p.post_data:JSON.stringify(p.post_data),timeout:p.timeout||5000});
        },
        getResp:function(id){return replies.get(id)||'';},
        openTorrentLink:function(){if(window.Lampa && Lampa.Noty) Lampa.Noty.show('Используйте встроенный клиент TorrServer');}
    });
    console.info('AIRLAMPA_JS_BRIDGE_READY');
})();
