# Curios slots: an audit (2026-12-15)

Sanchit asked which Curios slots the pack has, what could go in them, what to remove, and what we have not used yet.
This is a read of the jars in the Ascension Dev instance (Curios 9.5.1) and of our own data. **Nothing was changed
by the audit**; the decisions it ends with are Sanchit's. [`curios-slots.md`](curios-slots.md) is the build record of our two slots.

## 1. What a player has today

Curios 9.5.1 defines ten slot types (`back`, `belt`, `body`, `bracelet`, `charm`, `curio`, `hands`, `head`, `necklace`, `ring`) and
**assigns none of them to the player**. A slot exists on the player only when some mod's `curios/entities/*.json` names it. A slot with no
`size` in its file is size 1.

| Slot | Size | Who put it on the player | What can be worn there | Verdict |
|---|---|---|---|---|
| `ascension_tank` | 1 | us (`ascension-compat-curios`) | oxygen tank, helium tank | **Keep.** The whole air system leans on it. |
| `ascension_relic` | 1 | us | Zonia's Hourglass, Sterak's Harness | **Keep, and grow it** (section 3). Two items is a thin slot. |
| `back` | 1 | Icarus, Traveler's Backpack | 44 backpack items; Icarus wings | **Contested** (section 2.1). |
| `head` | 1 | Create | Create goggles; Aeronautics' aviator goggles (ours adds them); Cataclysm's three skulls and heads | Keep. Cheap and harmless. |
| `belt` | 1 | Tom's Storage | the wireless terminal | Keep. Nothing of ours uses it (section 3.4). |

Not on the player, on purpose: Cataclysm's own `necklace`, `rings` (2), `waist`, `talisman` (size **0**, so it could never hold anything), `hands`
(2) and `feet`. `ascension-compat-cataclysm` empties Cataclysm's `curios/entities/slots.json` (2026-10-22, "only slots we have a use for"). The
thirteen Cataclysm curios (Vitality Ankh, Berserker's Soul Amulet, Ring of the Grudged, Belt of the Beginner, Belt of the Monstrosity,
Unbreakable Skull, Sticky Gloves, Blazing Grips, Chitin Claw, Sturdy Boots, and the head items) are therefore **loot that cannot be worn**, except the
head ones. That is the biggest finding of this audit: it is a decision to revisit, not a bug.

Curios' own `ring`, `charm`, `bracelet`, `body`, `curio` and `necklace` slots exist as definitions but nothing wears into them. Nothing in the pack
needs them today.

**Death:** `keepCurios = "DEFAULT"` in `curios-server.toml`, so Curios items follow the `keepInventory` rule like everything else. GraveStone has no Curios code of
its own; whether it catches Curios drops (they come out through the normal drop event, so probably) is **not verified**. The client checklist in
`curios-slots.md` (item 6) covers dying with and without Soulbound; add GraveStone to that run.

## 2. Problems

1. **`back` is one slot and two mods want it.** A Traveler's Backpack and Icarus' wings cannot be worn together. With Cloudstep now
   in the Aetherwright page, wings also switch the double jump off (it is blocked while wings are worn), so the choice is real: backpack, or wings, or neither and a double jump.
   That may be good design (a trade-off) or an annoyance; it is worth deciding on purpose and not by accident. A second `back` slot is one data change.
2. **The Cataclysm curios are dead loot** (above). Their slot names are also non-standard (`rings`, `waist`, `talisman`, `feet`), so even
   restoring them keeps a private vocabulary that no other mod shares.
3. **`talisman` is size 0** in Cataclysm 3.33's own data. If it is ever restored it holds nothing until a size is added.
4. **Paragliders has no slot and cannot have one** without a mixin: the glider deploys only from the main hand (it reads the main-hand item, not Curios).
   ADR-0003 allows a mixin in a Tier 2 jar with an ADR. Nothing here needs one.
5. **No empty-slot or tooltip pass.** Our two slots have icons; the Cataclysm and Tom's slots use Curios' defaults. Cosmetic only.

## 3. What we can do with Curios, and have not

Ordered by how much each gives for how little code.

1. **Standard slot names, not private ones.** Curios lets any item join any slot by tagging it `curios:<slot>`. Put Cataclysm's curios in the **standard**
   slots from `ascension-compat-cataclysm`, as data: the ring in `ring`, the amulet and Ankh in `necklace`, both belts in `belt`, the Unbreakable Skull in `charm`,
   gloves in `hands`. (Sturdy Boots has no standard slot; `charm` is the least bad.) Every future mod's curios then work with no
   compat jar. *Data only, about ten tag files, and the slots stay as few as we choose.*
2. **Slots that open with progress, like the rune slots.** Curios slot counts are attributes: `CuriosApi` adds slot-size modifiers. The growth system already says what a
   boss or gate milestone is (`api.growth.GrowthProgress`). A second ring at the first boss, a third at the Wither, a second relic slot at the Dragon, would be a progression track
   that needs no new items and only a small listener in `ascension-compat-curios` (Tier 2, so Tier 1 never learns of Curios). *This is the strongest idea.*
3. **Trinkets from the 23 build-path components.** The components have no stats of their own and exist only to be crafted into the 26 items. A small set of
   ring and charm items, each +one modest stat from the existing stat system, crafted from one component and a material, would give a player who has not yet earned a legendary something
   to wear, and the stat sheet already labels a slot's stats ("Relic slot", through `StatSources`). *New items: Java and art. Needs a number pass with `check-balance.py`.*
4. **A bigger relic slot.** Only two items read `WornStacks` today (Zonia's, Sterak's). The other off-hand-style items could too, and `WornStacks`
   is the one place to say so. Cheap if there are items that want it.
5. **Cosmetic slots.** Curios can add a cosmetic twin to a slot (`add_cosmetic`), so a player can hide a bulky tank or relic. We set `add_cosmetic: false`. Only worth doing
   if the tank gets drawn on the back.
6. **A seat for the lore.** The Observers' relics (the Lunar Archive, the Last Lamp, the Sealers' carvings) could be wearable curios whose only effect is a line in the tablets' voice.
   This is design, not code, and a quiet place for the lore to live.

## 4. Decided (Sanchit, 2026-12-15): none of the four

Asked whether to restore Cataclysm's curios as standard slots, add a second `back` slot, open slots with milestones, or make trinkets from the components, Sanchit
said he wants **none of them**. The slots stay exactly as section 1 lists them (`ascension_tank`, `ascension_relic`, `back`, `head`, `belt`), Cataclysm's curios stay
loot that cannot be worn, and the backpack-or-wings choice on `back` stays. Sections 2 and 3 are kept as the record of what was looked at; do not build from them
without asking again.

Not touched by this audit: any slot's data, the instance's Curios config, ADR-0009 (the worn tank counts as open, a worn tank is not in the carry limit of two).
