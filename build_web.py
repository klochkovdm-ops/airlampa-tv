from pathlib import Path
import sys
p = Path(sys.argv[1]) / "gulpfile.js"
s = p.read_text()
old = "    rollup({\n        // Point to the entry file"
new = "    return rollup({\n        // Point to the entry file"
assert s.count(old) == 1
s = s.replace(old, new)
old = "      .pipe(dest(dstFolder));\n      \n    done();"
assert s.count(old) == 1
s = s.replace(old, "      .pipe(dest(dstFolder));")
s += "\nexports.airlampa_build = series(merge, sass_task, lang_task, sync_github, uglify_task, public_github, write_manifest, index_github);\n"
p.write_text(s)
