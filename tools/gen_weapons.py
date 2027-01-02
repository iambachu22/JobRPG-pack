#!/usr/bin/env python3
"""직업 무기 50종(10종류 x 5등급) 64x64 픽셀 아트 + 강화석 + 아이템 모델.
4배 크기(256)로 도형을 그린 뒤 줄여서 또렷한 픽셀 아트로 만들고, 테두리·하이라이트를 입힘.
무기마다 실루엣이 다름."""
import json, math, os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

S = 256          # 작업 크기
N = 64           # 결과 크기
TYPES = ["hammer", "sword", "spear", "axe", "dagger", "scythe", "shortbow", "bow", "wand", "staff", "tome"]
NAMES = {
    "hammer": ["나무 망치", "강철 전투망치", "대지의 망치", "거인의 철퇴", "천둥신의 망치 묠니르", "라그나로크 파쇄추"],
    "sword": ["견습 장검", "기사의 장검", "바람가르기", "용살검 발뭉", "검신의 검 엑스칼리버", "천공검 아스트랄"],
    "spear": ["병사의 창", "강철 장창", "뇌명의 창", "용아창", "천룡창 게이볼그", "궁니르"],
    "axe": ["나무꾼의 도끼", "강철 전투도끼", "수호자의 도끼", "성채 파괴자", "거신의 도끼 타이탄", "세계수 절단자"],
    "dagger": ["녹슨 단검", "흑철 단검", "독사의 이빨", "그림자 송곳니", "사신의 단검 녹턴", "공허의 송곳니"],
    "scythe": ["녹슨 낫", "흑철 낫", "핏빛 낫", "밤의 수확자", "진조의 낫 크림슨", "종말의 수확자"],
    "shortbow": ["초보 단궁", "자작나무 단궁", "바람의 단궁", "정령의 단궁", "폭풍궁 실피드", "바람의 왕 실피온"],
    "bow": ["사냥꾼의 활", "참나무 장궁", "질풍의 활", "매의 눈 장궁", "천공궁 아스트라", "별을 쏘는 활"],
    "wand": ["견습 마법봉", "룬 마법봉", "불꽃의 마법봉", "대마도사의 지팡이", "아르카나의 봉 솔라리스", "창세의 봉"],
    "staff": ["견습 지팡이", "은빛 성장", "빛의 홀", "대천사의 지팡이", "신성 지팡이 루미나", "천상의 지팡이 세라핌"],
    "tome": ["낡은 기도서", "은장 기도서", "성자의 기도서", "예언의 성전", "기적의 성전 에덴", "신의 계시록"],
}
GRADES = ["일반", "고급", "희귀", "영웅", "전설", "신화"]
GRADE_RGB = [(230, 230, 230), (120, 220, 120), (100, 160, 255), (190, 110, 255), (255, 190, 60), (255, 80, 90)]

WOOD = [(122, 82, 48), (92, 60, 34)]
DARKWOOD = [(70, 46, 38), (46, 30, 26)]
IRON = [(176, 182, 190), (120, 126, 136), (232, 236, 240)]
STEEL = [(196, 204, 214), (130, 140, 154), (250, 252, 255)]
BLUE = [(120, 170, 236), (60, 100, 190), (210, 232, 255)]
PURPLE = [(170, 120, 230), (100, 60, 170), (232, 210, 255)]
GOLD = [(255, 206, 80), (200, 130, 30), (255, 246, 190)]
BLACK = [(70, 66, 82), (36, 32, 44), (140, 134, 160)]
RED = [(220, 40, 56), (130, 14, 30), (255, 140, 150)]
GREEN = [(90, 200, 90), (40, 120, 50), (190, 255, 180)]
LEATHER = [(150, 96, 56), (100, 60, 34)]


# ------------------------------------------------------------ 좌표: 대각선 축 (손잡이=왼쪽 아래 → 끝=오른쪽 위)
O = (34, 222)
D = (1 / math.sqrt(2), -1 / math.sqrt(2))
NV = (1 / math.sqrt(2), 1 / math.sqrt(2))


def P(u, v=0.0):
    return (O[0] + u * D[0] + v * NV[0], O[1] + u * D[1] + v * NV[1])


