"""몬스터 텍스처 화가: 재질(천·털·비늘·갑각·돌·점액·금속·피부)별 16x16 타일 + 빛/그림자/외곽선."""
import random, math
from PIL import Image

def clamp(v): return max(0, min(255, int(v)))
def shade(rgb, k): return tuple(clamp(c + k) for c in rgb)
def mul(rgb, f): return tuple(clamp(c * f) for c in rgb)

T = 16

def _base(rgb, face, rnd, grain=8):
    px = [[list(rgb) for _ in range(T)] for _ in range(T)]
    for y in range(T):
        for x in range(T):
            if face == "side": k = 20 - y * 2.9
            elif face == "top": k = 22
            else: k = -38
            k += rnd.randint(-grain, grain)
            px[y][x] = [clamp(c + k) for c in rgb]
    return px

def _edge(px, face, amt=-34):
    for i in range(T):
        for (x, y) in ((i, 0), (i, T - 1), (0, i), (T - 1, i)):
            a = amt if (y == T - 1 or x == T - 1 or face != "side") else amt // 2
            if face == "side" and y == 0: a = 14    # 위쪽 가장자리는 밝게 (윗면 반사)
            px[y][x] = [clamp(c + a) for c in px[y][x]]

def _add(px, x, y, k):
    if 0 <= x < T and 0 <= y < T: px[y][x] = [clamp(c + k) for c in px[y][x]]

def _set(px, x, y, rgb):
    if 0 <= x < T and 0 <= y < T: px[y][x] = list(rgb)

def cloth(px, rnd, face):
    for y in range(T):
        if y % 4 == 3:
            for x in range(T): _add(px, x, y, -10)
    for _ in range(6): _add(px, rnd.randrange(T), rnd.randrange(T), rnd.choice((-16, 12)))
    if face == "side":
        for x in range(1, T - 1):   # 주름
            if rnd.random() < 0.12:
                for y in range(4, T - 1): _add(px, x, y, -9)

def fur(px, rnd, face):
    for _ in range(38):
        x, y = rnd.randrange(T), rnd.randrange(T)
        k = rnd.choice((-24, -16, 16, 22))
        for d in range(rnd.randint(2, 4)):
            _add(px, x + (d if face == "top" else 0) // 2, y + (0 if face == "top" else d), k)

def scales(px, rnd, face):
    for row in range(0, T, 4):
        off = 2 if (row // 4) % 2 else 0
        for cx in range(-2 + off, T + 2, 4):
            for dx in range(-2, 2):
                _add(px, cx + dx, row + 3, -26)
            _add(px, cx - 1, row + 1, 18); _add(px, cx, row + 1, 12)

def chitin(px, rnd, face):
    for y in range(T):
        if y % 5 == 4:
            for x in range(T): _add(px, x, y, -30)
    if face != "bottom":
        for x in range(2, T - 3): _add(px, x, 2, 34); _add(px, x + 1, 3, 18)

def stone(px, rnd, face):
    for _ in range(5):
        cx, cy, r = rnd.randrange(T), rnd.randrange(T), rnd.randint(2, 3)
        k = rnd.choice((-14, 12))
        for y in range(cy - r, cy + r + 1):
            for x in range(cx - r, cx + r + 1):
                if (x - cx) ** 2 + (y - cy) ** 2 <= r * r: _add(px, x, y, k)
    for _ in range(2):   # 금
        x, y = rnd.randrange(T), rnd.randrange(T)
        for _ in range(rnd.randint(5, 9)):
            _add(px, x, y, -42); _add(px, x + 1, y, 10)
            x += rnd.choice((-1, 0, 1)); y += 1

def goo(px, rnd, face):
    if face != "bottom":
        for y in range(2, 6):
            for x in range(2, 6):
                if (x - 3.5) ** 2 + (y - 3.5) ** 2 < 3.5: _add(px, x, y, 55)
    for _ in range(3):
        x, y = rnd.randrange(3, T - 2), rnd.randrange(6, T - 2)
        _add(px, x, y, 30); _add(px, x + 1, y + 1, -20)

def metal(px, rnd, face):
    for i in range(T):   # 대각선 반사
        for w in range(2):
            _add(px, i, (i + 3 + w) % T, 40 - w * 15)
    for (x, y) in ((2, 2), (T - 3, 2), (2, T - 3), (T - 3, T - 3)):
        _add(px, x, y, 45); _add(px, x + 1, y + 1, -40)

def skin(px, rnd, face):
    for _ in range(10): _add(px, rnd.randrange(T), rnd.randrange(T), rnd.choice((-8, 6)))

def smooth(px, rnd, face):
    for y in range(T):
        for x in range(T):
            if (x + y) % 7 == 0: _add(px, x, y, 6)

def crystal(px, rnd, face):
    for i in range(T):
        _add(px, i, i, 50); _add(px, i, (i + 1) % T, 25); _add(px, T - 1 - i, i, 20)

MAT = dict(cloth=cloth, fur=fur, scales=scales, chitin=chitin, stone=stone, goo=goo, metal=metal, skin=skin, smooth=smooth, crystal=crystal)

def tile(rgb, mat, face, rnd):
    if mat == "eye":
        im = Image.new("RGBA", (T, T))
        for y in range(T):
            for x in range(T):
                d = math.hypot(x - 7.5, y - 7.5)
                c = shade(rgb, 60 - d * 9) if d < 7 else shade(rgb, -40)
                im.putpixel((x, y), (*c, 255))
        for (x, y) in ((4, 4), (5, 4), (4, 5)): im.putpixel((x, y), (255, 255, 255, 255))
        return im
    px = _base(rgb, face, rnd, 5 if mat in ("metal", "crystal", "goo", "smooth") else 8)
    MAT.get(mat, smooth)(px, rnd, face)
    _edge(px, face)
    im = Image.new("RGBA", (T, T))
    for y in range(T):
        for x in range(T): im.putpixel((x, y), (*px[y][x], 255))
    return im

def face_tile(rgb, rnd, brow=True):
    """머리 앞면: 피부 + 눈썹 그림자 + 입 + 볼터치"""
    im = tile(rgb, "skin", "side", rnd)
    p = im.load()
    def add(x, y, k):
        r, g, b, a = p[x, y]; p[x, y] = (clamp(r + k), clamp(g + k), clamp(b + k), a)
    if brow:
        for x in range(2, 14): add(x, 4, -30)
    for x in range(5, 11): add(x, 12, -70)
    for x in (6, 9): add(x, 11, -25)
    for (x, y) in ((2, 10), (3, 10), (12, 10), (13, 10)):
        r, g, b, a = p[x, y]; p[x, y] = (clamp(r + 25), clamp(g - 10), clamp(b - 10), a)
    return im
