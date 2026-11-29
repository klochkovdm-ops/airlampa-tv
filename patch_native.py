from pathlib import Path
import shutil,sys
root=Path(sys.argv[1])
def edit(rel,old,new):
    p=root/rel
    s=p.read_text(encoding='utf-8')
    if s.count(old)!=1: raise RuntimeError(f'{rel}: unexpected source')
    p.write_text(s.replace(old,new,1),encoding='utf-8')
edit('src/core/platform.js', "else if(agent.indexOf(\"airlampa/\") > -1){\n        Storage.set('platform', 'android')", """else if(agent.indexOf("airlampa/") > -1){
        Storage.set('platform', window.AirLampaNative ? 'android' : 'browser')""")
edit('index/github/index.html','    <meta charset="UTF-8">','    <meta charset="UTF-8">\n    <script src="./airlampa-native.js"></script>')
edit('src/core/android.js','    if(typeof AndroidJS !== \'undefined\') {', """    if(window.AirLampaNative) return [1,10,15,16,25,484].indexOf(needVersion) >= 0
    if(typeof AndroidJS !== 'undefined') {""")
edit('src/interaction/settings/params.js',"        trigger('internal_torrclient', false)", """        trigger('internal_torrclient', !!window.AirLampaNative)
        if(window.AirLampaNative) Storage.set('internal_torrclient', true)""")
edit('src/interaction/settings/component.js',"        if(!Platform.any()){", """        if(window.AirLampaNative){
            comp.find('[data-name="internal_torrclient"]').remove()
        }
        if(!Platform.any()){""")
# Native transport is scoped to the local TorrServer; external APIs retain browser rules.
edit('src/utils/reguest.js',"        if(Platform.is('android')) android_go(params)", """        if(window.AirLampaNative && !window.AirLampaNative.isLocal(params.url)) go(params)
        else if(Platform.is('android')) android_go(params)""")
shutil.copyfile(Path(__file__).with_name('airlampa-native.js'),root/'public/airlampa-native.js')
print('Android client bridge and platform capability checks added')