class Art:
    def __init__(self):
        self.im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
        self.d = ImageDraw.Draw(self.im)
        self.glow = []      # (중심, 반지름, 색)

    def poly(self, pts, c):
        self.d.polygon([tuple(p) for p in pts], fill=tuple(c) + (255,))

    def line(self, a, b, c, w):
        self.d.line([tuple(a), tuple(b)], fill=tuple(c) + (255,), width=int(w))
        r = w / 2
        for p in (a, b):
            self.d.ellipse([p[0] - r, p[1] - r, p[0] + r, p[1] + r], fill=tuple(c) + (255,))

    def disc(self, c0, r, col):
        self.d.ellipse([c0[0] - r, c0[1] - r, c0[0] + r, c0[1] + r], fill=tuple(col) + (255,))

    def ring(self, c0, r, col, w):
        self.d.ellipse([c0[0] - r, c0[1] - r, c0[0] + r, c0[1] + r], outline=tuple(col) + (255,), width=int(w))

    def arc(self, c0, r, a0, a1, col, w):
        self.d.arc([c0[0] - r, c0[1] - r, c0[0] + r, c0[1] + r], a0, a1, fill=tuple(col) + (255,), width=int(w))

    # 축 방향 막대 (손잡이·자루)
    def shaft(self, u0, u1, w, pal, bands=None, band_col=None):
        self.line(P(u0), P(u1), pal[1], w)
        self.line(P(u0, -w * 0.18), P(u1, -w * 0.18), pal[0], w * 0.55)
        if bands:
            for u in bands:
                self.line(P(u - 4), P(u + 4), band_col, w + 6)

    # 칼날: prof = [(u, 왼쪽폭, 오른쪽폭)]  (왼쪽 = 위쪽 면, 밝게)
    def blade(self, prof, pal, fuller=None, edge=None):
        left = [P(u, -a) for u, a, b in prof]
        right = [P(u, b) for u, a, b in reversed(prof)]
        self.poly(left + right, pal[1])
        mid = [P(u, 0) for u, a, b in prof]
        self.poly(left + list(reversed(mid)), pal[0])
        if edge:
            self.d.line([tuple(p) for p in left], fill=tuple(edge) + (255,), width=5)
        if fuller:
            u0, u1, w = fuller
            self.line(P(u0), P(u1), pal[2], w)

    def gem(self, c0, r, col):
        self.disc(c0, r + 3, (40, 30, 40))
        self.disc(c0, r, col)
        self.disc((c0[0] - r * 0.35, c0[1] - r * 0.35), r * 0.35, (255, 255, 255))
        self.glow.append((c0, r * 2.6, col))

    def spark(self, c0, r, col):
        x, y = c0
        self.poly([(x, y - r), (x + r * 0.25, y - r * 0.25), (x + r, y), (x + r * 0.25, y + r * 0.25),
                   (x, y + r), (x - r * 0.25, y + r * 0.25), (x - r, y), (x - r * 0.25, y - r * 0.25)], col)

    def finish(self, grade):
        small = self.im.resize((N, N), Image.BOX)
        px = small.load()
        for y in range(N):
            for x in range(N):
                r, g, b, a = px[x, y]
                if a < 110:
                    px[x, y] = (0, 0, 0, 0)
                else:
                    f = 255 / a
                    px[x, y] = (min(255, int(r * f)), min(255, int(g * f)), min(255, int(b * f)), 255)
        # 빛 번짐 (보석·전설): 반투명 대신 밝은 테두리 픽셀
        out = small.copy()
        op = out.load()
        outline = (24, 18, 26, 255)
        for y in range(N):
            for x in range(N):
                if px[x, y][3] == 0:
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        nx, ny = x + dx, y + dy
                        if 0 <= nx < N and 0 <= ny < N and px[nx, ny][3] > 0:
                            op[x, y] = outline
                            break
        # 빛(glow): 전설·영웅 무기 주변 점
        if grade >= 3:
            for (c0, r, col) in self.glow:
                cx, cy = c0[0] / 4, c0[1] / 4
                for a in range(0, 360, 60 if grade == 3 else 40):
                    x = int(cx + math.cos(math.radians(a)) * r / 4 * 1.3)
                    y = int(cy + math.sin(math.radians(a)) * r / 4 * 1.3)
                    if 0 <= x < N and 0 <= y < N and op[x, y][3] == 0:
                        op[x, y] = tuple(min(255, v + 60) for v in col) + (255,)
        return out


# ============================================================ 종류별 그림 (등급마다 모양이 다름)
def dagger(a, g):
    if g == 0:
        a.shaft(0, 46, 16, LEATHER, bands=[10, 30], band_col=DARKWOOD[1])
        a.line(P(52, -22), P(52, 22), IRON[1], 12)
        a.blade([(56, 10, 10), (110, 9, 9), (140, 0, 0)], IRON, edge=(150, 110, 90))
        a.disc(P(-4), 9, IRON[1])
    elif g == 1:
        a.shaft(0, 50, 15, BLACK, bands=[12, 26, 40], band_col=STEEL[1])
        a.poly([P(54, -30), P(60, -10), P(60, 10), P(54, 30), P(50, 10), P(50, -10)], STEEL[1])
        a.blade([(60, 11, 11), (140, 9, 9), (170, 0, 0)], STEEL, fuller=(70, 140, 5))
        a.disc(P(-4), 10, STEEL[0])
    elif g == 2:   # 독사의 이빨: 톱니 + 초록 독
        a.shaft(0, 50, 15, DARKWOOD, bands=[20, 40], band_col=GREEN[1])
        a.poly([P(54, -34), P(64, -6), P(64, 6), P(54, 34), P(48, 0)], GREEN[1])
        prof = [(62, 12, 12)]
        for i, u in enumerate(range(72, 170, 12)):
            prof.append((u, 12 - (u - 62) / 12 + (6 if i % 2 == 0 else 0), 10 - (u - 62) / 14))
        prof.append((182, 0, 0))
        a.blade(prof, STEEL, fuller=(70, 150, 6))
        a.line(P(70), P(150), GREEN[0], 5)
        a.gem(P(54), 7, GREEN[0])
    elif g == 3:   # 그림자 송곳니: 물결 칼날
        a.shaft(0, 50, 15, BLACK, bands=[16, 34], band_col=PURPLE[1])
        a.poly([P(54, -30), P(66, -24), P(60, 0), P(66, 24), P(54, 30), P(50, 0)], PURPLE[1])
        prof = []
        for u in range(62, 186, 6):
            w = 12 * (1 - (u - 62) / 130) + 3 + 5 * math.sin((u - 62) / 14)
            prof.append((u, max(1, w), max(1, w - 6 * math.sin((u - 62) / 14))))
        prof.append((192, 0, 0))
        a.blade(prof, BLACK, fuller=(70, 160, 4))
        a.line(P(70), P(170), PURPLE[2], 4)
        a.gem(P(57), 8, PURPLE[0])
    else:          # 사신의 단검 녹턴: 두 갈래 칼날 + 보라 불꽃
        a.shaft(0, 52, 16, BLACK, bands=[14, 28, 42], band_col=GOLD[1])
        a.poly([P(56, -40), P(70, -16), P(62, 0), P(70, 16), P(56, 40), P(50, 0)], GOLD[1])
        a.blade([(66, 14, 4), (150, 10, 2), (200, -6, 8), (206, -10, 10)], BLACK)
        a.blade([(66, 4, 14), (140, 2, 12), (176, -12, 18)], BLACK)
        a.line(P(72), P(190, -4), PURPLE[2], 5)
        a.gem(P(58), 9, (190, 90, 255))
        for u, v in ((120, -30), (160, 28), (205, -24)):
            a.spark(P(u, v), 12, PURPLE[2])


