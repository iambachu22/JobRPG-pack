#!/usr/bin/env python3
"""JobRPG 리소스팩 + mobs.yml / regions.yml 생성기.
몹 데이터의 '원본'은 이 파일 하나. 실행하면 pack/ 과 plugin 리소스가 같이 갱신된다."""
import json, os, random, shutil, sys, math
import yaml
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PACK = os.path.join(ROOT, "pack", "JobRPG-pack")
RES = os.path.join(ROOT, "plugin", "src", "main", "resources")

def hx(s):
    s = s.lstrip("#"); return tuple(int(s[i:i+2], 16) for i in (0, 2, 4))

# ---------------------------------------------------------------- 모델 빌더
class M:
    def __init__(self, pal):
        self.boxes = []; self.pal = pal
    def b(self, f, t, c, rot=None, tag=None):
        col = self.pal.get(c, c)
        self.boxes.append((list(f), list(t), col, rot, c, tag))
        return self
    def mirror(self, f, t, c, rot=None, tag=None):
        """x 축 기준(8) 좌우 대칭 한 쌍"""
        self.b(f, t, c, rot, tag)
        f2 = [16 - t[0], f[1], f[2]]; t2 = [16 - f[0], t[1], t[2]]
        r2 = None
        if rot:
            r2 = dict(rot); r2["origin"] = [16 - rot["origin"][0], rot["origin"][1], rot["origin"][2]]
            if rot["axis"] in ("y", "z"): r2["angle"] = -rot["angle"]
        self.b(f2, t2, c, r2, tag)
        return self

def R(angle, axis, origin):
    return {"angle": angle, "axis": axis, "origin": origin}

# 앞쪽 = z 가 작은 쪽(-Z).  발 = y 0.  중심 x,z = 8
def biped(m, o):
    m.mirror((4.5, 0, 6.5), (7.5, 7, 9.5), "second")                    # 다리
    m.mirror((4.3, 0, 6.2), (7.7, 2.2, 9.8), "dark")                     # 장화
    m.mirror((4.4, 0, 5.6), (7.6, 1.2, 6.3), "dark")                     # 장화 코
    m.b((4, 7, 5.5), (12, 15, 10.5), "main")                           # 몸통
    m.b((4.6, 9.5, 5.2), (11.4, 14.2, 5.6), "light")                    # 가슴판
    m.b((3.8, 7, 5.3), (12.2, 8.2, 10.7), "belt"); m.b((7.2, 7.1, 5.0), (8.8, 8.1, 5.3), "buckle")   # 허리띠
    m.mirror((1, 7.5, 6.5), (4, 15, 9.5), "skin")                       # 팔
    m.mirror((0.7, 11.2, 6.2), (4.3, 15.3, 9.8), "main")                 # 소매
    m.mirror((1.2, 6.3, 6.7), (3.8, 7.6, 9.3), "skin")                   # 손
    m.b((5, 15, 5), (11, 21, 11), "skin", tag="head")                  # 머리
    m.b((7.5, 16.6, 4.6), (8.5, 17.8, 5.0), "skin")                     # 코
    m.mirror((6, 17.5, 4.6), (7.5, 19, 5), "eye")                       # 눈
    if "ears" in o: m.mirror((2.5, 18, 7), (5, 19.5, 8.5), "skin", R(-22.5, "z", (5, 18, 7)))
    if "tusks" in o: m.mirror((6.2, 15.3, 4.6), (7, 16.8, 5), "#f2ecd8")
    if "helmet" in o: m.b((4.6, 19, 4.6), (11.4, 22, 11.4), "accent"); m.b((7.5, 17, 4.4), (8.5, 21, 4.7), "accent")
    if "hood" in o: m.b((4.5, 17, 4.6), (11.5, 22, 11.5), "accent"); m.b((5.5, 22, 6), (10.5, 23.5, 11), "accent")
    if "horns" in o: m.mirror((4, 20, 7), (5.5, 24, 8.5), "accent", R(-22.5, "z", (5, 20, 7)))
    if "crown" in o:
        m.b((4.8, 21, 4.8), (11.2, 22, 11.2), "#f5c542")
        for x in (5, 7.5, 10): m.b((x, 22, 4.8), (x + 1, 24, 5.8), "#f5c542")
        m.b((7.5, 21.3, 4.4), (8.5, 22.3, 4.8), "#d93b3b")
    if "pharaoh" in o:
        m.b((4.4, 16, 4.5), (11.6, 22.5, 11.6), "#f5c542"); m.mirror((3.6, 12, 7), (4.6, 20, 11), "#2b4aa8")
        m.b((7, 22.5, 5), (9, 24.5, 7), "#2b4aa8")
    if "bandage" in o:
        for y in (8.5, 11, 13.5): m.b((3.8, y, 5.3), (12.2, y + 0.8, 10.7), "accent")
        for y in (16, 18.8): m.b((4.8, y, 4.8), (11.2, y + 0.7, 11.2), "accent")
    if "cape" in o: m.b((4, 2, 10.5), (12, 15, 11.3), "accent", R(22.5, "x", (8, 15, 10.5)))
    if "fin" in o: m.b((7.5, 9, 10.5), (8.5, 18, 13.5), "accent"); m.mirror((1, 18, 7.5), (5, 19, 8.5), "accent")
    if "pauldron" in o: m.mirror((0.5, 13.5, 6), (4.5, 16, 10), "accent")
    if "hat" in o:
        m.b((2, 21, 2), (14, 22, 14), "accent"); m.b((5, 22, 5), (11, 26, 11), "accent"); m.b((6.5, 26, 6.5), (9.5, 29, 9.5), "accent", R(-22.5, "x", (8, 26, 8)))
    if "bandana" in o: m.b((4.8, 19.5, 4.8), (11.2, 21.5, 11.2), "accent")
    w = o.get("weapon") if isinstance(o, dict) else None
    if w == "sword": m.b((13, 6, 1.5), (14, 8, 10), "#6b4a2b"); m.b((13, 7.5, -4), (14, 8.7, 2), "#cfd6de")
    if w == "bigsword": m.b((12.5, 7, 0), (14.5, 9, 10), "#6b4a2b"); m.b((12.6, 7.5, -12), (14.4, 9, 0), "#8a94a6"); m.b((11.5, 7, 0), (15.5, 9.5, 1), "accent")
    if w == "staff": m.b((13, 0, 7.5), (14, 22, 8.5), "#6b4a2b"); m.b((12.5, 22, 7), (14.5, 24, 9), "eye")
    if w == "spear": m.b((13, 0, 7.5), (14, 24, 8.5), "#6b4a2b"); m.b((12.6, 24, 7.1), (14.4, 27, 8.9), "#cfd6de")
    if w == "club": m.b((13, 6, 7), (14.5, 20, 8.5), "#6b4a2b"); m.b((12, 16, 6), (15.5, 21, 9.5), "#5a3b22")
    if w == "bow": m.b((13, 5, 4), (14, 17, 5), "#6b4a2b")
    if w == "scythe": m.b((13, 0, 7.5), (14, 24, 8.5), "#3a2a2a"); m.b((13, 22, 0), (14, 24, 8), "#b8c0c8")
    if "shield" in o: m.b((-0.5, 6, 4.5), (1, 15, 11.5), "accent")
    # ---- NPC 용 장식
    if "beard" in o: m.b((5, 13, 4.4), (11, 17.5, 5.6), "#7a4a2a"); m.b((6, 11.5, 4.6), (10, 13, 5.4), "#7a4a2a")
    if "whitebeard" in o: m.b((5, 12.5, 4.4), (11, 17.5, 5.6), "#e8e4dc"); m.b((6.5, 10.5, 4.6), (9.5, 12.5, 5.4), "#e8e4dc")
    if "apron" in o: m.b((4.5, 4, 5.1), (11.5, 14, 5.6), "#5a3a22"); m.b((4.2, 11, 5.2), (11.8, 11.8, 10.8), "#3a2a1a")
    if "backpack" in o: m.b((4.8, 8, 10.5), (11.2, 14.5, 13.5), "#8a5a32"); m.b((5.5, 14.5, 11), (10.5, 16, 13), "#c89a5a")
    if "robe" in o: m.b((3.8, 0, 5.2), (12.2, 8, 10.8), "main")
    if "wizard" in o:
        m.b((3, 21, 3), (13, 22, 13), "accent"); m.b((5, 22, 5), (11, 25, 11), "accent")
        m.b((6.2, 25, 6.2), (9.8, 28, 9.8), "accent", R(-22.5, "x", (8, 25, 8))); m.b((7, 27.5, 7.5), (9, 30, 9.5), "accent", R(-22.5, "x", (8, 27, 8)))
    if "wide_hat" in o: m.b((1.5, 21, 1.5), (14.5, 21.8, 14.5), "accent"); m.b((5, 21.8, 5), (11, 24, 11), "accent"); m.b((5, 21.8, 4.9), (11, 22.6, 11.1), "#d94a3a")
    if "glasses" in o: m.mirror((5.3, 17.2, 4.5), (7.7, 19.2, 4.8), "#3a3a44")
    if "halo" in o: m.b((5, 23, 5), (11, 23.6, 11), "#ffe36a")
    if "beads" in o:
        for x in (5, 6.5, 8, 9.5): m.b((x, 12.5 - abs(x - 7.2) * 0.6, 4.9), (x + 1, 13.5 - abs(x - 7.2) * 0.6, 5.5), "#8a4a2a")
    if w == "hammer": m.b((13, 3, 7.5), (14, 16, 8.5), "#6b4a2b"); m.b((12, 14, 5.5), (15, 18, 10.5), "#8a8f9a")
    if w == "coin": m.b((12.8, 9, 6.5), (14.8, 12, 9.5), "#c89a3a"); m.b((13.2, 12, 7.3), (14.4, 12.8, 8.7), "#f5c542")
    if w == "book": m.b((12.5, 8, 6), (15, 11.5, 10), "#7a2a3a"); m.b((12.7, 8.3, 6.2), (14.8, 11.2, 9.8), "#f2e6c8")

