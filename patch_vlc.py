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
        select('player_torrent', {
            'inner': '#{settings_param_player_inner}',
            'airlampa_vlc': 'VLC (Android)'
        }, 'airlampa_vlc')
    }

    trigger('glass_style', Platform.screen('mobile'))""")
edit('src/interaction/player.js', "    else if(Platform.is('apple')){\n        launchExternalPlayer(data, player_need, {", """    else if((!need || need === 'torrent') && navigator.userAgent.toLowerCase().indexOf('airlampa/') >= 0 &&
        (launch_player === 'airlampa_vlc' || launch_player === 'android' || (!launch_player && Storage.field(player_need) === 'airlampa_vlc'))){
        launch_player = ''
        let media = Torserver.toPlayUrl(data.url)
        if(data.torrent_hash && typeof media === 'string') media = media.replace(/&preload(?=&|$)/, '&play')
        if(typeof media !== 'string' || !/^https?:\\/\\//i.test(media)) launchInner()
        else Preroll.show(data,()=>{
            listener.send('external',data)
            console.info('AIRLAMPA_VLC_REQUEST')
            if(window.AirLampaNative && window.AndroidJS) AndroidJS.openPlayer(media)
            else window.location.assign('airlampa://vlc?url='+encodeURIComponent(media))
        })
    }
    else if(Platform.is('apple')){
        launchExternalPlayer(data, player_need, {""")
# Browser mode removes all .is--player elements in settings/component.js.
# Exempt the online and torrent selectors; leave IPTV routing unchanged.
edit('src/templates/settings/player.js',
     'class="settings-param selector is--player" data-type="select" data-name="player"',
     'class="settings-param selector" data-type="select" data-name="player"')
edit('src/templates/settings/player.js',
     'class="settings-param selector is--player" data-type="select" data-name="player_torrent"',
     'class="settings-param selector" data-type="select" data-name="player_torrent"')
print('VLC playback options for online video and torrents added')