def sword(a, g):
    if g == 0:
        a.shaft(0, 44, 14, LEATHER, bands=[14, 30], band_col=DARKWOOD[1])
        a.line(P(50, -26), P(50, 26), IRON[1], 12)
        a.blade([(54, 12, 12), (200, 11, 11), (230, 0, 0)], IRON, fuller=(60, 180, 4))
        a.disc(P(-6), 10, IRON[1])
    elif g == 1:   # 기사의 장검: 십자 가드
        a.shaft(0, 48, 14, LEATHER, bands=[12, 24, 36], band_col=STEEL[1])
        a.line(P(54, -38), P(54, 38), STEEL[1], 14)
        a.disc(P(54, -38), 8, STEEL[0]); a.disc(P(54, 38), 8, STEEL[0])
        a.blade([(58, 14, 14), (220, 12, 12), (254, 0, 0)], STEEL, fuller=(64, 200, 6))
        a.disc(P(-6), 11, STEEL[0])
    elif g == 2:   # 바람가르기: 휘어진 날 + 초록 바람
        a.shaft(0, 48, 14, DARKWOOD, bands=[16, 34], band_col=GREEN[1])
        a.poly([P(52, -40), P(62, -14), P(62, 14), P(52, 40), P(46, 0)], GREEN[1])
        prof = []
        for u in range(58, 250, 8):
            t = (u - 58) / 192
            prof.append((u, 14 - 6 * t + 6 * math.sin(t * 3), 12 - 10 * t))
        prof.append((262, -8, 8))
        a.blade(prof, STEEL, fuller=(64, 210, 5))
        for k in range(3):
            a.arc(P(130 + k * 40, -30), 18, 200, 320, GREEN[2], 4)
        a.gem(P(54), 8, GREEN[0])
    elif g == 3:   # 용살검 발뭉: 넓은 날 + 용 비늘 가드
        a.shaft(0, 50, 16, BLACK, bands=[14, 30, 44], band_col=PURPLE[1])
        a.poly([P(54, -46), P(70, -20), P(62, 0), P(70, 20), P(54, 46), P(48, 0)], PURPLE[1])
        a.blade([(64, 20, 20), (150, 22, 22), (230, 16, 16), (268, 0, 0)], BLACK, fuller=(70, 230, 8))
        a.line(P(74), P(236), PURPLE[2], 4)
        for u in (100, 150, 200):
            a.poly([P(u, 20), P(u + 12, 30), P(u + 24, 20)], PURPLE[1])
        a.gem(P(57), 10, (230, 120, 255))
    else:          # 엑스칼리버: 금빛 날개 가드 + 빛나는 날
        a.shaft(0, 50, 16, (80, 60, 140) and [(90, 70, 160), (50, 40, 100)], bands=[12, 26, 40], band_col=GOLD[1])
        for s_ in (1, -1):
            a.poly([P(52, 0), P(70, 30 * s_), P(60, 56 * s_), P(48, 44 * s_), P(44, 14 * s_)], GOLD[1])
            a.poly([P(56, 8 * s_), P(64, 30 * s_), P(56, 44 * s_)], GOLD[0])
        a.blade([(66, 16, 16), (240, 14, 14), (284, 0, 0)], [(235, 245, 255), (170, 190, 220), (255, 255, 255)], fuller=(74, 250, 6))
        a.line(P(80), P(250), (120, 200, 255), 4)
        a.gem(P(56), 11, (90, 180, 255))
        for u, v in ((150, -40), (230, 36), (290, -20)):
            a.spark(P(u, v), 12, (220, 240, 255))


def hammer(a, g):
    if g == 0:
        a.shaft(0, 200, 16, WOOD)
        a.poly([P(180, -40), P(236, -40), P(236, 40), P(180, 40)], WOOD[0])
        a.poly([P(180, 10), P(236, 10), P(236, 40), P(180, 40)], WOOD[1])
        a.line(P(184, -40), P(184, 40), DARKWOOD[1], 6); a.line(P(232, -40), P(232, 40), DARKWOOD[1], 6)
    elif g == 1:
        a.shaft(0, 200, 16, DARKWOOD, bands=[30, 60], band_col=IRON[1])
        a.poly([P(176, -46), P(240, -46), P(248, -30), P(248, 30), P(240, 46), P(176, 46), P(168, 30), P(168, -30)], IRON[1])
        a.poly([P(176, -46), P(240, -46), P(248, -30), P(168, -30)], IRON[0])
        a.line(P(170, -20), P(246, -20), IRON[2], 4)
    elif g == 2:   # 대지의 망치: 돌 머리 + 푸른 룬
        a.shaft(0, 196, 17, DARKWOOD, bands=[24, 56, 170], band_col=BLUE[1])
        a.poly([P(164, -54), P(236, -48), P(250, 0), P(236, 48), P(164, 54), P(152, 0)], (130, 130, 140))
        a.poly([P(164, -54), P(236, -48), P(250, 0), P(152, 0)], (160, 160, 170))
        for v in (-30, 0, 30):
            a.line(P(190, v), P(214, v), BLUE[0], 6)
        a.gem(P(202, 0), 9, BLUE[0])
    elif g == 3:   # 거인의 철퇴: 가시 달린 둥근 머리
        a.shaft(0, 190, 18, BLACK, bands=[20, 40, 160], band_col=PURPLE[1])
        c = P(212)
        for k in range(8):
            ang = k * math.pi / 4
            tip = (c[0] + math.cos(ang) * 64, c[1] + math.sin(ang) * 64)
            side1 = (c[0] + math.cos(ang + 0.3) * 38, c[1] + math.sin(ang + 0.3) * 38)
            side2 = (c[0] + math.cos(ang - 0.3) * 38, c[1] + math.sin(ang - 0.3) * 38)
            a.poly([tip, side1, side2], STEEL[1])
        a.disc(c, 40, PURPLE[1]); a.disc((c[0] - 8, c[1] - 8), 26, PURPLE[0])
        a.gem(c, 11, (230, 140, 255))
    else:          # 묠니르: 짧은 손잡이, 큰 금빛 머리, 번개
        a.shaft(30, 178, 18, LEATHER, bands=[60, 90, 120, 150], band_col=GOLD[1])
        a.disc(P(24), 14, GOLD[1])
        a.poly([P(160, -62), P(244, -62), P(252, -50), P(252, 50), P(244, 62), P(160, 62), P(152, 50), P(152, -50)], GOLD[1])
        a.poly([P(160, -62), P(244, -62), P(252, -50), P(152, -50)], GOLD[0])
        a.poly([P(176, -40), P(228, -40), P(228, 40), P(176, 40)], GOLD[2])
        a.poly([P(196, -30), P(210, -6), P(200, -6), P(212, 30), P(190, 0), P(200, 0)], (120, 200, 255))
        a.glow.append((P(202), 60, (140, 220, 255)))
        for u, v in ((140, -60), (120, 50), (250, 70)):
            a.spark(P(u, v), 12, (190, 240, 255))