def quadruped(m, o):
    long = "lizard" in o
    by = (4, 9) if long else (5, 11)
    m.b((4.5, by[0], 2), (11.5, by[1], 14), "main")
    ly = by[0]
    for z in (2.5, 11.5):
        m.mirror((4.2, 0, z), (6.2, ly, z + 2), "second")
        m.mirror((4.0, 0, z - 0.4), (6.4, 1.2, z + 2.2), "dark")        # 발
    m.b((5, by[0] - 0.3, 3), (11, by[0] + 0.6, 13), "light")            # 배
    hy = (6, 12) if long else (7, 13)
    m.b((5, hy[0], -4), (11, hy[1], 2), "main")
    m.b((6.2, hy[0] + .3, -7), (9.8, hy[0] + 3, -4), "second")
    m.b((7.2, hy[0] + 2.2, -7.3), (8.8, hy[0] + 3.1, -7), "#1a1416")       # 코
    m.b((6.6, hy[0] + .1, -6.8), (9.4, hy[0] + .6, -5), "#f2ecd8")          # 이빨
    m.mirror((5.6, hy[1] - 2.5, -4.4), (7, hy[1] - 1.2, -4), "eye")
    if "ears" in o: m.mirror((5.3, hy[1], -2), (7, hy[1] + 2.5, -1), "main")
    if "tusks" in o: m.mirror((5.8, hy[0] + .5, -7.5), (6.6, hy[0] + 3.5, -6.8), "#f2ecd8")
    if long: m.b((7, 4.5, 14), (9, 7, 24), "main", R(-22.5, "x", (8, 6, 14)))
    else: m.b((7.2, 9, 14), (8.8, 10.5, 19), "second", R(22.5, "x", (8, 10, 14)))
    if "mane" in o: m.b((4, hy[0] + 1, -1.5), (12, hy[1] + 1.5, 4), "accent")
    if "spikes" in o:
        for z in (3, 6, 9, 12): m.b((7.3, by[1], z), (8.7, by[1] + 2.5, z + 1.4), "accent")
    if "horns" in o: m.mirror((4.5, hy[1], -3), (5.8, hy[1] + 4, -1.7), "accent", R(-22.5, "z", (5.5, hy[1], -3)))
    if "flames" in o:
        for z in (3, 7, 11): m.b((6, by[1], z), (10, by[1] + 3, z + 2), "accent")
        m.mirror((5.5, hy[1] - 2.6, -4.6), (7.1, hy[1] - 1.1, -4.2), "eye")
    if "frost" in o:
        for z in (3, 8): m.b((6.5, by[1], z), (9.5, by[1] + 3, z + 2), "accent", R(22.5, "x", (8, by[1], z)))

def insect(m, o):
    m.b((4, 3, 3), (12, 7, 13), "main")
    m.b((5.5, 3.5, -1), (10.5, 6.8, 3), "second")
    m.mirror((6, 5.5, -1.4), (7.2, 6.5, -1), "eye")
    m.mirror((5.2, 3.4, -3), (6.6, 4.4, -0.8), "accent", R(-22.5, "y", (6, 4, -1)))   # 턱
    for z in (5.5, 8.5, 11.5): m.b((3.8, 6.8, z), (12.2, 7.3, z + 0.6), "dark")       # 마디
    for z in (4, 7.5, 11):
        m.mirror((0, 2.5, z), (4, 3.5, z + 1.2), "second", R(-22.5, "z", (4, 3, z)))
        m.mirror((-0.5, 0, z), (0.7, 3, z + 1.2), "second")
    if "claws" in o:
        m.mirror((2, 3.5, -4), (4.5, 5.5, 1), "second")
        m.mirror((1, 3, -8), (5, 6.5, -4), "main")
        m.mirror((1, 3.5, -9.5), (2.3, 5.5, -8), "accent")
    if "stinger" in o:
        m.b((7, 6, 12.5), (9, 8.5, 16), "main"); m.b((7, 8, 14.5), (9, 11, 17.5), "main")
        m.b((7, 10.5, 14), (9, 13.5, 16.5), "main"); m.b((7, 12.5, 11.5), (9, 14.5, 14.5), "main")
        m.b((7.5, 11, 10), (8.5, 13, 11.8), "accent")
    if "stalks" in o: m.mirror((5.5, 6.5, 0), (6.7, 10, 1.2), "second"); m.mirror((5.2, 10, -0.3), (7, 11.5, 1.5), "eye")
    if "shell" in o: m.b((3, 6.5, 2), (13, 8.5, 14), "accent")
    if "manyeyes" in o:
        for x, y in ((6.5, 5.2), (8.5, 5.2), (7.5, 6.2), (5.6, 4.2), (9.9, 4.2)): m.b((x, y, -1.3), (x + .9, y + .9, -1), "eye")
    if "spines" in o:
        for z in (4, 7, 10): m.mirror((5.5, 7, z), (6.5, 10, z + 1), "accent", R(-22.5, "z", (6, 7, z)))

def blob(m, o):
    m.b((2, 0, 2), (14, 10, 14), "main")
    m.b((3, .2, 1.6), (13, 1.5, 2), "second")
    m.mirror((4, 5, 1.6), (6.5, 7.5, 2), "eye")
    m.b((6, 2.5, 1.7), (10, 3.5, 2), "#2a1a1a")
    if "leaf" in o:
        m.b((7.5, 10, 7.5), (8.5, 13, 8.5), "#4a7a2a")
        m.b((8.5, 12, 7), (12, 13, 9), "accent", R(22.5, "z", (8.5, 12, 8))); m.b((4, 12, 7), (7.5, 13, 9), "accent", R(-22.5, "z", (7.5, 12, 8)))
    if "cap" in o:
        m.b((0, 9, 0), (16, 13, 16), "accent"); m.b((3, 13, 3), (13, 15, 13), "accent")
        for x, z in ((2, 4), (10, 2), (6, 10), (12, 11), (3, 12)): m.b((x, 13.05, z), (x + 2, 13.6, z + 2), "#f2f2e6")
    if "toad" in o:
        m.mirror((2.5, 9, 3), (6, 12.5, 6.5), "main"); m.mirror((3.2, 10.5, 2.6), (5.3, 12, 3), "eye")
        m.mirror((0.5, 0, 1), (3.5, 3, 6), "second")
        for x, z in ((5, 8), (10, 10), (8, 5)): m.b((x, 10, z), (x + 1.5, 10.8, z + 1.5), "accent")

