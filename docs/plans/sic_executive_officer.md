# Second-in-Command executive officer

An Exiled Sector aptitude for Second-in-Command (SiC): an executive officer whose skills reach the whole fleet through Exiled Sector's own systems, such as ship experience, node costs, auras, affinity, critical strikes, diminishing returns, items and Star Charts. SiC already covers plain stat bonuses many times over, so these skills only do what Exiled Sector can. The only way to get one is a pod in the Sleeper Habitat (`anomalies/sleeper_habitat.md`).

Status: proposed 2026-12-14. Not built.

## SiC facts this builds on

From SiC 2.2.0's source:

- The player has 3 XO slots. An XO tops out at level 5: one free origin skill plus 5 picks.
- Tiers unlock after a set number of earlier picks. Two aptitudes in the same category can't both be active.
- XOs copy the player's XP at x0.7, and unassigned XOs in the fleet earn half of that.
- Skills are `SCBaseSkillPlugin` subclasses. SiC applies them to every fleet member through its `sc_skill_controller` hullmod, and to the fleet through `advance`.
- Unassigning an XO deactivates its skills, so every skill has to switch off cleanly. SiC's own skills park or remove what they granted, as Best of the Best parks extra s-mods.
- The plugin API this needs: `SCUtils.createRandomSCOfficer(aptitudeId, faction, random)`, `SCData.addOfficerToFleet` and `setOfficerInEmptySlotIfAvailable`, `SCData.hasAptitudeInFleet` and `SCOfficer.increaseLevel`.
- Every aptitude needs an `executive_officer_<aptitudeId>` rank in `default_ranks.json`.

## The aptitude

Named Exiled Officer. It has no category, so it combines with any other XO, a Logistical one included. Its spawn weight is 0, it isn't a starting option, and its market and cryopod weights are 0, so the Sleeper Habitat is the only source.

The origin skill is always active. The first tier has eight skills with no requirement. The capstone tier is pick-one and needs 4 earlier skills. A full build is therefore four first-tier skills and one capstone.

Magnitudes and skill names are placeholders.

| Skill |
|---|
| Refit Logs (origin)<br>Ships in your fleet gain 25% increased experience<br>Your fleet finds 25% increased quantity of crafting items |
| Yard Allowance<br>-1 to the ordnance point cost of nodes on cruisers and capital ships in your fleet |
| Field Integration<br>Integrating a node on a ship in your fleet costs 50% less |
| Aura Discipline<br>Ships in your fleet have 30% increased flux reservation efficiency |
| Steady Hands<br>Ships in your fleet have +3% to critical strike chance |
| Affinity Drills<br>Ships in your fleet have 10% increased highest affinity |
| Salvage Assessors<br>Your fleet finds 15% increased quantity of hull items and subroutines<br>Your fleet finds 15% increased quantity of unique hull items |
| Chart Pilots<br>Star Chart Bosses drop 1 additional item<br>Your fleet has 20% more sensor range while in a Star Chart system |
| Debrief<br>Atlas officers your fleet defeats offer 1 additional reward to choose from |
| Veteran Crews (capstone, pick one, needs 4)<br>Ships in your fleet have 15% increased weapon damage<br>Ships in your fleet take 15% reduced damage |
| Wide Margins (capstone)<br>+15% to the diminishing returns thresholds of ships in your fleet |
| Open Ledger (capstone)<br>Ships in your fleet have 1 additional free node<br>+3 to maximum allocated nodes for ships in your fleet |

Affinity Drills applies at the start of the affinity order, together with increased Low Tech affinity. Because affinity bonuses come in whole steps, it adds a step only when it carries a ship's highest affinity past one, so it does most on ships with high affinity.

When the XO is unassigned, Open Ledger's extra nodes go dormant and wake when the XO is assigned again, the way Best of the Best parks s-mods.

## Colour and icons

Other aptitudes show one colour across their row and icons. This one blends across vanilla's three tech design type colours, left to right along SiC's skill row, each with its saturation raised 1.8 times: Low Tech (209, 110, 91) at the origin skill turns into Midline gold (221, 201, 104) by the end of Field Integration, the gold holds through Debrief, and Veteran Crews turns to High Tech blue (160, 213, 225), which holds over the last two capstones. The gold-to-blue turn fades the gold almost to neutral and then fades the blue in, so it never passes through green.

Each icon is recoloured with the part of the gradient it sits under in the row, as a horizontal gradient across the icon, so its left edge matches the end of the icon before it. The icons are done (in `graphics/exiledSector/skills/exiled_officer/`, one per skill, 64 px), each a vanilla skill icon from `graphics/icons/skills/`:

