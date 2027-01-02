#!/usr/bin/env python3
"""오픈월드 지도 -> worldmap.png (600x600, 1px = 5칸, 월드 x/z -1500 ~ 1500, 시작 마을 = 0,0).
네더/엔드 없이 모든 지역이 한 땅에 이어져 있음. 색 = 지역."""
import os
from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
HALF, SCALE = 1500, 5
COL = dict(plains=(159, 203, 107), coast=(232, 217, 168), sea=(111, 168, 208), darkwood=(79, 122, 69),
           frost=(223, 234, 242), desert=(227, 194, 122), swamp=(110, 125, 74), inferno=(120, 40, 30), abyss=(47, 42, 63))


def quad(p0, c, p1, n=24):
    return [((1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * c[0] + t * t * p1[0],
             (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * c[1] + t * t * p1[1]) for t in [i / n for i in range(n + 1)]]


def base_map():
    """사용자 지도(그림 좌표 40..640 x 30..470)를 그림으로"""
    im = Image.new("RGB", (600, 440), COL["plains"]); d = ImageDraw.Draw(im)
    o = lambda pts: [(x - 40, y - 30) for x, y in pts]
    d.rectangle(o([(40, 30), (170, 470)]), fill=COL["coast"])
    d.polygon(o([(170, 30), (430, 30), (430, 160)] + quad((430, 160), (360, 185), (300, 170)) + quad((300, 170), (230, 160), (170, 175))), fill=COL["darkwood"])
    d.polygon(o([(430, 30), (640, 30), (640, 225)] + quad((640, 225), (560, 210), (430, 215))), fill=COL["frost"])
    d.polygon(o(quad((430, 215), (560, 210), (640, 225)) + [(640, 470), (455, 470)] + quad((455, 470), (440, 380), (430, 300))), fill=COL["desert"])
    d.polygon(o(quad((170, 340), (240, 325), (330, 355)) + quad((330, 355), (345, 420), (330, 470)) + [(170, 470)]), fill=COL["swamp"])
    return im


def build(path):
    src = base_map()
    KX, KZ = 1250 / 340.0, 1250 / 225.0   # 시작 마을(300,255) 기준 -> 월드
    n = HALF * 2 // SCALE
    out = Image.new("RGB", (n, n))
    inv = {v: k for k, v in COL.items()}
    for py in range(n):
        for px in range(n):
            wx, wz = px * SCALE - HALF, py * SCALE - HALF
            sx = min(599, max(0, int(260 + wx / KX))); sz = min(439, max(0, int(225 + wz / KZ)))
            r = inv[src.getpixel((sx, sz))]
            if wx > 750 and wz > 800: r = "inferno"          # 남동쪽 끝: 화염 지옥 (사막 너머)
            if wx > 800 and wz < -1000: r = "abyss"          # 북동쪽 끝: 심연 (서리 고원 너머)
            if wx < -1380: r = "sea"                         # 서쪽 끝 바다 = 월드 끝
            out.putpixel((px, py), COL[r])
    out.save(path)
    return out


if __name__ == "__main__":
    import sys
    p = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, "plugin", "src", "main", "resources", "worldmap.png")
    build(p); print(p)
