"""NPC 모델 미리보기 (앞·옆 45도 간이 렌더)"""
import json, os, sys, math
from PIL import Image, ImageDraw, ImageFont
A = "pack/JobRPG-pack/assets/jobrpg"
F = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
NAMES = {"blacksmith": "대장장이 브론", "merchant": "상인 롤프", "wander": "떠돌이 상인", "trainer_warrior": "전사 스승", "trainer_lancer": "창술사 스승",
         "trainer_tank": "탱커 스승", "trainer_assassin": "암살자 스승", "trainer_vampire": "뱀파이어 스승", "trainer_archer": "궁수 스승",
         "trainer_sniper": "저격수 스승", "trainer_mage": "마법사 스승", "trainer_cleric": "성직자 스승", "trainer_prayer": "기도술사 스승"}

def render(nid, S=9):
    m = json.load(open(f"{A}/models/npc/{nid}.json"))
    atlas = Image.open(f"{A}/textures/item/mob/npc_{nid}.png").convert("RGB")
    W, H = 34 * S, 36 * S
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    ang = math.radians(30)
    def proj(x, y, z):
        # 살짝 돌린 정투영 (앞 = -z)
        xr = (x - 8) * math.cos(ang) - (z - 8) * math.sin(ang)
        zr = (x - 8) * math.sin(ang) + (z - 8) * math.cos(ang)
        return (W / 2 + xr * S, H - 3 * S - y * S + zr * S * 0.25), zr
    faces = []
    for el in m["elements"]:
        if "rotation" in el: pass
        f, t = el["from"], el["to"]
        uv = el["faces"]["north"]["uv"]; u, v = int(uv[0] * 4 + 2), int(uv[1] * 4 + 2)
        col = atlas.getpixel((min(63, u), min(63, v)))
        x0, y0, z0 = f; x1, y1, z1 = t
        quads = {
            "n": ([(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)], 1.0),
            "w": ([(x0, y0, z0), (x0, y0, z1), (x0, y1, z1), (x0, y1, z0)], 0.75),
            "u": ([(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], 1.15),
        }
        for k, (pts, sh) in quads.items():
            pp = [proj(*p) for p in pts]
            depth = sum(p[1] for p in pp) / 4
            c = tuple(max(0, min(255, int(v * sh))) for v in col)
            faces.append((depth, [p[0] for p in pp], c))
    faces.sort(key=lambda f: -f[0])
    for _, pts, c in faces:
        d.polygon(pts, fill=c + (255,), outline=tuple(int(v * 0.6) for v in c) + (255,))
    return im

ids = list(NAMES)
cols = 7
cw, ch = 200, 380
out = Image.new("RGB", (cw * cols, ch * 2 + 60), (30, 28, 36))
d = ImageDraw.Draw(out)
d.text((16, 14), "JobRPG NPC 모델 (리소스팩)", font=ImageFont.truetype(F, 24), fill=(255, 230, 160))
for i, nid in enumerate(ids):
    x, y = (i % cols) * cw, 60 + (i // cols) * ch
    im = render(nid, 8).resize((int(34 * 8 * 0.7), int(36 * 8 * 0.7)))
    out.paste(im, (x + (cw - im.width) // 2, y), im)
    d.text((x + cw // 2, y + ch - 40), NAMES[nid], font=ImageFont.truetype(F, 16), fill=(230, 230, 230), anchor="mm")
out.save(sys.argv[1])
