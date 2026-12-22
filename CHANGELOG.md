# Changelog

## Unreleased

- Femme Saoule runs a tavern in every newly generated village, remembers you in all of them, and sells Oblivion Wine, which gives all spent stat points back
- Every boss has an arena of its own: a building in the style of its vanilla structure with side rooms, a hall for the fight and a treasury. They also generate when another mod removes the vanilla structures
- The four strongest bosses bring their hall down: below half health the ceiling falls in lumps with a mark on the floor, below a quarter the Void Regent carries everybody out through the roof and throws them back onto the open floor, and the halls underground cave in. The hall is repaired once the fight is over and nobody is near
- The Venom Fruit has a beast form, a giant of living poison with three serpents on its back. It takes the place of Venom Fangs, holding the fruit makes you immune to poison, and its left clicks poison
- The eastern dragon is a new model: a long serpent with a mane of fire and a pearl in its claw, with moves of its own
- The western dragon is a new model too: a heavy green beast with golden plates, a crown of horns and wings of ember that it folds on the ground and beats in the air, with moves of its own
- The Buddha has a new wheel behind its back, with eight spokes that run on as handles, a light in its middle, and it never stops turning
- Fire and eyes of both dragons and the slime of Venom shine in the dark
- With a fruit in your hand or in beast form you sink and drown in deep water at once. `fruitsDrown` in the config turns it off
- Every beast form now moves for all five of its skills instead of two
- PvP balance: skills do 35% and swords of the mod 75% of their damage to players, stats and auras count for less against them, and armor protects from 70% of a skill hit. All of it can be changed in the config
- Skills stun players for half a second, freezing skills for a second, and nobody is stunned twice in a row
- Every hit of a volley counts against players instead of being lost to the half second of safety after a hit
- Leaving during a fight counts as a defeat, and cooldowns no longer reset when you come back
- The last attacker gets the bounty when a player falls, burns or is poisoned to death
- PvP switch in the bounty tab of the menu, and safe zones with `/safezone`
- Knockback and the Sovereign Aura no longer affect teammates or players with PvP off
- The knock-ups of one skill no longer add up on players, who were thrown 25 blocks up and lost most of their health in the fall
- Projectiles aimed at the head of a player no longer fly through
- The Farsight Aura only dodges attacks, gives one more dodge with each tier, and also avoids the knockback
- The Ironward Aura has a new look with shaders of its own: black metal with arcs and a glow that spreads from the fists, flares up with every strike and trails behind you when you dash. Each tier covers more, up to armor and weapon, everybody sees it, and there are eight colors in the menu. The last tier comes on with white wind and a burst of flames in your color, which then keep burning low around you
- Beast forms put on armor with the Ironward Aura: plates and horns grow out of all eleven beasts and carry the glow, while the beast keeps its own colors
- The Farsight Aura has a look of its own as well: a wave lights up whoever it reaches, enemies are red and all others blue even behind walls, the world turns paler around them, your eyes glow for other players, and a dodge leaves an image of you behind. The HUD shows the dodges you have left
- The effects of both auras follow the video settings of the game: Graphics decides how much detail they have, Particles how many embers, and Hide Lightning Flashes and Distortion Effects in the accessibility settings weaken the flashes and the color of the world
- Skill effects are no longer hidden behind the ground with Fabulous graphics on NeoForge
- The HUD takes far fewer draw calls, which cost more time than everything else in the mod
- Effects no longer draw the parts that nobody can see, and their textures are coloured before the first cast
- The Particles setting of the game now also thins out the skill effects; Minimal drops their glow as well

## 0.1.0

First public version, for Minecraft 1.21.1 on Fabric and NeoForge.

- 41 fruits with five skills each, 9 beast forms and 12 fruits that can be awakened
- 12 fighting styles and 12 swords, with support for Better Combat
- 11 bosses in vanilla structures
- Auras, dash, sky jump and a follow camera
- Levels and stats that grow with vanilla experience
- Bounty ranks, leaderboard and commands
- English and Vietnamese
