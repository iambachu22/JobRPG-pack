"""RPG 메뉴 배경 그림 (리소스팩 글꼴로 상자 창 위에 덮음).
6줄 상자 창 위쪽(176x126 GUI 픽셀)을 4배(704x504)로 그림. Menu.java 의 칸 배치와 같아야 함."""
import json, math, os, random
from PIL import Image, ImageDraw, ImageFont

X = 4                    # 배율
W, H = 176 * X, 126 * X
F = "/usr/share/fonts/opentype/noto/NotoSansCJK-Black.ttc"
if not os.path.exists(F):
    F = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"

# 칸 배치: (id, 라벨, 열, 행, 가로칸, 세로칸, 색1, 색2, 아이콘)
PAGES = [
    [("info", "정보", 0, 0, 2, 1, (240, 200, 120), (200, 150, 80), "head"),
     ("job", "직업", 0, 1, 3, 2, (230, 90, 80), (150, 40, 50), "w:spear_3"),
     ("skill", "스킬", 3, 1, 3, 2, (110, 90, 210), (50, 40, 130), "w:wand_3"),
     ("stat", "스탯", 6, 1, 3, 2, (100, 200, 230), (40, 120, 170), "chart"),
     ("journal", "퀘스트", 0, 3, 3, 2, (120, 200, 110), (50, 130, 60), "scroll"),
     ("enhance", "장비·강화", 3, 3, 3, 2, (160, 110, 220), (90, 50, 150), "a:3_chestplate"),
     ("nav", "길찾기", 6, 3, 3, 2, (90, 160, 240), (40, 80, 170), "compass"),
     ("advance", "전직", 0, 5, 2, 1, (250, 200, 80), (190, 130, 30), "crown"),
     ("map", "지도", 2, 5, 2, 1, (230, 200, 140), (170, 130, 80), "map"),
     ("settings", "설정", 4, 5, 2, 1, (150, 150, 170), (90, 90, 110), "gear"),
     ("help", "도움말", 6, 5, 2, 1, (240, 170, 200), (180, 100, 140), "help"),
     ("next", "", 8, 5, 1, 1, (120, 220, 120), (50, 150, 60), "next")],
    [("prev", "", 0, 0, 1, 1, (120, 220, 120), (50, 150, 60), "prev"),
     ("region", "사냥터", 0, 1, 3, 2, (130, 210, 120), (60, 140, 70), "slime"),
     ("boss", "보스", 3, 1, 3, 2, (90, 70, 110), (40, 30, 60), "skull"),
     ("rank", "랭킹", 6, 1, 3, 2, (110, 170, 240), (50, 100, 190), "trophy"),
     ("wander", "떠돌이 상인", 0, 3, 3, 2, (240, 180, 90), (180, 110, 40), "coins"),
     ("story", "메인 스토리", 3, 3, 3, 2, (230, 120, 120), (150, 60, 70), "w:tome_3"),
     ("weapon", "직업 무기", 6, 3, 3, 2, (200, 200, 210), (120, 120, 140), "w:hammer_4"),
     ("journal", "일지", 0, 5, 3, 1, (160, 130, 90), (110, 80, 50), "scroll"),
     ("skill", "스킬 키", 3, 5, 3, 1, (140, 110, 220), (80, 60, 150), "w:staff_2"),
     ("enhance", "강화", 6, 5, 3, 1, (180, 120, 230), (110, 60, 160), "anvil")],
]


def font(n): return ImageFont.truetype(F, n)


def lerp(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))


def rect_of(c, r, w, h):
    return (8 + 18 * c) * X, (18 + 18 * r) * X, (8 + 18 * (c + w)) * X, (18 + 18 * (r + h)) * X


def sky(d, im):
    random.seed(7)
    for y in range(0, 36 * X):
        d.line([(0, y), (W, y)], fill=lerp((40, 36, 90), (110, 80, 150), y / (36 * X)))
    for _ in range(40):
        x, y = random.randrange(W), random.randrange(30 * X)
        s = random.choice([1, 1, 2]) * X // 2
        d.rectangle([x, y, x + s, y + s], fill=(255, 250, 220))
    # 성 실루엣
    for i in range(0, W, 14 * X):
        h = random.choice([8, 10, 12]) * X
        d.rectangle([i, 36 * X - h, i + 10 * X, 36 * X], fill=(50, 40, 80))
        for k in range(3): d.rectangle([i + k * 4 * X, 36 * X - h - 2 * X, i + k * 4 * X + 2 * X, 36 * X - h], fill=(50, 40, 80))
    # 달
    d.ellipse([150 * X, 3 * X, 162 * X, 15 * X], fill=(255, 240, 170))
    d.ellipse([154 * X, 1 * X, 166 * X, 13 * X], fill=lerp((40, 36, 90), (110, 80, 150), 0.1))
    d.rectangle([0, 35 * X, W, 36 * X], fill=(90, 170, 80))


