(function(){
    'use strict';
    var hosts={'nb557.github.io':'PLUGIN','cors.nb557.workers.dev':'PROXY1','cors.fx666.workers.dev':'PROXY2','cors.nb557.deno.net':'PROXY3','appassets.androidplatform.net':'LOCAL'};
    function target(value){
        try{
            var u=new URL(typeof value==='string'?value:(value&&value.url)||'',document.baseURI);
            var scheme=u.protocol==='https:'?'HTTPS':u.protocol==='http:'?'HTTP':'OTHER';
            var host=/^[a-zA-Z0-9.:-]{1,253}$/.test(u.hostname)?u.hostname:'unknown';
            return scheme+'|'+(Object.prototype.hasOwnProperty.call(hosts,u.hostname)?hosts[u.hostname]:'OTHER')+'|'+host;
        }catch(e){return 'OTHER|OTHER|unknown';}
    }
    function emit(kind,where,result){
        try{console.info('AIRLAMPA_DIAG|'+kind+'|'+where+'|'+result);}catch(e){}
    }
    function outcome(kind,where,status){
        if(typeof status!=='number'||!Number.isInteger(status)||status<0||status>999)return;
        if(status===0||status>=400||/\|(?:PLUGIN|PROXY[123])\|/.test(where))emit(kind,where,'HTTP_'+status);
    }
    if(window.XMLHttpRequest){
        var x=XMLHttpRequest.prototype,open=x.open,send=x.send,meta=new WeakMap();
        x.open=function(method,url){
            var result=open.apply(this,arguments);
            meta.set(this,target(url));return result;
        };
        x.send=function(){
            var req=this,where=meta.get(req)||'OTHER|OTHER|unknown',done=false;
            var types=['load','error','timeout','abort'];
            function finish(e){
                if(done)return;done=true;
                types.forEach(function(t){req.removeEventListener(t,finish);});
                if(e.type==='load')outcome('XHR',where,req.status);
                else emit('XHR',where,e.type.toUpperCase());
            }
            types.forEach(function(t){req.addEventListener(t,finish);});
            try{return send.apply(req,arguments);}
            catch(e){types.forEach(function(t){req.removeEventListener(t,finish);});emit('XHR',where,'ERROR');throw e;}
        };
    }
    if(typeof window.fetch==='function'){
        var fetch=window.fetch;
        window.fetch=function(input){
            var where=target(input),p=fetch.apply(this,arguments);
            p.then(function(res){outcome('FETCH',where,res.status);},function(){emit('FETCH',where,'ERROR');});
            return p;
        };
    }
    document.addEventListener('error',function(e){
        var el=e.target;
        if(el && /^(VIDEO|AUDIO)$/.test(el.tagName||'') && el.error){
            var code=Number(el.error.code);
            if(Number.isInteger(code)&&code>=1&&code<=4)emit('MEDIA',target(el.currentSrc||el.src),'CODE_'+code);
        }else if(el&&el.tagName==='SCRIPT')emit('SCRIPT',target(el.src),'ERROR');
    },true);
})();
