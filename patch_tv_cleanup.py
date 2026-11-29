from pathlib import Path
import sys
root=Path(sys.argv[1])
def edit(rel,old,new):
    p=root/rel
    s=p.read_text(encoding='utf-8')
    if s.count(old)!=1: raise RuntimeError(f'{rel}: expected one match {old[:90]}')
    p.write_text(s.replace(old,new,1),encoding='utf-8')

# The sidebar DOM remains available to existing plugins and nav forwarding.
edit('src/interaction/menu/menu.js',"return Platform.screen('tv') && Storage.field('menu_always')","return !(window.AirLampaNative && !Platform.screen('mobile')) && Platform.screen('tv') && Storage.field('menu_always')")
edit('src/interaction/menu/menu.js',"return !menuAlwaysVisible() && window.innerWidth <= 480","return (!!window.AirLampaNative && !Platform.screen('mobile')) || (!menuAlwaysVisible() && window.innerWidth <= 480)")
edit('src/core/layer.js',"let menu_offset = document.body.classList.contains('menu--always') ? menu_width : 0","let menu_offset = document.body.classList.contains('lampa-tv-design') ? 0 : document.body.classList.contains('menu--always') ? menu_width : 0")
edit('src/core/layer.js',"width = window.innerWidth - (Platform.screen('light') && menu_left == 0 ? menu_width : menu_offset) - navi_width","width = window.innerWidth - (document.body.classList.contains('lampa-tv-design') ? 0 : Platform.screen('light') && menu_left == 0 ? menu_width : menu_offset) - navi_width")
edit('src/core/layer.js',"$('body').toggleClass('menu--always', Platform.screen('tv') && Storage.field('menu_always'))","$('body').toggleClass('menu--always', !document.body.classList.contains('lampa-tv-design') && Platform.screen('tv') && Storage.field('menu_always'))")
edit('src/interaction/head/head.js',"['favorite','Избранное'],['mytorrents','Торренты']","['favorite','Избранное'],['history','История'],['mytorrents','Торренты']")
edit('src/interaction/head/head.js',"        let nav = $('<div class=\"lampa-tv-nav\"></div>')","""        html.find('.head__logo-icon').addClass('selector').attr('aria-label','Дополнительное меню').on('hover:enter',()=>Controller.toggle('menu'))
        let nav = $('<div class="lampa-tv-nav"></div>')""")
edit('src/interaction/head/head.js',"            active.component === 'bookmarks' || active.component === 'favorite' ? 'favorite' :","""            active.component === 'watch_history' || (active.component === 'favorite' && active.type === 'history') ? 'history' :
            active.component === 'bookmarks' || active.component === 'favorite' ? 'favorite' :""")
edit('src/interaction/head/head.js',"        html.find('.lampa-tv-tab').removeClass('selected').filter('[data-tab=\"'+tab+'\"]').addClass('selected')","""        html.find('.lampa-tv-tab').removeClass('selected').filter('[data-tab="'+tab+'"]').addClass('selected')
        html.find('.head__title').toggleClass('lampa-tv-duplicate', Boolean(tab))""")
# Disable only the identifiable Shots feature, not the general plugin system.
edit('src/utils/utils.js',"function putScript(items, complete, error, success, show_logs){","""function isShotsPlugin(url){
    if(!window.AirLampaNative || typeof url !== 'string') return false
    try {
        let path = decodeURIComponent(new URL(url, window.location.href).pathname)
        return /(?:^|[\\/._-])(?:shots|shorts)(?:[\\/._-]|$)/i.test(path)
    } catch(e){ return false }
}

function putScript(items, complete, error, success, show_logs){
    items = items.filter(u=>!isShotsPlugin(u))
    if(!items.length){if(complete) complete();return}""")
edit('src/utils/utils.js',"function putScriptAsync(items, complete, error, success, show_logs){","""function putScriptAsync(items, complete, error, success, show_logs){
    items = items.filter(u=>!isShotsPlugin(u))
    if(!items.length){if(complete) complete();return}""")
edit('src/utils/utils.js',"function putScriptOfMirrors(items, complete, error, success, show_logs){","""function putScriptOfMirrors(items, complete, error, success, show_logs){
    items = items.filter(u=>!isShotsPlugin(u))
    if(!items.length){if(complete) complete();return}""")
edit('src/utils/utils.js',"    putScriptAsync,\n","    putScriptAsync,\n    isShotsPlugin,\n")
edit('src/core/plugins.js',"    list.forEach(a=>{","    list = list.filter(a=>!Utils.isShotsPlugin(a.url))\n\n    list.forEach(a=>{")
edit('src/core/plugins.js',"function add(plug){\n    _loaded.push(plug)","""function add(plug){
    if(Utils.isShotsPlugin(plug.url)) return Noty.show('Shots отключен в Lampa TV')
    _loaded.push(plug)""")
edit('src/core/plugins.js',"function push(plug){\n    let find","function push(plug){\n    if(Utils.isShotsPlugin(plug.url)) return\n    let find")
edit('src/core/plugins.js',"    _awaits.forEach(url=>{","    _awaits.filter(url=>!Utils.isShotsPlugin(url)).forEach(url=>{")
edit('src/core/plugins.js',"            _awaits = puts","            _awaits = puts.filter(url=>!Utils.isShotsPlugin(url))")
edit('plugins/shots/shots.js',"if(!window.plugin_shots_ready && Lampa.Lang.selected(['ru','uk','be'])) startPlugin()","if(!window.AirLampaNative && !window.plugin_shots_ready && Lampa.Lang.selected(['ru','uk','be'])) startPlugin()")
edit('src/core/content_rows.js',"function add(row){","""function add(row){
    if(window.AirLampaNative && row && (/^(shots|shorts)(_|$)/i.test(row.name || '') || /^(shots|shorts)$/i.test(row.title || ''))) return""")
# Some plugin bundles register their own menu button, rather than use a separate URL.
# Return a detached element for compatibility with callers that chain methods.
edit('src/interaction/menu/menu.js',"function addButton(svg_icon, title, action){","""function addButton(svg_icon, title, action){
    if(window.AirLampaNative && /^(shots|shorts)$/i.test(String(title).trim())) return $('<li></li>')""")
print('TV navigation and Shots cleanup applied')
