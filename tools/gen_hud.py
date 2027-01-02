"""JobRPG HUD 리소스: 체력·마나 바 글꼴, 숫자 글꼴, 바닐라 하트·배고픔·갑옷 숨기기, 경험치 바 새 모양.
Hud.java 의 글자 규칙과 같아야 함."""
import json, os
from PIL import Image, ImageDraw

W, H, STEPS = 80, 10, 40


def lerp(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(len(a)))


def bar_sheet(top, bottom, glow):
    sheet = Image.new("RGBA", (W * (STEPS + 1), H), (0, 0, 0, 0))
    for s in range(STEPS + 1):
        img = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        d = ImageDraw.Draw(img)
        # 테두리 (둥근 느낌: 모서리 한 칸 비움)
        d.rectangle([1, 0, W - 2, H - 1], fill=(20, 18, 24, 255))
        d.rectangle([0, 1, W - 1, H - 2], fill=(20, 18, 24, 255))
        d.rectangle([1, 1, W - 2, H - 2], fill=(52, 46, 58, 255))      # 빈 칸
        d.rectangle([2, 2, W - 3, H - 3], fill=(34, 30, 40, 255))
        fw = round((W - 4) * s / STEPS)
        if fw > 0:
            for y in range(2, H - 2):
                t = (y - 2) / (H - 5)
                c = lerp(top, bottom, t)
                d.line([(2, y), (2 + fw - 1, y)], fill=c + (255,))
            d.line([(2, 2), (2 + fw - 1, 2)], fill=glow + (255,))           # 윗줄 하이라이트
            if fw > 2:
                d.line([(2 + fw - 1, 2), (2 + fw - 1, H - 3)], fill=lerp(glow, (255, 255, 255), 0.5) + (255,))
        # 폭 계산이 항상 80px 이 되도록 오른쪽 끝 열은 테두리로 채워 둠
        sheet.paste(img, (s * W, 0))
    return sheet


def build(assets):
    tex = os.path.join(assets, "jobrpg", "textures", "font")
    os.makedirs(tex, exist_ok=True)
    bar_sheet((255, 90, 90), (170, 20, 35), (255, 170, 170)).save(os.path.join(tex, "hp.png"))
    bar_sheet((110, 170, 255), (30, 60, 190), (190, 220, 255)).save(os.path.join(tex, "mp.png"))

    font_dir = os.path.join(assets, "jobrpg", "font")
    os.makedirs(font_dir, exist_ok=True)
    adv = {}
    for bit in range(8):
        adv[chr(0xF801 + bit)] = -(1 << bit)
        adv[chr(0xF821 + bit)] = 1 << bit
    hud = {"providers": [
        {"type": "space", "advances": adv},
        {"type": "bitmap", "file": "jobrpg:font/hp.png", "height": H, "ascent": -25,
         "chars": ["".join(chr(0xE000 + i) for i in range(STEPS + 1))]},
        {"type": "bitmap", "file": "jobrpg:font/mp.png", "height": H, "ascent": -25,
         "chars": ["".join(chr(0xE100 + i) for i in range(STEPS + 1))]},
    ]}
    json.dump(hud, open(os.path.join(font_dir, "hud.json"), "w", encoding="utf-8"), ensure_ascii=True)

    # 바 위 숫자: 바닐라 ascii.png 를 그대로 쓰되 아래로 내림
    empty = "\u0000" * 16
    rows = [empty, empty, " !\"#$%&'()*+,-./", "0123456789:;<=>?", "@ABCDEFGHIJKLMNO", "PQRSTUVWXYZ[\\]^_",
            "`abcdefghijklmno", "pqrstuvwxyz{|}~\u0000"] + [empty] * 8
    num = {"providers": [
        {"type": "space", "advances": {" ": 4}},
        {"type": "bitmap", "file": "minecraft:font/ascii.png", "height": 8, "ascent": -26, "chars": rows},
    ]}
    json.dump(num, open(os.path.join(font_dir, "hudnum.json"), "w", encoding="utf-8"), ensure_ascii=True)

    # 바닐라 하트·배고픔·갑옷 칸 숨기기 (투명)
    hud_dir = os.path.join(assets, "minecraft", "textures", "gui", "sprites", "hud")
    heart_dir = os.path.join(hud_dir, "heart")
    os.makedirs(heart_dir, exist_ok=True)
    blank = Image.new("RGBA", (9, 9), (0, 0, 0, 0))
    names = ["container", "container_blinking", "container_hardcore", "container_hardcore_blinking",
             "vehicle_container", "vehicle_full", "vehicle_half"]
    for kind in ["", "poisoned_", "withered_", "absorbing_", "frozen_"]:
        for hc in ["", "hardcore_"]:
            for part in ["full", "half"]:
                for bl in ["", "_blinking"]:
                    names.append(f"{kind}{hc}{part}{bl}")
    for n in set(names):
        blank.save(os.path.join(heart_dir, n + ".png"))
    for n in ["food_empty", "food_full", "food_half", "food_empty_hunger", "food_full_hunger", "food_half_hunger",
              "armor_empty", "armor_full", "armor_half"]:
        blank.save(os.path.join(hud_dir, n + ".png"))

    # 경험치 바 새 모양 (182x5)
    bg = Image.new("RGBA", (182, 5), (0, 0, 0, 0))
    d = ImageDraw.Draw(bg)
    d.rectangle([1, 0, 180, 4], fill=(18, 16, 22, 255))
    d.rectangle([0, 1, 181, 3], fill=(18, 16, 22, 255))
    d.rectangle([1, 1, 180, 3], fill=(44, 40, 52, 255))
    for x in range(20, 182, 20):
        d.point((x, 2), fill=(70, 64, 80, 255))
    bg.save(os.path.join(hud_dir, "experience_bar_background.png"))
    pr = Image.new("RGBA", (182, 5), (0, 0, 0, 0))
    d = ImageDraw.Draw(pr)
    for x in range(1, 181):
        c = lerp((255, 200, 60), (120, 240, 200), x / 180)
        d.line([(x, 1), (x, 3)], fill=c + (255,))
        d.point((x, 1), fill=lerp(c, (255, 255, 255), 0.5) + (255,))
    pr.save(os.path.join(hud_dir, "experience_bar_progress.png"))


if __name__ == "__main__":
    import sys
    build(sys.argv[1])
