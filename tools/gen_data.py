#!/usr/bin/env python3
"""Генератор data-ресурсов SurvMine: пресеты мира, теги, рецепты, таблицы лута.
Запуск: python3 tools/gen_data.py [путь к vanilla overworld noise_settings.json]
"""
import json, os, sys

ROOT = os.path.join(os.path.dirname(__file__), '..', 'src', 'main', 'resources', 'data')
NS = 'survmine'
GATE_TYPES = ['single', 'double', 'garage', 'sliding', 'portcullis']
GATE_MATS = ['wood', 'iron', 'steel']


def w(path, obj):
    p = os.path.join(ROOT, path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8') as f:
        json.dump(obj, f, ensure_ascii=False, indent=2)


def nether_end():
    return {
        "minecraft:the_end": {"type": "minecraft:the_end", "generator": {"type": "minecraft:noise", "biome_source": {"type": "minecraft:the_end"}, "settings": "minecraft:end"}},
        "minecraft:the_nether": {"type": "minecraft:the_nether", "generator": {"type": "minecraft:noise", "biome_source": {"type": "minecraft:multi_noise", "preset": "minecraft:nether"}, "settings": "minecraft:nether"}},
    }


def presets(noise_src):
    if noise_src and os.path.exists(noise_src):
        with open(noise_src, encoding='utf-8') as f:
            w(f'{NS}/worldgen/noise_settings/overworld.json', json.load(f))
    dims = {"minecraft:overworld": {"type": "minecraft:overworld", "generator": {
        "type": "minecraft:noise", "biome_source": {"type": "minecraft:multi_noise", "preset": "minecraft:overworld"}, "settings": f"{NS}:overworld"}}}
    dims.update(nether_end())
    w(f'{NS}/worldgen/world_preset/survmine.json', {"dimensions": dims})
    flat = {"minecraft:overworld": {"type": "minecraft:overworld", "generator": {"type": f"{NS}:flat", "settings": {
        "biome": "minecraft:taiga", "features": True, "lakes": False,
        "layers": [{"block": "minecraft:bedrock", "height": 1}, {"block": "minecraft:stone", "height": 8}, {"block": "minecraft:dirt", "height": 3}, {"block": "minecraft:grass_block", "height": 1}],
        "structure_overrides": []}}}}
    flat.update(nether_end())
    w(f'{NS}/worldgen/world_preset/survmine_flat.json', {"dimensions": flat})
    w('minecraft/tags/worldgen/world_preset/normal.json', {"replace": False, "values": [f"{NS}:survmine", f"{NS}:survmine_flat"]})


def tags():
    gates = [f'{NS}:gate_{t}_{m}' for t in GATE_TYPES for m in GATE_MATS]
    wood_gates = [f'{NS}:gate_{t}_wood' for t in GATE_TYPES]
    metal_gates = [g for g in gates if g not in wood_gates]
    w('minecraft/tags/block/fences.json', {"replace": False, "values": [f"{NS}:palisade"]})
    w('minecraft/tags/block/wooden_fences.json', {"replace": False, "values": [f"{NS}:palisade"]})
    w('minecraft/tags/item/fences.json', {"replace": False, "values": [f"{NS}:palisade"]})
    w('minecraft/tags/block/mineable/axe.json', {"replace": False, "values": wood_gates + [f"{NS}:palisade", f"{NS}:building_flag", f"{NS}:reinforced_wooden_door", f"{NS}:tent"]})
    w('minecraft/tags/block/mineable/pickaxe.json', {"replace": False, "values": metal_gates + [f"{NS}:steel_door", f"{NS}:heater", f"{NS}:barbed_wire",
                                                                                          f"{NS}:turret_slot", f"{NS}:turret_mg", f"{NS}:turret_flame"]})
    w('minecraft/tags/block/doors.json', {"replace": False, "values": [f"{NS}:reinforced_wooden_door", f"{NS}:steel_door"]})
    w('minecraft/tags/block/wooden_doors.json', {"replace": False, "values": [f"{NS}:reinforced_wooden_door"]})


def shaped(name, pattern, key, result, count=1, cat="misc"):
    k = {c: v for c, v in key.items()}
    w(f'{NS}/recipe/{name}.json', {"type": "minecraft:crafting_shaped", "category": cat, "key": k, "pattern": pattern,
                                   "result": {"id": result, "count": count}})


def shapeless(name, ingredients, result, count=1, cat="misc"):
    w(f'{NS}/recipe/{name}.json', {"type": "minecraft:crafting_shapeless", "category": cat, "ingredients": ingredients,
                                   "result": {"id": result, "count": count}})


def recipes():
    m = 'minecraft:'
    s = NS + ':'
    shapeless('copper_coin', [m + 'copper_ingot'], s + 'copper_coin', 4)
    shapeless('gold_coin', [m + 'gold_ingot'], s + 'gold_coin', 4)
    shapeless('pistol_ammo', [m + 'copper_ingot', m + 'gunpowder', m + 'iron_nugget'], s + 'pistol_ammo', 8)
    shapeless('rifle_ammo', [m + 'copper_ingot', m + 'gunpowder', m + 'gunpowder', m + 'iron_nugget'], s + 'rifle_ammo', 6)
    shapeless('shotgun_shell', [m + 'paper', m + 'gunpowder', m + 'iron_nugget', m + 'iron_nugget'], s + 'shotgun_shell', 6)
    shaped('gun_parts', ["IC", "CI"], {"I": m + 'iron_ingot', "C": m + 'copper_ingot'}, s + 'gun_parts', 2)
    P, I, W, G = s + 'gun_parts', m + 'iron_ingot', '#minecraft:planks', m + 'gunpowder'
    shaped('pistol', ["IIP", " W "], {"I": I, "P": P, "W": W}, s + 'pistol', cat="equipment")
    shaped('revolver', ["III", "PPW"], {"I": I, "P": P, "W": W}, s + 'revolver', cat="equipment")
    shaped('smg', ["IIP", "PWP", " I "], {"I": I, "P": P, "W": W}, s + 'smg', cat="equipment")
    shaped('shotgun', ["IIW", "PP ", "  W"], {"I": I, "P": P, "W": W}, s + 'shotgun', cat="equipment")
    shaped('hunting_rifle', ["I  ", " IP", "  W"], {"I": I, "P": P, "W": W}, s + 'hunting_rifle', cat="equipment")
    shaped('assault_rifle', ["IIP", "PIW", "P  "], {"I": I, "P": P, "W": W}, s + 'assault_rifle', cat="equipment")
    shaped('machete', ["  I", " I ", "S  "], {"I": I, "S": m + 'stick'}, s + 'machete', cat="equipment")
    shaped('nail_bat', ["NPN", " S ", " S "], {"N": m + 'iron_nugget', "P": W, "S": m + 'stick'}, s + 'nail_bat', cat="equipment")
    shaped('fire_axe', ["IIR", "IS ", " S "], {"I": I, "R": m + 'red_dye', "S": m + 'stick'}, s + 'fire_axe', cat="equipment")
    L, WO = m + 'leather', '#minecraft:wool'
    shaped('fur_hood', ["WLW", "W W"], {"W": WO, "L": L}, s + 'fur_hood', cat="equipment")
    shaped('fur_coat', ["W W", "WLW", "LWL"], {"W": WO, "L": L}, s + 'fur_coat', cat="equipment")
    shaped('fur_pants', ["LWL", "W W", "W W"], {"W": WO, "L": L}, s + 'fur_pants', cat="equipment")
    shaped('felt_boots', ["W W", "L L"], {"W": WO, "L": L}, s + 'felt_boots', cat="equipment")
    shapeless('canned_food_beef', [m + 'iron_nugget', m + 'cooked_beef'], s + 'canned_food')
    shapeless('canned_food_pork', [m + 'iron_nugget', m + 'cooked_porkchop'], s + 'canned_food')
    shapeless('ration', [m + 'bread', m + 'apple'], s + 'ration', 2)
    shapeless('hot_tea', [m + 'glass_bottle', m + 'sweet_berries', m + 'sugar'], s + 'hot_tea')
    shapeless('bandage', [m + 'string', m + 'string', WO], s + 'bandage', 3)
    shaped('repair_kit', [" I ", "IPI", " S "], {"I": I, "P": W, "S": m + 'stick'}, s + 'repair_kit', 2)
    shaped('blueprint_tool', ["PIP", "PWP", "PPP"], {"P": m + 'paper', "I": m + 'ink_sac', "W": W}, s + 'blueprint_tool')
    shapeless('settlement_ledger', [m + 'book', m + 'ink_sac'], s + 'settlement_ledger')
    shaped('building_flag', ["SWW", "S  ", "S  "], {"S": m + 'stick', "W": WO}, s + 'building_flag', 2)
    shaped('palisade', ["LSL", "LSL"], {"L": '#minecraft:logs', "S": m + 'stick'}, s + 'palisade', 6)
    shaped('barbed_wire', ["N N", " I ", "N N"], {"N": m + 'iron_nugget', "I": I}, s + 'barbed_wire', 4)
    shaped('tent', [" W ", "WSW", "W W"], {"W": WO, "S": m + 'stick'}, s + 'tent')
    shaped('heater', ["I I", "IFI", "III"], {"I": I, "F": m + 'furnace'}, s + 'heater')
    shaped('reinforced_wooden_door', ["PI", "PP", "PI"], {"P": W, "I": I}, s + 'reinforced_wooden_door', 2)
    shaped('steel_door', ["II", "IB", "II"], {"I": I, "B": m + 'iron_block'}, s + 'steel_door', 2)
    R = m + 'redstone'
    shaped('turret_slot', ["PDP", "IRI", "III"], {"P": P, "D": m + 'dispenser', "I": I, "R": R}, s + 'turret_slot')
    shaped('turret_mg', ["PPP", "IRI", "III"], {"P": P, "I": I, "R": R}, s + 'turret_mg')
    shaped('turret_flame', ["PCP", "IRI", "III"], {"P": P, "C": m + 'campfire', "I": I, "R": R}, s + 'turret_flame')
    mat = {'wood': W, 'iron': I, 'steel': m + 'iron_block'}
    x = {'single': m + 'stick', 'double': m + 'tripwire_hook', 'garage': m + 'piston', 'sliding': m + 'rail', 'portcullis': m + 'iron_bars'}
    for t in GATE_TYPES:
        for mm in GATE_MATS:
            shaped(f'gate_{t}_{mm}', ["MXM", "MXM"], {"M": mat[mm], "X": x[t]}, f'{s}gate_{t}_{mm}', 6 if mm != 'steel' else 4, cat="building")


def entry(item, weight, lo=1, hi=1):
    e = {"type": "minecraft:item", "name": item, "weight": weight}
    if hi > 1:
        e["functions"] = [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": lo, "max": hi}, "add": False}]
    return e


def table(name, pools):
    w(f'{NS}/loot_table/chests/{name}.json', {"type": "minecraft:chest", "pools": pools})


def loot():
    m, s = 'minecraft:', NS + ':'
    food = [entry(m + 'bread', 10, 1, 3), entry(s + 'canned_food', 12, 1, 3), entry(s + 'ration', 10, 1, 2), entry(m + 'cooked_beef', 6, 1, 3),
            entry(m + 'apple', 8, 1, 4), entry(s + 'hot_tea', 4, 1, 2), entry(m + 'potato', 6, 2, 6), entry(m + 'carrot', 6, 2, 6)]
    junk = [entry(m + 'rotten_flesh', 10, 1, 5), entry(m + 'string', 8, 1, 4), entry(m + 'stick', 8, 2, 6), entry(m + 'paper', 6, 1, 4),
            entry(m + 'leather', 6, 1, 3), entry(m + 'torch', 8, 2, 8), entry(m + 'coal', 8, 2, 6), entry(m + 'white_wool', 4, 1, 3)]
    ammo = [entry(s + 'pistol_ammo', 12, 4, 16), entry(s + 'shotgun_shell', 8, 2, 8), entry(s + 'rifle_ammo', 6, 3, 10), entry(m + 'gunpowder', 6, 1, 4)]
    misc = [entry(s + 'bandage', 10, 1, 3), entry(s + 'copper_coin', 10, 2, 9), entry(s + 'gold_coin', 2, 1, 2), entry(m + 'iron_ingot', 6, 1, 3),
            entry(m + 'copper_ingot', 6, 1, 4), entry(s + 'repair_kit', 4), entry(s + 'gun_parts', 4, 1, 2), entry(m + 'iron_nugget', 6, 2, 8)]
    guns_light = [entry(s + 'pistol', 10), entry(s + 'revolver', 5), entry(s + 'machete', 8), entry(s + 'nail_bat', 8), entry(s + 'shotgun', 3)]
    guns_heavy = [entry(s + 'shotgun', 8), entry(s + 'hunting_rifle', 6), entry(s + 'smg', 5), entry(s + 'assault_rifle', 3), entry(s + 'fire_axe', 6)]
    clothes = [entry(s + 'fur_hood', 4), entry(s + 'fur_coat', 3), entry(s + 'fur_pants', 3), entry(s + 'felt_boots', 4), entry(m + 'leather_chestplate', 4)]

    def pool(entries, lo, hi):
        return {"rolls": {"type": "minecraft:uniform", "min": lo, "max": hi}, "bonus_rolls": 0.0, "entries": entries}

    table('camp', [pool(food, 2, 4), pool(junk, 2, 5), pool(misc + clothes, 1, 2), pool(ammo + [{"type": "minecraft:empty", "weight": 20}], 0, 1)])
    table('shack', [pool(food, 1, 3), pool(junk, 2, 4), pool(misc, 1, 3), pool(guns_light + [{"type": "minecraft:empty", "weight": 25}], 1, 1),
                    pool(clothes + [{"type": "minecraft:empty", "weight": 15}], 0, 1)])
    table('car', [pool(junk, 1, 3), pool(misc, 2, 4), pool(ammo, 1, 2), pool(guns_light + [{"type": "minecraft:empty", "weight": 10}], 1, 1)])
    table('military', [pool(ammo, 2, 4), pool(guns_heavy + guns_light, 1, 2), pool(misc, 1, 3), pool(food, 1, 2), pool(clothes, 0, 1)])


if __name__ == '__main__':
    presets(sys.argv[1] if len(sys.argv) > 1 else None)
    tags()
    recipes()
    loot()
    print('ok')
