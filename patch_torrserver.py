from pathlib import Path
import sys
root=Path(sys.argv[1])
def edit(rel,old,new):
    p=root/rel
    s=p.read_text(encoding='utf-8')
    if s.count(old)!=1: raise RuntimeError(f'{rel}: unexpected source')
    p.write_text(s.replace(old,new,1),encoding='utf-8')
edit('src/interaction/torserver.js', '    return u ? Utils.checkEmptyUrl(u) : u', """    if(typeof u === 'string' && /^(127\\.0\\.0\\.1|localhost):8090\\/?$/i.test(u.trim())){
        return 'http://' + u.trim().replace(/\\/$/, '')
    }
    return u ? Utils.checkEmptyUrl(u) : u""")
# Browser clients use the normal HTTP API, not the missing Android native bridge.
edit('src/interaction/settings/params.js',"trigger('internal_torrclient', true)","trigger('internal_torrclient', navigator.userAgent.toLowerCase().indexOf('airlampa/') < 0)")
print('Local TorrServer configuration patched')