def spear(a, g):
    if g == 0:
        a.shaft(0, 220, 11, WOOD)
        a.blade([(206, 14, 14), (232, 16, 16), (270, 0, 0)], IRON)
    elif g == 1:
        a.shaft(0, 216, 11, DARKWOOD, bands=[40, 200], band_col=STEEL[1])
        a.poly([P(206, -28), P(214, -8), P(214, 8), P(206, 28), P(200, 0)], STEEL[1])
        a.blade([(212, 12, 12), (250, 11, 11), (290, 0, 0)], STEEL, fuller=(218, 262, 4))
    elif g == 2:   # 뇌명의 창: 세 갈래 + 번개 선
        a.shaft(0, 206, 12, BLUE, bands=[30, 60, 196], band_col=STEEL[1])
        a.line(P(206, -30), P(206, 30), STEEL[1], 12)
        a.blade([(208, 8, 8), (270, 7, 7), (296, 0, 0)], BLUE)
        a.blade([(208, -20, 32), (240, -22, 30), (262, -28, 28)], BLUE)
        a.blade([(208, 32, -20), (240, 30, -22), (262, 28, -28)], BLUE)
        a.line(P(120, -14), P(150, 10), (220, 240, 255), 4); a.line(P(150, 10), P(176, -12), (220, 240, 255), 4)
    elif g == 3:   # 용아창: 휜 송곳니 날 + 붉은 술
        a.shaft(0, 204, 13, BLACK, bands=[24, 194], band_col=PURPLE[1])
        for k in range(5):
            a.line(P(196, 6 + k * 3), P(170 - k * 6, 30 + k * 6), RED[k % 2], 6)
        prof = [(204, 16, 16), (230, 20, 12), (262, 18, 6), (292, 8, -6), (300, 0, -12)]
        a.blade(prof, PURPLE, fuller=(210, 270, 4))
        a.gem(P(204), 8, (255, 80, 90))
    else:          # 게이볼그: 가시 달린 붉은 금빛 창
        a.shaft(0, 204, 13, RED, bands=[20, 50, 80, 196], band_col=GOLD[1])
        a.poly([P(198, -34), P(212, -14), P(212, 14), P(198, 34), P(190, 0)], GOLD[1])
        prof = [(210, 14, 14)]
        for u in range(222, 290, 14):
            prof += [(u, 20, 20), (u + 7, 10, 10)]
        prof.append((312, 0, 0))
        a.blade(prof, GOLD)
        a.line(P(214), P(296), RED[0], 4)
        a.gem(P(200), 9, (255, 60, 60))
        for u, v in ((260, -40), (300, 30), (150, -30)):
            a.spark(P(u, v), 12, GOLD[2])


def axe(a, g):
    if g == 0:
        a.shaft(0, 200, 15, WOOD)
        a.poly([P(170, 6), P(210, 6), P(222, 30), P(210, 62), P(170, 52), P(160, 24)], IRON[1])
        a.poly([P(170, 6), P(210, 6), P(222, 30), P(160, 24)], IRON[0])
    elif g == 1:   # 수염 도끼
        a.shaft(0, 206, 15, DARKWOOD, bands=[30, 180], band_col=STEEL[1])
        a.poly([P(176, 6), P(214, 6), P(226, 20), P(236, 84), P(196, 60), P(170, 28)], STEEL[1])
        a.poly([P(176, 6), P(214, 6), P(226, 20), P(230, 50), P(170, 28)], STEEL[0])
        a.line(P(228, 20), P(236, 82), STEEL[2], 4)
    elif g == 2:   # 양날 수호자 도끼
        a.shaft(0, 212, 15, BLUE, bands=[30, 60, 190], band_col=STEEL[1])
        for s in (1, -1):
            a.poly([P(180, 8 * s), P(218, 8 * s), P(240, 64 * s), P(196, 50 * s), P(160, 66 * s), P(170, 30 * s)], BLUE[1])
            a.poly([P(180, 8 * s), P(218, 8 * s), P(236, 46 * s), P(170, 30 * s)], BLUE[0])
        a.gem(P(200), 9, (200, 240, 255))
    elif g == 3:   # 성채 파괴자: 거대한 초승달 + 뒤쪽 가시
        a.shaft(0, 214, 17, BLACK, bands=[24, 48, 196], band_col=PURPLE[1])
        pts = [P(170, 8), P(220, 8)]
        for k in range(0, 11):
            t = k / 10
            ang = math.radians(-70 + 140 * t)
            pts.append(P(196 + math.sin(ang) * 66, 60 + math.cos(ang) * 50 - 20 + 30 * t))
        pts.append(P(160, 40))
        a.poly(pts, PURPLE[1])
        a.poly([P(170, 8), P(220, 8), P(240, 40), P(160, 36)], PURPLE[0])
        a.poly([P(186, -8), P(206, -8), P(196, -58)], STEEL[1])
        a.line(P(196, 104), P(262, 46), PURPLE[2], 4)
        a.gem(P(196, 24), 9, (230, 150, 255))
    else:          # 거신의 도끼 타이탄: 금빛 거대 양날
        a.shaft(0, 220, 18, BLACK, bands=[20, 40, 60, 200], band_col=GOLD[1])
        for s in (1, -1):
            pts = [P(176, 10 * s)]
            for k in range(0, 13):
                t = k / 12
                ang = math.radians(-80 + 160 * t)
                pts.append(P(200 + math.sin(ang) * 74, s * (30 + math.cos(ang) * 58)))
            pts.append(P(224, 10 * s))
            a.poly(pts, GOLD[1])
            a.poly([P(176, 10 * s), P(224, 10 * s), P(262, 40 * s), P(138, 40 * s)], GOLD[0])
        a.gem(P(200), 12, (255, 70, 50))
        for u, v in ((130, -80), (270, 80), (280, -60)):
            a.spark(P(u, v), 12, GOLD[2])


