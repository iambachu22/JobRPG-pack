"""RPG 메뉴 · 상태창 배경 (리소스팩 글꼴로 상자 창 위에 덮음) — '모험가의 서' 스타일.
6줄 상자 창 위쪽(176x126 GUI 픽셀)을 4배로 그림. Menu.java / Status.java 의 배치와 같아야 함."""
import json, math, os, random, re
from PIL import Image, ImageDraw, ImageFont, ImageFilter

X = 4
W, H = 176 * X, 126 * X
F = "/usr/share/fonts/opentype/noto/NotoSansCJK-Black.ttc"
FB = "/usr/share/fonts/opentype/noto/NotoSerifCJK-Black.ttc"
if not os.path.exists(FB): FB = F

GOLD = (222, 180, 92); GOLD_D = (140, 98, 40); GOLD_L = (255, 232, 160)
INK = (22, 20, 34)

# 메달 칸 (2x2) 4개 x 2줄, 아래 넓은 버튼 3개, 오른쪽 책갈피
MED_COLS = [0, 2, 4, 6]
PAGES = [
    {"title": "모험가의 서 · 캐릭터",
     "med": [("status", "상태창", (90, 150, 230), "head"), ("job", "직업", (220, 80, 70), "w:spear_3"),
             ("skill", "스킬", (140, 100, 230), "w:wand_3"), ("stat", "스탯", (70, 190, 200), "chart"),
             ("enhance", "장비·강화", (170, 110, 220), "a:3_chestplate"), ("journal", "퀘스트", (110, 190, 100), "scroll"),
             ("nav", "길찾기", (80, 150, 240), "compass"), ("map", "지도", (210, 170, 100), "map")],
     "wide": [("advance", "전직", "crown"), ("keys", "키 설정", "key"), ("help", "도움말", "help")]},
    {"title": "모험가의 서 · 세계",
     "med": [("region", "사냥터", (110, 190, 100), "slime"), ("boss", "보스", (140, 60, 90), "skull"),
             ("rank", "랭킹", (80, 150, 240), "trophy"), ("wander", "떠돌이 상인", (230, 160, 70), "coins"),
             ("story", "메인 스토리", (220, 90, 100), "w:tome_3"), ("mount", "탈것", (190, 130, 70), "horse"),
             ("wallet", "지갑", (230, 190, 70), "gem"), ("settings", "설정", (120, 120, 150), "gear")],
     "wide": [("journal", "일지", "scroll"), ("skill", "스킬 칸", "w:staff_2"), ("enhance", "강화", "anvil")]},
]
TABS = [("캐릭터", (170, 50, 50)), ("세계", (40, 110, 160))]


def font(n, serif=False): return ImageFont.truetype(FB if serif else F, n)
def lerp(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))
def slot_rect(c, r, w, h): return (8 + 18 * c) * X, (18 + 18 * r) * X, (8 + 18 * (c + w)) * X, (18 + 18 * (r + h)) * X


