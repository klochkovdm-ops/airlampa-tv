from pathlib import Path
import sys
root=Path(sys.argv[1])
def edit(rel,old,new):
    p=root/rel
    s=p.read_text(encoding='utf-8')
    if s.count(old)!=1: raise RuntimeError(f'{rel}: expected one match {old[:90]}')
    p.write_text(s.replace(old,new,1),encoding='utf-8')
edit('index/github/index.html','<div class="welcome"></div>','''<div class="welcome">
        <div class="lampa-startup-brand">
            <img src="./img/lampa-brand.jpg" alt="" />
            <span>Lampa</span>
        </div>
    </div>''')
edit('index/github/index.html','<body style="background: #1d1f20;">','<body style="background: #071528;">')
edit('src/sass/components/welcome.scss','    background: $bg_color url(../img/welcome.jpg) no-repeat 50% 50%;\n    background-size: cover;','''    background: #071528;
    .lampa-startup-brand {
        position: absolute;
        left: 50%;
        top: 46%;
        transform: translate(-50%, -50%);
        display: flex;
        align-items: center;
        gap: 1.25em;
        white-space: nowrap;
        font-family: Roboto, Arial, sans-serif;
    }
    .lampa-startup-brand img {
        width: 22vh;
        height: 22vh;
        object-fit: contain;
        border-radius: 1em;
    }
    .lampa-startup-brand span {
        color: #d8efff;
        font-weight: 600;
        font-size: 7vh;
        line-height: 1.2;
    }''')
# Leave the progress indicator and startup sequencing intact.
print('Startup brand replaced with local Lampa artwork')
