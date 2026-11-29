#!/usr/bin/env python3
import argparse
from pathlib import Path

def transform(root):
    changes = {}
    def edit(name, replacements):
        path = root / name
        src = path.read_text(encoding='utf-8')
        for old, new in replacements:
            if src.count(old) != 1:
                raise ValueError(f'{name}: expected exactly one match: {old[:100]}')
            src = src.replace(old, new, 1)
        changes[path] = src
    edit('src/interaction/settings/params.js', [
        ("}, Platform.screen('mobile') || Platform.is('apple_tv') || Platform.macOS() || Platform.desktop() || Platform.is('browser') ? 'integrate' : 'lampa')", "}, Platform.screen('mobile') || Platform.is('android') || Platform.is('apple_tv') || Platform.macOS() || Platform.desktop() || Platform.is('browser') ? 'integrate' : 'lampa')"),
        ("select('keyboard_type', {\n    'lampa': '#{settings_param_keyboard_lampa}',\n    'integrate': '#{settings_param_keyboard_system}'\n}, 'lampa')", "select('keyboard_type', {\n    'lampa': '#{settings_param_keyboard_lampa}',\n    'integrate': '#{settings_param_keyboard_system}'\n}, 'integrate')")])
    edit('src/interaction/extensions/add.js', [
        ('            nosave: true,\n            nomic: true', "            nosave: true,\n            nomic: true,\n            keyboard: 'integrate'")])
    edit('src/interaction/keyboard/keyboard.js', [
        ('            if(mobile){\n                input =', "            input.attr('autocapitalize', 'off').attr('spellcheck', 'false')\n            if(params.password) input.attr('type', 'password')\n            if(params.free && !params.password) input.attr('inputmode', 'url')\n\n            if(mobile){\n                input ="),
        ("                    if (Platform.is('orsay')) ime.onShow() \n                    input.focus()", "                    if (Platform.is('orsay')) ime.onShow() \n                    input.removeAttr('disabled')\n                    input.focus()"),
        ("                if(Platform.is('android') && Platform.screen('tv')) input.attr('disabled','true')", "                // Keep native input enabled for subsequent IME focus.")])
    return changes

if __name__ == '__main__':
    p = argparse.ArgumentParser()
    p.add_argument('source', type=Path)
    p.add_argument('--check', action='store_true')
    args = p.parse_args()
    changes = transform(args.source)
    if not args.check:
        for path, src in changes.items():
            path.write_text(src, encoding='utf-8')
    print(('Validated' if args.check else 'Patched') + ': ' + ', '.join(str(p.relative_to(args.source)) for p in changes))