def floating(m, o):
    m.b((4, 6, 4), (12, 14, 12), "main")
    m.b((5.5, 2.5, 5.5), (10.5, 6, 10.5), "second"); m.b((6.7, 0, 6.7), (9.3, 2.5, 9.3), "second")
    if "bigeye" in o:
        m.b((4.8, 7.5, 3.4), (11.2, 12.5, 4), "#f0ece2"); m.b((6.8, 8.8, 3.1), (9.2, 11.2, 3.4), "eye"); m.b((7.5, 9.5, 2.9), (8.5, 10.5, 3.1), "#0c0c10")
        for x in (4.5, 7.2, 10): m.b((x, -2, x / 2 + 4), (x + 1.2, 2.5, x / 2 + 5.2), "accent")
    else:
        m.mirror((5.5, 10, 3.6), (7, 11.5, 4), "eye")
    if "arms" in o: m.mirror((1, 8, 6), (3, 12, 10), "second")
    if "wings" in o: m.mirror((-3, 9, 11), (5, 16, 11.6), "accent", R(22.5, "y", (5, 12, 11)))
    if "horns" in o: m.mirror((4, 14, 6), (5.5, 17, 7.5), "accent", R(-22.5, "z", (5, 14, 6)))
    if "crystal" in o:
        m.b((7, 14, 7), (9, 19, 9), "accent"); m.mirror((3, 12, 7), (5, 16, 9), "accent", R(-22.5, "z", (5, 12, 8)))
    if "flames" in o:
        m.b((5, 14, 5), (11, 16.5, 11), "accent"); m.b((6.5, 16.5, 6.5), (9.5, 19, 9.5), "#ffd34d")
    if "crown" in o:
        m.b((4.5, 14, 4.5), (11.5, 15, 11.5), "#f5c542")
        for x in (4.5, 7.5, 10.5): m.b((x, 15, 4.5), (x + 1, 17, 5.5), "#f5c542")

def golem(m, o):
    m.mirror((3, 0, 5), (7, 8, 10), "second")
    m.b((1, 8, 3), (15, 20, 12), "main")
    m.mirror((-3, 4, 5), (1, 19, 10), "second")
    m.mirror((-3.6, 1.5, 4.4), (1.6, 5.5, 10.6), "dark")                 # 주먹
    m.mirror((-3.8, 16.5, 4), (2.2, 21, 11), "main")                     # 어깨 바위
    m.b((5, 19, 2), (11, 25, 8), "skin")
    m.mirror((6, 21.5, 1.6), (7.5, 23, 2), "eye")
    if "moss" in o:
        m.mirror((-3.3, 16, 4.7), (2, 19.5, 10.3), "accent"); m.b((3, 12, 2.6), (8, 15, 3), "accent")
    if "branches" in o:
        m.b((6, 25, 4), (7, 30, 5), "#5a3b22"); m.b((9, 25, 4), (10, 29, 5), "#5a3b22")
        m.b((4, 28, 2), (12, 31, 8), "accent"); m.mirror((-4, 19, 6), (-2, 24, 8), "#5a3b22", R(-22.5, "z", (-3, 19, 7)))
    if "fur" in o:
        m.b((0.5, 14, 2.5), (15.5, 20.5, 12.5), "accent"); m.b((4.5, 24, 1.5), (11.5, 25.5, 8.5), "accent")
    if "crystals" in o:
        for x, zz in ((3, 11), (7, 12), (11, 11)): m.b((x, 17, zz), (x + 2, 23, zz + 2), "accent", R(-22.5, "x", (x + 1, 17, zz)))
    if "lava" in o:
        for y in (10, 14, 17): m.b((3, y, 2.7), (13, y + .8, 3), "accent")
        m.mirror((-3.2, 9, 6), (1.2, 10, 9), "accent")
    if "tusks" in o: m.mirror((5.8, 19, 1.5), (6.8, 21, 2), "#f2ecd8")
    if "crown" in o:
        m.b((4.5, 25, 1.5), (11.5, 26, 8.5), "#9fe3ff")
        for x in (4.5, 7.5, 10.5): m.b((x, 26, 1.5), (x + 1, 29, 2.5), "#9fe3ff")

def serpent(m, o):
    for i in range(6):
        z = 20 - i * 4; y = 1 + (1.5 if i % 2 else 0); s = 2.2 + i * 0.35
        m.b((8 - s, y, z - 2), (8 + s, y + s * 1.6, z + 2.2), "main" if i % 2 == 0 else "second")
    if "hydra" in o:
        for x, h in ((3.5, 12), (8, 16), (12.5, 12)):
            m.b((x - 1.5, 6, -1), (x + 1.5, h, 2), "main")
            m.b((x - 2.5, h, -4), (x + 2.5, h + 4, 2), "second")
            m.b((x - 2.2, h, -5.5), (x - 1.6, h + 1.5, -4), "#f2ecd8"); m.b((x + 1.6, h, -5.5), (x + 2.2, h + 1.5, -4), "#f2ecd8")
            m.b((x - 2, h + 2.5, -4.4), (x - .8, h + 3.5, -4), "eye"); m.b((x + .8, h + 2.5, -4.4), (x + 2, h + 3.5, -4), "eye")
    else:
        m.b((4.5, 1, -4), (11.5, 7, 2), "second")
        m.mirror((5, 4.5, -4.4), (6.5, 6, -4), "eye")
        m.mirror((5.5, 0.5, -5), (6.3, 2.5, -4), "#f2ecd8")
    if "sucker" in o:
        for z in (3, 11, 19): m.b((6, 0, z), (10, 0.5, z + 1.5), "accent")
    if "tentacles" in o:
        for x, zz in ((1, 0), (14, 0), (0, 10), (15, 10)): m.b((x, 0, zz), (x + 1.5, 9, zz + 1.5), "accent", R(22.5, "x", (x, 0, zz)))

TEMPLATES = dict(biped=biped, quadruped=quadruped, insect=insect, blob=blob, floating=floating, golem=golem, serpent=serpent)

# ---------------------------------------------------------------- 데이터
# base: ZOMBIE(근접 인간형) SKELETON(원거리) HOGLIN(네발/곤충/뱀) SLIME(점액) VEX(근접 비행) BLAZE(원거리 비행)
# hp/atk/armor/mr = Lv1 기준 수치 (레벨이 오를수록 자동으로 커짐)
MOBS = {}
DATA_VERSION = 3   # 몹·지역 설정을 바꾸면 올림 → 서버의 옛 mobs.yml/regions.yml 을 자동으로 새로 씀
def mob(mid, name, base, tpl, pal, opts=(), scale=1.0, hp=30, atk=4, armor=5, mr=5, speed=None, xp=10,
        abilities=(), boss=False, skills=(), glow=False, drops=(), color="&f", sound="entity.zombie.ambient"):
    MOBS[mid] = dict(name=name, base=base, tpl=tpl, pal=pal, opts=opts, scale=scale, hp=hp, atk=atk, armor=armor,
                     mr=mr, speed=speed, xp=xp, abilities=list(abilities), boss=boss, skills=list(skills), glow=glow,
                     drops=list(drops), color=color, sound=sound)

P = lambda main, second, skin=None, accent="#ffffff", eye="#ffe14d": dict(main=main, second=second, skin=skin or main, accent=accent, eye=eye)

# 1. 초록 평원
mob("grass_slime", "풀잎 슬라임", "SLIME", "blob", P("#6fcf4a", "#4fa83a", accent="#3f8f2a", eye="#1c2a10"), {"leaf"}, 0.9, hp=22, atk=3, armor=2, mr=2, xp=8, drops=["SLIME_BALL:0.5:&a끈적한 풀잎"], color="&a", sound="entity.slime.squish")
mob("wild_boar", "들판 멧돼지", "HOGLIN", "quadruped", P("#8a5a3a", "#5e3b24", accent="#3a2416", eye="#1a0c06"), {"tusks", "ears", "mane"}, 0.85, hp=34, atk=5, armor=6, mr=3, speed=0.30, xp=11, abilities=["knockback"], drops=["PORKCHOP:0.7:&6멧돼지 고기", "LEATHER:0.4:&6거친 가죽"], color="&6", sound="entity.hoglin.ambient")
mob("goblin_scout", "고블린 정찰병", "ZOMBIE", "biped", P("#5b7a3a", "#5a4026", skin="#7fae4a", accent="#8a6a3a", eye="#ffde3a"), {"ears": 1, "tusks": 1, "bandana": 1, "weapon": "sword"}, 0.8, hp=28, atk=5, armor=4, mr=4, speed=0.27, xp=10, drops=["EMERALD:0.12:&a고블린 동전", "FLINT:0.5:&7고블린의 부싯돌"], color="&2")
mob("goblin_chief", "고블린 족장 그룩", "ZOMBIE", "biped", P("#5b3a2a", "#3a2a1a", skin="#6f9e3a", accent="#a84032", eye="#ff5a2a"), {"ears": 1, "tusks": 1, "crown": 1, "cape": 1, "weapon": "club"}, 1.8, hp=45, atk=7, armor=8, mr=6, speed=0.25, xp=14, boss=True, skills=["slam", "summon", "roar"], drops=["EMERALD:1.0:&a족장의 금고", "GOLD_INGOT:0.8:&e그룩의 금니"], color="&c")