def scythe(a, g):
    pal = [IRON, STEEL, RED, BLACK, RED][g]
    shaft = [WOOD, DARKWOOD, BLACK, BLACK, BLACK][g]
    a.shaft(0, 250, 13, shaft, bands=[40, 240] if g >= 1 else None, band_col=[IRON, STEEL, RED, PURPLE, GOLD][g][1])
    size = 1.0 + g * 0.08
    c = P(238)
    pts_out, pts_in = [], []
    for k in range(0, 17):
        t = k / 16
        ang = math.radians(200 + t * 120)
        r = 104 * size * (1 - 0.15 * t)
        pts_out.append((c[0] + math.cos(ang) * r - 40, c[1] + math.sin(ang) * r * 0.55 + 30))
        r2 = r - (30 - 24 * t) * size
        pts_in.append((c[0] + math.cos(ang) * r2 - 34, c[1] + math.sin(ang) * r2 * 0.55 + 38))
    blade = pts_out + list(reversed(pts_in))
    a.poly(blade, pal[1])
    a.poly(pts_out[:12] + list(reversed(pts_in[:12])), pal[0])
    a.d.line(pts_out, fill=pal[2] + (255,), width=4)
    if g >= 2:   # 톱니
        for k in range(2, 14, 2):
            p = pts_in[k]
            a.poly([p, (p[0] + 6, p[1] + 14), (p[0] + 12, p[1])], pal[1])
    if g >= 1:
        a.disc(c, 14, [IRON, STEEL, RED, PURPLE, GOLD][g][1])
    if g >= 2:
        a.gem(c, 8, [(0, 0, 0), (0, 0, 0), (255, 60, 60), (200, 80, 255), (255, 40, 60)][g])
    if g == 4:   # 박쥐 날개
        for s in (1, -1):
            w0 = P(200, 0)
            a.poly([w0, P(180, 46 * s), P(196, 36 * s), P(204, 60 * s), P(214, 40 * s), P(228, 52 * s)], BLACK[1])
        for u, v in ((150, -60), (110, 40)):
            a.spark(P(u, v), 12, RED[2])


def bowlike(a, g, short, pulling):
    pal = {True: [WOOD, (200, 190, 150), GREEN, BLUE, (120, 220, 200)], False: [WOOD, DARKWOOD, BLUE, PURPLE, GOLD]}[short][g]
    if isinstance(pal, tuple):
        pal = [pal, tuple(int(v * 0.7) for v in pal)]
    acc = [IRON, STEEL, GREEN if short else BLUE, PURPLE, GOLD][g]
    R = 118 if short else 156
    c = (S - 40, S - 40) if not short else (S - 56, S - 56)
    # 활대 (두께 변화)
    pts = []
    for k in range(0, 41):
        t = k / 40
        ang = math.radians(180 + t * 90)
        pts.append((c[0] + math.cos(ang) * R, c[1] + math.sin(ang) * R))
    for i in range(len(pts) - 1):
        t = i / 40
        w = 20 - 10 * abs(t - 0.5) * 2
        a.line(pts[i], pts[i + 1], pal[1], w + 4)
        a.line(pts[i], pts[i + 1], pal[0], w)
    top, bot = pts[-1], pts[0]
    # 리커브 끝 / 장식
    if short:
        a.line(top, (top[0] + 22, top[1] - 6), acc[1], 8); a.line(bot, (bot[0] - 6, bot[1] + 22), acc[1], 8)
    if g >= 2:
        for p, q in ((top, (top[0] + 18, top[1] - 24)), (bot, (bot[0] - 24, bot[1] + 18))):
            a.poly([p, q, (p[0] + 10, p[1] + 10)], acc[0])
    if g >= 3:  # 날개 장식
        for p, s in ((pts[10], 1), (pts[30], -1)):
            a.poly([p, (p[0] - 30, p[1] - 10 * s), (p[0] - 10, p[1] + 20 * s)], acc[1])
    # 손잡이
    mid = pts[20]
    a.line((mid[0] + 8, mid[1] + 8), (mid[0] - 8, mid[1] - 8), LEATHER[1], 22)
    if g >= 1:
        a.gem(mid, 7 + g, acc[0] if g < 4 else (255, 80, 60))
    # 시위
    sc = (235, 232, 220)
    if pulling:
        pull = (mid[0] + 44, mid[1] + 44)
        a.line(top, pull, sc, 3); a.line(pull, bot, sc, 3)
        a.line(pull, (pull[0] - 110, pull[1] - 110), (150, 110, 70), 6)
        a.poly([(pull[0] - 124, pull[1] - 124), (pull[0] - 100, pull[1] - 116), (pull[0] - 116, pull[1] - 100)], IRON[0])
    else:
        a.line(top, bot, sc, 3)
    if g == 4:
        for p in ((40, 60), (200, 30), (60, 200)):
            a.spark(p, 12, acc[2])


