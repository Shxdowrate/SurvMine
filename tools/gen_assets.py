#!/usr/bin/env python3
"""Генератор ассетов SurvMine: текстуры (процедурный пиксель-арт), модели, блокстейты, звуки, языки.
Запуск: python3 tools/gen_assets.py
"""
import json, os, random, subprocess, wave, struct, math, shutil
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'survmine')
NS = 'survmine'
GATE_TYPES = ['single', 'double', 'garage', 'sliding', 'portcullis']
GATE_MATS = ['wood', 'iron', 'steel']
R = random.Random(1337)


def path(*p):
    q = os.path.join(ROOT, *p)
    os.makedirs(os.path.dirname(q), exist_ok=True)
    return q


def wjson(rel, obj):
    with open(path(rel), 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)


def hexc(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def shade(c, f):
    return tuple(max(0, min(255, int(v * f))) for v in c[:3]) + (c[3],)


class Img:
    def __init__(self, w=16, h=16):
        self.a = np.zeros((h, w, 4), dtype=np.uint8)
        self.w, self.h = w, h

    def px(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.a[y, x] = c

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.px(x, y, c)

    def noise_rect(self, x0, y0, x1, y1, c, amp=0.12, rnd=None):
        rnd = rnd or R
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.px(x, y, shade(c, 1 + (rnd.random() - 0.5) * 2 * amp))

    def outline(self, color=(30, 24, 20, 255)):
        """Тёмный контур вокруг непрозрачных пикселей (для предметов)."""
        a = self.a.copy()
        for y in range(self.h):
            for x in range(self.w):
                if a[y, x, 3] == 0:
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        xx, yy = x + dx, y + dy
                        if 0 <= xx < self.w and 0 <= yy < self.h and a[yy, xx, 3] > 0 and tuple(a[yy, xx][:3]) != color[:3]:
                            self.a[y, x] = color
                            break

    def save(self, rel):
        Image.fromarray(self.a, 'RGBA').save(path(rel))


# ============================================================ ПРЕДМЕТЫ
def gun_body(img, pts, c):
    for (x0, y0, x1, y1) in pts:
        img.rect(x0, y0, x1, y1, c)


def items():
    metal = hexc('5a5f66'); metal_d = hexc('3a3e44'); metal_l = hexc('8a9098')
    wood = hexc('7a4f2a'); wood_d = hexc('5a3518'); black = hexc('25272b')
    T = {}
    # --- пистолет
    i = Img(); i.rect(3, 5, 12, 7, metal); i.rect(3, 5, 12, 5, metal_l); i.rect(9, 8, 11, 12, black); i.rect(9, 8, 9, 12, metal_d); i.rect(7, 8, 8, 9, metal_d)
    i.px(12, 4, metal_l); i.outline(); T['pistol'] = i
    # --- револьвер
    i = Img(); i.rect(1, 5, 9, 6, metal); i.rect(1, 5, 9, 5, metal_l); i.rect(8, 4, 11, 8, metal_d); i.rect(9, 5, 10, 7, metal_l); i.rect(11, 6, 13, 7, metal)
    i.rect(11, 8, 13, 13, wood); i.rect(12, 9, 13, 13, wood_d); i.px(10, 9, metal_d); i.outline(); T['revolver'] = i
    # --- пистолет-пулемёт
    i = Img(); i.rect(1, 6, 12, 8, black); i.rect(1, 6, 12, 6, metal); i.rect(4, 9, 5, 13, metal_d); i.rect(9, 9, 10, 11, black); i.rect(12, 7, 15, 8, metal_d)
    i.px(0, 7, metal_l); i.outline(); T['smg'] = i
    # --- дробовик
    i = Img(); i.rect(0, 6, 10, 7, metal); i.rect(0, 6, 10, 6, metal_l); i.rect(2, 8, 7, 8, wood_d); i.rect(9, 7, 15, 9, wood); i.rect(12, 9, 15, 11, wood); i.rect(13, 10, 15, 11, wood_d)
    i.outline(); T['shotgun'] = i
    # --- охотничья винтовка (с прицелом)
    i = Img(); i.rect(0, 7, 9, 7, metal); i.rect(4, 4, 8, 5, black); i.px(4, 4, metal_l); i.rect(5, 6, 6, 6, metal_d); i.rect(8, 7, 15, 9, wood); i.rect(11, 9, 15, 11, wood); i.rect(9, 10, 10, 10, metal_d)
    i.rect(12, 10, 15, 11, wood_d); i.outline(); T['hunting_rifle'] = i
    # --- автомат
    i = Img(); i.rect(0, 6, 11, 7, metal_d); i.rect(0, 6, 4, 6, metal); i.rect(5, 5, 9, 5, metal); i.rect(6, 8, 7, 12, hexc('3d3420')); i.rect(7, 9, 8, 13, hexc('4d4228'))
    i.rect(10, 8, 11, 10, wood_d); i.rect(11, 6, 15, 8, wood); i.rect(13, 8, 15, 10, wood); i.outline(); T['assault_rifle'] = i
    # --- мачете
    i = Img()
    for k in range(9):
        i.rect(5 + k, 9 - k, 6 + k, 10 - k, metal_l if k % 3 else hexc('b8bec6'))
        i.px(6 + k, 11 - k, metal)
    i.rect(1, 12, 4, 14, wood_d); i.rect(2, 13, 3, 13, wood); i.outline(); T['machete'] = i
    # --- бита с гвоздями
    i = Img()
    for k in range(11):
        w0 = 1 if k < 4 else 2
        i.rect(2 + k, 13 - k - w0 + 1, 2 + k + w0, 13 - k + 1, wood if k % 2 else hexc('8c5f35'))
    for (x, y) in [(11, 2), (13, 4), (10, 5), (14, 1), (12, 6)]:
        i.px(x, y, metal_l)
    i.outline(); T['nail_bat'] = i
    # --- пожарный топор
    i = Img()
    for k in range(11):
        i.rect(2 + k, 13 - k, 3 + k, 14 - k, wood_d if k < 3 else hexc('2e2e33'))
    i.rect(9, 1, 14, 6, hexc('c8302a')); i.rect(13, 2, 15, 5, metal_l); i.rect(9, 1, 10, 3, hexc('a52520')); i.outline(); T['fire_axe'] = i
    # --- монеты
    for name, c, d in [('copper_coin', hexc('c87a3e'), hexc('8e4d22')), ('gold_coin', hexc('f2c94c'), hexc('b08524'))]:
        i = Img()
        for y in range(16):
            for x in range(16):
                dx, dy = x - 7.5, y - 8.5
                rr = math.hypot(dx, dy)
                if rr < 5.5:
                    i.px(x, y, shade(c, 1.1 if dx + dy < -2 else 0.95))
                elif rr < 6.4:
                    i.px(x, y, d)
        i.rect(7, 6, 8, 11, d); i.rect(6, 7, 9, 7, d); i.px(5, 6, (255, 255, 255, 200))
        # второй монеткой сзади
        T[name] = i
    # --- патроны
    i = Img()
    for k, x in enumerate([3, 7, 11]):
        i.rect(x, 7, x + 2, 13, hexc('c8a24a')); i.rect(x, 5, x + 2, 6, hexc('b06a32')); i.px(x + 1, 4, hexc('b06a32')); i.rect(x, 13, x + 2, 13, hexc('8c6d2a'))
    i.outline(); T['pistol_ammo'] = i
    i = Img()
    for x in [4, 9]:
        i.rect(x, 5, x + 2, 13, hexc('c8a24a')); i.rect(x, 2, x + 2, 4, hexc('b06a32')); i.px(x + 1, 1, hexc('b06a32')); i.rect(x, 12, x + 2, 13, hexc('8c6d2a'))
    i.outline(); T['rifle_ammo'] = i
    i = Img()
    for x in [3, 8]:
        i.rect(x, 4, x + 4, 11, hexc('b8312f')); i.rect(x, 4, x + 1, 11, hexc('d24a45')); i.rect(x, 12, x + 4, 13, hexc('c8a24a'))
    i.outline(); T['shotgun_shell'] = i
    i = Img(); i.rect(2, 6, 7, 9, metal); i.rect(3, 7, 6, 8, metal_d); i.rect(9, 3, 10, 12, metal_l); i.rect(8, 11, 11, 12, metal); i.rect(11, 6, 14, 8, hexc('c87a3e'))
    i.px(12, 7, hexc('8e4d22')); i.outline(); T['gun_parts'] = i
    # --- тёплая одежда
    fur = hexc('7b5536'); fur_l = hexc('e8e0d0'); fur_d = hexc('5a3c25')
    i = Img(); i.rect(3, 3, 12, 10, fur); i.rect(5, 6, 10, 11, hexc('2a1f18')); i.rect(3, 3, 12, 4, fur_l); i.rect(2, 4, 3, 11, fur_l); i.rect(12, 4, 13, 11, fur_l); i.outline(); T['fur_hood'] = i
    i = Img(); i.rect(3, 2, 12, 13, fur); i.rect(1, 3, 3, 10, fur); i.rect(12, 3, 14, 10, fur); i.rect(7, 2, 8, 13, fur_d); i.rect(5, 2, 10, 3, fur_l); i.rect(3, 13, 12, 13, fur_l)
    i.rect(1, 10, 3, 10, fur_l); i.rect(12, 10, 14, 10, fur_l); i.outline(); T['fur_coat'] = i
    i = Img(); i.rect(3, 2, 12, 5, fur_d); i.rect(3, 6, 6, 13, fur_d); i.rect(9, 6, 12, 13, fur_d); i.rect(3, 2, 12, 2, fur); i.rect(3, 12, 6, 13, fur_l); i.rect(9, 12, 12, 13, fur_l)
    i.outline(); T['fur_pants'] = i
    i = Img(); i.rect(2, 7, 6, 13, hexc('5c5a57')); i.rect(9, 7, 13, 13, hexc('5c5a57')); i.rect(2, 12, 7, 13, hexc('46443f')); i.rect(9, 12, 14, 13, hexc('46443f'))
    i.rect(2, 7, 6, 8, fur_l); i.rect(9, 7, 13, 8, fur_l); i.outline(); T['felt_boots'] = i
    # --- еда и медицина
    i = Img(); i.rect(4, 4, 11, 13, hexc('9ea4ab')); i.rect(4, 4, 11, 4, hexc('c9ced4')); i.rect(4, 7, 11, 10, hexc('b33a2f')); i.rect(6, 8, 9, 9, hexc('f2e6c8'))
    i.rect(4, 13, 11, 13, hexc('6e747b')); i.outline(); T['canned_food'] = i
    i = Img(); i.rect(2, 5, 13, 11, hexc('6b7a3a')); i.rect(2, 5, 13, 6, hexc('8a9a4e')); i.rect(5, 7, 10, 9, hexc('e8dcb0')); i.px(6, 8, hexc('6b7a3a')); i.px(9, 8, hexc('6b7a3a'))
    i.outline(); T['ration'] = i
    i = Img(); i.rect(4, 6, 10, 13, hexc('f0f0f0')); i.rect(5, 8, 9, 12, hexc('a35a2a')); i.rect(10, 8, 12, 10, hexc('f0f0f0')); i.px(11, 9, (0, 0, 0, 0))
    i.px(6, 3, (230, 230, 230, 150)); i.px(7, 2, (230, 230, 230, 120)); i.px(8, 4, (230, 230, 230, 150)); i.outline(); T['hot_tea'] = i
    i = Img(); i.rect(3, 4, 12, 11, hexc('efe9dc')); i.rect(3, 4, 12, 5, hexc('ffffff')); i.rect(6, 6, 9, 9, hexc('d33a35')); i.rect(7, 5, 8, 10, hexc('d33a35'))
    i.rect(12, 6, 14, 9, hexc('d8d0c0')); i.outline(); T['bandage'] = i
    i = Img(); i.rect(2, 6, 13, 13, hexc('c8302a')); i.rect(2, 6, 13, 7, hexc('e04a40')); i.rect(6, 3, 9, 5, metal_d); i.rect(6, 3, 9, 3, metal); i.rect(6, 9, 9, 10, hexc('f0f0f0'))
    i.outline(); T['repair_kit'] = i
    i = Img(); i.rect(2, 1, 13, 14, hexc('2f5d8a')); i.rect(3, 2, 12, 13, hexc('3d74ab'))
    for k in range(3, 13, 3):
        i.rect(3, k, 12, k, hexc('6fa0d0')); i.rect(k, 2, k, 13, hexc('6fa0d0'))
    i.rect(5, 5, 9, 9, hexc('eef4fa')); i.rect(6, 6, 8, 8, hexc('3d74ab')); i.rect(10, 0, 12, 3, hexc('c8a24a')); i.outline(); T['blueprint_tool'] = i
    i = Img(); i.rect(3, 2, 12, 14, hexc('6b3d1f')); i.rect(4, 3, 12, 13, hexc('8a5230')); i.rect(4, 2, 4, 14, hexc('3e220f')); i.rect(6, 5, 10, 7, hexc('e0b060'))
    i.rect(7, 9, 9, 9, hexc('e0b060')); i.outline(); T['settlement_ledger'] = i
    i = Img()
    for y in range(16):
        for x in range(16):
            dx, dy = (x - 7.5) / 5.2, (y - 8.5) / 6.5
            if dx * dx + dy * dy < 1:
                i.px(x, y, hexc('c8a070') if (x * 7 + y * 3) % 5 else hexc('6b4a2a'))
    i.outline(); T['settler_spawn_egg'] = i
    for k, v in T.items():
        v.save(f'textures/item/{k}.png')


# ============================================================ БЛОКИ
def planks_tex(base, dark, rnd, vertical=True):
    i = Img()
    for y in range(16):
        for x in range(16):
            k = x if vertical else y
            board = k // 4
            c = shade(base, 0.92 + 0.12 * ((board * 37) % 5) / 4 + (rnd.random() - 0.5) * 0.08)
            if k % 4 == 0:
                c = dark
            i.px(x, y, c)
    return i


def metal_tex(base, rnd, rivets=True):
    i = Img()
    i.noise_rect(0, 0, 15, 15, base, 0.06, rnd)
    i.rect(0, 0, 15, 0, shade(base, 1.25)); i.rect(0, 15, 15, 15, shade(base, 0.7)); i.rect(0, 0, 0, 15, shade(base, 1.15)); i.rect(15, 0, 15, 15, shade(base, 0.75))
    if rivets:
        for (x, y) in [(2, 2), (13, 2), (2, 13), (13, 13), (7, 2), (7, 13)]:
            i.px(x, y, shade(base, 1.5)); i.px(x + 1, y + 1, shade(base, 0.6))
    return i


def gates():
    rnd = random.Random(7)
    mats = {
        'wood': (hexc('8a5a32'), hexc('4e3018')),
        'iron': (hexc('8e959c'), hexc('5c6268')),
        'steel': (hexc('4a5058'), hexc('2c3036')),
    }
    for m, (base, dark) in mats.items():
        # ребро и рулон
        e = Img(); e.noise_rect(0, 0, 15, 15, dark, 0.1, rnd); e.rect(0, 0, 15, 0, shade(dark, 1.3)); e.save(f'textures/block/gate_edge_{m}.png')
        r = Img()
        for y in range(16):
            r.rect(0, y, 15, y, shade(base, 0.75 + 0.35 * abs(math.sin(y / 2.2))))
        r.save(f'textures/block/gate_roll_{m}.png')
        for t in GATE_TYPES:
            if t == 'portcullis':
                i = Img()
                bar = dark if m != 'wood' else hexc('4e3018')
                for k in range(0, 16, 5):
                    i.rect(k, 0, k + 1, 15, bar); i.rect(k, 0, k, 15, shade(bar, 1.4))
                    i.rect(0, k, 15, k + 1, bar); i.rect(0, k, 15, k, shade(bar, 1.4))
                for k in range(0, 16, 5):
                    i.px(k, 15, shade(bar, 0.6)); i.px(k + 1, 15, shade(bar, 0.6))
                i.save(f'textures/block/gate_{t}_{m}.png')
                continue
            if m == 'wood':
                i = planks_tex(base, dark, rnd, vertical=(t != 'garage'))
                if t in ('single', 'double'):
                    for k in range(14):  # диагональная распорка
                        i.rect(1 + k, 14 - k, 2 + k, 14 - k, shade(base, 0.8))
                    i.rect(0, 2, 15, 3, shade(base, 0.75)); i.rect(0, 12, 15, 13, shade(base, 0.75))
            else:
                i = metal_tex(base, rnd, rivets=(t != 'garage'))
                if t in ('single', 'double'):
                    i.rect(0, 7, 15, 8, shade(base, 0.8))
            if t == 'garage':
                for y in range(3, 16, 4):
                    i.rect(0, y, 15, y, shade(base, 0.55)); i.rect(0, y - 1, 15, y - 1, shade(base, 1.2))
            if t == 'sliding':
                i.rect(0, 0, 15, 1, hexc('2a2a2a')); i.rect(0, 14, 15, 15, hexc('2a2a2a'))
                for x in range(1, 16, 4):
                    i.px(x, 0, hexc('9a9a9a')); i.px(x, 15, hexc('9a9a9a'))
            if t == 'double':
                i.rect(13, 6, 13, 9, hexc('c8a24a'))  # ручка
            if m == 'steel' and t != 'garage':
                for x in range(16):  # предупреждающая полоса
                    c = hexc('e0b020') if (x // 2) % 2 == 0 else hexc('1e1e1e')
                    i.px(x, 15, c); i.px(x, 14, c)
            i.save(f'textures/block/gate_{t}_{m}.png')


def door_textures():
    rnd = random.Random(9)
    # укреплённая деревянная: доски + железные полосы
    for name, base, dark, band in [('reinforced_wooden_door', hexc('7a4f2a'), hexc('4a2c14'), hexc('5c6268')), ('steel_door', hexc('5a6068'), hexc('3a3e44'), hexc('2a2e33'))]:
        full = Img(16, 32)
        for y in range(32):
            for x in range(16):
                if name == 'steel_door':
                    c = shade(base, 1 + (rnd.random() - 0.5) * 0.08)
                    if x in (0, 15) or y in (0, 31): c = dark
                else:
                    c = shade(base, 0.92 + 0.1 * ((x // 4 * 37) % 5) / 4 + (rnd.random() - 0.5) * 0.08)
                    if x % 4 == 0: c = dark
                full.px(x, y, c)
        for y in (4, 15, 27):
            full.rect(0, y, 15, y + 1, band)
            for x in (2, 7, 12): full.px(x, y, shade(band, 1.6))
        if name == 'steel_door':
            full.rect(4, 5, 11, 9, hexc('1a1c1f')); full.rect(5, 6, 10, 8, hexc('6fa0c0'))
        full.rect(12, 16, 13, 18, hexc('c8a24a'))
        top = Img(); top.a = full.a[0:16].copy(); top.save(f'textures/block/{name}_top.png')
        bot = Img(); bot.a = full.a[16:32].copy(); bot.save(f'textures/block/{name}_bottom.png')
        it = Img()
        for y in range(16):
            for x in range(16):
                if 4 <= x <= 11:
                    it.a[y, x] = full.a[y * 2, (x - 4) * 2]
        it.outline(); it.save(f'textures/item/{name}.png')


def misc_blocks():
    rnd = random.Random(3)
    # частокол: брёвна с заострением
    i = Img()
    for y in range(16):
        for x in range(16):
            c = shade(hexc('6b4626'), 0.85 + 0.25 * abs(math.sin(x / 1.6)) + (rnd.random() - 0.5) * 0.1)
            i.px(x, y, c)
    for y in range(0, 16, 5):
        i.rect(0, y, 15, y, hexc('3e2812'))
    i.save('textures/block/palisade.png')
    # колючая проволока
    i = Img()
    for k in range(16):
        y = int(8 + 4 * math.sin(k / 2.0))
        i.px(k, y, hexc('8a9098')); i.px(k, 16 - y, hexc('6a7078'))
        if k % 4 == 0:
            i.px(k, y - 1, hexc('c0c6cc')); i.px(k, y + 1, hexc('c0c6cc'))
    i.save('textures/block/barbed_wire.png')
    # палатка
    i = Img(); i.noise_rect(0, 0, 15, 15, hexc('4f6b3a'), 0.08, rnd)
    for y in range(0, 16, 4): i.rect(0, y, 15, y, hexc('3e5630'))
    i.save('textures/block/tent.png')
    i = Img(); i.noise_rect(0, 0, 15, 15, hexc('4f6b3a'), 0.08, rnd); i.rect(5, 4, 10, 15, hexc('1e2618')); i.rect(7, 4, 8, 15, hexc('2a3424')); i.save('textures/block/tent_door.png')
    # буржуйка
    side = metal_tex(hexc('3c3f44'), rnd, rivets=True); side.save('textures/block/heater_side.png')
    top = metal_tex(hexc('34373c'), rnd, rivets=False); top.rect(6, 6, 9, 9, hexc('1a1a1a')); top.save('textures/block/heater_top.png')
    for lit in (False, True):
        f = metal_tex(hexc('3c3f44'), rnd, rivets=True)
        f.rect(4, 6, 11, 12, hexc('121212'))
        if lit:
            for y in range(7, 12):
                for x in range(5, 11):
                    f.px(x, y, hexc('ff9a2a') if (x + y) % 3 else hexc('ffd060'))
        for x in range(4, 12, 2): f.px(x, 6, hexc('5a5f66'))
        f.save(f'textures/block/heater_front{"_lit" if lit else ""}.png')
    # флаг: древко и полотна
    i = Img(); i.noise_rect(0, 0, 15, 15, hexc('6e4a2a'), 0.1, rnd); i.save('textures/block/flag_pole.png')
    colors = ['d8d2c4', 'c0392b', 'e67e22', '27ae60', 'f1c40f', '8e44ad', '7f8c8d', '2980b9', '6d4c41', '16a085', '2c3e50', '95a5a6']
    for k, c in enumerate(colors):
        i = Img(); i.noise_rect(0, 0, 15, 15, hexc(c), 0.07, rnd)
        i.rect(0, 0, 15, 0, shade(hexc(c), 0.7)); i.rect(0, 15, 15, 15, shade(hexc(c), 0.7))
        if k > 0:
            i.rect(5, 5, 10, 10, shade(hexc(c), 1.3)); i.rect(6, 6, 9, 9, shade(hexc(c), 0.75))
        i.save(f'textures/block/flag_cloth_{k}.png')
    # турели
    base = metal_tex(hexc('50565e'), rnd, rivets=True)
    for x in range(16):
        c = hexc('d8a020') if (x // 2) % 2 == 0 else hexc('222222')
        base.px(x, 0, c); base.px(x, 1, c)
    base.save('textures/block/turret_base.png')
    metal_tex(hexc('5c636b'), rnd, rivets=False).save('textures/block/turret_side.png')
    h = metal_tex(hexc('3e444b'), rnd, rivets=True); h.save('textures/block/turret_head.png')
    b = Img(); b.noise_rect(0, 0, 15, 15, hexc('25282c'), 0.08, rnd); b.save('textures/block/turret_barrel.png')
    f = metal_tex(hexc('7a2e22'), rnd, rivets=True); f.save('textures/block/turret_flame.png')


# ============================================================ СКИНЫ
SKIN_TONES = ['f0c8a0', 'e0b08a', 'c99068', 'a87050', '8a5a3c']
HAIR = ['2a1d14', '5a3a20', '8a6a3a', 'c8a060', '1a1a1a', '6b2a1a', '9a9a9a']
JACKETS = ['4a5a3a', '3a4a5a', '6a3a2a', '5a5a5a', '7a5a2a', '2a3a2a', '5a2a2a', '3a3a4a']
PANTS = ['2e3440', '3a3226', '4a4a3a', '262626', '3e2e22']


def fill_box(img, ox, oy, w, h, d, color_fn):
    """Заливка развёртки куба (ширина w, высота h, глубина d) в стандартной раскладке скина."""
    # top, bottom
    for y in range(d):
        for x in range(w):
            img.px(ox + d + x, oy + y, color_fn('top', x, y))
            img.px(ox + d + w + x, oy + y, color_fn('bottom', x, y))
    faces = [('right', d), ('front', w), ('left', d), ('back', w)]
    cx = ox
    for name, fw in faces:
        for y in range(h):
            for x in range(fw):
                img.px(cx + x, oy + d + y, color_fn(name, x, y))
        cx += fw


def skin(idx, female, trader=False):
    rnd = random.Random(100 + idx)
    img = Img(64, 64)
    skin_c = hexc(SKIN_TONES[rnd.randrange(len(SKIN_TONES))])
    hair = hexc(HAIR[rnd.randrange(len(HAIR))])
    jacket = hexc(JACKETS[rnd.randrange(len(JACKETS))]) if not trader else hexc('6a4a8a')
    shirt = shade(jacket, 1.5)
    pants = hexc(PANTS[rnd.randrange(len(PANTS))])
    boots = hexc('2a2018')
    scarf = hexc(['b03a2e', 'c8a040', '3a6ab0', 'e0e0e0'][rnd.randrange(4)])
    long_hair = female and rnd.random() < 0.8
    beard = (not female) and rnd.random() < 0.5

    def n(c, a=0.08):
        return shade(c, 1 + (rnd.random() - 0.5) * 2 * a)

    def head(face, x, y):
        if face == 'top':
            return n(hair)
        if face == 'bottom':
            return n(skin_c)
        if face == 'front':
            if y <= 1 or (long_hair and (x == 0 or x == 7) and y < 7):
                return n(hair)
            if y == 3 and x in (2, 5):
                return hexc('ffffff')
            if y == 3 and x in (1, 6):
                return hexc('2a3a5a') if not trader else hexc('3a2a1a')
            if y == 3 and x in (2, 5):
                return hexc('ffffff')
            if y == 6 and 3 <= x <= 4:
                return shade(skin_c, 0.7)
            if beard and y >= 5:
                return n(shade(hair, 1.1))
            return n(skin_c, 0.04)
        if face == 'back':
            return n(hair)
        # бока
        if y <= 2 or long_hair and y < 7 or x >= 6 and y < 5:
            return n(hair)
        return n(skin_c, 0.04)

    fill_box(img, 0, 0, 8, 8, 8, head)
    # глаза аккуратнее
    img.px(8 + 2, 8 + 4, hexc('ffffff')); img.px(8 + 5, 8 + 4, hexc('ffffff'))
    img.px(8 + 1, 8 + 4, hexc('ffffff')); img.px(8 + 6, 8 + 4, hexc('ffffff'))
    img.px(8 + 2, 8 + 4, hexc('2a3a5a')); img.px(8 + 5, 8 + 4, hexc('2a3a5a'))
    # шапка-ушанка у некоторых (слой шляпы)
    if rnd.random() < 0.45 or trader:
        hat = hexc(['5a3a20', '3a3a3a', '6a5a3a', '2a3a5a'][rnd.randrange(4)]) if not trader else hexc('3a2a4a')

        def hatf(face, x, y):
            if face in ('top',):
                return n(hat)
            if face == 'bottom':
                return (0, 0, 0, 0)
            if y <= 1:
                return n(hat) if face != 'front' or True else (0, 0, 0, 0)
            if face in ('left', 'right') and y <= 5:
                return n(shade(hat, 1.2))
            if face == 'back' and y <= 4:
                return n(hat)
            return (0, 0, 0, 0)
        fill_box(img, 32, 0, 8, 8, 8, hatf)

    def body(face, x, y):
        if face in ('top', 'bottom'):
            return n(jacket)
        if face == 'front':
            if y <= 1:
                return n(scarf)
            if x in (3, 4):
                return n(shirt if y < 6 else shade(jacket, 0.8))
            if y == 9:
                return hexc('3a2a1a')
            return n(jacket)
        return n(jacket if y > 1 else scarf)

    fill_box(img, 16, 16, 8, 12, 4, body)

    def arm(face, x, y):
        if face == 'top':
            return n(jacket)
        if face == 'bottom':
            return n(skin_c)
        if y >= 10:
            return n(skin_c if not female or y > 10 else jacket) if y >= 11 else n(shade(jacket, 0.8))
        return n(jacket)

    fill_box(img, 40, 16, 4, 12, 4, arm)
    fill_box(img, 32, 48, 4, 12, 4, arm)

    def leg(face, x, y):
        if face == 'top':
            return n(pants)
        if face == 'bottom' or y >= 9:
            return n(boots)
        if y == 8:
            return n(shade(boots, 1.3))
        return n(pants)

    fill_box(img, 0, 16, 4, 12, 4, leg)
    fill_box(img, 16, 48, 4, 12, 4, leg)
    # верхний слой куртки: воротник/капюшон по бокам
    def jack2(face, x, y):
        if face == 'front' and y >= 10 and x in (0, 7):
            return n(shade(jacket, 0.7))
        return (0, 0, 0, 0)
    fill_box(img, 16, 32, 8, 12, 4, jack2)
    img.save(f'textures/entity/settler/skin_{idx}.png')


def armor_tex():
    rnd = random.Random(5)
    fur = hexc('7b5536'); fluff = hexc('e8e0d0')
    a = Img(64, 32)
    # слой 1: шлем, тело, руки, ботинки (раскладка как у старой брони)
    fill_box(a, 0, 0, 8, 8, 8, lambda f, x, y: shade(fluff if y < 2 or f == 'top' else fur, 1 + (rnd.random() - .5) * .15) if f != 'bottom' else (0, 0, 0, 0))
    fill_box(a, 16, 16, 8, 12, 4, lambda f, x, y: shade(fluff if (f == 'front' and x in (3, 4)) or y > 10 else fur, 1 + (rnd.random() - .5) * .15))
    fill_box(a, 40, 16, 4, 12, 4, lambda f, x, y: shade(fluff if y > 9 else fur, 1 + (rnd.random() - .5) * .15))
    fill_box(a, 0, 16, 4, 12, 4, lambda f, x, y: shade(hexc('5c5a57') if y > 6 else (0, 0, 0, 0), 1) if y > 6 else (0, 0, 0, 0))
    os.makedirs(path('textures/entity/equipment/humanoid/x'), exist_ok=True)
    a.save('textures/entity/equipment/humanoid/fur.png')
    b = Img(64, 32)
    fill_box(b, 0, 16, 4, 12, 4, lambda f, x, y: shade(hexc('5a3c25'), 1 + (rnd.random() - .5) * .15) if y < 10 else (0, 0, 0, 0))
    fill_box(b, 16, 16, 8, 12, 4, lambda f, x, y: shade(hexc('5a3c25'), 1) if y >= 8 else (0, 0, 0, 0))
    b.save('textures/entity/equipment/humanoid_leggings/fur.png')
    wjson('equipment/fur.json', {"layers": {
        "humanoid": [{"texture": f"{NS}:fur"}],
        "humanoid_leggings": [{"texture": f"{NS}:fur"}]}})


# ============================================================ МОДЕЛИ И БЛОКСТЕЙТЫ
def item_def(name, model):
    wjson(f'items/{name}.json', {"model": {"type": "minecraft:model", "model": model}})


GUN_DISPLAY = {
    "thirdperson_righthand": {"rotation": [0, -90, 0], "translation": [0, 3, 1.5], "scale": [0.9, 0.9, 0.9]},
    "thirdperson_lefthand": {"rotation": [0, 90, 0], "translation": [0, 3, 1.5], "scale": [0.9, 0.9, 0.9]},
    "firstperson_righthand": {"rotation": [0, -90, 5], "translation": [1.5, 4.0, 0.5], "scale": [0.8, 0.8, 0.8]},
    "firstperson_lefthand": {"rotation": [0, 90, -5], "translation": [1.5, 4.0, 0.5], "scale": [0.8, 0.8, 0.8]},
    "ground": {"translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
    "gui": {"rotation": [0, 0, 0], "scale": [1, 1, 1]},
    "fixed": {"rotation": [0, 180, 0], "scale": [1, 1, 1]},
}


def models():
    guns = ['pistol', 'revolver', 'smg', 'shotgun', 'hunting_rifle', 'assault_rifle']
    melee = ['machete', 'nail_bat', 'fire_axe']
    plain = ['copper_coin', 'gold_coin', 'pistol_ammo', 'rifle_ammo', 'shotgun_shell', 'gun_parts', 'fur_hood', 'fur_coat', 'fur_pants', 'felt_boots',
             'canned_food', 'ration', 'hot_tea', 'bandage', 'repair_kit', 'blueprint_tool', 'settlement_ledger', 'settler_spawn_egg',
             'reinforced_wooden_door', 'steel_door']
    for g in guns:
        wjson(f'models/item/{g}.json', {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{g}"}, "display": GUN_DISPLAY})
        item_def(g, f"{NS}:item/{g}")
    for m in melee:
        wjson(f'models/item/{m}.json', {"parent": "minecraft:item/handheld", "textures": {"layer0": f"{NS}:item/{m}"}})
        item_def(m, f"{NS}:item/{m}")
    for p in plain:
        wjson(f'models/item/{p}.json', {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/{p}"}})
        item_def(p, f"{NS}:item/{p}")

    # ---- ворота
    for t in GATE_TYPES:
        for m in GATE_MATS:
            name = f'gate_{t}_{m}'
            tex = {"gate": f"{NS}:block/{name}", "edge": f"{NS}:block/gate_edge_{m}", "particle": f"{NS}:block/{name}"}
            thin = (7, 9) if t == 'portcullis' else (6, 10)
            full = {"north": {"uv": [0, 0, 16, 16], "texture": "#gate"}, "south": {"uv": [16, 0, 0, 16], "texture": "#gate"},
                    "east": {"uv": [thin[0], 0, thin[1], 16], "texture": "#edge"}, "west": {"uv": [thin[0], 0, thin[1], 16], "texture": "#edge"},
                    "up": {"uv": [0, thin[0], 16, thin[1]], "texture": "#edge"}, "down": {"uv": [0, thin[0], 16, thin[1]], "texture": "#edge"}}
            wjson(f'models/block/{name}.json', {"parent": "minecraft:block/block", "textures": tex,
                                               "elements": [{"from": [0, 0, thin[0]], "to": [16, 16, thin[1]], "faces": full}]})
            side = {"east": {"uv": [0, 0, 16, 16], "texture": "#gate"}, "west": {"uv": [16, 0, 0, 16], "texture": "#gate"},
                    "north": {"uv": [0, 0, 3, 16], "texture": "#edge"}, "south": {"uv": [0, 0, 3, 16], "texture": "#edge"},
                    "up": {"uv": [0, 0, 3, 16], "texture": "#edge"}, "down": {"uv": [0, 0, 3, 16], "texture": "#edge"}}
            wjson(f'models/block/{name}_open_l.json', {"parent": "minecraft:block/block", "textures": tex,
                                                      "elements": [{"from": [0, 0, 0], "to": [3, 16, 16], "faces": side}]})
            wjson(f'models/block/{name}_open_r.json', {"parent": "minecraft:block/block", "textures": tex,
                                                      "elements": [{"from": [13, 0, 0], "to": [16, 16, 16], "faces": side}]})
            rtex = dict(tex)
            rtex["roll"] = f"{NS}:block/gate_roll_{m}" if t != 'portcullis' else f"{NS}:block/{name}"
            roll = {k: {"uv": [0, 0, 16, 6], "texture": "#roll"} for k in ("north", "south")}
            roll.update({k: {"uv": [4, 0, 12, 6], "texture": "#edge"} for k in ("east", "west")})
            roll.update({k: {"uv": [0, 4, 16, 12], "texture": "#roll"} for k in ("up", "down")})
            wjson(f'models/block/{name}_roll.json', {"parent": "minecraft:block/block", "textures": rtex,
                                                    "elements": [{"from": [0, 10, 4], "to": [16, 16, 12], "faces": roll}]})
            wjson(f'models/block/{name}_rail.json', {"parent": "minecraft:block/block", "textures": tex,
                                                    "elements": [{"from": [0, 15, 6], "to": [16, 16, 10], "faces": {k: {"texture": "#edge"} for k in ("north", "south", "east", "west", "up", "down")}}]})
            variants = {}
            for axis, rot in (("x", 0), ("z", 90)):
                for open_ in ("false", "true"):
                    for right in ("false", "true"):
                        for top in ("false", "true"):
                            if open_ == "false":
                                mdl = name
                            elif t in ('single', 'double'):
                                mdl = name + ("_open_r" if right == "true" else "_open_l")
                            elif t in ('garage', 'portcullis'):
                                mdl = name + "_roll" if top == "true" else "survmine:block/empty"
                            else:
                                mdl = name + "_rail" if top == "true" else "survmine:block/empty"
                            if not mdl.startswith("survmine:"):
                                mdl = f"{NS}:block/{mdl}"
                            v = {"model": mdl}
                            if rot:
                                v["y"] = rot
                            variants[f"axis={axis},open={open_},right={right},top={top}"] = v
            wjson(f'blockstates/{name}.json', {"variants": variants})
            item_def(name, f"{NS}:block/{name}")
    wjson('models/block/empty.json', {"textures": {"particle": "minecraft:block/iron_block"}, "elements": []})

    # ---- двери
    door_vs = json.load(open(os.path.join(os.path.expanduser('~'), 'dev', 'assets', 'assets', 'minecraft', 'blockstates', 'oak_door.json')))
    for d in ('reinforced_wooden_door', 'steel_door'):
        for part in ('bottom_left', 'bottom_left_open', 'bottom_right', 'bottom_right_open', 'top_left', 'top_left_open', 'top_right', 'top_right_open'):
            wjson(f'models/block/{d}_{part}.json', {"parent": f"minecraft:block/door_{part}", "textures": {"bottom": f"{NS}:block/{d}_bottom", "top": f"{NS}:block/{d}_top"}})
        vs = json.loads(json.dumps(door_vs).replace("minecraft:block/oak_door", f"{NS}:block/{d}"))
        wjson(f'blockstates/{d}.json', vs)

    # ---- частокол
    pal = f"{NS}:block/palisade"
    wjson('models/block/palisade_post.json', {"parent": "minecraft:block/fence_post", "textures": {"texture": pal}})
    wjson('models/block/palisade_side.json', {"parent": "minecraft:block/fence_side", "textures": {"texture": pal}})
    wjson('models/block/palisade_inventory.json', {"parent": "minecraft:block/fence_inventory", "textures": {"texture": pal}})
    mp = [{"apply": {"model": f"{NS}:block/palisade_post"}}]
    for dirn, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        a = {"model": f"{NS}:block/palisade_side", "uvlock": True}
        if y: a["y"] = y
        mp.append({"apply": a, "when": {dirn: "true"}})
    wjson('blockstates/palisade.json', {"multipart": mp})
    item_def('palisade', f"{NS}:block/palisade_inventory")

    # ---- колючая проволока
    wjson('models/block/barbed_wire.json', {"parent": "minecraft:block/cross", "textures": {"cross": f"{NS}:block/barbed_wire"}})
    wjson('blockstates/barbed_wire.json', {"variants": {"": {"model": f"{NS}:block/barbed_wire"}}})
    wjson('models/item/barbed_wire.json', {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:block/barbed_wire"}})
    item_def('barbed_wire', f"{NS}:item/barbed_wire")

    # ---- палатка (ступенчатая)
    def box(f, t, tex="#tent", front=None):
        faces = {k: {"texture": tex} for k in ("north", "south", "east", "west", "up", "down")}
        if front:
            faces["south"] = {"texture": front}
        return {"from": f, "to": t, "faces": faces}
    tent_el = [box([0, 0, 1], [16, 4, 15], front="#door"), box([1, 4, 2], [15, 8, 14], front="#door"), box([3, 8, 3], [13, 11, 13], front="#door"),
               box([5, 11, 4], [11, 13, 12]), box([7, 13, 5], [9, 14, 11])]
    wjson('models/block/tent.json', {"parent": "minecraft:block/block", "textures": {"tent": f"{NS}:block/tent", "door": f"{NS}:block/tent_door", "particle": f"{NS}:block/tent"},
                                     "elements": tent_el})
    wjson('blockstates/tent.json', {"variants": {f"facing={d}": ({"model": f"{NS}:block/tent", "y": y} if y else {"model": f"{NS}:block/tent"})
                                                 for d, y in (("south", 0), ("west", 90), ("north", 180), ("east", 270))}})
    item_def('tent', f"{NS}:block/tent")

    # ---- буржуйка
    for lit in (False, True):
        front = f"{NS}:block/heater_front" + ("_lit" if lit else "")
        el = [{"from": [3, 2, 3], "to": [13, 12, 13], "faces": {"north": {"texture": "#front"}, "south": {"texture": "#side"}, "east": {"texture": "#side"},
                                                                   "west": {"texture": "#side"}, "up": {"texture": "#top"}, "down": {"texture": "#side"}}},
              {"from": [7, 12, 9], "to": [9, 16, 11], "faces": {k: {"texture": "#side"} for k in ("north", "south", "east", "west", "up")}},
              {"from": [3, 0, 3], "to": [5, 2, 5], "faces": {k: {"texture": "#side"} for k in ("north", "south", "east", "west", "down")}},
              {"from": [11, 0, 3], "to": [13, 2, 5], "faces": {k: {"texture": "#side"} for k in ("north", "south", "east", "west", "down")}},
              {"from": [3, 0, 11], "to": [5, 2, 13], "faces": {k: {"texture": "#side"} for k in ("north", "south", "east", "west", "down")}},
              {"from": [11, 0, 11], "to": [13, 2, 13], "faces": {k: {"texture": "#side"} for k in ("north", "south", "east", "west", "down")}}]
        wjson(f'models/block/heater{"_lit" if lit else ""}.json', {"parent": "minecraft:block/block",
                                                                   "textures": {"front": front, "side": f"{NS}:block/heater_side", "top": f"{NS}:block/heater_top", "particle": f"{NS}:block/heater_side"},
                                                                   "elements": el})
    hv = {}
    for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for lit in ("false", "true"):
            v = {"model": f"{NS}:block/heater" + ("_lit" if lit == "true" else "")}
            if y: v["y"] = y
            hv[f"facing={d},lit={lit}"] = v
    wjson('blockstates/heater.json', {"variants": hv})
    item_def('heater', f"{NS}:block/heater")

    # ---- флаг
    for k in range(12):
        el = [{"from": [7.5, 0, 7.5], "to": [8.5, 16, 8.5], "faces": {s: {"texture": "#pole"} for s in ("north", "south", "east", "west", "up", "down")}},
              {"from": [8.5, 8, 7.75], "to": [15.5, 15, 8.25], "faces": {"north": {"uv": [0, 0, 16, 16], "texture": "#cloth"}, "south": {"uv": [16, 0, 0, 16], "texture": "#cloth"},
                                                                    "east": {"texture": "#cloth"}, "up": {"texture": "#cloth"}, "down": {"texture": "#cloth"}}}]
        wjson(f'models/block/building_flag_{k}.json', {"textures": {"pole": f"{NS}:block/flag_pole", "cloth": f"{NS}:block/flag_cloth_{k}", "particle": f"{NS}:block/flag_pole"},
                                                       "elements": el, "display": {"gui": {"rotation": [30, 225, 0], "scale": [0.8, 0.8, 0.8]}}})
    fv = {}
    for d, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
        for k in range(12):
            v = {"model": f"{NS}:block/building_flag_{k}"}
            if y: v["y"] = y
            fv[f"facing={d},kind={k}"] = v
    wjson('blockstates/building_flag.json', {"variants": fv})
    item_def('building_flag', f"{NS}:block/building_flag_1")

    # ---- турели
    for kind in ('slot', 'mg', 'flame'):
        el = [{"from": [1, 0, 1], "to": [15, 3, 15], "faces": {s: {"texture": "#base"} for s in ("north", "south", "east", "west", "up", "down")}},
              {"from": [4, 3, 4], "to": [12, 9, 12], "faces": {s: {"texture": "#side"} for s in ("north", "south", "east", "west", "up")}}]
        wjson(f'models/block/turret_{kind}.json', {"parent": "minecraft:block/block", "textures": {"base": f"{NS}:block/turret_base", "side": f"{NS}:block/turret_side", "particle": f"{NS}:block/turret_side"},
                                                  "elements": el})
        wjson(f'blockstates/turret_{kind}.json', {"variants": {"": {"model": f"{NS}:block/turret_{kind}"}}})
        # предмет турели — блок + голова
        item_def(f'turret_{kind}', f"{NS}:item/turret_{kind}_full")
    fixed = {"fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}, "gui": {"rotation": [30, 45, 0], "scale": [0.7, 0.7, 0.7]}}
    def hb(f, t, tex):
        return {"from": f, "to": t, "faces": {s: {"texture": tex} for s in ("north", "south", "east", "west", "up", "down")}}
    heads = {
        'slot': [hb([4, 4, 3], [12, 6, 13], "#head"), hb([4, 6, 3], [5, 9, 13], "#head"), hb([11, 6, 3], [12, 9, 13], "#head")],
        'mg': [hb([4, 3, 2], [12, 9, 11], "#head"), hb([6.5, 5, 11], [8.5, 7, 20], "#barrel"), hb([8.5, 5, 11], [10.5, 7, 18], "#barrel"), hb([3, 4, 4], [4, 8, 9], "#barrel")],
        'flame': [hb([4, 3, 2], [12, 9, 10], "#flame"), hb([6, 4, 10], [10, 8, 15], "#barrel"), hb([5.5, 3.5, 15], [10.5, 8.5, 17], "#head"), hb([10, 2, 3], [13, 7, 8], "#flame")],
    }
    for kind, el in heads.items():
        wjson(f'models/item/turret_head_{kind}.json', {"textures": {"head": f"{NS}:block/turret_head", "barrel": f"{NS}:block/turret_barrel", "flame": f"{NS}:block/turret_flame",
                                                                   "particle": f"{NS}:block/turret_head"}, "elements": el, "display": fixed})
        item_def(f'turret_head_{kind}', f"{NS}:item/turret_head_{kind}")
        full = [hb([1, 0, 1], [15, 3, 15], "#base"), hb([4, 3, 4], [12, 9, 12], "#side")]
        for e in el:
            e2 = json.loads(json.dumps(e))
            e2["from"] = [e2["from"][0], e2["from"][1] + 7, min(16, e2["from"][2])]
            e2["to"] = [e2["to"][0], e2["to"][1] + 7, min(16, e2["to"][2])]
            full.append(e2)
        wjson(f'models/item/turret_{kind}_full.json', {"parent": "minecraft:block/block", "textures": {"base": f"{NS}:block/turret_base", "side": f"{NS}:block/turret_side",
                                                                                                     "head": f"{NS}:block/turret_head", "barrel": f"{NS}:block/turret_barrel", "flame": f"{NS}:block/turret_flame",
                                                                                                     "particle": f"{NS}:block/turret_side"}, "elements": full})


# ============================================================ ЗВУКИ
def write_ogg(name, samples, sr=44100):
    samples = np.clip(samples, -1, 1)
    wav = '/tmp/_sm.wav'
    with wave.open(wav, 'w') as w:
        w.setnchannels(1); w.setsampwidth(2); w.setframerate(sr)
        w.writeframes((samples * 32767).astype('<i2').tobytes())
    out = path(f'sounds/{name}.ogg')
    subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-c:a', 'libvorbis', '-q:a', '4', out], check=True)


def sounds():
    sr = 44100
    rng = np.random.default_rng(42)

    def shot(dur, decay, thump_hz, crack, low):
        t = np.arange(int(sr * dur)) / sr
        noise = rng.standard_normal(t.size)
        # «хлопок»: шум с быстрым спадом + низкий удар
        env = np.exp(-t / decay)
        body = noise * env
        # простой фильтр низких частот для «тела»
        k = int(low)
        if k > 1:
            body = np.convolve(body, np.ones(k) / k, mode='same') * 2.5
        crackle = noise * np.exp(-t / 0.006) * crack
        thump = np.sin(2 * np.pi * thump_hz * t * (1 - t * 2)) * np.exp(-t / (decay * 1.5)) * 0.8
        tail = np.convolve(noise * np.exp(-t / (decay * 4)) * 0.15, np.ones(20) / 20, mode='same')
        s = body + crackle + thump + tail
        return s / np.max(np.abs(s)) * 0.95

    write_ogg('pistol', shot(0.45, 0.035, 110, 0.9, 6))
    write_ogg('rifle', shot(0.8, 0.06, 80, 1.0, 4))
    write_ogg('shotgun', shot(0.9, 0.08, 60, 0.7, 10))
    write_ogg('smg', shot(0.25, 0.02, 140, 0.8, 4))

    def click(t0, f, length=0.012, amp=1.0):
        n = int(sr * length)
        t = np.arange(n) / sr
        return t0, np.sin(2 * np.pi * f * t) * np.exp(-t / 0.003) * amp + rng.standard_normal(n) * np.exp(-t / 0.002) * 0.5 * amp

    def compose(dur, parts):
        s = np.zeros(int(sr * dur))
        for t0, p in parts:
            i = int(t0 * sr)
            s[i:i + p.size] += p[:max(0, s.size - i)]
        return s / max(1e-6, np.max(np.abs(s))) * 0.8

    write_ogg('reload', compose(0.7, [click(0.02, 1800), click(0.08, 1200, 0.02), click(0.35, 2400), click(0.42, 900, 0.03, 1.2)]))
    write_ogg('empty', compose(0.15, [click(0.0, 2600, 0.01)]))
    t = np.arange(int(sr * 0.6)) / sr
    fl = rng.standard_normal(t.size)
    fl = np.convolve(fl, np.ones(30) / 30, mode='same') * (0.6 + 0.4 * np.sin(2 * np.pi * 7 * t)) * np.minimum(1, t * 20) * np.minimum(1, (0.6 - t) * 10)
    write_ogg('flame', fl / np.max(np.abs(fl)) * 0.7)
    wjson('sounds.json', {
        "gun.pistol": {"sounds": [f"{NS}:pistol"], "subtitle": "subtitles.survmine.gun"},
        "gun.rifle": {"sounds": [f"{NS}:rifle"], "subtitle": "subtitles.survmine.gun"},
        "gun.shotgun": {"sounds": [f"{NS}:shotgun"], "subtitle": "subtitles.survmine.gun"},
        "gun.smg": {"sounds": [f"{NS}:smg"], "subtitle": "subtitles.survmine.gun"},
        "gun.reload": {"sounds": [f"{NS}:reload"], "subtitle": "subtitles.survmine.reload"},
        "gun.empty": {"sounds": [f"{NS}:empty"]},
        "turret.flame": {"sounds": [f"{NS}:flame"], "subtitle": "subtitles.survmine.flame"},
    })


# ============================================================ ЯЗЫК
def lang():
    L = {
        "itemGroup.survmine.main": "SurvMine",
        "generator.survmine.survmine": "SurvMine",
        "generator.survmine.survmine_flat": "SurvMine (плоский)",
        "key.category.survmine.main": "SurvMine",
        "key.survmine.panel": "Панель поселения",
        "key.survmine.reload": "Перезарядка оружия",
        "entity.survmine.settler": "Житель",
        "subtitles.survmine.gun": "Выстрел",
        "subtitles.survmine.reload": "Перезарядка",
        "subtitles.survmine.flame": "Рёв огнемёта",
        "container.survmine.settler": "Житель",
        "item.survmine.copper_coin": "Медная монета",
        "item.survmine.gold_coin": "Золотая монета",
        "item.survmine.pistol_ammo": "Патроны 9×19 мм",
        "item.survmine.rifle_ammo": "Патроны 7,62 мм",
        "item.survmine.shotgun_shell": "Патроны 12 калибра",
        "item.survmine.gun_parts": "Оружейные детали",
        "item.survmine.pistol": "Пистолет",
        "item.survmine.revolver": "Револьвер",
        "item.survmine.smg": "Пистолет-пулемёт",
        "item.survmine.shotgun": "Дробовик",
        "item.survmine.hunting_rifle": "Охотничья винтовка",
        "item.survmine.assault_rifle": "Автомат",
        "item.survmine.machete": "Мачете",
        "item.survmine.nail_bat": "Бита с гвоздями",
        "item.survmine.fire_axe": "Пожарный топор",
        "item.survmine.fur_hood": "Меховая ушанка",
        "item.survmine.fur_coat": "Тулуп",
        "item.survmine.fur_pants": "Ватные штаны",
        "item.survmine.felt_boots": "Валенки",
        "item.survmine.canned_food": "Тушёнка",
        "item.survmine.ration": "Сухпаёк",
        "item.survmine.hot_tea": "Горячий чай",
        "item.survmine.bandage": "Бинт",
        "item.survmine.repair_kit": "Ремкомплект",
        "item.survmine.blueprint_tool": "Чертёжный планшет",
        "item.survmine.settlement_ledger": "Книга учёта поселения",
        "item.survmine.settler_spawn_egg": "Яйцо призыва жителя",
        "item.survmine.turret_head_slot": "Голова турели",
        "item.survmine.turret_head_mg": "Голова турели",
        "item.survmine.turret_head_flame": "Голова турели",
        "block.survmine.building_flag": "Флаг здания",
        "block.survmine.palisade": "Частокол",
        "block.survmine.barbed_wire": "Колючая проволока",
        "block.survmine.tent": "Палатка",
        "block.survmine.heater": "Буржуйка",
        "block.survmine.reinforced_wooden_door": "Укреплённая деревянная дверь",
        "block.survmine.steel_door": "Стальная дверь",
        "block.survmine.turret_slot": "Турель с оружейным слотом",
        "block.survmine.turret_mg": "Пулемётная турель",
        "block.survmine.turret_flame": "Огнемётная турель",
    }
    tnames = {'single': 'одностворчатые ворота', 'double': 'двустворчатые ворота', 'garage': 'секционные ворота', 'sliding': 'откатные ворота', 'portcullis': 'подъёмная решётка'}
    mnames = {'wood': 'Деревянные', 'iron': 'Железные', 'steel': 'Укреплённые'}
    mnames_f = {'wood': 'Деревянная', 'iron': 'Железная', 'steel': 'Укреплённая'}
    for t in GATE_TYPES:
        for m in GATE_MATS:
            mm = mnames_f[m] if t == 'portcullis' else mnames[m]
            L[f"block.survmine.gate_{t}_{m}"] = f"{mm} {tnames[t]}"
    wjson('lang/ru_ru.json', L)
    wjson('lang/en_us.json', L)


if __name__ == '__main__':
    items(); gates(); door_textures(); misc_blocks()
    for i in range(10):
        skin(i, female=i >= 5)
    skin(10, female=False, trader=True)
    armor_tex(); models(); sounds(); lang()
    print('ok')
