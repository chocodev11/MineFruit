**Hold a fruit, gain its power. Master it, and become the beast.**

MineFruit adds 41 fruits that each carry five active skills, along with fighting styles, auras, swords and eleven bosses that live in vanilla structures. Everything is found, fought for, traded or crafted in a normal survival world, and your progress grows from the vanilla experience you already collect.

## What it adds

- **41 fruits in five rarities**, each with five skills, a left click combo and its own effects
- **10 beast forms**: Dragon, Kitsune, Venom, Phoenix, T-Rex, Tiger, Yeti, Mammoth, Eagle and Buddha
- **12 fighting styles** for the empty hand, unlocked by training the ones before them
- **12 swords** with two or three skills each, with support for Better Combat
- **11 bosses** in vanilla structures and in arenas of their own, from the Jungle Temple to the End City. The four strongest bring theirs down during the fight
- **Awakening** for 12 fruits at an altar, paid with Fruit Fragments
- **Auras, dash and sky jump** for dodging, harder hits and movement
- **Levels and stats** that grow with vanilla experience without spending it
- **A bounty system** with ranks and a leaderboard for multiplayer
- **The curse of the sea**: with a fruit in your hand you sink and drown in deep water, so take a boat

## Why play it

You do not need a new dimension, a shop or a quest line. A glowing fruit may drop near you while you build, a Jungle Temple now has an owner, and a stack of emeralds buys a gamble from the Wandering Trader. Every fruit plays differently, and every skill is aimed and timed by you.

## Before you download

- Requires **Architectury API** and **GeckoLib**. The Fabric version also needs **Fabric API**.
- Install it on the client **and** on the server. Fabric and NeoForge players cannot join each other.
- Works well with [Small Ships](https://modrinth.com/mod/small-ships): fruit users cannot swim, but they are safe on board.
- This is an early version. Back up your world, and expect balance changes.
- **Photosensitivity warning:** many skills use bright flashes and fast moving light.

## Getting started

1. **Find a fruit.** Every 30 minutes one can appear near a player in the Overworld, and the chat announces it. Chests, bosses, villagers and Wandering Traders have them too.
2. **Hold it and fight.** Damage raises its mastery, which unlocks the later skills.
3. **Press K** to spend the points you get for each level.
4. **Go after a boss.** The Temple Ape Warlord in a Jungle Temple is the weakest one.

Item tooltips tell you where each fruit, sword and scroll comes from.

| Key | Action |
|---|---|
| Z X C V R | Skills |
| Left click | Combo attacks (sneak and click to mine) |
| Q | Dash (sneak + Q drops the item) |
| G / H / B | Ironward, Farsight and Sovereign Aura |
| K | Menu |
| Left Alt | Lock the camera, hold and scroll to zoom |

All keys can be changed in the controls menu.

<details>
<summary>Bosses and where they live</summary>

| Boss | Structure | Health |
|---|---|---|
| Temple Ape Warlord | Jungle Temple | 220 |
| Jester Raider | Pillager Outpost | 260 |
| Frost Brute | Igloo | 280 |
| Deep Tidelord | Ocean Monument | 360 |
| Wreckbound Captain | Shipwreck | 420 |
| Cinder Admiral | Nether Fortress | 500 |
| Duke Plume | Bastion Remnant | 580 |
| Iron Gaoler | Stronghold | 640 |
| Gravetide Reaper | Ancient City | 780 |
| Sentinel Prime | Trial Chambers | 840 |
| Void Regent | End City | 1200 |

Bosses gain health for every extra player nearby. Everybody who deals at least 10% of the damage gets loot. A boss returns one hour after it last appeared.

</details>

<details>
<summary>For server owners</summary>

Level cap, experience rate, fruit spawns and bounty ranks are set in `config/minefruit.json`. Skills, bosses and their respawn time, styles and loot are JSON files that a data pack can change. PvP damage, stuns and the combat timer are in the same config, and players can switch PvP off for themselves unless you forbid it. Operators can use `/bounty set`, `/bounty reset` and `/safezone add <radius>`.

</details>

## Credits

The interface uses the font Be Vietnam Pro (SIL Open Font License 1.1). Animations are played by GeckoLib. The Femme Saoule model is by 流风LF & Wone_J, MMixelArt (CC BY-NC-SA 4.0).

**Use of AI:** generative AI (Claude) was used to make this mod, including code, art and text, and to write this page.

MineFruit is a fan project inspired by Blox Fruits. It is not affiliated with or endorsed by its developers, Roblox, Mojang or Microsoft.