def sign(d, text):
    x0, y0, x1, y1 = 48 * X, 3 * X, 128 * X, 33 * X
    d.rectangle([x0 - 2 * X, y0 - 2 * X, x1 + 2 * X, y1 + 2 * X], fill=(60, 36, 20))
    d.rectangle([x0, y0, x1, y1], fill=(170, 110, 60))
    for k in range(3): d.line([(x0, y0 + (k + 1) * 8 * X), (x1, y0 + (k + 1) * 8 * X)], fill=(140, 86, 44), width=X)
    for (x, y) in ((x0 + 3 * X, y0 + 3 * X), (x1 - 4 * X, y0 + 3 * X), (x0 + 3 * X, y1 - 4 * X), (x1 - 4 * X, y1 - 4 * X)):
        d.rectangle([x, y, x + X, y + X], fill=(80, 60, 40))
    d.text(((x0 + x1) // 2, (y0 + y1) // 2), text, font=font(17 * X // 2 * 2 // 2), fill=(255, 245, 225), anchor="mm",
           stroke_width=X, stroke_fill=(70, 40, 20))


def tile(d, im, tl, icons):
    tid, label, c, r, w, h, c1, c2, ic = tl
    x0, y0, x1, y1 = rect_of(c, r, w, h)
    x0 += X // 2; y0 += X // 2; x1 -= X // 2; y1 -= X // 2
    d.rectangle([x0, y0, x1, y1], fill=(30, 24, 36))
    for y in range(y0 + X, y1 - X):
        d.line([(x0 + X, y), (x1 - X, y)], fill=lerp(c1, c2, (y - y0) / (y1 - y0)))
    # 바닥 풀/그림자 띠 (큰 칸)
    if h >= 2:
        d.rectangle([x0 + X, y1 - 7 * X, x1 - X, y1 - X], fill=lerp(c2, (0, 0, 0), 0.25))
        d.rectangle([x0 + X, y1 - 8 * X, x1 - X, y1 - 7 * X], fill=lerp(c1, (255, 255, 255), 0.3))
    d.rectangle([x0 + X, y0 + X, x1 - X, y0 + 2 * X], fill=lerp(c1, (255, 255, 255), 0.45))
    # 아이콘
    icon = icons(ic)
    if icon is not None:
        size = (min(x1 - x0, y1 - y0) - 6 * X) if h >= 2 else (y1 - y0 - 4 * X)
        size = max(8, size)
        ico = icon.resize((size, size), Image.NEAREST)
        if h >= 2:
            px, py = x1 - size - 3 * X, y1 - size - 2 * X
        elif label:
            px, py = x0 + 2 * X, y0 + 2 * X
        else:
            px, py = (x0 + x1 - size) // 2, (y0 + y1 - size) // 2
        im.alpha_composite(ico, (px, py))
    if label:
        if h >= 2:
            fs = 9 * X if len(label) <= 3 else 7 * X
            d.text((x0 + 3 * X, y0 + 2 * X), label, font=font(fs), fill=(255, 255, 255), stroke_width=X, stroke_fill=(30, 20, 40))
        else:
            fs = 6 * X if len(label) <= 3 else 5 * X
            d.text((x0 + (16 * X if icon is not None else 3 * X), (y0 + y1) // 2), label, font=font(fs), fill=(255, 255, 255), anchor="lm",
                   stroke_width=X * 3 // 4, stroke_fill=(30, 20, 40))


def shapes(name):
    """간단한 픽셀 아이콘 (32x32)"""
    im = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    O = (30, 20, 30, 255)
    if name == "chart":
        for i, (h, c) in enumerate(((10, (240, 80, 80)), (18, (250, 190, 60)), (24, (90, 200, 90)), (30, (80, 150, 240)))):
            d.rectangle([2 + i * 7, 31 - h, 7 + i * 7, 31], fill=c + (255,), outline=O)
    elif name == "scroll":
        d.rectangle([6, 4, 26, 28], fill=(245, 230, 190, 255), outline=O)
        for y in (10, 15, 20): d.line([(10, y), (22, y)], fill=(120, 90, 60, 255), width=2)
        d.rectangle([3, 2, 29, 6], fill=(200, 160, 100, 255), outline=O); d.rectangle([3, 26, 29, 30], fill=(200, 160, 100, 255), outline=O)
    elif name == "compass":
        d.ellipse([3, 3, 29, 29], fill=(230, 220, 200, 255), outline=O, width=2)
        d.polygon([(16, 5), (19, 16), (13, 16)], fill=(230, 50, 50, 255)); d.polygon([(16, 27), (19, 16), (13, 16)], fill=(80, 80, 100, 255))
    elif name == "crown":
        d.polygon([(3, 26), (3, 10), (10, 18), (16, 6), (22, 18), (29, 10), (29, 26)], fill=(255, 210, 60, 255), outline=O)
        for x in (8, 16, 24): d.ellipse([x - 2, 20, x + 2, 24], fill=(230, 50, 60, 255))
    elif name == "map":
        d.polygon([(2, 6), (11, 3), (21, 6), (30, 3), (30, 26), (21, 29), (11, 26), (2, 29)], fill=(235, 220, 170, 255), outline=O)
        d.line([(6, 20), (12, 14), (18, 18), (26, 9)], fill=(200, 60, 60, 255), width=2)
    elif name == "gear":
        for k in range(8):
            a = k * math.pi / 4
            d.rectangle([16 + math.cos(a) * 11 - 3, 16 + math.sin(a) * 11 - 3, 16 + math.cos(a) * 11 + 3, 16 + math.sin(a) * 11 + 3], fill=(180, 180, 195, 255))
        d.ellipse([6, 6, 26, 26], fill=(180, 180, 195, 255), outline=O, width=2); d.ellipse([12, 12, 20, 20], fill=(60, 60, 80, 255))
    elif name == "help":
        d.ellipse([3, 3, 29, 27], fill=(255, 255, 255, 255), outline=O, width=2); d.polygon([(8, 24), (6, 31), (14, 26)], fill=(255, 255, 255, 255))
        d.text((16, 15), "?", font=font(18), fill=(200, 80, 140, 255), anchor="mm")
    elif name in ("next", "prev"):
        pts = [(8, 4), (26, 16), (8, 28)] if name == "next" else [(24, 4), (6, 16), (24, 28)]
        d.polygon(pts, fill=(255, 255, 255, 255), outline=O)
    elif name == "slime":
        d.rounded_rectangle([4, 8, 28, 30], 6, fill=(120, 220, 90, 255), outline=O, width=2)
        d.rectangle([9, 15, 12, 19], fill=(20, 40, 20, 255)); d.rectangle([20, 15, 23, 19], fill=(20, 40, 20, 255)); d.rectangle([13, 23, 19, 25], fill=(20, 40, 20, 255))
    elif name == "skull":
        d.ellipse([4, 3, 28, 24], fill=(235, 230, 220, 255), outline=O, width=2); d.rectangle([9, 20, 23, 29], fill=(235, 230, 220, 255), outline=O)
        d.ellipse([8, 10, 14, 16], fill=(30, 20, 30, 255)); d.ellipse([18, 10, 24, 16], fill=(30, 20, 30, 255))
    elif name == "trophy":
        d.rectangle([9, 3, 23, 17], fill=(255, 210, 60, 255), outline=O); d.arc([2, 4, 12, 14], 90, 270, fill=(255, 210, 60, 255), width=2)
        d.arc([20, 4, 30, 14], 270, 90, fill=(255, 210, 60, 255), width=2); d.rectangle([14, 17, 18, 24], fill=(220, 170, 40, 255)); d.rectangle([8, 24, 24, 29], fill=(140, 90, 50, 255), outline=O)
    elif name == "coins":
        for (x, y) in ((4, 14), (14, 18), (12, 8)):
            d.ellipse([x, y, x + 14, y + 10], fill=(255, 210, 60, 255), outline=O); d.line([(x + 4, y + 5), (x + 10, y + 5)], fill=(200, 150, 30, 255), width=2)
    elif name == "anvil":
        d.polygon([(2, 8), (30, 8), (26, 15), (20, 15), (22, 24), (28, 29), (4, 29), (10, 24), (12, 15), (6, 15)], fill=(110, 110, 125, 255), outline=O)
    elif name == "head":
        d.rectangle([6, 4, 26, 28], fill=(220, 180, 140, 255), outline=O); d.rectangle([6, 4, 26, 11], fill=(110, 70, 40, 255))
        d.rectangle([10, 14, 13, 17], fill=(60, 60, 120, 255)); d.rectangle([19, 14, 22, 17], fill=(60, 60, 120, 255)); d.rectangle([13, 22, 19, 24], fill=(150, 90, 80, 255))
    else:
        return None
    return im


def build(assets_root):
    A = os.path.join(assets_root, "jobrpg")
    wdir = os.path.join(A, "textures", "item", "weapon")
    adir = os.path.join(A, "textures", "item", "armor")

    def icons(name):
        if name.startswith("w:"):
            p = os.path.join(wdir, name[2:] + ".png")
            return Image.open(p).convert("RGBA") if os.path.exists(p) else None
        if name.startswith("a:"):
            p = os.path.join(adir, name[2:] + ".png")
            return Image.open(p).convert("RGBA") if os.path.exists(p) else None
        return shapes(name)

    os.makedirs(os.path.join(A, "textures", "font"), exist_ok=True)
    out = []
    for pi, page in enumerate(PAGES):
        im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        d = ImageDraw.Draw(im)
        # 창 테두리
        d.rounded_rectangle([0, 0, W - 1, H - 1], 4 * X, fill=(44, 34, 56))
        sky(d, im)
        d.rectangle([0, 36 * X, W, H], fill=(44, 34, 56))
        sign(d, "RPG 메뉴")
        d.text((10 * X, 9 * X), f"{pi + 1}/{len(PAGES)}", font=font(7 * X), fill=(255, 255, 255), stroke_width=X // 2, stroke_fill=(30, 20, 40))
        # 닫기 버튼 (8열 0행)
        x0, y0, x1, y1 = rect_of(8, 0, 1, 1)
        d.rectangle([x0 + X, y0 + X, x1 - X, y1 - X], fill=(30, 20, 30))
        d.rectangle([x0 + 2 * X, y0 + 2 * X, x1 - 2 * X, y1 - 2 * X], fill=(220, 60, 60))
        d.line([(x0 + 6 * X, y0 + 6 * X), (x1 - 6 * X, y1 - 6 * X)], fill=(255, 255, 255), width=2 * X)
        d.line([(x1 - 6 * X, y0 + 6 * X), (x0 + 6 * X, y1 - 6 * X)], fill=(255, 255, 255), width=2 * X)
        for tl in page:
            tile(d, im, tl, icons)
        im.save(os.path.join(A, "textures", "font", f"menu{pi + 1}.png"))
        out.append(im)
    font_json = {"providers": [
        {"type": "bitmap", "file": f"jobrpg:font/menu{i + 1}.png", "height": 126, "ascent": 13, "chars": [chr(0xE300 + i)]}
        for i in range(len(PAGES))]}
    os.makedirs(os.path.join(A, "font"), exist_ok=True)
    json.dump(font_json, open(os.path.join(A, "font", "gui.json"), "w"), ensure_ascii=True)
    return out


def preview(pages, out):
    """실제 창처럼 보이게 (아래 가방 칸 포함) 미리보기"""
    Wp = (176 * 3 + 20) * len(pages)
    im = Image.new("RGBA", (Wp, 222 * 3 + 20), (20, 18, 26, 255))
    for i, pg in enumerate(pages):
        ox = 10 + i * (176 * 3 + 20)
        inv = Image.new("RGBA", (176 * 3, 222 * 3), (198, 198, 198, 255))
        d = ImageDraw.Draw(inv)
        for r in range(4):
            for c in range(9):
                x, y = (8 + 18 * c) * 3, (140 + 18 * r + (4 if r == 3 else 0)) * 3
                d.rectangle([x, y, x + 17 * 3, y + 17 * 3], fill=(139, 139, 139, 255))
        inv.alpha_composite(pg.resize((176 * 3, 126 * 3), Image.LANCZOS), (0, 0))
        im.alpha_composite(inv, (ox, 10))
    im.convert("RGB").save(out)


if __name__ == "__main__":
    import sys
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    pg = build(os.path.join(root, "pack", "JobRPG-pack", "assets"))
    preview(pg, sys.argv[1] if len(sys.argv) > 1 else os.path.join(root, "menu-preview.png"))