# 2. 어둠의 숲
mob("moss_wolf", "이끼 늑대", "HOGLIN", "quadruped", P("#4a5a44", "#2f3a2c", accent="#6a9a3a", eye="#c8ff4a"), {"ears", "mane", "spikes"}, 0.8, hp=30, atk=6, armor=5, mr=4, speed=0.34, xp=11, abilities=["bleed"], drops=["BONE:0.6:&2이끼 낀 송곳니"], color="&2", sound="entity.wolf.growl")
mob("forest_troll", "숲 트롤", "ZOMBIE", "golem", P("#4f6b4a", "#3d5239", skin="#6a8a5a", accent="#2f5a1f", eye="#ff9a2a"), {"moss", "tusks"}, 0.95, hp=55, atk=7, armor=10, mr=3, speed=0.22, xp=15, abilities=["knockback"], drops=["MOSS_BLOCK:0.5:&2트롤의 이끼"], color="&2", sound="entity.ravager.ambient")
mob("spore_shroom", "독버섯 포자병", "SLIME", "blob", P("#d8cbb0", "#b0a080", accent="#9a2a4a", eye="#1a0a10"), {"cap"}, 0.85, hp=26, atk=4, armor=3, mr=8, xp=11, abilities=["poison"], drops=["RED_MUSHROOM:0.6:&d독포자 버섯"], color="&d", sound="block.fungus.break")
mob("ancient_treant", "고목의 수호자", "ZOMBIE", "golem", P("#5a3b22", "#4a2f1a", skin="#6b4a2b", accent="#3f7a2a", eye="#8aff5a"), {"branches", "moss"}, 2.2, hp=60, atk=8, armor=14, mr=8, speed=0.2, xp=16, boss=True, skills=["slam", "root", "summon"], abilities=["slow"], drops=["OAK_SAPLING:1.0:&2고목의 씨앗", "EMERALD:1.0:&a수호자의 보석"], color="&2", sound="block.wood.break")

# 3. 파도 해안
mob("crab_warrior", "집게 전사", "HOGLIN", "insect", P("#d8563a", "#a83a2a", accent="#f2e0c0", eye="#101010"), {"claws", "stalks", "shell"}, 0.8, hp=32, atk=5, armor=12, mr=3, speed=0.26, xp=11, drops=["COD:0.6:&c게살"], color="&c", sound="entity.turtle.ambient_land")
mob("pirate_skeleton", "해적 해골", "SKELETON", "biped", P("#3a3a5a", "#2a2a3a", skin="#e8e2cc", accent="#a82a2a", eye="#1a1a1a"), {"bandana": 1, "weapon": "bow"}, 1.0, hp=24, atk=5, armor=3, mr=4, xp=11, drops=["GOLD_NUGGET:0.5:&e해적의 금화", "ARROW:0.6:&7녹슨 화살"], color="&e", sound="entity.skeleton.ambient")
mob("merfolk", "심해 어인", "ZOMBIE", "biped", P("#2a7a8a", "#1f5a6a", skin="#3aa0a0", accent="#7ad8d0", eye="#ffea4a"), {"fin": 1, "weapon": "spear"}, 1.0, hp=30, atk=6, armor=5, mr=6, speed=0.25, xp=12, abilities=["slow"], drops=["PRISMARINE_SHARD:0.6:&b어인의 비늘"], color="&3", sound="entity.drowned.ambient")
mob("kraken_spawn", "심해의 크라켄", "HOGLIN", "serpent", P("#7a2a6a", "#5a1f4f", accent="#f0a0c0", eye="#ffd34d"), {"sucker", "tentacles"}, 2.3, hp=55, atk=8, armor=10, mr=10, speed=0.22, xp=16, boss=True, skills=["slam", "nova", "charge"], abilities=["slow"], drops=["NAUTILUS_SHELL:1.0:&d크라켄의 심장", "EMERALD:1.0:&a가라앉은 보석"], color="&5", sound="entity.elder_guardian.ambient")

# 4. 타는 사막
mob("sand_scorpion", "모래 전갈", "HOGLIN", "insect", P("#d8b060", "#b08a40", accent="#5a1a1a", eye="#101010"), {"claws", "stinger"}, 0.9, hp=34, atk=6, armor=10, mr=4, speed=0.3, xp=12, abilities=["poison"], drops=["SPIDER_EYE:0.5:&6전갈 독주머니"], color="&6", sound="entity.spider.ambient")
mob("mummy_warrior", "미라 전사", "ZOMBIE", "biped", P("#c8b890", "#a89870", skin="#d8c8a0", accent="#f0e6cc", eye="#4affb0"), {"bandage": 1, "weapon": "sword"}, 1.0, hp=36, atk=6, armor=6, mr=4, speed=0.22, xp=12, abilities=["wither"], drops=["PAPER:0.6:&f낡은 붕대"], color="&e", sound="entity.husk.ambient")
mob("sand_lizard", "사막 도마뱀", "HOGLIN", "quadruped", P("#c88a3a", "#a86a2a", accent="#e8c070", eye="#101010"), {"lizard", "spikes"}, 0.85, hp=28, atk=5, armor=6, mr=4, speed=0.36, xp=11, drops=["RABBIT_HIDE:0.6:&6도마뱀 비늘"], color="&6", sound="entity.frog.ambient")
mob("sand_pharaoh", "사막의 파라오 세트", "ZOMBIE", "biped", P("#e8d8b0", "#2b4aa8", skin="#c8a870", accent="#f5c542", eye="#4affff"), {"pharaoh": 1, "cape": 1, "weapon": "staff"}, 2.0, hp=50, atk=8, armor=9, mr=14, speed=0.23, xp=16, boss=True, skills=["nova", "summon", "roar"], abilities=["wither"], glow=False, drops=["GOLD_BLOCK:1.0:&e파라오의 황금", "EMERALD:1.0:&a왕가의 보석"], color="&e", sound="entity.husk.ambient")

# 5. 독안개 늪
mob("bog_toad", "늪 두꺼비", "SLIME", "blob", P("#5a7a3a", "#3f5a2a", accent="#a8b04a", eye="#ffb02a"), {"toad"}, 1.0, hp=34, atk=6, armor=5, mr=5, xp=12, abilities=["poison"], drops=["SLIME_BALL:0.6:&2두꺼비 점액"], color="&2", sound="entity.frog.ambient")
mob("poison_leech", "독 거머리", "HOGLIN", "serpent", P("#3a2a3a", "#5a3a4a", accent="#9aff5a", eye="#9aff5a"), {"sucker"}, 0.75, hp=26, atk=5, armor=4, mr=4, speed=0.28, xp=11, abilities=["poison", "lifesteal"], drops=["FERMENTED_SPIDER_EYE:0.5:&5거머리 이빨"], color="&5", sound="entity.silverfish.ambient")
mob("swamp_witch", "늪 마녀", "SKELETON", "biped", P("#3a2a4a", "#2a1a3a", skin="#8ab07a", accent="#2a1a2a", eye="#c86aff"), {"hat": 1, "weapon": "staff"}, 1.0, hp=26, atk=6, armor=3, mr=10, xp=13, abilities=["slow", "weakness"], drops=["GLASS_BOTTLE:0.6:&d마녀의 약병"], color="&5", sound="entity.witch.ambient")
mob("swamp_hydra", "늪의 히드라", "HOGLIN", "serpent", P("#3a5a2a", "#2a4a1f", accent="#a8d040", eye="#ff3a2a"), {"hydra"}, 2.2, hp=60, atk=9, armor=10, mr=10, speed=0.22, xp=17, boss=True, skills=["nova", "charge", "slam"], abilities=["poison"], drops=["DRAGON_BREATH:1.0:&2히드라의 독액", "EMERALD:1.0:&a늪의 보석"], color="&2", sound="entity.ravager.roar")