def wand(a, g):
    if g == 0:
        a.shaft(0, 150, 12, WOOD)
        for u, v in ((60, -14), (110, 12)):
            a.line(P(u), P(u + 16, v), WOOD[0], 6)
        a.gem(P(160), 10, (255, 200, 90))
    elif g == 1:
        a.shaft(0, 160, 13, DARKWOOD, bands=[20, 60, 100, 140], band_col=BLUE[0])
        a.poly([P(156, 0), P(176, -14), P(210, 0), P(176, 14)], BLUE[1])
        a.gem(P(180), 9, (140, 220, 255))
    elif g == 2:   # 불꽃의 마법봉: 발톱이 감싼 불꽃 보석
        a.shaft(0, 158, 14, BLACK, bands=[30, 140], band_col=GOLD[1])
        for s in (1, -1):
            a.line(P(156, 4 * s), P(186, 30 * s), GOLD[1], 7)
            a.line(P(186, 30 * s), P(206, 14 * s), GOLD[1], 6)
        a.gem(P(190), 16, (255, 110, 40))
        for u, v in ((214, -18), (224, 8), (206, 22)):
            a.poly([P(u, v), P(u + 14, v - 4), P(u + 4, v + 6)], (255, 180, 60))
    elif g == 3:   # 대마도사의 지팡이: 공중에 뜬 보주 + 고리
        a.shaft(0, 170, 14, PURPLE, bands=[24, 50, 160], band_col=STEEL[1])
        a.poly([P(166, -20), P(184, 0), P(166, 20), P(160, 0)], STEEL[1])
        c = P(214)
        a.ring(c, 34, STEEL[0], 6)
        a.gem(c, 18, (200, 120, 255))
    else:          # 솔라리스: 태양 원반 + 빛살
        a.shaft(0, 170, 15, GOLD, bands=[20, 40, 60, 160], band_col=RED[1])
        c = P(214)
        for k in range(12):
            ang = k * math.pi / 6
            a.poly([(c[0] + math.cos(ang) * 60, c[1] + math.sin(ang) * 60),
                    (c[0] + math.cos(ang + 0.2) * 32, c[1] + math.sin(ang + 0.2) * 32),
                    (c[0] + math.cos(ang - 0.2) * 32, c[1] + math.sin(ang - 0.2) * 32)], GOLD[0])
        a.disc(c, 34, GOLD[1])
        a.gem(c, 20, (255, 90, 40))


def staff(a, g):
    if g == 0:   # 나무 지팡이 (휜 손잡이)
        a.shaft(0, 220, 13, WOOD)
        a.arc(P(232, 18), 22, 160, 340, WOOD[1], 12)
        a.gem(P(214, -6), 7, (230, 230, 200))
    elif g == 1:  # 은빛 성장: 십자
        a.shaft(0, 220, 13, STEEL, bands=[40, 200], band_col=GOLD[1])
        a.line(P(216), P(270), STEEL[0], 14)
        a.line(P(240, -26), P(240, 26), STEEL[0], 14)
        a.gem(P(240), 8, (120, 230, 140))
    elif g == 2:  # 빛의 홀: 고리 속 빛
        a.shaft(0, 212, 14, BLUE, bands=[30, 60, 204], band_col=GOLD[1])
        c = P(244)
        a.ring(c, 32, GOLD[1], 8)
        for k in range(4):
            ang = k * math.pi / 2 + math.pi / 4
            a.line((c[0] + math.cos(ang) * 28, c[1] + math.sin(ang) * 28), (c[0] + math.cos(ang) * 46, c[1] + math.sin(ang) * 46), GOLD[0], 6)
        a.gem(c, 14, (150, 220, 255))
    elif g == 3:  # 대천사: 날개
        a.shaft(0, 212, 14, PURPLE, bands=[24, 200], band_col=GOLD[1])
        c = P(236)
        for s in (1, -1):
            for k in range(4):
                base = P(226, 10 * s)
                a.poly([base, P(250 - k * 14, (70 - k * 8) * s), P(232 - k * 14, (40 - k * 4) * s)], (245, 240, 255) if k % 2 == 0 else (210, 200, 240))
        a.gem(c, 14, (230, 160, 255))
    else:         # 루미나: 후광 + 별
        a.shaft(0, 212, 15, GOLD, bands=[20, 40, 60, 204], band_col=(255, 255, 255))
        c = P(240)
        a.ring(c, 44, GOLD[0], 7)
        a.ring(c, 30, GOLD[2], 4)
        a.spark(c, 40, (255, 250, 220))
        a.gem(c, 12, (255, 90, 60))
        for p in ((60, 60), (200, 40)):
            a.spark(p, 12, GOLD[2])


