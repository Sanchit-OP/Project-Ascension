#!/usr/bin/env python3
"""The combat items' build paths (docs/progression/build-paths.md, resource-economy.md section 5).

One table below says everything: the 6 basic components, the 17 epic components, the 6 boss hearts,
and what makes each of the 26 combat items. This script writes, from that table alone:

  * the item models of the 29 components and hearts (their pictures: tools/generate-component-art.py),
  * every shapeless crafting recipe (components, boots, legendaries),
  * the hearts' loot tables and loot modifiers (Warden and Wither in combat; the Cataclysm bosses in
    ascension-compat-cataclysm),
  * their English names (merged into the lang file, existing keys untouched).

Materials from other modules are asked for by `c:` tag, never by id (ADR-0003, ADR-0011).
Re-running reproduces every file byte for byte.

Run:  python tools/generate-build-paths.py
"""

import json
import os

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
HERE = os.path.dirname(os.path.abspath(__file__))
COMBAT = os.path.join(ROOT, 'modules', 'combat', 'src', 'main', 'resources')
CATA = os.path.join(ROOT, 'modules', 'compat', 'cataclysm', 'src', 'main', 'resources')


# ---------------------------------------------------------------------------------------------
# The table
# ---------------------------------------------------------------------------------------------

TI = '#c:ingots/titanium'          # Earth
HE = '#c:raw_materials/helium'     # the Moon


def mc(name):
    return 'minecraft:' + name


def ours(name):
    return 'ascension_combat:' + name


# name: (display, ingredients). Ingredients are (id or #tag, count). Pictures: tools/generate-component-art.py.
BASICS = {
    'long_sword': ('Long Sword', [(TI, 3), (mc('stick'), 1)]),
    'dagger': ('Dagger', [(TI, 2), (mc('stick'), 1)]),
    'cloth_armor': ('Cloth Armor', [(mc('leather'), 5)]),
    'null_magic_mantle': ('Null-Magic Mantle',
                          [(mc('amethyst_shard'), 4), (mc('echo_shard'), 1)]),
    'ruby_crystal': ('Ruby Crystal', [(mc('diamond'), 1), (mc('redstone'), 4)]),
    'basic_boots': ('Boots', [(mc('leather'), 2), (TI, 1)]),
}

EPICS = {
    # The Moon's helium
    'pickaxe': ('Pickaxe', [(ours('long_sword'), 1), (ours('dagger'), 1), (HE, 3)]),
    'caulfields_warhammer': ('Caulfield\'s Warhammer',
                             [(ours('long_sword'), 2), (HE, 6)]),
    'giants_belt': ('Giant\'s Belt',
                    [(ours('ruby_crystal'), 2), (ours('cloth_armor'), 1), (HE, 3)]),
    'recurve_bow': ('Recurve Bow', [(mc('bow'), 1), (ours('dagger'), 1), (HE, 3)]),
    'chain_vest': ('Chain Vest', [(ours('cloth_armor'), 2), (HE, 3)]),
    'seekers_armguard': ('Seeker\'s Armguard',
                         [(ours('cloth_armor'), 1), (ours('dagger'), 1), (HE, 3)]),
    'last_whisper': ('Last Whisper',
                     [(ours('long_sword'), 1), (ours('dagger'), 1), (HE, 4)]),
    'noonquiver': ('Noonquiver', [(ours('dagger'), 2), (mc('string'), 1), (HE, 3)]),
    # Planet 3: the Nether
    'bf_sword': ('B. F. Sword', [(ours('long_sword'), 2), (mc('netherite_ingot'), 1)]),
    'phage': ('Phage', [(ours('long_sword'), 1), (ours('ruby_crystal'), 1), (mc('blaze_powder'), 4)]),
    'kindlegem': ('Kindlegem', [(ours('ruby_crystal'), 1), (mc('magma_cream'), 2)]),
    'vampiric_scepter': ('Vampiric Scepter',
                         [(ours('long_sword'), 1), (mc('ghast_tear'), 2)]),
    'serrated_dirk': ('Serrated Dirk', [(ours('dagger'), 2), (mc('quartz'), 2)]),
    'negatron_cloak': ('Negatron Cloak',
                       [(ours('null_magic_mantle'), 2), (mc('glowstone_dust'), 2)]),
    'spectres_cowl': ('Spectre\'s Cowl',
                      [(ours('null_magic_mantle'), 1), (ours('ruby_crystal'), 1), (mc('nether_wart'), 2)]),
    'hearthbound_axe': ('Hearthbound Axe',
                        [(ours('long_sword'), 1), (ours('dagger'), 1), (mc('blaze_rod'), 2)]),
    'executioners_calling': ('Executioner\'s Calling',
                             [(ours('long_sword'), 1), (ours('dagger'), 1), (mc('wither_skeleton_skull'), 1)]),
}