# 6. 서리 고원
mob("frost_wolf", "서리 늑대", "HOGLIN", "quadruped", P("#dfe8f0", "#b0c0d0", accent="#8ad0ff", eye="#4ac0ff"), {"ears", "mane", "frost"}, 0.85, hp=32, atk=6, armor=5, mr=6, speed=0.36, xp=12, abilities=["freeze"], drops=["WHITE_WOOL:0.6:&b서리 털"], color="&b", sound="entity.wolf.growl")
mob("ice_wisp", "얼음 정령", "BLAZE", "floating", P("#a0e0ff", "#70c0f0", accent="#e0f8ff", eye="#ffffff"), {"crystal", "arms"}, 0.8, hp=22, atk=6, armor=2, mr=14, xp=13, abilities=["freeze"], glow=True, drops=["PACKED_ICE:0.6:&b영원의 얼음"], color="&b", sound="block.amethyst_block.chime")
mob("yeti", "설인", "ZOMBIE", "golem", P("#e8eef2", "#c8d4dc", skin="#6a8aa0", accent="#ffffff", eye="#1a2a3a"), {"fur", "tusks"}, 1.0, hp=55, atk=8, armor=9, mr=5, speed=0.23, xp=15, abilities=["knockback", "slow"], drops=["SNOW_BLOCK:0.6:&f설인의 털뭉치"], color="&f", sound="entity.polar_bear.warning")
mob("frost_giant", "빙결 거인 요툰", "ZOMBIE", "golem", P("#7ab0d8", "#5a90b8", skin="#9ad0f0", accent="#d0f4ff", eye="#ffffff"), {"crystals", "crown"}, 2.4, hp=65, atk=9, armor=12, mr=12, speed=0.2, xp=18, boss=True, skills=["slam", "nova", "roar"], abilities=["freeze"], glow=True, drops=["BLUE_ICE:1.0:&b거인의 심장얼음", "DIAMOND:0.6:&b서리 다이아"], color="&b", sound="entity.iron_golem.hurt")

# 7. 화염 지옥 (네더)
mob("magma_golem", "용암 골렘", "ZOMBIE", "golem", P("#3a2a2a", "#2a1a1a", skin="#4a2f2a", accent="#ff7a1a", eye="#ffd34d"), {"lava"}, 1.0, hp=60, atk=9, armor=14, mr=6, speed=0.2, xp=16, abilities=["burn"], glow=True, drops=["MAGMA_CREAM:0.6:&6용암핵"], color="&6", sound="entity.magma_cube.squish")
mob("fire_imp", "화염 임프", "BLAZE", "floating", P("#c83a2a", "#8a2a1a", accent="#ff9a2a", eye="#ffee4a"), {"horns", "wings", "flames"}, 0.75, hp=24, atk=7, armor=3, mr=12, xp=14, abilities=["burn"], glow=True, drops=["BLAZE_POWDER:0.6:&c임프의 불씨"], color="&c", sound="entity.blaze.ambient")
mob("hellhound", "지옥 사냥개", "HOGLIN", "quadruped", P("#2a1a1a", "#1a0f0f", accent="#ff5a1a", eye="#ffcc2a"), {"ears", "flames", "horns"}, 0.9, hp=36, atk=8, armor=7, mr=6, speed=0.38, xp=14, abilities=["burn", "bleed"], glow=True, drops=["BONE:0.6:&4그을린 뼈"], color="&4", sound="entity.wolf.growl")
mob("flame_lord", "화염 군주 이프리트", "ZOMBIE", "biped", P("#8a1a1a", "#5a0f0f", skin="#c8401a", accent="#ff9a2a", eye="#fff04a"), {"horns": 1, "pauldron": 1, "cape": 1, "weapon": "bigsword"}, 2.3, hp=60, atk=10, armor=12, mr=12, speed=0.24, xp=20, boss=True, skills=["nova", "charge", "slam", "summon"], abilities=["burn"], glow=True, drops=["NETHERITE_SCRAP:0.6:&c군주의 잔불", "EMERALD:1.0:&a불꽃 보석"], color="&4", sound="entity.blaze.shoot")

# 8. 심연 (딥다크·동굴·엔드)
mob("abyss_eye", "심연의 눈", "VEX", "floating", P("#2a1a3a", "#1a0f2a", accent="#5a2a7a", eye="#c83aff"), {"bigeye"}, 0.9, hp=30, atk=8, armor=4, mr=14, xp=15, abilities=["blind"], glow=True, drops=["ENDER_EYE:0.4:&5심연의 수정체"], color="&5", sound="entity.enderman.stare")
mob("shadow_knight", "그림자 기사", "ZOMBIE", "biped", P("#1f1f2a", "#15151f", skin="#2a2a3a", accent="#5a3a8a", eye="#8a5aff"), {"helmet": 1, "pauldron": 1, "shield": 1, "weapon": "sword"}, 1.05, hp=45, atk=9, armor=14, mr=10, speed=0.25, xp=16, abilities=["weakness"], drops=["OBSIDIAN:0.5:&8그림자 조각"], color="&8", sound="entity.wither_skeleton.ambient")
mob("cave_crawler", "동굴 포식자", "HOGLIN", "insect", P("#2a2f3a", "#1a1f2a", accent="#4affd0", eye="#4affd0"), {"manyeyes", "spines"}, 1.0, hp=36, atk=8, armor=8, mr=6, speed=0.34, xp=15, abilities=["poison", "bleed"], glow=True, drops=["SCULK:0.5:&3포식자의 갑각"], color="&3", sound="entity.spider.ambient")
mob("abyss_watcher", "심연의 감시자", "VEX", "floating", P("#1a0f2a", "#0f0a1a", accent="#3a1a5a", eye="#ff3aff"), {"bigeye", "crown", "arms"}, 2.2, hp=65, atk=10, armor=10, mr=16, xp=22, boss=True, skills=["nova", "roar", "summon", "charge"], abilities=["blind", "wither"], glow=True, drops=["ECHO_SHARD:1.0:&5감시자의 메아리", "NETHER_STAR:0.3:&d심연의 별"], color="&5", sound="entity.warden.roar")