def tome(a, g):
    cover = [LEATHER, [(200, 205, 215), (130, 136, 150)], BLUE, PURPLE, GOLD][g]
    x0, y0, x1, y1 = 56, 30, 204, 226
    a.d.rounded_rectangle([x0 - 6, y0 + 8, x1 + 10, y1 + 6], 10, fill=(236, 226, 200, 255))      # 종이
    a.d.rounded_rectangle([x0, y0, x1, y1], 12, fill=cover[1] + (255,))
    a.d.rounded_rectangle([x0 + 8, y0 + 8, x1 - 8, y1 - 8], 8, fill=cover[0] + (255,))
    a.d.rectangle([x0, y0, x0 + 20, y1], fill=tuple(int(v * 0.7) for v in cover[1]) + (255,))  # 책등
    mc = [IRON, STEEL, GOLD, GOLD, (255, 255, 240)][g]
    mc = mc[1] if isinstance(mc, list) else mc
    cx, cy = (x0 + x1) // 2 + 8, (y0 + y1) // 2
    if g == 0:
        a.line((cx, cy - 40), (cx, cy + 40), mc, 10); a.line((cx - 26, cy - 14), (cx + 26, cy - 14), mc, 10)
    elif g == 1:
        a.line((cx, cy - 50), (cx, cy + 50), mc, 12); a.line((cx - 32, cy - 18), (cx + 32, cy - 18), mc, 12)
        a.d.rectangle([x1 - 4, cy - 20, x1 + 14, cy + 20], fill=mc + (255,))
    elif g == 2:
        a.ring((cx, cy), 46, mc, 7)
        a.line((cx, cy - 60), (cx, cy + 60), mc, 12); a.line((cx - 40, cy - 16), (cx + 40, cy - 16), mc, 12)
        a.gem((cx, cy - 16), 8, (150, 220, 255))
    elif g == 3:   # 눈
        a.d.ellipse([cx - 50, cy - 28, cx + 50, cy + 28], fill=GOLD[0] + (255,))
        a.d.ellipse([cx - 42, cy - 20, cx + 42, cy + 20], fill=(30, 20, 40, 255))
        a.gem((cx, cy), 14, (230, 130, 255))
        for k in range(5):
            ang = math.radians(200 + k * 35)
            a.line((cx + math.cos(ang) * 60, cy + math.sin(ang) * 40), (cx + math.cos(ang) * 76, cy + math.sin(ang) * 54), GOLD[0], 5)
    else:          # 빛나는 성전 + 날개
        a.spark((cx, cy), 56, (255, 250, 230))
        a.gem((cx, cy), 14, (255, 80, 60))
        for s in (1, -1):
            for k in range(3):
                a.poly([(x1 if s > 0 else x0, cy - 20 + k * 20), ((x1 + 46) if s > 0 else (x0 - 46), cy - 50 + k * 26),
                        ((x1 + 20) if s > 0 else (x0 - 20), cy - 6 + k * 24)], (255, 250, 235))
    for (x, y) in ((x0 + 28, y0 + 14), (x1 - 14, y0 + 14), (x0 + 28, y1 - 14), (x1 - 14, y1 - 14)):
        a.disc((x, y), 7, mc)


def mythic(kind, pulling=False):
    """신화: 전설 모양을 붉은·보랏빛 우주색으로 다시 칠하고 별빛 후광"""
    import colorsys
    base = draw(kind, 4, pulling)
    px = base.load()
    out = Image.new("RGBA", (N, N), (0, 0, 0, 0))
    o = out.load()
    # 후광 (뒤쪽 원)
    for y in range(N):
        for x in range(N):
            dd = math.hypot(x - 40, y - 24)
            if 21 <= dd <= 23 and (x + y) % 2 == 0: o[x, y] = (200, 60, 120, 255)
    for y in range(N):
        for x in range(N):
            r, g, b, a = px[x, y]
            if a == 0: continue
            h, l, sat = colorsys.rgb_to_hls(r / 255, g / 255, b / 255)
            if sat > 0.25 and l > 0.15:
                t = y / N
                h = (0.95 - 0.12 * t) % 1.0      # 진홍 → 보라
                sat = min(1, sat + 0.2)
            rr, gg, bb = colorsys.hls_to_rgb(h, l, sat)
            o[x, y] = (int(rr * 255), int(gg * 255), int(bb * 255), 255)
    for (x, y) in ((6, 10), (58, 52), (12, 56), (52, 6), (30, 4)):
        for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            if 0 <= x + dx < N and 0 <= y + dy < N and o[x + dx, y + dy][3] == 0:
                o[x + dx, y + dy] = (255, 230, 255, 255) if (dx, dy) == (0, 0) else (255, 120, 200, 255)
    return out


def draw(kind, g, pulling=False):
    if g == 5:
        return mythic(kind, pulling)
    a = Art()
    if kind == "dagger": dagger(a, g)
    elif kind == "sword": sword(a, g)
    elif kind == "hammer": hammer(a, g)
    elif kind == "spear": spear(a, g)
    elif kind == "axe": axe(a, g)
    elif kind == "scythe": scythe(a, g)
    elif kind == "shortbow": bowlike(a, g, True, pulling)
    elif kind == "bow": bowlike(a, g, False, pulling)
    elif kind == "wand": wand(a, g)
    elif kind == "staff": staff(a, g)
    elif kind == "tome": tome(a, g)
    return a.finish(g)


def stone(tier):
    cols = {1: ((150, 165, 185), (210, 220, 235)), 2: ((180, 90, 220), (235, 190, 255)), 3: ((255, 190, 50), (255, 240, 170))}
    base, hi = cols[tier]
    a = Art()
    a.poly([(128, 20), (210, 90), (180, 228), (76, 228), (46, 90)], base)
    a.poly([(128, 20), (160, 90), (128, 200), (96, 90)], hi)
    a.poly([(46, 90), (210, 90), (196, 110), (60, 110)], tuple(int(v * 0.8) for v in base))
    if tier >= 2: a.spark((110, 70), 14, (255, 255, 255))
    if tier == 3:
        a.glow.append(((128, 128), 110, hi))
    return a.finish(4 if tier == 3 else 0)


