# Anomaly: Sleeper Habitat

A rare orbital habitat holds three officers in cryosleep. The player wakes one of them, free, and the other two stay asleep for good. These sleeper officers exist only in the atlas: each starts with an Exiled Sector officer skill, can learn the rest of them alongside vanilla's skills, and goes one level and one elite skill past officers from the regular sector.

Status: built 2026-12-14 (see Build order). See `docs/plans/anomalies/overview.md` for the shared framework.

## How it plays

The anomaly is rare on its own `chart_anomalies.csv` row (placeholder: low weight, an `opening_chance` well under the common 0.08), and finding it is the challenge. It places vanilla's orbital habitat on a clear orbit, as the Derelict Forge places its station, with no guards and no added fleets.

Interacting with the habitat opens a dialog of ours showing the three pods, each with its officer's portrait, name, personality and starting Exiled Sector skill. Waking one is free, and like vanilla's sleeper pods it doesn't check the officer limit. Once one is woken the habitat goes dark and the other two pods are gone. A woken officer is the player's for good and stays in the save after the run, unlike the rest of the chart.

## Sleeper officers

A sleeper officer is a normal vanilla officer (an independent Lieutenant with one of the four combat personalities) marked by the memory flag `$exiledSector_sleeperOfficer`. They differ in three ways:

- They start at level 1 with one Exiled Sector officer skill, the one their pod showed, instead of a vanilla skill.
- Their level-up pool is vanilla's combat officer skills plus the Exiled Sector officer skills. Every set of choices holds at least one Exiled Sector skill they don't know yet while any remain; the rest come from vanilla's picker as usual.
- They can go 1 level higher and have 1 more elite skill than officers from the regular sector.

They count toward the officer limit, level from vanilla's XP and turn elite with story points like any officer. No officer outside the atlas, and no NPC, gets the Exiled Sector skills.

## Officer skills

The first set. Magnitudes are placeholders.

| Officer skill |
|---|
| Weak Point Analysis<br>+5% to critical strike chance.<br>30% increased critical strike chance.<br>Elite: +25% to critical strike multiplier. |
| Component Tuning<br>20% increased effect of hull items.<br>Elite: 33% increased effect of hull items. |
| Emitter Discipline<br>40% increased flux reservation efficiency.<br>10% increased effect of auras from this ship.<br>Elite: 25% increased area of effect of auras from this ship. |
| Low Tech Expertise<br>+50 to Low Tech Affinity.<br>Elite: 10% increased Low Tech Affinity. |
| Midline Expertise<br>+50 to Midline Affinity.<br>Elite: 10% increased Midline Affinity. |
| High Tech Expertise<br>+50 to High Tech Affinity.<br>Elite: 10% increased High Tech Affinity. |
| Wing Marksmanship<br>Strikecraft launched from this ship have +8% to critical strike chance.<br>Elite: Bonuses and penalties to this ship's critical strike chance and critical strike multiplier also apply to strikecraft launched from this ship. |

Component Tuning's elite 33% replaces the base 20%, so an elite officer gives 33% in all.

Wing Marksmanship's elite carries every source of the ship's critical strike chance and multiplier, flat "+N% to" and increased or reduced alike, onto its strikecraft, where they add to the strikecraft's own (the base +8% included). Unlike the tree's existing `STRIKECRAFT_CRITICAL_STRIKES_EQUAL_TO_CARRIER`, which sets the strikecraft's values to the ship's, it doesn't replace them.

## How it works

- The skills are vanilla skill specs (`data/characters/skills/skill_data.csv` rows and `.skill` files), combat officer skills governed by the combat aptitude and tagged `npc_only`, as vanilla's Omega EW is. `SkillData` drops `npc_only` skills, so vanilla's level-up picker, the player's skill screen (`AptitudeRow`), new officers (`OfficerManagerEvent`), the AI core screen and the codex all leave them out, while the officer panel still shows them in combat colours. Their `.skill` scripts only describe the skill. The effects come from a ship effect source in core that reads the captain's skills and contributes the existing skill effects, so they stack, step affinity, scale hull items and meet diminishing returns like every other source. It is always on, whatever the domain switches say.
- The level-up choices and the caps: vanilla looks the `officerLevelUp` plugin up by key in the merged settings JSON and caches the instance on first use (`StarfarerSettings`). At application load we keep whatever class the JSON names, another mod's included, under a key of ours and point `officerLevelUp` at a wrapper. For every officer but a sleeper the wrapper hands each call to that class. For a sleeper it adds 1 to the max level and max elite skills and makes sure the picks hold an Exiled Sector skill they lack. Vanilla makes picks after XP gain, right after each level-up and on mentoring (`OfficerData`), so going through the plugin covers all three. Vanilla offers 5 choices (`officerSkillChoicesBase`), 8 when mentored.

## Checks (settled 2026-12-14)

1. `getSkillPicks()` returns the officer's live list, but the officer screen re-picks inside `levelUp` the moment a level is taken, before any script could swap. Hence the plugin wrapper.
2. A skill with no aptitude would break the officer panel, which colours each skill by `getGoverningAptitude()`. Governed by combat and tagged `npc_only`, it shows correctly and stays out of every vanilla pool.
3. Affinity steps are computed over every source's contributions together (`EffectTotals`, `AffinitySteps.withSteppedBonuses`), so the captain skill source feeds them with no change to the tree.
4. A save stores skills by id (`CharacterStats.SkillLevel`). Loaded without the mod, the skill is null and vanilla dereferences it, so the save breaks. The mod is already not safe to remove (README), so nothing extra is needed.

## Build order

1. [x] Settle the checks above.
2. [x] The skill specs, their describing scripts and the captain skill effect source (core), the Wing Marksmanship elite effect, strings (en and zh_CN). Built in core `exiledsector.officers` (`OfficerSkills`, `OfficerSkill`, `OfficerSkillEffectSource`, `OfficerSkillDescription`), `officer_skills.csv`, `data/characters/skills/`, `STRIKECRAFT_GAIN_CRITICAL_STRIKE_BONUSES` with `CriticalHits.STRIKECRAFT_ADD_CARRIER_KEY`. Skill icons are vanilla placeholders until picked.
3. [x] The sleeper flag and the level-up plugin wrapper (picks and caps), with tests. Built in `SleeperOfficers` and `SleeperOfficerLevelup` (installed in `onApplicationLoad`).
4. [x] The anomaly class (`exiledsector.charts.anomaly.habitat`), its insertable `chart_anomalies.csv` row, the habitat on a clear orbit, the three pods rolled on the chart seed into the run's anomaly state, atlas marker icon (placeholder). Built as `SleeperHabitat` and `SleeperPods` with the `exiledSector_chart_sleeper_habitat` entity; the pods keep only seeds, from which `SleeperOfficers.create` rebuilds the same officer, so no save alias is needed. The marker borrows the Derelict Forge icon until one is picked.
5. [x] The pod dialog through `ChartCampaignPlugin`, waking an officer into the player fleet, the `overview.md` table row, the `docs/docs.md` section, tests. Built as `SleeperHabitatDialog`. Its scene text is a draft awaiting approval.

## Resolved questions

- Component Tuning's elite 33% replaces the base 20% (decided 2026-12-14).
- Wing Marksmanship's elite carries every bonus and penalty to this ship's critical strike chance and multiplier, flat ones included, over to its strikecraft, on top of the base +8% (decided 2026-12-14).
- Sleeper officers' skills apply as normal while the Star Charts domain is switched off (decided 2026-12-14).
- No guards and no cost: waking one of the three is free (decided 2026-12-14).
