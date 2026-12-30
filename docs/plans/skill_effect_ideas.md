# Skill effect ideas

> Proposal · Evaluate candidates for future nodes.

These proposals remain unbuilt on Starsector 0.98.5a-RC10. The links point to existing mechanics in [core skill effects](../../exiledsector-core/src/main/java/exiledsector/skills/skilleffect/). Check [skill_types.json](../../data/skilltrees/skill_types.json) for effects assigned to nodes. Move a proposal to its own plan when its design is ready and remove it here once shipped.

## Pull enemies by mass

Pull nearby enemies toward the source ship. A heavier source could pull harder, or a lighter target could move farther. The [aura package](../../exiledsector-core/src/main/java/exiledsector/skills/skilleffect/aura/) already has `GravityDragField`, which changes local time flow. This proposal would move ships.

## Turn spent bombers into Terminator drones

After firing its last missile, a bomber would behave like a Terminator drone instead of returning to rearm. The existing [BomberPayloadDetonation](../../exiledsector-core/src/main/java/exiledsector/skills/skilleffect/fighter/BomberPayloadDetonation.java) acts on bombers that still carry payload. The new behaviour would start when the payload is gone.

## Give fighters an opening advantage

For the first 120 seconds of battle, strikecraft would have unlimited engagement range and higher top speed. Use [FighterSkillEffect](../../exiledsector-core/src/main/java/exiledsector/skills/skilleffect/fighter/FighterSkillEffect.java) for carrier bonuses. Decide how a late deployment shares the battle clock. The existing `OpeningVolley` tracks time since an individual ship deployed.

## Expand Heartless stacks

[NearbyDestructionHeartless](../../exiledsector-core/src/main/java/exiledsector/skills/skilleffect/special/NearbyDestructionHeartless.java) grants a stack per nearby wreck, excluding fighters and attached modules. [HeartlessStacks](../../exiledsector-core/src/main/java/exiledsector/skills/skilleffect/special/HeartlessStacks.java) has a default cap of five. Configured effects can restore or increase armor, reduce mobility, trigger radiation EMP or increase flux dissipation. `LiveMunitionsListener` uses the count for missile bonuses and crew risk. These effects leave stacks in place.

Ideas still open include new ways to earn stacks, further per-stack bonuses and spending stacks to strengthen a ship system activation.
