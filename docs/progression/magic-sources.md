# Magic sources

Sanchit, 2026-10-22: "we have a big thriving system for Magic Resist and Magic Penetration and everything, we need more sources
of magic damage." Chosen scope: **more items and enchantments, and more magic mobs and bosses.** Branch `magic-sources`.

## Where magic damage came from before

Items: Darken Blade, Ragefang, Heartwood of Pallas, Divine Sunderer (half), Unending Despair, Test Magic Blade (dev).
Runes: Starfall, Arc, Brace. Enchantment: Sweeping Edge (extra targets, added 2026-10-22). Vanilla: blasts, fire, lightning, potions,
Evoker fangs, guardian beams, Wither, dragon breath, sonic boom. Cataclysm: see `damage-kinds.md`.

## Added 2026-10-22 (built, compiled, **not yet proved on a server or seen in a client**)

| What | Does | Numbers (placeholders) |
|---|---|---|
| **Arcane Edge** (enchantment, melee weapons, I-III) | each melee hit adds magic damage | `level x (4 + 12% of Magic Power)` (of Attack Damage until 2026-12-24) |
| **Aether Tip** (enchantment, bows and crossbows, I-III) | each arrow that hits adds magic damage (level read from the weapon that fired it) | same |
| **Spellpiercing** (enchantment, weapons, I-III) | your magic damage ignores part of the target's Magic Resist (plain data: Magic Penetration) | +5% a level |
| **Shulker bullets** | now a magic attack (the levitation bolt), so Magic Resist answers it | tag entry |