# ---------------------------------------------------------------- 추가 몬스터 (지역마다 2종)
mob("honey_bee", "꿀벌 병정", "VEX", "floating", P("#f2c23a", "#2a2010", accent="#fff2b0", eye="#101010"), {"wings"}, 0.6, hp=18, atk=4, armor=2, mr=3, xp=9, abilities=["poison"], drops=["HONEYCOMB:0.5:&e꿀벌집 조각"], color="&e", sound="entity.bee.loop_aggressive")
mob("field_bandit", "들판 도적", "ZOMBIE", "biped", P("#6a4a3a", "#3a2a1e", skin="#d9a27a", accent="#2a2a2a", eye="#2a2a2a"), {"hood": 1, "weapon": "sword"}, 0.95, hp=30, atk=5, armor=4, mr=3, speed=0.28, xp=11, drops=["GOLD_NUGGET:0.6:&e훔친 금화"], color="&7", sound="entity.pillager.ambient")
mob("shadow_bat", "그림자 박쥐", "VEX", "floating", P("#2a2230", "#1a141f", accent="#4a3a5a", eye="#ff3a3a"), {"wings", "bigeye"}, 0.6, hp=20, atk=5, armor=2, mr=5, xp=10, abilities=["blind"], drops=["LEATHER:0.5:&8박쥐 날개막"], color="&8", sound="entity.bat.ambient")
mob("thorn_dryad", "가시 드라이어드", "SKELETON", "biped", P("#3f6a2a", "#2a4a1f", skin="#8ac06a", accent="#5a3a22", eye="#ffea4a"), {"hood": 1, "weapon": "staff"}, 1.0, hp=26, atk=5, armor=3, mr=9, xp=12, abilities=["slow"], drops=["VINE:0.6:&2가시 덩굴"], color="&2", sound="block.azalea_leaves.break")
mob("drowned_sailor", "익사한 선원", "ZOMBIE", "biped", P("#3a5a6a", "#2a3a4a", skin="#7aa0a0", accent="#a82a2a", eye="#aaffee"), {"bandana": 1, "weapon": "sword"}, 1.0, hp=32, atk=6, armor=5, mr=4, speed=0.24, xp=12, drops=["KELP:0.6:&3젖은 해초"], color="&3", sound="entity.drowned.ambient")
mob("jellyfish", "독 해파리", "VEX", "floating", P("#c8a0ff", "#a070e0", accent="#f0d8ff", eye="#ffffff"), {"crystal", "arms"}, 0.7, hp=22, atk=5, armor=1, mr=10, xp=12, abilities=["poison", "slow"], glow=True, drops=["GLOW_INK_SAC:0.5:&d해파리 젤"], color="&d", sound="entity.squid.ambient")
mob("sand_worm", "모래 지렁이", "HOGLIN", "serpent", P("#b08a50", "#8a6a3a", accent="#e8c890", eye="#2a1a0a"), {"sucker"}, 1.2, hp=44, atk=7, armor=9, mr=4, speed=0.24, xp=14, abilities=["knockback"], drops=["SAND:0.5:&6지렁이 모래주머니"], color="&6", sound="entity.silverfish.ambient")
mob("desert_nomad", "사막 약탈자", "SKELETON", "biped", P("#c8a060", "#6a4a2a", skin="#c8905a", accent="#2b4aa8", eye="#2a2a2a"), {"hood": 1, "weapon": "bow"}, 1.0, hp=30, atk=6, armor=5, mr=5, xp=13, drops=["ARROW:0.7:&6약탈자의 화살"], color="&6", sound="entity.pillager.ambient")
mob("swamp_zombie", "늪 좀비", "ZOMBIE", "biped", P("#4a5a3a", "#3a4a2a", skin="#6a8a5a", accent="#2f3a1f", eye="#c8ff4a"), {"weapon": "club"}, 1.05, hp=42, atk=7, armor=7, mr=5, speed=0.22, xp=13, abilities=["poison"], drops=["ROTTEN_FLESH:0.7:&2늪에 젖은 살점"], color="&2", sound="entity.zombie.ambient")
mob("mosquito", "독모기 떼", "VEX", "floating", P("#3a3a2a", "#2a2a1a", accent="#c84a4a", eye="#ff5a2a"), {"wings"}, 0.5, hp=18, atk=6, armor=1, mr=4, xp=12, abilities=["lifesteal", "poison"], drops=["STRING:0.5:&5모기 날개"], color="&5", sound="entity.bee.loop")
mob("ice_golem", "얼음 골렘", "ZOMBIE", "golem", P("#9ad0f0", "#7ab0d8", skin="#b8e8ff", accent="#e8faff", eye="#4ac0ff"), {"crystals"}, 1.1, hp=62, atk=8, armor=14, mr=8, speed=0.2, xp=16, abilities=["freeze", "knockback"], glow=True, drops=["BLUE_ICE:0.5:&b골렘의 얼음핵"], color="&b", sound="entity.iron_golem.hurt")
mob("snow_archer", "설원 궁수", "SKELETON", "biped", P("#e8eef2", "#a0b0c0", skin="#d8c0a8", accent="#4a6a9a", eye="#2a2a2a"), {"hood": 1, "weapon": "bow"}, 1.0, hp=32, atk=7, armor=5, mr=6, xp=14, abilities=["slow"], drops=["SNOWBALL:0.7:&f얼음 화살촉"], color="&f", sound="entity.stray.ambient")
mob("lava_slime", "용암 슬라임", "SLIME", "blob", P("#ff6a1a", "#c83a0a", accent="#ffd34d", eye="#2a0a0a"), {"leaf"}, 1.0, hp=40, atk=8, armor=6, mr=8, xp=15, abilities=["burn"], glow=True, drops=["MAGMA_CREAM:0.6:&6끓는 젤"], color="&6", sound="entity.magma_cube.squish")
mob("demon_knight", "악마 기사", "ZOMBIE", "biped", P("#3a1a1a", "#2a0f0f", skin="#8a2a1a", accent="#ff5a1a", eye="#ffee4a"), {"horns": 1, "pauldron": 1, "weapon": "bigsword"}, 1.1, hp=55, atk=10, armor=14, mr=10, speed=0.25, xp=18, abilities=["burn", "bleed"], drops=["NETHER_BRICK:0.6:&4악마의 갑주 조각"], color="&4", sound="entity.wither_skeleton.ambient")
mob("void_wraith", "공허 망령", "VEX", "floating", P("#140f1f", "#0a0714", accent="#6a3aaa", eye="#d05aff"), {"arms", "horns"}, 1.0, hp=38, atk=10, armor=5, mr=16, xp=17, abilities=["weakness", "wither"], glow=True, drops=["ECHO_SHARD:0.3:&5공허의 파편"], color="&5", sound="entity.vex.ambient")
mob("abyss_spider", "심연 거미", "HOGLIN", "insect", P("#1a1a24", "#0f0f18", accent="#a03aff", eye="#ff3aff"), {"manyeyes", "claws"}, 1.1, hp=44, atk=9, armor=9, mr=8, speed=0.36, xp=17, abilities=["poison", "slow"], drops=["SPIDER_EYE:0.6:&5심연 거미눈"], color="&5", sound="entity.spider.ambient")

REGIONS = {
    "plains": dict(name="&a초록 평원", min=1, max=10, mobs=["grass_slime", "wild_boar", "goblin_scout", "honey_bee", "field_bandit"], boss="goblin_chief",
                   biomes=["plains", "sunflower_plains", "meadow", "flower_forest", "forest", "birch_forest", "old_growth_birch_forest", "cherry_grove", "river"]),
    "coast": dict(name="&3파도 해안", min=8, max=20, mobs=["crab_warrior", "pirate_skeleton", "merfolk", "drowned_sailor", "jellyfish"], boss="kraken_spawn",
                  biomes=["beach", "stony_shore", "mushroom_fields", "ocean", "deep_ocean", "lukewarm_ocean", "deep_lukewarm_ocean", "warm_ocean", "cold_ocean", "deep_cold_ocean"]),
    "darkwood": dict(name="&2어둠의 숲", min=10, max=22, mobs=["moss_wolf", "forest_troll", "spore_shroom", "shadow_bat", "thorn_dryad"], boss="ancient_treant",
                     biomes=["dark_forest", "pale_garden", "dappled_forest", "taiga", "old_growth_pine_taiga", "old_growth_spruce_taiga", "jungle", "sparse_jungle", "bamboo_jungle"]),
    "desert": dict(name="&6타는 사막", min=20, max=35, mobs=["sand_scorpion", "mummy_warrior", "sand_lizard", "sand_worm", "desert_nomad"], boss="sand_pharaoh",
                   biomes=["desert", "badlands", "eroded_badlands", "wooded_badlands", "savanna", "savanna_plateau", "windswept_savanna"]),
    "swamp": dict(name="&5독안개 늪", min=30, max=45, mobs=["bog_toad", "poison_leech", "swamp_witch", "swamp_zombie", "mosquito"], boss="swamp_hydra",
                  biomes=["swamp", "mangrove_swamp"]),
    "frost": dict(name="&b서리 고원", min=40, max=55, mobs=["frost_wolf", "ice_wisp", "yeti", "ice_golem", "snow_archer"], boss="frost_giant",
                  biomes=["snowy_plains", "ice_spikes", "snowy_taiga", "snowy_beach", "grove", "snowy_slopes", "frozen_peaks", "jagged_peaks",
                          "stony_peaks", "frozen_river", "frozen_ocean", "deep_frozen_ocean", "windswept_hills", "windswept_forest", "windswept_gravelly_hills"]),
    "inferno": dict(name="&c화염 지옥", min=60, max=80, mobs=["magma_golem", "fire_imp", "hellhound", "lava_slime", "demon_knight"], boss="flame_lord",
                    biomes=["nether_wastes", "crimson_forest", "warped_forest", "soul_sand_valley", "basalt_deltas"]),
    "abyss": dict(name="&5심연", min=75, max=95, mobs=["abyss_eye", "shadow_knight", "cave_crawler", "void_wraith", "abyss_spider"], boss="abyss_watcher",
                  biomes=["deep_dark", "dripstone_caves", "lush_caves", "the_end", "end_highlands", "end_midlands", "small_end_islands", "end_barrens"]),
}

