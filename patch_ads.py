from pathlib import Path
import sys

root = Path(sys.argv[1])

def edit(rel, replacements, import_storage=False):
    p = root / rel
    s = p.read_text(encoding='utf-8')
    if import_storage:
        s = "import Storage from '../../core/storage/storage'\n" + s
    for old, new in replacements:
        if s.count(old) != 1:
            raise RuntimeError(f'{rel}: unexpected upstream source: {old}')
        s = s.replace(old, new, 1)
    p.write_text(s, encoding='utf-8')

guard = "Storage.get('airlampa_block_ads', true) !== false"
edit('src/interaction/settings/params.js', [
    ("trigger('animation',true)", "trigger('airlampa_block_ads', true)\ntrigger('animation',true)")
])
edit('src/templates/settings/interface.js', [
    ('    <div class="settings-param-title"><span>#{settings_interface_background}</span></div>',
     """    <div class="settings-param selector" data-type="toggle" data-name="airlampa_block_ads">
        <div class="settings-param__name">Блокировка рекламы</div>
        <div class="settings-param__value"></div>
        <div class="settings-param__descr">Ролики и баннеры встроенного плеера. При отключении перезапустите приложение.</div>
    </div>

    <div class="settings-param-title"><span>#{settings_interface_background}</span></div>""")
])
edit('src/interaction/advert/preroll.js', [
    ('function show(data, call){', 'function show(data, call){\n    if(' + guard + ') return call()\n')
], True)
edit('src/interaction/advert/banner.js', [
    ('    Timer.add(1000 * 60, ()=>{', '    Timer.add(1000 * 60, ()=>{\n        if(' + guard + '){ stop(); return }'),
    ('function start(){\n    IMA.loadSDK3().then(() => {', 'function start(){\n    if(' + guard + ') return\n    IMA.loadSDK3().then(() => {\n        if(' + guard + ') return'),
    ('function loaded(event) {', 'function loaded(event) {\n    if(' + guard + '){ stop(); return }')
], True)
edit('src/interaction/advert/vast_manager.js', [
    ('    load(){', '    load(){\n        if(' + guard + ') return')
])
print('AirLampa player ad blocking enabled by default')
