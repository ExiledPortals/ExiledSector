# NPC build cohesion

> Open · Role and synergy rules guide allocation. Review damage tags and tune builds.

Two tasks remain after the role-based builder shipped. Review the damage-type themes and tune the weights against representative builds. The CSVs are live inputs. Changes affect generated fleets.

## Review damage-type tags

Keep traits visible to players in [skill types](../../data/skilltrees/skill_types.json). Use [NPC node tags](../../data/config/exiledSector/npc_node_tags.csv) for build preferences such as range, exclusions and first picks. Review inherited tags and scope with the [theme tag plan](tagging.md).

| Candidate | Question |
| --- | --- |
| `adaptive_munitions` | It has kinetic and high-explosive tags and a `FRAGMENTATION_DAMAGE_MULT` line. Should that trade-off also match fragmentation? |
| `nskr_volatile` and `exo_tech_grid_splice` | Both carry EMP damage taken lines. Should their defensive effects count toward `emp`? |
| `anti_armor_ammunition` | The current lines change hit strength and shield damage. The old proposal assumed a kinetic requirement. Check the effect before adding a weapon damage type. |

Check base and integrated effects, including penalties. A tag affects crafting or build weights where its parent also matches. An effect name alone is insufficient evidence that a build should prefer the node.

## Tune the shipped builder

The [role table](../../data/config/exiledSector/npc_roles.csv) defines eight roles, including separate brawler and bastion roles. `NpcRoleChoice` can add a second eligible role at half strength when the total node budget reaches 40. Compare similar ships on either side of that threshold before changing the secondary weight.

- `NpcWeaponShare` weights fitted small, medium and large weapons by 1, 2 and 4. Both PD hints count. Compare different weapon fits, wing roles, shield types and hull sizes on the same seeds.
- `NpcRelevance`, `NpcMomentum` and `NpcSynergies` influence subsequent picks. Check how often builds reach the payoff, how much travel contributes to the role and whether changing personality or faction still produces useful variation. Preserve the root affinity preference and existing fit and exclusion checks.
- Inspect carrier behaviour separately. `unified_targeting_core` has priority for non-bomber wings. `defensive_targeting_array` has priority for escort wings and is excluded for roaming wings. A rule in `npc_node_tags.csv` can affect choices even if the role's payoffs do not mention it.
- Review `npc_personality_focus.csv`, `npc_synergies.csv` and `star_chart_npc_focus.csv` with the role weights. The last table keys off raised or lowered fleet stats. Check ordinary fleets separately from chart grants, fleet doctrine and Atlas officer intent.

## How to compare changes

[NpcCohesionReportTest](../../exiledsector-skill-tree/src/test/java/exiledsector/skills/npc/build/NpcCohesionReportTest.java) runs 24 seeded builds per archetype with a 40-node budget, rotating factions and four personalities. Its aggregate limits are at least 90% payoff reach and at least 25% of charged nodes sharing a focus key. It also rejects opposed goals and Safety Overrides on carriers or capitals. These are regression thresholds. Use `NpcBuildSimulator` to inspect individual paths, since a passing aggregate can hide poor choices on a single hull.

Compare before and after using the same seeds. Keep saved builds intact, including older `NpcTreeTag` values without the optional `role:` field. For rule changes, check the existing `NpcDataTest`, `NpcSkillTreeBuilderTest` and `NpcFleetLevellerTest` scenarios.
