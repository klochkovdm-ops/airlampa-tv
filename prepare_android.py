from pathlib import Path
import sys
root = Path(sys.argv[1])
platform = root / 'src/core/platform.js'
s = platform.read_text()
old = '    else if(agent.indexOf("lampa_client") > -1){'
new = '    else if(agent.indexOf("airlampa/") > -1){\n        Storage.set(\'platform\', \'android\')\n    }\n' + old
assert s.count(old) == 1
platform.write_text(s.replace(old, new))
html = root / 'index/github/index.html'
s = html.read_text()
html.write_text(s.replace('<title>Lampa -', '<title>AirLampa -'))
