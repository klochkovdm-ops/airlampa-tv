from pathlib import Path
import sys
root=Path(sys.argv[1])
def edit(rel,old,new):
    p=root/rel
    s=p.read_text(encoding='utf-8')
    if s.count(old)!=1: raise RuntimeError(f'{rel}: unexpected source')
    p.write_text(s.replace(old,new,1),encoding='utf-8')

# Add the sync menu after the previous VLC template patch.
edit('src/templates/settings/player.js',
     '<div class="settings-param selector" data-type="select" data-name="player">',
     '''<div class="settings-param selector" data-type="button" data-name="airlampa_sync">
        <div class="settings-param__name">Синхронизация звука и видео</div>
        <div class="settings-param__descr">Задержка изображения, Bluetooth и AirPlay (встроенный VLC)</div>
    </div>
    <div class="settings-param selector" data-type="select" data-name="player">''')
edit('src/interaction/settings/params.js',
     "            if(name === 'airlampa_updates'){ console.info('AIRLAMPA_UPDATE_OPEN'); return }",
     "            if(name === 'airlampa_updates'){ console.info('AIRLAMPA_UPDATE_OPEN'); return }\n            if(name === 'airlampa_sync'){ console.info('AIRLAMPA_SYNC_OPEN'); return }")
edit('src/interaction/settings/params.js',
     "    if(name === 'airlampa_diagnostics' || name === 'airlampa_updates') return",
     "    if(name === 'airlampa_diagnostics' || name === 'airlampa_updates' || name === 'airlampa_sync') return")