# name: (display, entity loot table)
HEARTS = {
    'warden_heart': ('Heart of the Warden', 'minecraft:entities/warden'),
    'ender_guardian_heart': ('Heart of the Ender Guardian', 'cataclysm:entities/ender_guardian'),
    'ender_golem_heart': ('Heart of the Ender Golem', 'cataclysm:entities/ender_golem'),
    'netherite_monstrosity_heart': ('Heart of the Netherite Monstrosity', 'cataclysm:entities/netherite_monstrosity'),
    'ignis_heart': ('Heart of Ignis', 'cataclysm:entities/ignis'),
    'wither_heart': ('Heart of the Wither', 'minecraft:entities/wither'),
}
CATACLYSM_HEARTS = ['ender_guardian_heart', 'ender_golem_heart', 'netherite_monstrosity_heart', 'ignis_heart']

# The 26 combat items. Three tiers, each on its own line: Earth (basics) is implied everywhere.
LEGENDARIES = {
    # Weapons, melee
    'veigos_blade': [('pickaxe', 1), ('serrated_dirk', 1), ('long_sword', 1)],
    'darius_axe': [('phage', 1), ('caulfields_warhammer', 1)],
    'spear_of_shojin': [('last_whisper', 1), ('hearthbound_axe', 1), ('dagger', 1)],
    'divine_sunderer': [('bf_sword', 1), ('caulfields_warhammer', 1), ('ignis_heart', 1)],
    'darken_blade': [('bf_sword', 1), ('vampiric_scepter', 1), ('pickaxe', 1)],
    'ragefang': [('phage', 1), ('pickaxe', 1), ('dagger', 1)],
    # The hardest weapon: three epics and the Warden's heart.
    'endless_hunger': [('bf_sword', 1), ('giants_belt', 1), ('vampiric_scepter', 1), ('warden_heart', 1)],
    'wraithblade': [('serrated_dirk', 1), ('last_whisper', 1), ('dagger', 1)],
    # Ranged
    'mortal_reminder': [('last_whisper', 1), ('recurve_bow', 1), ('executioners_calling', 1)],
    'heartwood_of_pallas': [('recurve_bow', 1), ('noonquiver', 1), ('spectres_cowl', 1)],
    'galeforce': [('noonquiver', 1), ('recurve_bow', 1), ('kindlegem', 1)],
    # Helmets, chestplates, leggings
    'protean_mask': [('spectres_cowl', 1), ('chain_vest', 1), ('ruby_crystal', 1)],
    'edge_of_night': [('negatron_cloak', 1), ('seekers_armguard', 1), ('dagger', 1)],
    'gargoyle_stoneplate': [('chain_vest', 1), ('negatron_cloak', 1), ('cloth_armor', 1)],
    'guardian_wing': [('chain_vest', 1), ('spectres_cowl', 1), ('ender_guardian_heart', 1)],
    'rocketbelt': [('giants_belt', 1), ('kindlegem', 1), ('ruby_crystal', 1)],
    'collectors_pants': [('executioners_calling', 1), ('seekers_armguard', 1), ('cloth_armor', 1)],
    'unending_despair': [('giants_belt', 1), ('spectres_cowl', 1), ('wither_heart', 1)],
    # Off-hand
    'zonias_hourglass': [('seekers_armguard', 1), ('kindlegem', 1), ('netherite_monstrosity_heart', 1)],
    'steraks_harness': [('giants_belt', 1), ('vampiric_scepter', 1), ('ender_golem_heart', 1)],
    # Boots: never a heart. Four can be made from Earth alone.
    'ninja_tabi': [('basic_boots', 1), ('cloth_armor', 1)],
    'mercury_treads': [('basic_boots', 1), ('null_magic_mantle', 1)],
    'swifty': [('basic_boots', 1), ('dagger', 1)],
    'berserkers_greaves': [('basic_boots', 1), ('dagger', 2)],
    'wizards_agony': [('basic_boots', 1), (HE, 3)],
    'tasted_blood': [('basic_boots', 1), (mc('ghast_tear'), 2)],
}

DISPLAY = {
    'veigos_blade': None,  # existing items keep their existing names
}

# ---------------------------------------------------------------------------------------------
# Writing
# ---------------------------------------------------------------------------------------------

def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write('\n')


