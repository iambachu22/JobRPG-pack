#!/usr/bin/env python3
"""지도(시작 마을 가운데) -> worldmap.png. 1px = 지도 좌표 1칸. 플러그인이 월드 좌표를 이 그림 좌표로 바꿔 지역/바이옴을 정함."""
import os, sys
from PIL import Image, ImageDraw
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
COL = dict(plains=(159,203,107), ocean=(111,168,208), coast=(232,217,168), darkwood=(79,122,69),
           frost=(223,234,242), desert=(227,194,122), swamp=(110,125,74))
def quad(p0, c, p1, n=24):
    return [((1-t)**2*p0[0]+2*(1-t)*t*c[0]+t*t*p1[0], (1-t)**2*p0[1]+2*(1-t)*t*c[1]+t*t*p1[1]) for t in [i/n for i in range(n+1)]]
def build(path):
    # 그림 영역: x 40..640, y 30..470  ->  600 x 440
    im = Image.new("RGB", (600, 440), COL["plains"]); d = ImageDraw.Draw(im)
    o = lambda pts: [(x-40, y-30) for x, y in pts]
    d.rectangle(o([(40,30),(135,470)]), fill=COL["ocean"])
    d.rectangle(o([(135,30),(170,470)]), fill=COL["coast"])
    dark = [(170,30),(430,30),(430,160)] + quad((430,160),(360,185),(300,170)) + quad((300,170),(230,160),(170,175))
    d.polygon(o(dark), fill=COL["darkwood"])
    frost = [(430,30),(640,30),(640,225)] + quad((640,225),(560,210),(430,215))
    d.polygon(o(frost), fill=COL["frost"])
    desert = quad((430,215),(560,210),(640,225)) + [(640,470),(455,470)] + quad((455,470),(440,380),(430,300))
    d.polygon(o(desert), fill=COL["desert"])
    swamp = quad((170,340),(240,325),(330,355)) + quad((330,355),(345,420),(330,470)) + [(170,470)]
    d.polygon(o(swamp), fill=COL["swamp"])
    im.save(path)
    return im
if __name__ == "__main__":
    out = os.path.join(ROOT, "src", "main", "resources", "worldmap.png")
    build(out); print(out)
