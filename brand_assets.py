from pathlib import Path
from PIL import Image, ImageDraw, ImageFont
import base64
root=Path(__file__).parent
target=root/'android/app/src/main/res/drawable-nodpi'
target.mkdir(parents=True,exist_ok=True)
import io
im=Image.open(io.BytesIO(base64.b64decode((root/'lampa-icon.b64').read_text()))).convert('RGB')
im.save(target/'lampa_icon.png',optimize=True)
canvas=Image.new('RGB',(320,180),'#071528')
canvas.paste(im.resize((150,150),Image.Resampling.LANCZOS),(0,15))
draw=ImageDraw.Draw(canvas)
font=ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf',40)
draw.text((145,65),'Lampa',font=font,fill='#D8F3FF')
canvas.save(target/'lampa_banner.png',optimize=True)