| Skill | Source icon |
|---|---|
| Refit Logs | industrial_planning |
| Yard Allowance | fleet_logistics |
| Field Integration | computer_systems |
| Aura Discipline | flux_dynamics |
| Steady Hands | target_analysis |
| Affinity Drills | applied_physics |
| Salvage Assessors | salvaging |
| Chart Pilots | surveying |
| Debrief | officer_management |
| Veteran Crews | impact_mitigation |
| Wide Margins | safety_procedures |
| Open Ledger | neural_link |

SiC draws an active skill's icon in its own colours, so the icons can carry the gradient as they are. Everything else in the row, the background strip, skill borders, separators and gap arrows, takes one colour from `SCBaseAptitudePlugin.getColor()`, called once per row. So do the officer's name, XP bar, tooltip titles and codex text.

The skill borders and the gap arrows follow the gradient anyway, without changing SiC. `AptitudeSkillBarElement` adds each skill's `SkillWidgetElement` to its section's public `activeSkillsInUI` list and sets each tier's arrow on that section's public `uiGap`, and the sections are ours, made in `createSections`. Each of our sections gets its own `activeSkillsInUI` list that, as SiC adds a skill, sets that skill's `color` to the gradient colour at its place in the row and recolours the section's `uiGap`. The border then follows the gradient both active and inactive.

The rest stays one colour, `getColor()`, which returns Midline gold:
- the origin skill's border, since Refit Logs belongs to no section (an orange icon in a gold border);
- the background strip, the separators between first-tier skills and the underline under the pick-one capstones;
- the officer's name, XP bar, tooltip titles and codex text;
- the borders in the screens that build skill rows without sections: SiC's recruit dialog and the compact rows in `SCUtils` tooltips. The icons there still carry the gradient.

Drawing our own strip and separators over SiC's would depend on SiC's hard-coded sizes and positions, so the plan doesn't. The hook reads SiC's field names, so SiC goes into the compat check's tested versions (2.2.0), and an unknown version falls back to plain Midline borders.

## Sleeper Habitat pod

With SiC installed, every Sleeper Habitat holds this XO in one of its three pods, unless the player's fleet already has an XO of this aptitude, assigned or not. In that case a third sleeper officer fills the pod. The habitat rolls a reserve officer along with its pods, and the dialog shows the reserve instead of the XO when the player already has one. A dismissed XO is gone from the fleet, so the next habitat offers a new one.

The pod shows the XO's portrait, name and origin skill. Waking it follows the habitat's rule: it is free, and the other two pods go dark. It needs no free officer slot, since SiC keeps unassigned XOs in the fleet. The XO joins through `addOfficerToFleet` and takes an empty XO slot if one is free.

Without SiC the habitat is unchanged: three sleeper officers.

## How it works

- Exiled Sector detects SiC by reflection today (`exiledsector.compat.SecondInCommandCompat`). The aptitude and skill classes have to extend SiC's base classes, so they need SiC's jar at compile time, in an optional module or jar that is only touched when SiC is enabled. That is a build change to settle before step 2.
- SiC reads `data/config/secondInCommand/SCAptitudes.csv` and `SCSkills.csv` only when it is installed, so the data rows are harmless without it.
- The ship-stat skills (Aura Discipline, Steady Hands, Affinity Drills, Wide Margins, Veteran Crews) contribute through a ship effect source in core, as the sleeper officers' skills do, so they stack, step affinity and meet diminishing returns like every other source. Wide Margins changes the thresholds themselves.
- The tree skills (Yard Allowance, Field Integration, Open Ledger) and the item and chart skills (Refit Logs, Salvage Assessors, Chart Pilots, Debrief) read whether the skill is active through `SCUtils.isSkillActive`, as the Reconfiguration compat already does.
- Domain switches: each skill does nothing while its domain is switched off, and says so in its tooltip.

## Build order

1. [ ] Settle the open questions below.
2. [ ] The build change for compiling against SiC.
3. [ ] Aptitude and skill plugins, the CSV rows, the rank entry, strings (en and zh_CN), `getColor()` as Midline and the section hook that colours skill borders and gap arrows. The icons are done.
4. [ ] The effect hooks for each skill, the dormant handling for Open Ledger, and tests.
5. [ ] The XO pod and the reserve officer in the Sleeper Habitat, waking the XO, tests.

## Open questions

- The skill names.
- Whether to ask SiC's author for a per-skill colour hook (`getColor(skillId)` or similar), so the origin border, strip, separators and underline can follow the gradient too.
- The XO's starting level. SiC's derelict XOs start 1-2 levels up, and sleeper officers go a level past regular ones, so level 2 would match.
- The codex description and the pod text, which need the prose rules and approval.
- Whether NPC fleets get this aptitude, for example guaranteed for Star Chart Bosses and Atlas officers' fleets, weighted by tree level elsewhere, with the campaign-only skills at NPC weight 0.
