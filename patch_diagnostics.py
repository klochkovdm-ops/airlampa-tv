from pathlib import Path
import shutil, sys
root=Path(sys.argv[1])
def edit(rel, old, new):
    p=root/rel
    s=p.read_text(encoding='utf-8')
    if s.count(old)!=1: raise RuntimeError(f'{rel}: unexpected source')
    p.write_text(s.replace(old,new,1),encoding='utf-8')
edit('index/github/index.html','    <meta charset="UTF-8">','    <meta charset="UTF-8">\n    <script src="./airlampa-diagnostics.js"></script>')
edit('src/templates/settings/interface.js','    <div class="settings-param-title"><span>#{settings_interface_background}</span></div>', '''    <div class="settings-param selector" data-type="button" data-name="airlampa_diagnostics">
        <div class="settings-param__name">Диагностика сети</div>
        <div class="settings-param__descr">Открыть журнал ошибок AirLampa</div>
    </div>
    <div class="settings-param selector" data-type="button" data-name="airlampa_updates">
        <div class="settings-param__name">Обновления AirLampa</div>
        <div class="settings-param__descr">Проверить новую версию и настроить автопроверку</div>
    </div>
    <div class="settings-param-title"><span>#{settings_interface_background}</span></div>''')
edit('src/interaction/settings/params.js',"        if(type == 'button'){","        if(type == 'button'){\n            if(name === 'airlampa_diagnostics'){ console.info('AIRLAMPA_DIAG_OPEN'); return }\n            if(name === 'airlampa_updates'){ console.info('AIRLAMPA_UPDATE_OPEN'); return }")
edit('src/interaction/settings/params.js',"function update(elem,elems,elems_html){\n    let name = elem.data('name')","function update(elem,elems,elems_html){\n    let name = elem.data('name')\n    if(name === 'airlampa_diagnostics' || name === 'airlampa_updates') return")
shutil.copyfile(Path(__file__).with_name('airlampa-diagnostics.js'),root/'public/airlampa-diagnostics.js')