def stone_bg(im):
    rnd = random.Random(3)
    base = Image.new("RGB", (W // X, H // X), (30, 30, 46))
    px = base.load()
    for y in range(H // X):
        for x in range(W // X):
            n = rnd.randint(-6, 6)
            c = (30 + n, 30 + n, 48 + n)
            if (x // 11 + y // 7) % 2 == 0 and (x % 11 == 0 or y % 7 == 0): c = (24, 24, 38)
            px[x, y] = c
    im.paste(base.resize((W, H), Image.NEAREST), (0, 0))


def frame(d, box, r=3):
    x0, y0, x1, y1 = box
    d.rounded_rectangle(box, r * X, outline=GOLD_D, width=3 * X)
    d.rounded_rectangle((x0 + X, y0 + X, x1 - X, y1 - X), r * X, outline=GOLD, width=X)
    for (cx, cy) in ((x0, y0), (x1, y0), (x0, y1), (x1, y1)):
        d.polygon([(cx, cy - 3 * X), (cx + 3 * X, cy), (cx, cy + 3 * X), (cx - 3 * X, cy)], fill=GOLD_L, outline=GOLD_D)


def ribbon(d, text, box):
    x0, y0, x1, y1 = box
    d.polygon([(x0 - 6 * X, y0 + 2 * X), (x0, y0 + 2 * X), (x0, y1 - 2 * X), (x0 - 6 * X, y1 - 2 * X), (x0 - 3 * X, (y0 + y1) // 2)], fill=(110, 24, 30))
    d.polygon([(x1 + 6 * X, y0 + 2 * X), (x1, y0 + 2 * X), (x1, y1 - 2 * X), (x1 + 6 * X, y1 - 2 * X), (x1 + 3 * X, (y0 + y1) // 2)], fill=(110, 24, 30))
    d.rectangle(box, fill=(150, 36, 42))
    d.rectangle((x0, y0, x1, y0 + X), fill=(200, 70, 70)); d.rectangle((x0, y1 - X, x1, y1), fill=(90, 18, 24))
    d.line([(x0 + 2 * X, y0 + 2 * X), (x1 - 2 * X, y0 + 2 * X)], fill=GOLD, width=X // 2)
    d.line([(x0 + 2 * X, y1 - 2 * X), (x1 - 2 * X, y1 - 2 * X)], fill=GOLD, width=X // 2)
    d.text(((x0 + x1) // 2, (y0 + y1) // 2), text, font=font(7 * X, True), fill=GOLD_L, anchor="mm", stroke_width=X // 2, stroke_fill=(60, 10, 14))


def medallion(d, im, box, label, col, icon):
    x0, y0, x1, y1 = box
    cx = (x0 + x1) // 2
    R = 13 * X
    cy = y0 + R + 2 * X
    d.ellipse((cx - R - 2 * X, cy - R - 2 * X, cx + R + 2 * X, cy + R + 2 * X), fill=GOLD_D)
    d.ellipse((cx - R - X, cy - R - X, cx + R + X, cy + R + X), fill=GOLD)
    for k in range(R, 0, -1):
        t = 1 - k / R
        d.ellipse((cx - k, cy - k, cx + k, cy + k), fill=lerp(lerp(col, INK, 0.55), lerp(col, (255, 255, 255), 0.25), t))
    # 반짝임
    d.arc((cx - R + 2 * X, cy - R + 2 * X, cx + R - 2 * X, cy + R - 2 * X), 200, 250, fill=(255, 255, 255), width=X)
    if icon is not None:
        s = int(R * 1.45)
        ico = icon.resize((s, s), Image.NEAREST)
        im.alpha_composite(ico, (cx - s // 2, cy - s // 2))
    # 이름표
    fs = 6 * X if len(label) <= 3 else 5 * X
    tw = d.textlength(label, font=font(fs))
    py0 = y1 - 8 * X
    d.rounded_rectangle((cx - tw / 2 - 3 * X, py0, cx + tw / 2 + 3 * X, y1 - X), 2 * X, fill=INK, outline=GOLD_D, width=X // 2)
    d.text((cx, (py0 + y1 - X) // 2), label, font=font(fs), fill=(250, 240, 220), anchor="mm")


def plaque(d, im, box, label, icon):
    x0, y0, x1, y1 = box
    x0 += X; y0 += X; x1 -= X; y1 -= X
    d.rounded_rectangle((x0, y0, x1, y1), 2 * X, fill=(196, 170, 120), outline=GOLD_D, width=X)
    d.rectangle((x0 + X, y0 + X, x1 - X, y0 + 2 * X), fill=(232, 212, 166))
    if icon is not None:
        s = y1 - y0 - 4 * X
        im.alpha_composite(icon.resize((s, s), Image.NEAREST), (x0 + 3 * X, y0 + 2 * X))
    d.text((x0 + (y1 - y0) + 3 * X, (y0 + y1) // 2), label, font=font(6 * X), fill=(50, 30, 20), anchor="lm")


def tab(d, box, label, col, active):
    x0, y0, x1, y1 = box
    if not active: x1 -= 3 * X
    d.rectangle((x0 + X, y0 + X, x1, y1 - X), fill=col if active else lerp(col, (20, 20, 30), 0.5))
    d.polygon([(x0 + X, y1 - X), ((x0 + x1) // 2, y1 - 5 * X), (x1, y1 - X)], fill=(30, 30, 46))
    d.rectangle((x0 + X, y0 + X, x0 + 2 * X, y1 - 5 * X), fill=lerp(col, (255, 255, 255), 0.3))
    yy = y0 + 4 * X
    for ch in label:
        d.text(((x0 + x1) // 2, yy), ch, font=font(6 * X), fill=(255, 245, 225) if active else (170, 160, 160), anchor="mt")
        yy += 7 * X


def close_btn(d, box):
    x0, y0, x1, y1 = box
    d.ellipse((x0 + 2 * X, y0 + 2 * X, x1 - 2 * X, y1 - 2 * X), fill=GOLD_D)
    d.ellipse((x0 + 3 * X, y0 + 3 * X, x1 - 3 * X, y1 - 3 * X), fill=(170, 40, 40))
    d.line([(x0 + 6 * X, y0 + 6 * X), (x1 - 6 * X, y1 - 6 * X)], fill=(255, 240, 230), width=2 * X)
    d.line([(x1 - 6 * X, y0 + 6 * X), (x0 + 6 * X, y1 - 6 * X)], fill=(255, 240, 230), width=2 * X)


def shapes(name):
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
            d.rectangle([16 + math.cos(a) * 11 - 3, 16 + math.sin(a) * 11 - 3, 16 + math.cos(a) * 11 + 3, 16 + math.sin(a) * 11 + 3], fill=(190, 190, 205, 255))
        d.ellipse([6, 6, 26, 26], fill=(190, 190, 205, 255), outline=O, width=2); d.ellipse([12, 12, 20, 20], fill=(60, 60, 80, 255))
    elif name == "help":
        d.ellipse([3, 3, 29, 27], fill=(255, 255, 255, 255), outline=O, width=2)
        d.text((16, 15), "?", font=font(18), fill=(200, 80, 140, 255), anchor="mm")
    elif name == "key":
        d.ellipse([3, 3, 15, 15], fill=(255, 210, 60, 255), outline=O, width=2); d.ellipse([7, 7, 11, 11], fill=(0, 0, 0, 0))
        d.rectangle([13, 8, 29, 11], fill=(255, 210, 60, 255), outline=O); d.rectangle([22, 11, 25, 16], fill=(255, 210, 60, 255)); d.rectangle([26, 11, 29, 14], fill=(255, 210, 60, 255))
    elif name == "slime":
        d.rounded_rectangle([4, 8, 28, 30], 6, fill=(120, 220, 90, 255), outline=O, width=2)
        d.rectangle([9, 15, 12, 19], fill=(20, 40, 20, 255)); d.rectangle([20, 15, 23, 19], fill=(20, 40, 20, 255))
    elif name == "skull":
        d.ellipse([4, 3, 28, 24], fill=(235, 230, 220, 255), outline=O, width=2); d.rectangle([9, 20, 23, 29], fill=(235, 230, 220, 255), outline=O)
        d.ellipse([8, 10, 14, 16], fill=(30, 20, 30, 255)); d.ellipse([18, 10, 24, 16], fill=(30, 20, 30, 255))
    elif name == "trophy":
        d.rectangle([9, 3, 23, 17], fill=(255, 210, 60, 255), outline=O); d.rectangle([14, 17, 18, 24], fill=(220, 170, 40, 255)); d.rectangle([8, 24, 24, 29], fill=(140, 90, 50, 255), outline=O)
    elif name == "coins":
        for (x, y) in ((4, 14), (14, 18), (12, 8)):
            d.ellipse([x, y, x + 14, y + 10], fill=(255, 210, 60, 255), outline=O)
    elif name == "gem":
        d.polygon([(16, 3), (27, 12), (16, 29), (5, 12)], fill=(140, 90, 230, 255), outline=O); d.polygon([(16, 3), (20, 12), (16, 24), (12, 12)], fill=(210, 180, 255, 255))
    elif name == "horse":
        d.polygon([(4, 14), (10, 10), (20, 10), (24, 4), (29, 6), (28, 12), (24, 14), (24, 22), (21, 22), (20, 17), (12, 17), (11, 22), (8, 22), (7, 17), (4, 17)], fill=(150, 100, 60, 255), outline=O)
        d.rectangle([11, 10, 17, 13], fill=(120, 60, 40, 255)); d.point((26, 7), fill=(20, 10, 10, 255))
        d.line([(24, 4), (20, 9)], fill=(60, 40, 30, 255), width=2)
    elif name == "anvil":
        d.polygon([(2, 8), (30, 8), (26, 15), (20, 15), (22, 24), (28, 29), (4, 29), (10, 24), (12, 15), (6, 15)], fill=(120, 120, 135, 255), outline=O)
    elif name == "head":
        d.rectangle([6, 4, 26, 28], fill=(220, 180, 140, 255), outline=O); d.rectangle([6, 4, 26, 11], fill=(110, 70, 40, 255))
        d.rectangle([10, 14, 13, 17], fill=(60, 60, 120, 255)); d.rectangle([19, 14, 22, 17], fill=(60, 60, 120, 255))
    else:
        return None
    return im


def page_image(pi, icons):
    pg = PAGES[pi]
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    stone_bg(im)
    d = ImageDraw.Draw(im)
    frame(d, (X, X, W - X - 1, H - X - 1))
    ribbon(d, pg["title"], (28 * X, 4 * X, 146 * X, 16 * X))
    close_btn(d, slot_rect(8, 0, 1, 1))
    for i, (tid, label, col, ic) in enumerate(pg["med"]):
        c = MED_COLS[i % 4]; r = 1 + (i // 4) * 2
        medallion(d, im, slot_rect(c, r, 2, 2), label, col, icons(ic))
    for i, (tid, label, ic) in enumerate(pg["wide"]):
        plaque(d, im, slot_rect(i * 3, 5, 3, 1), label, icons(ic))
    for ti, (label, col) in enumerate(TABS):
        tab(d, slot_rect(8, 1 + ti * 2, 1, 2), label, col, ti == pi)
    return im


# ---------------- 상태창
STAT_LINES = ["체력", "마나", "주문력", "물리피해", "물리방어", "마법방어", "이동속도", "체력재생", "골드", "영혼석"]
STAT_COL = [(240, 90, 90), (100, 150, 255), (120, 220, 255), (255, 170, 60), (200, 200, 210), (220, 130, 255), (240, 240, 240), (120, 230, 120), (255, 210, 70), (190, 140, 255)]
STAT_Y0, STAT_DY = 22, 9          # GUI 픽셀 (Status.java 와 같아야 함)
# 장비 칸 (행, 열)
EQUIP_SLOTS = [(1, 1), (2, 1), (3, 1), (4, 1), (2, 0), (2, 2)]


def status_image():
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    stone_bg(im)
    d = ImageDraw.Draw(im)
    frame(d, (X, X, W - X - 1, H - X - 1))
    # 머리 띠
    d.rectangle((3 * X, 3 * X, W - 3 * X, 16 * X), fill=(20, 18, 30))
    d.line([(3 * X, 16 * X), (W - 3 * X, 16 * X)], fill=GOLD, width=X)
    close_btn(d, slot_rect(8, 0, 1, 1))
    # 왼쪽: 장비 판
    d.rounded_rectangle((6 * X, 20 * X, 62 * X, 122 * X), 3 * X, fill=(20, 20, 32), outline=GOLD_D, width=X)
    d.text((34 * X, 116 * X), "장비", font=font(5 * X), fill=GOLD, anchor="mm")
    # 사람 실루엣
    sil = (44, 44, 62)
    d.ellipse((26 * X, 24 * X, 42 * X, 40 * X), fill=sil)
    d.rectangle((24 * X, 40 * X, 44 * X, 76 * X), fill=sil)
    d.rectangle((27 * X, 76 * X, 41 * X, 110 * X), fill=sil)
    for (r, c) in EQUIP_SLOTS:
        x0, y0, x1, y1 = slot_rect(c, r, 1, 1)
        d.rectangle((x0, y0, x1 - X, y1 - X), fill=(14, 14, 22), outline=GOLD_D, width=X)
    labels = {(2, 0): "무기", (2, 2): "보조"}
    for (r, c), t in labels.items():
        x0, y0, x1, y1 = slot_rect(c, r, 1, 1)
        d.text(((x0 + x1) // 2, y1 + 2 * X), t, font=font(4 * X), fill=(180, 170, 150), anchor="mt")
    # 오른쪽: 스탯 줄
    d.rounded_rectangle((66 * X, 20 * X, 172 * X, 122 * X), 3 * X, fill=(20, 20, 32), outline=GOLD_D, width=X)
    for i, (t, c) in enumerate(zip(STAT_LINES, STAT_COL)):
        y = (STAT_Y0 + i * STAT_DY) * X
        if i % 2 == 0: d.rectangle((68 * X, y, 170 * X, y + STAT_DY * X), fill=(28, 28, 42))
        d.rectangle((70 * X, y + 3 * X, 72 * X, y + 6 * X), fill=c)
        d.text((75 * X, y + STAT_DY * X // 2), t, font=font(5 * X), fill=c, anchor="lm")
    return im


def job_names(root):
    src = os.path.join(root, "plugin", "src", "main", "java", "kr", "jobrpg", "Jobs.java")
    return re.findall(r'^        add\("(\w+)", "([^"]+)"', open(src, encoding="utf-8").read(), re.M)


def build(assets_root):
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    A = os.path.join(assets_root, "jobrpg")
    wdir = os.path.join(A, "textures", "item", "weapon"); adir = os.path.join(A, "textures", "item", "armor")

    def icons(name):
        if name.startswith("w:"):
            p = os.path.join(wdir, name[2:] + ".png"); return Image.open(p).convert("RGBA") if os.path.exists(p) else None
        if name.startswith("a:"):
            p = os.path.join(adir, name[2:] + ".png"); return Image.open(p).convert("RGBA") if os.path.exists(p) else None
        return shapes(name)

    T = os.path.join(A, "textures", "font")
    os.makedirs(T, exist_ok=True)
    out = []
    images = [page_image(pi, icons) for pi in range(len(PAGES))] + [status_image()]
    # 글꼴 그림은 한 장이 256px 를 넘으면 안 보이므로 4x3 조각(176x168)으로 나눔
    # 조각 문자 = 0xE500 + 화면번호*16 + 행*4 + 열 (Menu.java 의 bg() 와 같음)
    adv = {}
    for bit in range(8):
        adv[chr(0xF801 + bit)] = -(1 << bit)
        adv[chr(0xF821 + bit)] = 1 << bit
    providers = [{"type": "space", "advances": adv}]
    for si, im in enumerate(images):
        out.append(im)
        for r in range(3):
            for c in range(4):
                tile = im.crop((c * 176, r * 168, (c + 1) * 176, (r + 1) * 168))
                fn = f"screen{si}_{r}{c}.png"
                tile.save(os.path.join(T, fn))
                providers.append({"type": "bitmap", "file": f"jobrpg:font/{fn}", "height": 42, "ascent": 13 - r * 42,
                                  "chars": [chr(0xE500 + si * 16 + r * 4 + c)]})
    # 직업 이름 글자 (상태창 머리띠용): 높이 9, 위치 y=6
    jobs = job_names(root)
    jt = Image.new("RGBA", (60 * X, 9 * X * len(jobs)), (0, 0, 0, 0))
    jd = ImageDraw.Draw(jt)
    for i, (jid, nm) in enumerate(jobs):
        fs = 7 * X
        while jd.textlength(nm, font=font(fs)) > 58 * X and fs > 4 * X: fs -= X // 2
        jd.text((0, i * 9 * X + 4 * X), nm, font=font(fs), fill=(255, 225, 140), anchor="lm", stroke_width=X // 2, stroke_fill=(40, 20, 10))
    jt.save(os.path.join(T, "jobnames.png"))
    providers.append({"type": "bitmap", "file": "jobrpg:font/jobnames.png", "height": 9, "ascent": 13 - 5,
                      "chars": [chr(0xE400 + i) for i in range(len(jobs))]})
    os.makedirs(os.path.join(A, "font"), exist_ok=True)
    json.dump({"providers": providers}, open(os.path.join(A, "font", "gui.json"), "w"), ensure_ascii=True)
    # 상태창 숫자 글꼴: st0..st9 (줄마다), sth (머리띠)
    empty = "\u0000" * 16
    rows = [empty, empty, " !\"#$%&'()*+,-./", "0123456789:;<=>?", "@ABCDEFGHIJKLMNO", "PQRSTUVWXYZ[\\]^_",
            "`abcdefghijklmno", "pqrstuvwxyz{|}~\u0000"] + [empty] * 8
    def numfont(top):
        return {"providers": [{"type": "space", "advances": {" ": 4}},
                              {"type": "bitmap", "file": "minecraft:font/ascii.png", "height": 8, "ascent": 13 - top, "chars": rows}]}
    for i in range(len(STAT_LINES)):
        json.dump(numfont(STAT_Y0 + i * STAT_DY + 1), open(os.path.join(A, "font", f"st{i}.json"), "w"), ensure_ascii=True)
    json.dump(numfont(6), open(os.path.join(A, "font", "sth.json"), "w"), ensure_ascii=True)
    return out


def preview(pages, out):
    Wp = (176 * 3 + 20) * len(pages)
    im = Image.new("RGBA", (Wp, 222 * 3 + 20), (20, 18, 26, 255))
    for i, pg in enumerate(pages):
        ox = 10 + i * (176 * 3 + 20)
        inv = Image.new("RGBA", (176 * 3, 222 * 3), (198, 198, 198, 255))
        dd = ImageDraw.Draw(inv)
        for r in range(4):
            for c in range(9):
                x, y = (8 + 18 * c) * 3, (140 + 18 * r + (4 if r == 3 else 0)) * 3
                dd.rectangle([x, y, x + 17 * 3, y + 17 * 3], fill=(139, 139, 139, 255))
        inv.alpha_composite(pg.resize((176 * 3, 126 * 3), Image.LANCZOS), (0, 0))
        if i == len(pages) - 1:   # 상태창 예시 숫자
            f = font(21)
            vals = ["212/240", "180/220", "96", "48", "135", "88", "24%", "3.4/s", "12,840", "37"]
            for k, v in enumerate(vals):
                y = (STAT_Y0 + k * STAT_DY) * 3 + 13
                dd.text((166 * 3, y), v, font=f, fill=(255, 255, 255), anchor="rm")
            dd.text((24, 24), "Steve  Lv.34", font=font(24), fill=(255, 255, 255))
            dd.text((230, 24), "드래곤 나이트", font=font(24), fill=(255, 225, 140))
        im.alpha_composite(inv, (ox, 10))
    im.convert("RGB").save(out)


if __name__ == "__main__":
    import sys
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    pg = build(os.path.join(root, "pack", "JobRPG-pack", "assets"))
    preview(pg, sys.argv[1] if len(sys.argv) > 1 else os.path.join(root, "menu-preview.png"))
