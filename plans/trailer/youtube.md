# The teaser on YouTube (2026-12-15)

What to paste when Sanchit uploads `Project Ascension - Teaser.mp4` (cut 4, `tools/trailer/teaser.py`). Claude drafts;
Sanchit uploads from his own account. Words in [brackets] are his to fill in.

## Files (in Downloads)

| File | What |
|---|---|
| `Project Ascension - Teaser.mp4` | the video, 74 s, 1080p60, H.264, AAC 320k |
| `Project Ascension - Thumbnail 1 (Earth to Moon).jpg` | 1280 x 720: the ship lifting off the desert, a diagonal seam, the ship flying at the Moon (recommended) |
| `Project Ascension - Thumbnail 2 (liftoff).jpg` | the ship lifting off the desert, the mesa behind it |
| `Project Ascension - Thumbnail 3 (fight to Moon).jpg` | the fight with pillagers and a ravager, then the ship at the Moon |

Drawn by `python tools/trailer/thumbnails.py` from real frames of the takes (the starfield behind the Moon is seeded, our
own), in our own type (Barlow, OFL), subtitle "MINECRAFT SPACE MODPACK". The first try (the Dragon) was dropped by
Sanchit: it did not say Minecraft enough. Under 2 MB, as YouTube asks. YouTube's "Test & Compare" can run all three
against each other and keep the one that gets the most watch time.

## Title (pick one, under 100 characters)

1. **Project Ascension | Teaser: Build a Ship, Leave Earth, Fight Across Four Worlds** (recommended: says what it is)
2. Project Ascension | Official Teaser (Minecraft Space Modpack, Alpha Out Now)
3. Every Portal Is Dead. | Project Ascension Teaser

"Minecraft" is fine in a title or description as a description of the game; Mojang's guidelines ask only that it is
not presented as official, which the disclaimer below covers.

## Description

```
Minecraft space modpack teaser: build a Create spaceship, fly to the Moon, fight bosses across four worlds. Project Ascension alpha is out now for Minecraft 1.21.1 (NeoForge).

Every portal is dead. Build a ship and find out why.

Project Ascension is a Minecraft modpack built on mods we write ourselves: survive on Earth, build an engineered ship with Create Aeronautics, fly it into space and land on other worlds: the Moon, a Nether opened to the sky, and an asteroid belt where the Ender Dragon waits. RPG gear, skill trees, runes and boss fights along the way. The alpha is out for testing.

▶ Download the modpack (CurseForge): [link]
▶ Join the server / Discord: [link]

Every shot is real gameplay from the alpha, filmed in-game with optional shaders.

Made with:
• Create and Create Aeronautics (the ships), Create Propulsion (the thrusters)
• L_Ender's Cataclysm (the Netherite Monstrosity)
• Shaders shown: Complementary Shaders: Reimagined by EminGT, with Euphoria Patches by SpacEagle17, on Iris
• Music: "Ascension" by [Sanchit], made with Suno

Not an official Minecraft product. Not approved by or associated with Mojang or Microsoft.

#Minecraft #Modpack #MinecraftModded #CreateMod #Space
```

Why the first line reads like that: YouTube shows only the first 100 to 150 characters of a description in search
results and above "Show more", and weighs those words most. They carry the terms people search for (Minecraft, space
modpack, Create, spaceship, Moon, bosses, 1.21.1, NeoForge); the story line follows.

## Tags (studio.youtube.com > Content > the video > Details > "Show more" at the bottom > Tags)

minecraft modpack, minecraft space modpack, minecraft mods 1.21.1, neoforge modpack, create mod, create aeronautics,
minecraft spaceship, minecraft moon, minecraft rpg modpack, cataclysm mod, minecraft teaser, project ascension

## Upload settings

- **Category:** Gaming, under the same "Show more" (YouTube never asks for it). Choosing Gaming adds a **Game title**
  box: Minecraft (it links the video to the game's page). Studio > Settings > Upload defaults presets these for later uploads.
- **Audience:** not made for kids (it shows combat and bosses).
- **Altered or synthetic content:** answer **Yes** for the music if YouTube asks about AI-generated sound; the footage is
  real gameplay, not altered. (YouTube asks this of realistic synthetic media; disclosing a Suno track is the safe side.)
- **Visibility:** Unlisted first; watch it once on YouTube (the processed HD version appears a few minutes after SD),
  then Public. A Premiere is an option if friends should watch together.
- **End screen:** a subscribe element and, once the CurseForge page is up, a link card (needs a verified channel and
  the link added under "associated website" if YouTube offers it).
- **Upload resolution:** this 1080p file is fine. For YouTube's better encoder, export the Resolve timeline
  (`build/trailer/teaser/teaser.fcpxml`) at 3840 x 2160 (`plans/trailer/resolve-edit.md`, step 4) and upload that.

## Before going public

- **The song's licence:** Suno grants commercial use (which a monetised YouTube video is) only to tracks made on a paid
  plan. If "Ascension" was made on the free plan, either do not monetise, or re-make it on a paid plan. Content ID can
  also flag Suno tracks that resemble others; if a claim appears, it can be disputed with the Suno receipt.
- **The links:** the CurseForge page and the server or Discord link go in before Public.
- **The lore:** the title, the description and the three lines in the video use no guarded word
  (`pack/quests/guarded-words.txt`), and none of them explains the mystery.