Arcane Edge and Aether Tip add to the hit that is landing (`MagicDamage.apply`), so invulnerability frames cannot swallow them and the
Aetherwright runes (Slow Burn's growth, Siphon) count them. `damage-checks` has a check for Arcane Edge; Aether
Tip has none yet (an arrow needs a stand-in shooter).

## Still to decide (the bigger half of what Sanchit asked)

**Settled 2026-12-24 (ADR-0044): magic has a stat, Magic Power, and five items carry it** (`item-stats.md` section 3). What follows was written before that.

- **Items:** which of the 26 give magic damage or Magic Penetration. Today only one item (Wizard's Agony) gives Magic Penetration, and
  only five deal magic. The balance tools (`tools/check-balance.py`, `time-to-kill.py`) hold item numbers, so each change needs a
  deliberate retune. Candidates: Magic Penetration on Darken Blade, Heartwood, Ragefang and Unending Despair; a magic on-hit for one
  more weapon of each kind (a bow, an axe).
- **Mobs and bosses:** which of a boss's attacks are magic. Cataclysm's four are sorted; the Ender Dragon's breath is magic and its
  wings physical. The Moon, the Nether and the End have no custom mobs of ours yet; every magic attacker beyond the lists above needs
  a mob or an attack to exist first.

## Enchantment rules, 2026-10-22 (Sanchit)

- **Exclusive sets:** Keen Edge now goes with Sharpness (it gives Lethality, Sharpness Attack Damage; they complement). Warding is still
  exclusive with Protection. Arcane Edge, Spellpiercing and every other enchantment of ours exclude nothing.
- **Limit:** 6 enchantments on an ordinary item, 7 on a legendary one (`EnchantmentLimits`). The anvil gives no result when a combine
  would add a new enchantment past it; raising a level is always allowed. Books, commands and creative are not limited.
- **Richer table:** after vanilla's roll the table adds extra enchantments the item can take and that fit (75% for a first, 15% less
  for each further), up to the limit. Placeholders. **Proved:** the compatibility and the anvil limit (damage-checks, 296 checks). **Not
  proved:** the table's extra rolls (needs the enchanting menu in a client).
- **Library (not built):** see the question to Sanchit.

## The Enchantment Library (built 2026-10-22, redrawn 2026-12-24)

A block (`ascension_combat:enchantment_library`; recipe: 4 obsidian... see `recipe/enchantment_library.json`: obsidian, book, lapis block,
bookshelf). Right-click: put enchanted books in the first slot and they join the library at once (copies add up to higher levels, below). The list on the left shows what it holds; click enchantments to pick a combination
(they must be compatible with each other, at most 6), put a blank book in the middle slot and press Take: the book appears in the third
slot and costs experience levels equal to the sum of the picked levels. Taking never uses the library up. Breaking the block returns
its contents as enchanted books, the copies on the way to the next level among them. No packets of our own: contents and picks travel as menu data slots, clicks
as vanilla menu-button presses. `damage-checks` proves put-in, joining, compatibility, cost and the result (311 checks, 0 failures);
the rules are untouched by the redrawing.

**Experience (2026-12-26).** The library also keeps experience, for everybody who uses it. A field at the top of its page takes a number of levels (typed, or scrolled; empty is all); **Put in** and **Take out** move that
many, and say before the press from which level to which it goes and how many points that is. Sanchit: "multiple people can store their levels into it together", "add specific levels and take specific levels", and stored
"as a XP, not just a plain level number". So it is one pool of points for each library block (`StoredExperience`, at most 1,073,741,823): ten levels put in at level 40 are 1,525 points, ten at level 10 are 160. A number of
levels moves the player that many levels with the bar as full as it was, as the game's own prices do. Asked for more than there is, it gives what there is. The press is the menu's own button press, with the number of levels
in the button's number, so there is no packet of ours; the server decides. The levels are set and not given, or the Scholar rune would add its share on every trip. The pool goes with the block when it is picked up.
Sanchit had first looked for a way to make Sophisticated Storage's Experience Pump, which has no recipe and needs a Tank Upgrade that only Sophisticated Backpacks has; `ascension-compat-jei` leaves its three pumps out
of the recipe list as long as that mod is missing.

**Copies (2026-12-26).** Sanchit: rolling books at the table gives many twice, so "if we add twice the sharpness 3, it becomes sharpness 4, or if we add a lot of small sharpnesses at some point, it becomes ... the higher
level", and past the highest level "convert that enchantment into experience of that book's worth". Before, only two books of exactly the stored level joined; a lower one was swallowed. Now every book counts, by the anvil's own measure:
a level is worth two of the one below (`LibraryStore`, counted in books of level I), so a Sharpness V is two IV, or four III, or sixteen I. A thin line under a name shows how far it is, the hint in numbers.
- **Past the highest level** a book becomes experience in the shared pool: twice the enchanting power its enchantment needs (`StoredExperience.ofBook`; a grindstone gives half to all of that power). Sharpness V is 90 points, Mending 50. Curses are
  worth nothing. A book that raised no level comes back blank, for the next roll.
- **No experience out of nothing.** Taking a book out never uses the library up, so a book it wrote carries a mark (`ascension_combat:library_copy`, a line in its hint says so): put into a library it can teach a higher level, as before, and never
  counts as a copy or as experience. And the table takes more than its books give back at every power: `EnchantChecks` rolls 400 books at each of eleven powers.
- The page says what the last book did, for four seconds, where "Copies add up to higher levels" stands otherwise.
- Saved beside the levels (`LibrarySpare`), so a library from 1.0 goes on as it is.

**The page (2026-12-24).** A hall of books in a brass frame, in the style of the rune page (`docs/technical/rune-system.md` section 10,
"Drawn smooth"). On the left everything stored, with a tick on what is picked; what does not go with the picks is dim. On the right, from
top to bottom: the place for enchanted books, the picks for the new book, then blank book, cost and finished book in a row, with Take beside
them. A line under it says what is still missing: a blank book, or levels. `LibraryScreen` holds the page, `SmoothLibraryPage` draws it.
Drawing it takes 1.13 ms a frame with 18 items in it, where the old page took 1.70; without items 0.28 and 0.97. Seen on a dedicated server too.

![The library's page](../../design/smooth-screens/in-game/library-picked.jpg)

**The block (2026-12-24).** A walnut bookcase with four open sides on a dark stone foot: standing books that stick out by different amounts, one
leaning, one glowing spine to a side, and a book lying open in the lid. `tools/generate-library-art.py` writes its model and pictures. Its glow
is one small animated picture, not light: the block still gives off none. Where two libraries touch, the sides between them are not drawn. Now and
then a glyph drifts down into the open book.

![The library's block](../../design/smooth-screens/in-game/block-near.jpg)

**What it costs** (dev client, 2026-12-24): a floor of 1,596 libraries drew in 7.79 ms a frame, the same floor of Minecraft's bookshelves in
8.04 ms. The old plain cube was level with bookshelves too (8.79 and 8.71 ms, in an earlier run).