def build(assets):
    for sub in ("textures/item/weapon", "textures/item/stone", "models/item/weapon", "models/item/stone", "items/weapon", "items/stone"):
        os.makedirs(os.path.join(assets, sub), exist_ok=True)
    sprites = {}
    for kind in TYPES:
        bowish = kind in ("bow", "shortbow")
        for g in range(6):
            nm = f"{kind}_{g}"
            im = draw(kind, g)
            sprites[nm] = im
            im.save(os.path.join(assets, f"textures/item/weapon/{nm}.png"))
            parent = "minecraft:item/bow" if bowish else ("minecraft:item/generated" if kind == "tome" else "minecraft:item/handheld")
            json.dump({"parent": parent, "textures": {"layer0": f"jobrpg:item/weapon/{nm}"}},
                      open(os.path.join(assets, f"models/item/weapon/{nm}.json"), "w"))
            if bowish:
                draw(kind, g, pulling=True).save(os.path.join(assets, f"textures/item/weapon/{nm}_pull.png"))
                json.dump({"parent": "minecraft:item/bow", "textures": {"layer0": f"jobrpg:item/weapon/{nm}_pull"}},
                          open(os.path.join(assets, f"models/item/weapon/{nm}_pull.json"), "w"))
                item = {"model": {"type": "minecraft:condition", "property": "minecraft:using_item",
                                  "on_false": {"type": "minecraft:model", "model": f"jobrpg:item/weapon/{nm}"},
                                  "on_true": {"type": "minecraft:model", "model": f"jobrpg:item/weapon/{nm}_pull"}}}
            else:
                # 손에 들 때·바닥·액자: 입체 모델 / 가방 칸: 평면 그림
                from weapon3d import model as model3d
                json.dump(model3d(im, f"jobrpg:item/weapon/{nm}", tome=(kind == "tome")),
                          open(os.path.join(assets, f"models/item/weapon/{nm}_3d.json"), "w"), separators=(",", ":"))
                item = {"model": {"type": "minecraft:select", "property": "minecraft:display_context",
                                  "cases": [{"when": "gui", "model": {"type": "minecraft:model", "model": f"jobrpg:item/weapon/{nm}"}}],
                                  "fallback": {"type": "minecraft:model", "model": f"jobrpg:item/weapon/{nm}_3d"}}}
            json.dump(item, open(os.path.join(assets, f"items/weapon/{nm}.json"), "w"))
    for t in (1, 2, 3):
        im = stone(t)
        sprites[f"stone_{t}"] = im
        im.save(os.path.join(assets, f"textures/item/stone/tier{t}.png"))
        json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"jobrpg:item/stone/tier{t}"}},
                  open(os.path.join(assets, f"models/item/stone/tier{t}.json"), "w"))
        json.dump({"model": {"type": "minecraft:model", "model": f"jobrpg:item/stone/tier{t}"}},
                  open(os.path.join(assets, f"items/stone/tier{t}.json"), "w"))
    return sprites


FONT = "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc"
LABELS = {"hammer": "망치\n전사", "sword": "장검\n검사", "spear": "창\n창술사", "axe": "도끼\n탱커", "dagger": "단검\n암살자", "scythe": "낫\n뱀파이어",
          "shortbow": "단궁\n궁수", "bow": "장궁\n저격수", "wand": "마법봉\n마법사", "staff": "지팡이\n성직자", "tome": "기도서\n기도술사"}


def preview(sprites, out, traits=None):
    font = ImageFont.truetype(FONT, 15); small = ImageFont.truetype(FONT, 12); tiny = ImageFont.truetype(FONT, 11)
    title = ImageFont.truetype(FONT, 22)
    cw, ch, top, left = 200, 176, 90, 110
    W, H = left + cw * 6 + 20, top + ch * len(TYPES) + 40
    im = Image.new("RGB", (W, H), (30, 28, 36))
    d = ImageDraw.Draw(im)
    d.text((20, 18), "JobRPG 직업 무기 (몬스터 드롭) · 11직업 x 6등급 · 무기마다 고유 효과", font=title, fill=(255, 230, 160))
    for g in range(6):
        d.text((left + g * cw + cw // 2, top - 20), GRADES[g], font=font, fill=GRADE_RGB[g], anchor="mm")
    for r, kind in enumerate(TYPES):
        y0 = top + r * ch
        d.multiline_text((18, y0 + 55), LABELS[kind], font=font, fill=(230, 230, 230), spacing=6)
        for g in range(6):
            x0 = left + g * cw
            d.rounded_rectangle((x0 + 6, y0 + 4, x0 + cw - 6, y0 + ch - 8), 10, fill=(44, 42, 52), outline=GRADE_RGB[g], width=2)
            big = sprites[f"{kind}_{g}"].resize((112, 112), Image.NEAREST)
            im.paste(big, (x0 + cw // 2 - 56, y0 + 8), big)
            d.text((x0 + cw // 2, y0 + 128), NAMES[kind][g], font=small, fill=GRADE_RGB[g], anchor="mm")
            if traits:
                d.text((x0 + cw // 2, y0 + 148), traits.get(f"{kind}_{g}", ""), font=tiny, fill=(190, 190, 200), anchor="mm")
    im.save(out)


if __name__ == "__main__":
    import sys
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    assets = os.path.join(root, "pack", "JobRPG-pack", "assets", "jobrpg")
    s = build(assets)
    # 무기 고유 효과 이름 (Traits.java 에서 읽음)
    import re
    traits = {}
    src = os.path.join(root, "plugin", "src", "main", "java", "kr", "jobrpg", "Traits.java")
    order = ["bow", "staff", "spear", "dagger", "axe", "tome", "hammer", "shortbow", "wand", "scythe", "sword"]
    if os.path.exists(src):
        names = re.findall(r't\(Kind\.\w+, [\d.]+, [\d.]+, "([^"]+)"', open(src, encoding="utf-8").read())
        for i, n in enumerate(names[:66]):
            traits[f"{order[i // 6]}_{i % 6}"] = "◆ " + n
    preview(s, sys.argv[1] if len(sys.argv) > 1 else os.path.join(root, "weapon-designs.png"), traits)
