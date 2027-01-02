"""64x64 무기 그림을 두께·모서리 깎임(베벨)이 있는 입체 모델로 바꿈.
가장자리는 얇고 가운데로 갈수록 두꺼워져서 칼날·망치머리가 입체로 보임."""
HANDHELD = {
    "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 4.0, 0.5], "scale": [0.85, 0.85, 0.85]},
    "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 4.0, 0.5], "scale": [0.85, 0.85, 0.85]},
    "firstperson_righthand": {"rotation": [0, -90, 25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "firstperson_lefthand": {"rotation": [0, 90, -25], "translation": [1.13, 3.2, 1.13], "scale": [0.68, 0.68, 0.68]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "head": {"rotation": [0, 180, 0], "translation": [0, 13, 7], "scale": [1, 1, 1]},
    "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
    "gui": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]},
}
GENERATED = dict(HANDHELD)
GENERATED.update({
    "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
    "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 3, 1], "scale": [0.55, 0.55, 0.55]},
})

# 단계별 반두께 (모델 단위, 1단위 = 그림 4픽셀)
HALF = [0, 0.22, 0.42, 0.62, 0.80]


def levels(im):
    W, H = im.size
    a = im.getchannel("A").load()
    INF = 99
    dist = [[0 if a[x, y] < 100 else INF for x in range(W)] for y in range(H)]
    # 체비쇼프 거리 (투명까지)
    for _ in range(4):
        for y in range(H):
            for x in range(W):
                if dist[y][x] == 0: continue
                m = INF
                for dy in (-1, 0, 1):
                    for dx in (-1, 0, 1):
                        yy, xx = y + dy, x + dx
                        v = 0 if not (0 <= xx < W and 0 <= yy < H) else dist[yy][xx]
                        m = min(m, v)
                dist[y][x] = min(dist[y][x], m + 1)
    return [[min(4, d) if d < INF else 4 for d in row] for row in dist]


def model(im, tex, tome=False):
    W, H = im.size
    lv = levels(im)
    u = 16.0 / W
    els = []
    for k in range(1, 5):
        hz = HALF[k]
        for y in range(H):
            x = 0
            while x < W:
                if lv[y][x] >= k:
                    x0 = x
                    while x < W and lv[y][x] >= k: x += 1
                    x1 = x
                    fx0, fx1 = x0 * u, x1 * u
                    fy0, fy1 = 16 - (y + 1) * u, 16 - y * u
                    uv = [x0 * u, y * u, x1 * u, (y + 1) * u]
                    uvr = [x1 * u, y * u, x0 * u, (y + 1) * u]
                    el = {"from": [round(fx0, 4), round(fy0, 4), round(8 - hz, 4)], "to": [round(fx1, 4), round(fy1, 4), round(8 + hz, 4)],
                          "faces": {"north": {"uv": uvr, "texture": "#0"}, "south": {"uv": uv, "texture": "#0"}}}
                    # 위·아래 면: 위/아래 칸이 이 층보다 낮을 때만
                    if y == 0 or lv[y - 1][x0] < k or any(lv[y - 1][i] < k for i in range(x0, x1)):
                        el["faces"]["up"] = {"uv": [x0 * u, y * u, x1 * u, y * u + u], "texture": "#0"}
                    if y == H - 1 or any(lv[y + 1][i] < k for i in range(x0, x1)):
                        el["faces"]["down"] = {"uv": [x0 * u, y * u, x1 * u, y * u + u], "texture": "#0"}
                    el["faces"]["west"] = {"uv": [x0 * u, y * u, x0 * u + u, y * u + u], "texture": "#0"}
                    el["faces"]["east"] = {"uv": [x1 * u - u, y * u, x1 * u, y * u + u], "texture": "#0"}
                    els.append(el)
                else:
                    x += 1
    return {"textures": {"0": tex, "particle": tex}, "elements": els, "display": GENERATED if tome else HANDHELD}
