from pathlib import Path
import sys
root=Path(sys.argv[1])
def edit(rel,old,new):
    p=root/rel
    s=p.read_text(encoding='utf-8')
    if s.count(old)!=1: raise RuntimeError(f'{rel}: unexpected source: {old[:80]}')
    p.write_text(s.replace(old,new,1),encoding='utf-8')
# Apply before Layer.init and before caches/activities initialize. Storage.set(...,true)
# updates both local and in-memory values, without triggering early UI refresh.
edit('src/app.js','    Params.init()\n',"""    Params.init()

    if(navigator.userAgent.toLowerCase().indexOf('airlampa/') >= 0 &&
        !Storage.get('airlampa_tv_profile_v1',false)){
        const profile = {
            animation: false,
            advanced_animation: false,
            glass_style: false,
            background: false,
            poster_size: 'w200',
            pages_save_total: '2',
            hide_outside_the_screen: true
        }
        if(Storage.field('screensaver_type') === 'aerial') profile.screensaver_type = 'nature'
        Object.keys(profile).forEach(key=>Storage.set(key,profile[key],true))
        Storage.set('airlampa_tv_profile_v1',true,true)
    }
""")
# Keep the same UI options and allow users to turn backgrounds back on.
p=root/'src/interaction/background.js'
s=p.read_text(encoding='utf-8')
start=s.index("    let u = Platform.any()")
end=s.index("    Lampa.Listener.follow('resize_start'",start)
original=s[start:end]
load=original[:original.index('    background.one.canvas[0].width')]
s=s[:start]+"    resize()\n\n"+s[end:]
anchor="function bg(){"
assert s.count(anchor)==1
s=s.replace(anchor,"""function loadBokeh(){
    if(bokeh.h.length || Storage.field('background_type') !== 'complex') return
"""+load+"""}

"""+anchor)
s=s.replace("function resize(){\n", """function resize(){
    if(!Storage.field('background')){
        clearTimeout(timer)
        clearTimeout(timer_change)
        src = ''
        loaded = {}
        bokeh.h = []
        bokeh.c = []
        Object.keys(background).forEach(key=>{
            background[key].canvas[0].width = 1
            background[key].canvas[0].height = 1
        })
        html[0].toggleClass('hide', true)
        return
    }
    loadBokeh()
""",1)
s=s.replace("    if(noimage) return","    if(noimage || !Storage.field('background')) return",1)
s=s.replace("    if(a.length > 30){","    if(a.length >= 6){",1)
s=s.replace("        delete loaded[u]","        delete loaded[u[0]]",1)
s=s.replace("            img.onload = function(){","            img.onload = function(){\n                if(!Storage.field('background') || cache_src !== src) return",1)
s=s.replace("function fadeTo(new_bg) {","function fadeTo(new_bg) {\n    if(!Storage.field('animation')){\n        html.find('canvas').removeClass('visible')\n        new_bg.canvas.addClass('visible')\n        return\n    }",1)
s=s.replace("    function step() {\n        const elapsed", "    function step() {\n        if(!Storage.field('background')) return\n        const elapsed",1)
p.write_text(s,encoding='utf-8')
edit('src/interaction/console.js','let MAX_ENTRIES  = 300','let MAX_ENTRIES  = 100')
edit('src/interaction/console.js','let MAX_ORIGINAL = 200','let MAX_ORIGINAL = 60')
edit('src/interaction/console.js','                msgs.push(Utils.shortText(decode(arr), 600))\n                mcon.push(arr)\n                orgn.push(decode(arr))','                let decoded = decode(arr)\n                msgs.push(Utils.shortText(decoded, 600))\n                mcon.push(arr)\n                orgn.push(decoded)')
print('TV performance profile and memory optimizations applied')
