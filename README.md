# MineFruit

![MineFruit logo: a bitten purple fruit with glowing eyes next to the name of the mod](https://github.com/chocodev11/MineFruit/raw/main/docs/banner.png)

![Minecraft 1.21.1](https://img.shields.io/badge/Minecraft-1.21.1-3C8527)
![Fabric](https://img.shields.io/badge/loader-Fabric-DBB69B)
![NeoForge](https://img.shields.io/badge/loader-NeoForge-F16436)
![Java 21](https://img.shields.io/badge/Java-21-437291)
[![MIT license](https://img.shields.io/badge/license-MIT-7A2FD0)](LICENSE)

A mod with 41 fruit powers, beast forms, fighting styles, swords and bosses in vanilla structures.

Hold a fruit and you have its five skills. Everything is found, fought for, traded or crafted in a normal survival world, and your level grows with the vanilla experience you already collect. It works in singleplayer and multiplayer.

[![Watch the MineFruit trailer on YouTube](https://img.youtube.com/vi/YxT84ySJCJ0/maxresdefault.jpg)](https://youtu.be/YxT84ySJCJ0)

| | |
|---|---|
| ![Ice Fruit skills with the skill list on screen](https://github.com/chocodev11/MineFruit/raw/main/docs/ice_hud.jpg) | ![Gravity Fruit pulling a meteor from the sky](https://github.com/chocodev11/MineFruit/raw/main/docs/gravity.jpg) |
| ![The Cinder Admiral erupting in a Nether Fortress](https://github.com/chocodev11/MineFruit/raw/main/docs/cinder_admiral.jpg) | ![Flying over the sea with the wings of the Flame Fruit](https://github.com/chocodev11/MineFruit/raw/main/docs/flame_flight.jpg) |

*Recorded in game with the Complementary Reimagined shader pack, which is not part of the mod.*

## Table of Contents

- [Features](#features)
- [Install](#install)
- [Usage](#usage)
  - [Controls](#controls)
  - [Bosses](#bosses)
- [For server owners](#for-server-owners)
  - [Configuration](#configuration)
  - [Commands](#commands)
- [Building from source](#building-from-source)
- [Credits](#credits)
- [Contributing](#contributing)
- [License](#license)

## Features

- **41 fruits in five rarities.** Each has five skills and its own left click combo. Some also give a passive trait, such as walking on water, climbing walls or taking no fall damage.
- **10 beast forms.** Dragon, Kitsune, Venom, Phoenix, T-Rex, Tiger, Yeti, Mammoth, Eagle and Buddha replace your body and your attacks. The dragon has a western and an eastern shape.
- **The curse of the sea.** With a fruit in your hand or in beast form you sink and drown in deep water at once. Put the fruit away before you go in, or take a boat.
- **12 fighting styles.** Fight with an empty hand and unlock stronger styles by training the ones before them.
- **12 swords.** Each has two or three skills. They work with vanilla combat and support Better Combat.
- **11 bosses.** Each guards one kind of vanilla structure and an arena of its own, and gains health for every extra player nearby. Everybody who deals at least 10% of the damage gets loot.
- **Awakening.** Bring a fruit and enough Fruit Fragments to the Awakening Altar to upgrade its skills. 12 fruits can be awakened.
- **Auras and movement.** Dodge hits, strike harder, burst with raw will and jump in mid-air. Dash is available from the start.
- **Levels and stats.** Collecting vanilla experience also raises your MineFruit level, up to 300. Your vanilla experience is not spent.
- **Femme Saoule.** Every new village has her tavern. She remembers you in all of them and sells Oblivion Wine, which gives all spent stat points back.
- **Bounty.** Defeating players and bosses raises your bounty and rank. Repeated kills of the same player pay less and less.
- **PvP.** Skills hit players for less than bosses, armor counts and a hit stuns for a moment, so fights are about combos. Leaving in the middle of a fight costs bounty.

## Install

1. Install Fabric Loader or NeoForge for Minecraft 1.21.1.
2. Download MineFruit for your loader and the required mods from the table below.
3. Put all `.jar` files into the `mods` folder of **both the client and the server**.

| | Fabric | NeoForge |
|---|---|---|
| Loader version | 0.17.2 or newer | 21.1 or newer |
| [Fabric API](https://modrinth.com/mod/fabric-api) | required | not needed |
| [Architectury API](https://modrinth.com/mod/architectury-api) | 13.0.12 or newer | 13.0.12 or newer |
| [GeckoLib](https://modrinth.com/mod/geckolib) | 4.8 or newer | 4.8 or newer |
| [Better Combat](https://modrinth.com/mod/better-combat) | optional | optional |
| [Small Ships](https://modrinth.com/mod/small-ships) | optional | optional |

Small Ships adds sailing ships with cannons. It fits well because fruit users cannot swim, and nobody on board is touched by the curse of the sea.

Fabric clients can only join Fabric servers, and NeoForge clients only NeoForge servers.

## Usage

1. **Find a fruit.** Every 30 minutes a glowing fruit can appear 64 to 256 blocks from a player in the Overworld, and the chat announces it. Structure chests and bosses hold them too, farmers and clerics sell a few, and every Wandering Trader offers Mystery Fruits.
2. **Hold it and fight.** Skills are on `Z` `X` `C` `V` `R`. Damage dealt with a fruit or sword raises its mastery, which unlocks the later skills.
3. **Spend your points.** Press `K` to put level points into Melee, Defense, Sword, Ranged or Fruit.
4. **Go after a boss.** The Temple Ape Warlord in a Jungle Temple is the weakest one.

Item tooltips list where each fruit, sword and scroll comes from. Creative mode unlocks everything for testing and gives your survival progress back when you leave it.

### Controls

| Key | Action |
|---|---|
| `Z` `X` `C` `V` `R` | Skills of the held fruit or sword, or of your fighting style with an empty hand |
| Left click | Combo attacks. Sneak and click to mine as usual |
| `Q` | Dash. Sneak + `Q`, or `Q` with any other item in hand, still drops the item |
| Jump in mid-air | Sky Jump, once learned from a manual |
| `G` | Ironward Aura: 25 / 50 / 75% more damage by tier, and your melee hits reach elemental fruit users. It turns your arms, then your weapon and at the last tier all of you into black metal, in one of eight colors from the aura tab of the menu. The last tier comes on with a burst of flames and keeps burning low around you. A beast form grows plates and horns of armor instead |
| `H` | Farsight Aura: a wave runs out from you and shows everybody within 32 blocks through walls, enemies in red and all others in blue, while the world around them loses some of its color. It also dodges 3, 4 or 5 attacks every 30 seconds by tier, and the dots in the HUD show how many are left |
| `B` | Sovereign Aura: weakens everything around you and doubles your damage for 5 seconds |
| `K` | Menu with stats, styles, auras, the bounty ranking and your PvP switch |
| `Left Alt` | Lock the follow camera, hold and scroll to zoom |

Keys can be changed in the controls menu of Minecraft. Dash and Sky Jump use hunger, skills do not.

### Bosses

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

Every boss also has an arena, a building in the style of its structure with a hall made for the fight and a treasury behind it. Arenas are structures of their own, so they still generate when another mod changes or removes the vanilla ones. `/locate structure minefruit:end_arena` finds the nearest, the others are `jungle`, `outpost`, `igloo`, `monument`, `shipwreck`, `fortress`, `bastion`, `stronghold`, `ancient` and `trial` with the same ending.

The four strongest break their hall during the fight. Below half health the ceiling comes down in lumps, each with a red mark on the floor first. Below a quarter the halls of Iron Gaoler, Gravetide Reaper and Sentinel Prime cave in, and Void Regent carries everybody up through the roof and slams them back onto what is left: the open floor, two trees and the moon. Only blocks of the hall break, chests stay, and everything is repaired once the boss is gone and no player is within 48 blocks.

A boss returns to its structure one hour after it last appeared.

## For server owners

### Configuration

The file `config/minefruit.json` is created on first start.

| Setting | Default | Meaning |
|---|---|---|
| `maxLevel` | 300 | Highest MineFruit level |
| `statPointsPerLevel` | 3 | Stat points for each level |
| `xpRatio` | 1.0 | MineFruit experience for each point of vanilla experience |
| `naturalSpawnIntervalMinutes` | 30 | Minutes between wild fruits |
| `maxActiveNaturalFruits` | 3 | Wild fruits that can exist at once |
| `naturalFruitDespawnTicks` | 24000 | How long a wild fruit stays |
| `announceNaturalSpawnCoords` | false | Show the coordinates of a wild fruit in chat |
| `bossRespawnTicks` | 72000 | Time until a boss returns, only for bosses without their own `respawnTicks`. The 11 built-in bosses all set it in their files |
| `bossBreaksArena` | true | The strongest bosses break the blocks of their hall. With false, or with the game rule `mobGriefing` off, only the effects and the damage remain |
| `fruitsDrown` | true | Players with a fruit in their hand or in beast form sink and drown in deep water |
| `disableBetterCombatInForm` | true | No sword skills while in beast form |
| `bountyRanks` | 6 ranks | Names of the ranks and the bounty they need |
| `pvpSkillDamage` | 0.35 | Share of its damage a skill does to other players |
| `pvpArmorPierce` | 0.3 | Share of a skill hit on a player that armor and Protection do not reduce |
| `pvpSwordDamage` | 0.75 | Like `pvpSkillDamage`, for plain hits with a sword of the mod |
| `pvpStatBonus` | 0.25 | How much of the damage bonus from stats, auras and forms counts against players |
| `pvpStunSeconds` | 0.5 | Stun after a skill hits a player, twice as long for freezing skills. 0 turns it off |
| `combatTagSeconds` | 15 | How long a fight lasts after the last hit. Leaving, falling or burning in that time counts as a kill for the last attacker. 0 turns it off |
| `allowPvpToggle` | true | Players can switch PvP off for themselves in the menu |
| `followCamera`, `cameraDistance` | true, 5.0 | Client: third person camera |
| `hudX`, `hudY` | 6, 6 | Client: position of the player card |

Skills, bosses, styles and loot are JSON files under `data/minefruit`, so a data pack can rebalance them. `stunSeconds` in the parameters of a skill sets its own stun.

### Commands

| Command | Permission | Effect |
|---|---|---|
| `/bounty me` | everyone | Shows your rank and bounty |
| `/bounty top` | everyone | Shows the ten highest bounties |
| `/bounty set <player> <amount>` | level 2 | Sets a bounty |
| `/bounty reset <player>` | level 2 | Clears a bounty |
| `/safezone add <radius>` | level 2 | Makes a round area without PvP around you, from bedrock to sky |
| `/safezone remove` | level 2 | Removes the safe zones you stand in |
| `/safezone list` | level 2 | Lists all safe zones |

## Building from source

You need JDK 21.

```sh
./gradlew build
```

The jars are written to `fabric/build/libs` and `neoforge/build/libs`.

## Credits

- [Architectury API](https://github.com/architectury/architectury-api) for running on both loaders.
- [GeckoLib](https://github.com/bernie-g/geckolib) for playing the animations.
- [Be Vietnam Pro](https://github.com/bettergui/BeVietnamPro), the font of the interface, under the SIL Open Font License 1.1.
- The Femme Saoule model is by 流风LF & Wone_J, MMixelArt, under [CC BY-NC-SA 4.0](docs/femme_saoule_license.md).
- The other models were built with parts of [3dixel](https://github.com/mankidev/3dixel) (MIT) and [ysm-ai-engine](https://github.com/chenx5452321/ysm-ai-engine) (Beerware).
- Generative AI (Claude) was used to make this mod, including code, art and text.

MineFruit is a fan project inspired by Blox Fruits. It is not affiliated with or endorsed by its developers, Roblox, Mojang or Microsoft.

## Contributing

Report bugs and ideas in the [issue tracker](https://github.com/chocodev11/MineFruit/issues). For a bug, name the MineFruit version, the loader and your mod list, and attach `logs/latest.log` or the crash report.

Pull requests are welcome. Before you send one, make sure that `./gradlew build` passes, and that new in-game text is added to both `en_us` and `vi_vn`.

## License

[MIT](LICENSE) © 2026 MineFruit, except the [Femme Saoule model](docs/femme_saoule_license.md), which is CC BY-NC-SA 4.0 and not for commercial use.
