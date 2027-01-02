"""텍스처를 입혀서 몹 모델 미리보기 (앞·왼쪽 45도)"""
import json, os, math, glob, sys
from PIL import Image, ImageDraw, ImageFont
A = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "pack", "JobRPG-pack", "assets", "jobrpg")

def rot(p, r):
    if not r: return p
    a = math.radians(r['angle']); o = r['origin']; x, y, z = [p[i] - o[i] for i in range(3)]
    c, s = math.cos(a), math.sin(a)
    if r['axis'] == 'x': y, z = y * c - z * s, y * s + z * c
    if r['axis'] == 'y': x, z = x * c + z * s, -x * s + z * c
    if r['axis'] == 'z': x, y = x * c - y * s, x * s + y * c
    return [x + o[0], y + o[1], z + o[2]]

YAW, PITCH = math.radians(-35), math.radians(18)
def cam(p):
    x, y, z = p[0] - 8, p[1] - 8, p[2] - 8
    X = x * math.cos(YAW) - z * math.sin(YAW); Z = x * math.sin(YAW) + z * math.cos(YAW)
    Y = y * math.cos(PITCH) + Z * math.sin(PITCH); Z2 = -y * math.sin(PITCH) + Z * math.cos(PITCH)
    return X, Y, Z2

def persp_coeffs(dst, src):
    import numpy as np
    A_ = []; B = []
    for (x, y), (u, v) in zip(dst, src):
        A_.append([x, y, 1, 0, 0, 0, -u * x, -u * y]); B.append(u)
        A_.append([0, 0, 0, x, y, 1, -v * x, -v * y]); B.append(v)
    return np.linalg.lstsq(np.array(A_, float), np.array(B, float), rcond=None)[0].tolist()

def render(model_path, tex_path, W=220):
    m = json.load(open(model_path)); tex = Image.open(tex_path).convert("RGBA"); ts = tex.size[0] / 16.0
    pts = []
    for e in m['elements']:
        for p in (e['from'], e['to']): pts.append(cam(rot(p, e.get('rotation'))))
    ext = max(max(abs(p[0]) for p in pts), max(abs(p[1]) for p in pts), 10)
    S = W / (ext * 2.4)
    img = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    def scr(c): return (W / 2 + c[0] * S, W / 2 + 10 - c[1] * S)
    faces = []
    for e in m['elements']:
        (x0, y0, z0), (x1, y1, z1) = e['from'], e['to']
        F = {"north": [(x0, y1, z0), (x1, y1, z0), (x1, y0, z0), (x0, y0, z0)],
             "south": [(x1, y1, z1), (x0, y1, z1), (x0, y0, z1), (x1, y0, z1)],
             "west": [(x0, y1, z1), (x0, y1, z0), (x0, y0, z0), (x0, y0, z1)],
             "east": [(x1, y1, z0), (x1, y1, z1), (x1, y0, z1), (x1, y0, z0)],
             "up": [(x0, y1, z1), (x1, y1, z1), (x1, y1, z0), (x0, y1, z0)],
             "down": [(x0, y0, z0), (x1, y0, z0), (x1, y0, z1), (x0, y0, z1)]}
        light = {"north": 0.95, "south": 0.6, "west": 0.8, "east": 0.7, "up": 1.0, "down": 0.5}
        for k, q in F.items():
            if k not in e['faces']: continue
            c3 = [cam(rot(list(p), e.get('rotation'))) for p in q]
            # 뒷면 제거
            ax, ay = c3[1][0] - c3[0][0], c3[1][1] - c3[0][1]; bx, by = c3[3][0] - c3[0][0], c3[3][1] - c3[0][1]
            if ax * by - ay * bx >= 0: continue
            depth = sum(p[2] for p in c3) / 4
            faces.append((depth, [scr(p) for p in c3], e['faces'][k]['uv'], light[k]))
    for depth, q, uv, li in sorted(faces, key=lambda f: -f[0]):
        u0, v0, u1, v1 = [c * ts for c in uv]
        tile = tex.crop((int(u0), int(v0), max(int(u0) + 1, int(round(u1))), max(int(v0) + 1, int(round(v1))))).resize((32, 32), Image.NEAREST)
        if li < 1:
            r, g, b, a = tile.split()
            tile = Image.merge("RGBA", [ch.point(lambda v: int(v * li)) for ch in (r, g, b)] + [a])
        minx, miny = int(min(p[0] for p in q)) - 1, int(min(p[1] for p in q)) - 1
        maxx, maxy = int(max(p[0] for p in q)) + 2, int(max(p[1] for p in q)) + 2
        w, h = max(1, maxx - minx), max(1, maxy - miny)
        local = [(p[0] - minx, p[1] - miny) for p in q]
        try: co = persp_coeffs(local, [(0, 0), (32, 0), (32, 32), (0, 32)])
        except Exception: continue
        warped = tile.transform((w, h), Image.PERSPECTIVE, co, Image.NEAREST)
        mask = Image.new("L", (w, h), 0); ImageDraw.Draw(mask).polygon(local, fill=255)
        img.paste(warped, (minx, miny), mask)
    return img

if __name__ == "__main__":
    kind = sys.argv[1] if len(sys.argv) > 1 else "mob"
    out = sys.argv[2] if len(sys.argv) > 2 else "/home/claude/jobrpg/mob-remodel.png"
    files = sorted(glob.glob(os.path.join(A, "models", kind, "*.json")))
    cols = 8; W = 220
    rows = (len(files) + cols - 1) // cols
    sheet = Image.new("RGB", (cols * W, rows * (W + 20)), (34, 36, 44)); d = ImageDraw.Draw(sheet)
    font = ImageFont.truetype("/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc", 14)
    names = {}
    try:
        import yaml
        y = yaml.safe_load(open(os.path.join(A, "..", "..", "..", "..", "plugin", "src", "main", "resources", "mobs.yml")))
        names = {k: v["name"] for k, v in y["mobs"].items()}
    except Exception: pass
    for i, f in enumerate(files):
        mid = os.path.basename(f)[:-5]
        tp = os.path.join(A, "textures", "item", "mob", (mid if kind == "mob" else kind + "_" + mid) + ".png")
        im = render(f, tp, W)
        x, y = (i % cols) * W, (i // cols) * (W + 20)
        sheet.paste(im, (x, y), im)
        d.text((x + W // 2, y + W + 6), names.get(mid, mid), font=font, fill=(235, 225, 200), anchor="mm")
    sheet.save(out)
    print(out, len(files))
