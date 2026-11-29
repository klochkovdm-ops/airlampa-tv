from pathlib import Path
import sys, shutil, base64
root=Path(sys.argv[1])
def edit(rel,old,new):
    p=root/rel
    s=p.read_text(encoding='utf-8')
    if s.count(old)!=1: raise RuntimeError(f'{rel}: expected one match {old[:90]}')
    p.write_text(s.replace(old,new,1),encoding='utf-8')
here=Path(__file__).parent
(root/'public/img/lampa-brand.jpg').write_bytes(base64.b64decode((here/'lampa-icon.b64').read_text()))
shutil.copyfile(here/'tv-design.scss',root/'src/sass/tv-design.scss')
p=root/'src/sass/app.scss'
p.write_text(p.read_text(encoding='utf-8')+"\n@import 'tv-design';\n",encoding='utf-8')
edit('src/core/layer.js',"function toggleClasses(){", """function toggleClasses(){
    $('body').toggleClass('lampa-tv-design', !!window.AirLampaNative && !Platform.screen('mobile'))""")
# Keep the original menu/controller; nav forwards to actual menu actions.
edit('src/interaction/head/head.js',"    html = Template.get('head')", """    html = Template.get('head')
    if(window.AirLampaNative){
        html.find('.head__logo-icon').html('<img src="./img/lampa-brand.jpg" alt=""><span>Lampa</span>')
        let nav = $('<div class="lampa-tv-nav"></div>')
        const tabs = [['main','Главная'],['movie','Фильмы'],['tv','Сериалы'],['favorite','Избранное'],['mytorrents','Торренты']]
        tabs.forEach(([action,label])=>{
            let tab = $('<div class="lampa-tv-tab selector"></div>').text(label).attr('data-tab',action)
            tab.on('hover:enter',()=>{
                let item = Menu.render().find('.menu__item[data-action="'+action+'"]').first()
                if(item.length) item.trigger('hover:enter')
            })
            nav.append(tab)
        })
        html.find('.head__title').before(nav)
    }""")
edit('src/interaction/head/head.js',"    html.find('.head__title').text(title || '')", """    html.find('.head__title').text(title || '')
    if(window.AirLampaNative){
        let active = Activity.active() || {}
        let tab = active.component === 'main' ? 'main' :
            active.component === 'mytorrents' ? 'mytorrents' :
            active.component === 'bookmarks' || active.component === 'favorite' ? 'favorite' :
            active.component === 'category' && ['movie','tv'].includes(active.url) ? active.url : ''
        html.find('.lampa-tv-tab').removeClass('selected').filter('[data-tab="'+tab+'"]').addClass('selected')
    }""")
# Keep current provider-specific logic for restrictions and plugin rows, but stop after the compact home.
for rel,indices in [('src/core/api/sources/tmdb.js',[4,5,0]),('src/core/api/sources/cub.js',[4,5,1])]:
    p=root/rel
    s=p.read_text(encoding='utf-8')
    start=s.index('function main(')
    pos=s.index("    ContentRows.call('main', params, parts_data)",start)
    end=pos+len("    ContentRows.call('main', params, parts_data)")
    s=s[:pos]+"""    if(window.AirLampaNative){
        parts_data = ["""+','.join('parts_data['+str(i)+']' for i in indices)+"""]
        ContentRows.call('main', params, parts_data)
        function compactNext(loaded,empty){
            Api.partNext(parts_data, 3, loaded, empty)
        }
        compactNext(oncomplete,onerror)
        return compactNext
    }

"""+s[pos:]
    p.write_text(s,encoding='utf-8')
# Visual layout uses original cards and their real metadata. Only use landscape when there is a backdrop.
edit('src/components/main.js',"            item.use({", """            if(window.AirLampaNative && Array.isArray(data.results)){
                data.results.forEach(card=>{
                    if(card.backdrop_path){
                        card.params = Object.assign({},card.params,{style:Object.assign({},card.params && card.params.style,{name:'wide'})})
                    }
                })
                data.params = Object.assign({},data.params,{items:Object.assign({},data.params && data.params.items,{view:6})})
            }
            item.use({""")
# Use smaller landscape artwork on the TV without changing other image requests.
edit('src/interaction/card/module/card.js',"TMDB.img(this.data.backdrop_path, 'w780')","TMDB.img(this.data.backdrop_path, window.AirLampaNative ? 'w500' : 'w780')")
# Add synopsis and direct shortcuts only when the existing source buttons are visible.
edit('src/components/full/start.js',"        this.emit('create')\n    }","""        this.emit('create')
        if(window.AirLampaNative){
            this.html.find('.full-start-new__details').after(
                $('<div class="lampa-tv-synopsis"></div>').text(this.card.overview || '').toggleClass('hide',!this.card.overview))
            let bar=this.html.find('.full-start-new__buttons')
            let play=bar.find('.button--play')
            if(play.length){
                let after=play
                for(const kind of ['torrent','trailer']){
                    let original=this.html.find('.buttons--container .view--'+kind).not('.hide').first()
                    if(!original.length || !original.hasClass('selector')) continue
                    let shortcut=original.clone().removeClass('view--'+kind).addClass('lampa-tv-shortcut')
                    shortcut.on('hover:enter',()=>original.trigger('hover:enter')).on('hover:focus',()=>{this.last=shortcut[0]})
                    shortcut.insertAfter(after)
                    after=shortcut
                }
            }
        }
    }""")
print('Lampa TV theme and compact catalogue patched')
