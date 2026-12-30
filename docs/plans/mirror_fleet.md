# Mirror Fleet

> Proposal · Face a copy of the player fleet in a possible endgame encounter.

**Unbuilt endgame encounter.** Proposed as an anomaly on 2026-10-28 and moved to endgame design the same day. “Echo Fleet” is an alternative name to avoid confusion with mirrored items.

Deep in the Outer Reaches, a wormhole folds back on itself. Fleets that pass through leave an echo behind, and the echo believes it is the original. The player gets one fight against a copy of their own builds.

## Where it could appear

1. **A new atlas site**, the preferred option. Add a `mirror` kind to [AtlasSpecial](../../exiledsector-star-charts/src/main/java/exiledsector/charts/atlas/AtlasSpecial.java) and [atlas_specials.csv](../../data/config/exiledSector/atlas_specials.csv). Start with `min_steps=20`, a tier 15 chart and one attempt per site. New sites could appear as the atlas grows, so later encounters reflect the player's current fleet.
2. **A Bastion finale.** The current three fixed Bastions award key fragments. [AtlasState](../../exiledsector-star-charts/src/main/java/exiledsector/charts/atlas/AtlasState.java) counts them, but collecting three does not open a finale. The [Wormhole Gateway](../docs.md#starting-star-charts) already serves normal chart travel. An endgame gate would need its own unlock rule.
3. **A unique system** using the existing `AtlasSpecial.Kind.UNIQUE`.

## What the echo would copy

Take a snapshot when the run opens. Clone each ship's variant with its weapons, wings, hull mods and S-mods. Copy officer levels and skills, give the commander the player's fleet-wide skills, and start the copies at full CR. Fight once on a mirrored starfield, tint the copies for recognition and prevent them from retreating.

The current [NpcTreeTag.encode(shipData, roleId)](../../exiledsector-skill-tree/src/main/java/exiledsector/skills/npc/record/NpcTreeTag.java) can carry level, allocations and choices onto a cloned variant. `SkillDataResolver.npcRecord` reads the tag. Only socket entries accepted by `NpcItems.isNpcId` survive encoding. Ordinary player items would need non-dropping NPC equivalents with matching rolls, or the encounter could omit them and compensate elsewhere.

## Recovery and rewards

Block both ordinary and story-point recovery. Starsector 0.98.5a-RC10 exposes `Tags.VARIANT_UNBOARDABLE`, already used by [OfficerFleets](../../exiledsector-star-charts/src/main/java/exiledsector/charts/officer/OfficerFleets.java), and the fleet flag `MemFlags.MEMORY_KEY_NO_SHIP_RECOVERY`. Apply both to copies only. Verify recovery after battle, including boarding or capture mods, and decide whether weapons and wings can appear in salvage.

Scale rewards with copied fleet points. A minimum threshold or copying the whole fleet could discourage bringing one frigate. The proposed flagship drop is a Contraband Modspec Cache whose notables come from the player's allocated nodes. [ModspecCaches](../../exiledsector-skill-tree/src/main/java/exiledsector/items/subroutine/ModspecCaches.java) already supports the item. The encounter-specific pool is new. A mirrored item would duplicate the Replicator Nanoseed's reward.

Still open are the site, the reward floor, other drops, and how to handle station modules, campaign-dependent mod hulls and hull mods granted by the player's nodes.