# ---------------------------------------------------------------- 텍스처/모델 출력
def tile_img(rgb, rnd, eye=False):
    im = Image.new("RGBA", (8, 8))
    for y in range(8):
        for x in range(8):
            if eye:
                c = rgb if not (x < 3 and y < 3) else tuple(min(255, v + 90) for v in rgb)
            else:
                n = rnd.randint(-14, 14)
                edge = -18 if (x == 7 or y == 7) else (10 if (x == 0 or y == 0) else 0)
                c = tuple(max(0, min(255, v + n + edge)) for v in rgb)
            im.putpixel((x, y), (*c, 255))
    return im

TPL_MAT = {
    "biped": dict(main="cloth", second="cloth", skin="skin", accent="metal", light="cloth", dark="cloth"),
    "quadruped": dict(main="fur", second="fur", skin="fur", accent="crystal", light="fur", dark="fur"),
    "insect": dict(main="chitin", second="chitin", skin="chitin", accent="crystal", dark="chitin"),
    "blob": dict(main="goo", second="goo", skin="goo", accent="smooth"),
    "floating": dict(main="smooth", second="cloth", skin="smooth", accent="crystal"),
    "golem": dict(main="stone", second="stone", skin="stone", accent="crystal", dark="stone"),
    "serpent": dict(main="scales", second="scales", skin="scales", accent="crystal"),
}

def _mat(tpl, key, rgb):
    if key == "eye": return "eye"
    if key == "belt": return "cloth"
    if key == "buckle": return "metal"
    m = TPL_MAT.get(tpl, {}).get(key)
    if m: return m
    r, g, b = rgb
    if (max(rgb) - min(rgb) < 40 and sum(rgb) / 3 > 150) or (r > 200 and g > 150 and b < 110): return "metal"
    return "smooth"