def ingredient(spec):
    return {'tag': spec[1:]} if spec.startswith('#') else {'item': spec}


def recipe(result, parts):
    ingredients = []
    for spec, count in parts:
        ingredients += [ingredient(spec)] * count
    assert len(ingredients) <= 9, (result, len(ingredients))
    return {'type': 'minecraft:crafting_shapeless', 'category': 'equipment',
            'ingredients': ingredients, 'result': {'id': ours(result), 'count': 1}}


def lang_entries():
    out = {}
    for name, v in {**BASICS, **EPICS}.items():
        out['item.ascension_combat.' + name] = v[0]
    for name, v in HEARTS.items():
        out['item.ascension_combat.' + name] = v[0]
    return out


def main():
    mdl = os.path.join(COMBAT, 'assets', 'ascension_combat', 'models', 'item')
    # Not a folder called `build`: .gitignore skips those (Gradle's output), and these recipes were once lost that way.
    rec = os.path.join(COMBAT, 'data', 'ascension_combat', 'recipe', 'build_path')
    os.makedirs(mdl, exist_ok=True)

    components = {**BASICS, **EPICS}
    for name, (_, parts) in components.items():
        write_json(os.path.join(rec, name + '.json'), recipe(name, parts))
    for name in list(components) + list(HEARTS):
        write_json(os.path.join(mdl, name + '.json'),
                   {'parent': 'minecraft:item/generated', 'textures': {'layer0': 'ascension_combat:item/' + name}})

    known = set(components) | set(HEARTS)
    for name, parts in LEGENDARIES.items():
        resolved = []
        for spec, count in parts:
            resolved.append((ours(spec) if spec in known else spec, count))
        write_json(os.path.join(rec, name + '.json'), recipe(name, resolved))

    # Heart drops. One heart per kill, only when a player did it.
    def heart_table(name):
        return {'type': 'minecraft:entity', 'pools': [{
            'rolls': 1,
            'entries': [{'type': 'minecraft:item', 'name': ours(name)}],
            'conditions': [{'condition': 'minecraft:killed_by_player'}]}]}

    def modifier(table_id, loot_id, conditions=None):
        data = {'type': 'neoforge:add_table',
                'conditions': [{'condition': 'neoforge:loot_table_id', 'loot_table_id': loot_id}],
                'table': table_id}
        if conditions:
            data = {'neoforge:conditions': conditions, **data}
        return data

    combat_data = os.path.join(COMBAT, 'data', 'ascension_combat')
    cata_data = os.path.join(CATA, 'data', 'ascension_compat_cataclysm')
    for name, (_, loot_id) in HEARTS.items():
        if name in CATACLYSM_HEARTS:
            write_json(os.path.join(cata_data, 'loot_table', 'entities', name + '.json'), heart_table(name))
            write_json(os.path.join(cata_data, 'loot_modifiers', name + '.json'),
                       modifier('ascension_compat_cataclysm:entities/' + name, loot_id,
                                [{'type': 'neoforge:mod_loaded', 'modid': 'ascension_combat'}]))
        else:
            write_json(os.path.join(combat_data, 'loot_table', 'entities', name + '.json'), heart_table(name))
            write_json(os.path.join(combat_data, 'loot_modifiers', name + '.json'),
                       modifier('ascension_combat:entities/' + name, loot_id))

    # Global loot modifier lists: add ours, keep what is there.
    def merge_entries(path, ids):
        with open(path, encoding='utf-8') as f:
            data = json.load(f)
        for i in ids:
            if i not in data['entries']:
                data['entries'].append(i)
        write_json(path, data)

    merge_entries(os.path.join(COMBAT, 'data', 'neoforge', 'loot_modifiers', 'global_loot_modifiers.json'),
                  ['ascension_combat:' + n for n in HEARTS if n not in CATACLYSM_HEARTS])
    merge_entries(os.path.join(CATA, 'data', 'neoforge', 'loot_modifiers', 'global_loot_modifiers.json'),
                  ['ascension_compat_cataclysm:' + n for n in CATACLYSM_HEARTS])

    # Names: add what is missing, never touch what is there.
    lang_path = os.path.join(COMBAT, 'assets', 'ascension_combat', 'lang', 'en_us.json')
    with open(lang_path, encoding='utf-8') as f:
        lang = json.load(f)
    for k, v in lang_entries().items():
        lang.setdefault(k, v)
    write_json(lang_path, lang)

    print('wrote %d components, %d hearts, %d legendary recipes' % (len(components), len(HEARTS), len(LEGENDARIES)))


if __name__ == '__main__':
    main()
