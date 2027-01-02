"""세계 지도 안내도: 지역 이름·적정 레벨·보스, 시작 마을, 직업 스승 캠프 (확대 창 포함)."""
import sys
from PIL import Image, ImageDraw, ImageFont, ImageFilter
F = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
REG = [("plains", "초록 평원", "Lv.1~10", "고블린 족장 그룩", 0, 15), ("coast", "파도 해안", "Lv.8~20", "심해의 크라켄", -930, -1050),
       ("darkwood", "어둠의 숲", "Lv.10~22", "고목의 수호자", 0, -1025), ("desert", "타는 사막", "Lv.20~35", "사막의 파라오 세트", 990, 295),
       ("swamp", "독안개 늪", "Lv.30~45", "늪의 히드라", -170, 800), ("frost", "서리 고원", "Lv.40~55", "빙결 거인 요툰", 1100, -605),
       ("inferno", "화염 지옥", "Lv.60~80", "화염 군주 이프리트", 1100, 1150), ("abyss", "심연", "Lv.75~95", "심연의 감시자", 1050, -1255),
       ("sea", "바다", "", "", -1455, 300)]
CAMPS = [("전사", 0, -190), ("창술사", 140, -150), ("탱커", 210, -40), ("암살자", 175, 125), ("뱀파이어", 60, 220),
         ("궁수", -70, 200), ("저격수", -200, 110), ("마법사", -215, -50), ("성직자", -150, -160), ("기도술사", -60, -230)]


def main(src, out):
    wm = Image.open(src).convert("RGB")
    S = 1200
    base = wm.resize((S, S), Image.NEAREST).filter(ImageFilter.SMOOTH)
    W = S + 520
    im = Image.new("RGB", (W, S + 90), (26, 24, 32))
    im.paste(base, (20, 70))
    d = ImageDraw.Draw(im)
    f = lambda n: ImageFont.truetype(F, n)
    def P(x, z): return (20 + (x + 1500) * S / 3000, 70 + (z + 1500) * S / 3000)
    d.text((20, 18), "JobRPG 세계 지도 — 지역 · 적정 레벨 · 보스 · 직업 스승", font=f(30), fill=(255, 230, 160))
    # 방위
    d.text((20 + S - 60, 80), "N ↑", font=f(26), fill=(255, 255, 255), stroke_width=3, stroke_fill=(0, 0, 0))
    for rid, nm, lv, boss, x, z in REG:
        if rid == "plains": continue
        px, py = P(x, z)
        d.text((px, py - 16), nm, font=f(30 if rid != "sea" else 20), fill=(255, 255, 255), anchor="mm", stroke_width=4, stroke_fill=(0, 0, 0))
        if lv:
            d.text((px, py + 18), lv, font=f(24), fill=(255, 220, 90), anchor="mm", stroke_width=3, stroke_fill=(0, 0, 0))
            d.text((px, py + 46), "보스: " + boss, font=f(17), fill=(255, 150, 150), anchor="mm", stroke_width=3, stroke_fill=(0, 0, 0))
    # 평원 + 마을 + 스승 (작게)
    px, py = P(0, 0)
    d.text((px, py + 150), "초록 평원", font=f(30), fill=(255, 255, 255), anchor="mm", stroke_width=4, stroke_fill=(0, 0, 0))
    d.text((px, py + 184), "Lv.1~10 · 보스: 고블린 족장 그룩", font=f(20), fill=(255, 220, 90), anchor="mm", stroke_width=3, stroke_fill=(0, 0, 0))
    d.ellipse([px - 7, py - 7, px + 7, py + 7], fill=(255, 255, 255), outline=(0, 0, 0), width=2)
    for j, x, z in CAMPS:
        cx, cy = P(x, z)
        d.ellipse([cx - 4, cy - 4, cx + 4, cy + 4], fill=(255, 200, 60), outline=(0, 0, 0))
    bx0, by0 = P(-320, -320); bx1, by1 = P(320, 320)
    d.rectangle([bx0, by0, bx1, by1], outline=(255, 255, 255), width=2)
    # 확대 창
    ox, oy, Z = S + 40, 70, 460
    crop = wm.crop((int((1500 - 320) / 5), int((1500 - 320) / 5), int((1500 + 320) / 5), int((1500 + 320) / 5))).resize((Z, Z), Image.NEAREST)
    im.paste(crop, (ox, oy + 40))
    d.text((ox, oy), "확대: 시작 마을 주변 (직업 스승 캠프)", font=f(20), fill=(255, 255, 255))
    def Q(x, z): return (ox + (x + 320) * Z / 640, oy + 40 + (z + 320) * Z / 640)
    qx, qy = Q(0, 0)
    r = 52 * Z / 640
    d.ellipse([qx - r, qy - r, qx + r, qy + r], fill=(200, 180, 140), outline=(255, 255, 255), width=3)
    d.text((qx, qy), "시작 마을", font=f(18), fill=(255, 255, 255), anchor="mm", stroke_width=3, stroke_fill=(0, 0, 0))
    d.text((qx, qy + 22), "대장장이·상인", font=f(12), fill=(255, 240, 200), anchor="mm", stroke_width=2, stroke_fill=(0, 0, 0))
    for j, x, z in CAMPS:
        cx, cy = Q(x, z)
        d.ellipse([cx - 8, cy - 8, cx + 8, cy + 8], fill=(255, 200, 60), outline=(0, 0, 0), width=2)
        d.text((cx, cy + 18), j + " 스승", font=f(16), fill=(255, 230, 150), anchor="mm", stroke_width=3, stroke_fill=(0, 0, 0))
        d.text((cx, cy + 35), f"({x}, {z})", font=f(12), fill=(230, 230, 230), anchor="mm", stroke_width=2, stroke_fill=(0, 0, 0))
    # 범례
    ly = oy + 40 + Z + 30
    tips = ["● 노란 점 = 직업 스승 캠프 (입문 시험 → 직업)", "● 흰 점 = 시작 마을 (몹이 안 나옴)", "",
            "추천 순서", "평원 → 해안·어둠의 숲 → 사막 → 늪 → 서리 고원", "→ 화염 지옥 → 심연", "",
            "게임 안에서: /길찾기 로 어디든 안내", "메뉴 → 지도 로 지도 아이템 받기"]
    for i, t in enumerate(tips):
        if t.startswith("●"):
            col = (255, 200, 60) if "노란" in t else (255, 255, 255)
            d.ellipse([ox, ly + i * 30 + 6, ox + 14, ly + i * 30 + 20], fill=col, outline=(0, 0, 0), width=2)
            t = t[1:]
        d.text((ox + (18 if i < 2 else 0), ly + i * 30), t, font=f(18), fill=(255, 230, 160) if t == "추천 순서" else (225, 225, 230))
    im.save(out)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
