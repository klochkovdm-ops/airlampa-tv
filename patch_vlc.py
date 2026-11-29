from pathlib import Path
import sys
root=Path(sys.argv[1])
def edit(rel, old, new):
    p=root/rel
    s=p.read_text(encoding='utf-8')
    if s.count(old)!=1: raise RuntimeError(f'{rel}: unexpected source')
    p.write_text(s.replace(old,new,1),encoding='utf-8')
edit('src/interaction/settings/params.js', "    trigger('glass_style', Platform.screen('mobile'))", """    if(navigator.userAgent.toLowerCase().indexOf('airlampa/') >= 0){
        select('player', {
            'inner': '#{settings_param_player_inner}',
            'airlampa_vlc': 'VLC (Android)'
        }, 'inner')
    }

    trigger('glass_style', Platform.screen('mobile'))""")
edit('src/interaction/player.js', "    else if(Platform.is('apple')){\n        launchExternalPlayer(data, player_need, {", """    else if(!need && navigator.userAgent.toLowerCase().indexOf('airlampa/') >= 0 &&
        (launch_player === 'airlampa_vlc' || Storage.field(player_need) === 'airlampa_vlc')){
        let media = Torserver.toPlayUrl(data.url)
        if(typeof media !== 'string' || !/^https?:\\/\\//i.test(media)) launchInner()
        else Preroll.show(data,()=>{
            listener.send('external',data)
            window.location.assign('airlampa://vlc?url='+encodeURIComponent(media))
        })
    }
    else if(Platform.is('apple')){
        launchExternalPlayer(data, player_need, {""")
# Browser mode removes all .is--player elements in settings/component.js.
# Exempt only the online player selector; leave IPTV and torrent routing unchanged.
edit('src/templates/settings/player.js',
     'class="settings-param selector is--player" data-type="select" data-name="player"',
     'class="settings-param selector" data-type="select" data-name="player"')
print('VLC playback option, visible selector and handoff added')