def build_model(mid, d):
    import mobtex
    pal = dict(d["pal"])
    sec, mn = hx(pal["second"]), hx(pal["main"])
    pal.setdefault("dark", "#%02x%02x%02x" % tuple(int(c * 0.55) for c in sec))
    pal.setdefault("light", "#%02x%02x%02x" % tuple(min(255, int(c * 1.18 + 12)) for c in mn))
    pal.setdefault("belt", "#3a2a1a"); pal.setdefault("buckle", "#e0b84a")
    m = M(pal)
    TEMPLATES[d["tpl"]](m, d["opts"])
    rnd = random.Random(mid)
    tiles = {}      # (색, 재질, 면, 얼굴) → 칸 번호
    order = []
    def want(col, mat, face, head):
        k = (col, mat, face, head)
        if k not in tiles: tiles[k] = len(order); order.append(k)
        return tiles[k]
    plan = []
    for f, t, col, rot, key, tag in m.boxes:
        mat = _mat(d["tpl"], key, hx(col))
        head = tag == "head" and key == "skin"
        fs = {}
        for fc in ("north", "south", "east", "west", "up", "down"):
            face = "top" if fc == "up" else "bottom" if fc == "down" else "side"
            fs[fc] = want(col, mat, face, head and fc == "north")
        plan.append((f, t, rot, fs))
    n = len(order)
    grid = 8 if n <= 64 else 16
    assert n <= grid * grid, (mid, n)
    size = grid * 16
    atlas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    for i, (col, mat, face, head) in enumerate(order):
        rgb = hx(col)
        im = mobtex.face_tile(rgb, random.Random(mid + col)) if head else mobtex.tile(rgb, mat, face, random.Random(f"{mid}{col}{mat}{face}"))
        atlas.paste(im, ((i % grid) * 16, (i // grid) * 16))
    unit = 16.0 / grid
    elements = []
    for f, t, rot, fs in plan:
        f = list(f); t = list(t)
        for a in range(3):
            f[a] = max(-16, min(32, f[a])); t[a] = max(-16, min(32, t[a]))
            if t[a] - f[a] < 0.05: t[a] = f[a] + 0.05
        faces = {}
        for fc, i in fs.items():
            u, v = (i % grid) * unit, (i // grid) * unit
            e = unit * 0.02
            faces[fc] = {"uv": [round(u + e, 4), round(v + e, 4), round(u + unit - e, 4), round(v + unit - e, 4)], "texture": "#t"}
        el = {"from": [round(x, 3) for x in f], "to": [round(x, 3) for x in t], "faces": faces}
        if rot: el["rotation"] = {"angle": rot["angle"], "axis": rot["axis"], "origin": [round(x, 3) for x in rot["origin"]]}
        elements.append(el)
    model = {"textures": {"t": f"jobrpg:item/mob/{mid}", "particle": f"jobrpg:item/mob/{mid}"}, "elements": elements}
    return model, atlas

# ============================================================ NPC (마을·스승) 모델
NPCS = {
    "blacksmith": (P("#6a4a32", "#3a2a1e", skin="#d9a27a", accent="#3a3a44", eye="#2a2a2a"), {"beard": 1, "apron": 1, "bandana": 1, "weapon": "hammer"}),
    "merchant": (P("#2f6a4a", "#5a3a22", skin="#e0b090", accent="#4a2a6a", eye="#2a2a2a"), {"wide_hat": 1, "backpack": 1, "glasses": 1, "weapon": "coin"}),
    "wander": (P("#4a3a7a", "#2a2440", skin="#c89a7a", accent="#6a4aa8", eye="#ffd34a"), {"hood": 1, "backpack": 1, "cape": 1, "weapon": "staff"}),
    "trainer_warrior": (P("#8a3a2a", "#3a2a2a", skin="#d9a27a", accent="#8a8f9a", eye="#2a2a2a"), {"helmet": 1, "pauldron": 1, "beard": 1, "weapon": "club"}),
    "trainer_swordsman": (P("#2a3a5a", "#1a2030", skin="#e0b090", accent="#c8d0e0", eye="#2a2a2a"), {"cape": 1, "bandana": 1, "weapon": "sword"}),
    "elder": (P("#6a4a8a", "#3a2a4a", skin="#d9a27a", accent="#c89a3a", eye="#2a2a2a"), {"robe": 1, "whitebeard": 1, "weapon": "staff"}),
    "dungeon": (P("#3a3a44", "#22222a", skin="#c8a080", accent="#8a1a2a", eye="#ff4a4a"), {"helmet": 1, "pauldron": 1, "cape": 1, "weapon": "bigsword"}),
    "guard": (P("#7a7f8a", "#4a4f5a", skin="#d9a27a", accent="#2a4aa8", eye="#2a2a2a"), {"helmet": 1, "shield": 1, "weapon": "spear"}),
    "gambler": (P("#1a1a1a", "#8a1a1a", skin="#e0b090", accent="#c89a3a", eye="#2a2a2a"), {"wide_hat": 1, "glasses": 1, "weapon": "coin"}),
    "alchemist": (P("#2a6a6a", "#1a3a3a", skin="#e0b090", accent="#8a3ac8", eye="#2a2a2a"), {"wizard": 1, "robe": 1, "weapon": "book"}),
    "arena": (P("#8a2a1a", "#3a1a10", skin="#c8905a", accent="#f5c542", eye="#2a2a2a"), {"pauldron": 1, "beard": 1, "crown": 1, "weapon": "bigsword"}),
    "trainer_lancer": (P("#2a4a8a", "#2a2a3a", skin="#e0b090", accent="#b8c0c8", eye="#2a2a2a"), {"helmet": 1, "cape": 1, "weapon": "spear"}),
    "trainer_tank": (P("#7a7f8a", "#4a4f5a", skin="#d9a27a", accent="#2a4aa8", eye="#2a2a2a"), {"helmet": 1, "pauldron": 1, "shield": 1, "weapon": "sword"}),
    "trainer_assassin": (P("#2a2a32", "#1a1a20", skin="#d0a080", accent="#3a2a4a", eye="#c84aff"), {"hood": 1, "bandana": 1, "cape": 1, "weapon": "sword"}),
    "trainer_vampire": (P("#5a1a2a", "#1a1014", skin="#e8dcd8", accent="#a8142a", eye="#ff2a3a"), {"cape": 1, "crown": 1, "weapon": "scythe"}),
    "trainer_archer": (P("#3a6a2a", "#5a4026", skin="#e0b090", accent="#2f5a1f", eye="#2a2a2a"), {"hood": 1, "weapon": "bow"}),
    "trainer_sniper": (P("#5a4a32", "#3a2a1e", skin="#d9a27a", accent="#3a3024", eye="#2a2a2a"), {"wide_hat": 1, "cape": 1, "weapon": "bow"}),
    "trainer_mage": (P("#3a2a8a", "#2a1a5a", skin="#e0b090", accent="#5a3ac8", eye="#2a2a2a"), {"wizard": 1, "robe": 1, "whitebeard": 1, "weapon": "staff"}),
    "trainer_cleric": (P("#e8e4dc", "#c8c0b0", skin="#e0b090", accent="#f5c542", eye="#2a2a2a"), {"robe": 1, "halo": 1, "weapon": "book"}),
    "trainer_prayer": (P("#d9822a", "#a85a1a", skin="#d9a27a", accent="#8a4a2a", eye="#2a2a2a"), {"robe": 1, "beads": 1}),
}


# ============================================================ 탈것 모델
MOUNT_MODELS = {
    "frost_wolf": (P("#e8f0f8", "#b8c8d8", accent="#8ad0ff", eye="#4ac0ff"), {"ears", "mane", "frost"}),
    "flame_lion": (P("#d89a3a", "#a86a1a", accent="#ff6a1a", eye="#ffee4a"), {"mane", "flames"}),
}


def main():
    if os.path.exists(PACK): shutil.rmtree(PACK)
    A = os.path.join(PACK, "assets", "jobrpg")
    for sub in ("items/mob", "models/mob", "textures/item/mob", "models/misc"):
        os.makedirs(os.path.join(A, sub), exist_ok=True)
    json.dump({"pack": {"min_format": 97, "max_format": 105,
                        "description": "§6JobRPG §7오픈월드 몬스터 팩 (26.3)"}}, open(os.path.join(PACK, "pack.mcmeta"), "w", encoding="utf-8"), ensure_ascii=False, indent=2)
    # 투명 모델 (원거리 몹의 활 숨기기용)
    json.dump({"textures": {}, "elements": []}, open(os.path.join(A, "models/misc/empty.json"), "w"))
    json.dump({"model": {"type": "minecraft:model", "model": "jobrpg:misc/empty"}}, open(os.path.join(A, "items/empty.json"), "w"))
    os.makedirs(os.path.join(A, "items/npc"), exist_ok=True)
    os.makedirs(os.path.join(A, "models/npc"), exist_ok=True)
    for nid, (pal, opts) in NPCS.items():
        model, atlas = build_model("npc_" + nid, dict(pal=pal, tpl="biped", opts=opts))
        json.dump(model, open(os.path.join(A, f"models/npc/{nid}.json"), "w"), separators=(",", ":"))
        atlas.save(os.path.join(A, f"textures/item/mob/npc_{nid}.png"))
        json.dump({"model": {"type": "minecraft:model", "model": f"jobrpg:npc/{nid}"}}, open(os.path.join(A, f"items/npc/{nid}.json"), "w"))
    os.makedirs(os.path.join(A, "items/mount"), exist_ok=True)
    os.makedirs(os.path.join(A, "models/mount"), exist_ok=True)
    for mid, (pal, opts) in MOUNT_MODELS.items():
        model, atlas = build_model("mount_" + mid, dict(pal=pal, tpl="quadruped", opts=opts))
        json.dump(model, open(os.path.join(A, f"models/mount/{mid}.json"), "w"), separators=(",", ":"))
        atlas.save(os.path.join(A, f"textures/item/mob/mount_{mid}.png"))
        json.dump({"model": {"type": "minecraft:model", "model": f"jobrpg:mount/{mid}"}}, open(os.path.join(A, f"items/mount/{mid}.json"), "w"))
    for mid, d in MOBS.items():
        model, atlas = build_model(mid, d)
        json.dump(model, open(os.path.join(A, f"models/mob/{mid}.json"), "w"), separators=(",", ":"))
        atlas.save(os.path.join(A, f"textures/item/mob/{mid}.png"))
        json.dump({"model": {"type": "minecraft:model", "model": f"jobrpg:mob/{mid}"}}, open(os.path.join(A, f"items/mob/{mid}.json"), "w"))
    # 직업 무기·강화석 아이콘
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    import gen_weapons
    gen_weapons.build(A)
    import gen_hud
    gen_hud.build(os.path.dirname(A))
    import gen_armor
    gen_armor.build(os.path.dirname(A))
    import gen_menu
    gen_menu.build(os.path.dirname(A))
    # 팩 아이콘
    icon = Image.new("RGBA", (64, 64), (30, 20, 40, 255))
    for i, d in enumerate(list(MOBS.values())[:16]):
        c = hx(d["pal"]["main"]); icon.paste(Image.new("RGBA", (14, 14), (*c, 255)), ((i % 4) * 16 + 1, (i // 4) * 16 + 1))
    icon.save(os.path.join(PACK, "pack.png"))

    # ---- 플러그인 설정 파일
    os.makedirs(RES, exist_ok=True)
    mobs_out = {}
    for mid, d in MOBS.items():
        e = dict(name=d["name"], color=d["color"], base=d["base"], model=f"jobrpg:mob/{mid}", scale=d["scale"],
                 hp=d["hp"], atk=d["atk"], armor=d["armor"], mr=d["mr"], xp=d["xp"], boss=d["boss"], glow=d["glow"],
                 sound=d["sound"], abilities=d["abilities"], drops=d["drops"])
        if d["speed"]: e["speed"] = d["speed"]
        if d["skills"]: e["boss-skills"] = d["skills"]
        mobs_out[mid] = e
    hdr_m = ("# JobRPG 커스텀 몹 설정\n# hp/atk/armor/mr 은 Lv1 기준. 레벨이 오르면 자동으로 강해짐\n"
             "#   체력 x(1+0.18*(레벨-1)), 공격력 x(1+0.10*(레벨-1)), 방어/마저 +0.8*레벨  (보스는 체력 x8, 공격 x1.6)\n"
             "# base: 움직임(AI)을 빌려올 바닐라 몹. 본체는 투명해지고 model(리소스팩 모델)이 대신 보임\n"
             "# abilities(피격 효과): poison slow burn wither freeze blind bleed weakness knockback lifesteal\n"
             "# boss-skills: slam summon roar nova charge root\n# drops: 재료:확률:이름\n")
    with open(os.path.join(RES, "mobs.yml"), "w", encoding="utf-8") as fp:
        fp.write("data-version: %d\n" % DATA_VERSION); fp.write(hdr_m); yaml.safe_dump({"mobs": mobs_out}, fp, allow_unicode=True, sort_keys=False, width=200)
    reg_out = {k: dict(name=v["name"], **{"min-level": v["min"], "max-level": v["max"]}, mobs=v["mobs"], boss=v["boss"], biomes=v["biomes"]) for k, v in REGIONS.items()}
    hdr_r = ("# JobRPG 지역 설정\n# 바이옴으로 지역이 자동으로 정해짐. areas 에 사각형 구역을 넣으면 바이옴보다 먼저 적용됨\n"
             "# 예) areas:\n#   - {region: abyss, world: world, x1: 1000, z1: 1000, x2: 1400, z2: 1400}\n"
             "# worlds 가 비어 있으면 모든 월드에 적용. model-yaw-offset: 몹이 뒤로 걷는 것처럼 보이면 180 으로\n")
    with open(os.path.join(RES, "regions.yml"), "w", encoding="utf-8") as fp:
        fp.write("data-version: %d\n" % DATA_VERSION)
        fp.write(hdr_r)
        yaml.safe_dump({"settings": {"worlds": [], "replace-vanilla-monsters": True, "spawn-interval-seconds": 4, "mobs-per-player": 10,
                                     "spawn-min-distance": 14, "spawn-max-distance": 32, "safe-zone-radius": 52, "boss-chance": 0.015,
                                     "default-region": "plains", "model-yaw-offset": 0.0},
                        "regions": reg_out,
                        "areas": []},
                       fp, allow_unicode=True, sort_keys=False, width=200)
    print("mobs", len(MOBS), "regions", len(REGIONS))

if __name__ == "__main__":
    main()
