from pathlib import Path
import sys
p=Path(sys.argv[1])/'src/utils/utils.js'
s=p.read_text(encoding='utf-8')
old="function rewriteIfHTTPS(u){"
new=old+"\n    if(window.AirLampaNative) return u"
assert s.count(old)==1
s=s.replace(old,new,1)
old="function fixProtocolLink(u){"
new=old+r"""
    if(window.AirLampaNative && /^https?:\/\//i.test(u)) return u"""
assert s.count(old)==1
p.write_text(s.replace(old,new,1),encoding='utf-8')
print('Explicit HTTP endpoints retained in Android wrapper')
