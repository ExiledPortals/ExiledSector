# Anomalies in the sector

Three anomalies also generate in the normal sector when a new game starts: Excavation Sites (the AI War bolt-holes), Anomalous Debris and the Spatial Breach. They're a taste of what the player meets once they reach Star Charts, so they always play at tier 1, carry no atlas tuning, and each drops its own signature reward and nothing else from Star Charts. The Supply Convoy and the Depot (Listening Post) come later in their own plan, since both need a reputation design and convoys that move between real markets.

Status: planned 2026-11-29.

## Decisions

- Tier 1 everywhere in the sector. Sector anomalies are never scaled by distance, player level or game time.
- Each drops its signature reward: Excavation Sites tag inhibitors, Anomalous Debris engrams from corrupted fleets, the Spatial Breach warped hull items. None drops Star Charts, catalysts or ciphers. Guardian and dormant fleets drop the loot an ordinary sector fleet would.
- New games only. Existing saves never get them, and nothing is seeded on load.
- Not save compatible. Sector anomalies live in the save, so a change to how one is saved or placed is a "Not save compatible." changelog line. There is no migration, no version stamp and no regeneration. This is an exception to the general save compatibility rule, like the one for Star Chart run state.
- Each anomaly has its own LunaLib toggle. Off, that anomaly never generates in a new game, and the next load of an existing game removes everything it placed.
- Counts follow the size of the sector, each matched to a vanilla feature of similar rarity (see Generation).
- The breach count is set at generation. A breach that collapses is replaced only in a system the player has never entered, so the player isn't sent back over systems they've already searched. Once no such system is left, no replacement forms.

## Hosting an anomaly outside a run

Every anomaly hook assumes a live chart run today. `ChartAnomalies.dialogAfter` asks `AnomalyRun.in(location)` and gives up without one, so the dormant fleet screen and the excavation site screen never open outside a chart. State is stored in the run record (`AnomalyState.of(run)`). Tier, faction and tuning are read from the run (`run.tier()`, `run.contentFaction()`, `ChartRunEffects.contextOf(run)`). Loot goes through `ChartLootContext`, `ChartFleetLoot` and `ChartVanillaLoot`, and `ChartRunCloser` cleans up. Cavern battle selection (`battleFor`) is the one hook that already works anywhere.

An anomaly host replaces `ChartRun` wherever an anomaly reads it:

- The host gives the tier, the content faction (none in the sector), the tuning context (`ChartGenContext.none()` in the sector), the anomaly state, a loot context and `holds(entity)`.
- A chart run is one host, behaving exactly as today. A sector host is a star system tagged as holding sector anomalies, with its anomaly ids and `AnomalyState` fields kept in the system's memory.
- `ChartAnomalies.dialogAfter`, `checkRun`, `intelText` and the loot hooks ask for the host of a location instead of a live run, so the same anomaly code runs in both.
- The sector loot context rolls at tier 1 with no chart drops. It hands each anomaly its signature reward through the anomaly's own roll, so the reward counts as Exiled Sector loot and item quantity and rarity apply to it.

Anything gated on atlas tuning stays off in the sector, because the sector host carries no tuning. That covers the breach incursion, drift, lightning and its other tuning lines; corruptible excavation guardians; and the extra-sites, extra-fields and quantity lines.

## Generation

The pass runs on the first load of a new game (`onGameLoad` with `newGame`), after every mod's new-game steps, as Industrial.Evolution places its derelict stations and artillery after the economy loads. Nexerelin populates its random sector after proc-gen, picks homeworlds after the economy loads and founds random starting colonies after the time pass, so placing any earlier could put anomalies in systems that become colonies. By the first load every market, theme tag, ruin, inactive gate and other mod's station is in place. It does nothing when the Star Charts domain is off or every sector anomaly toggle is off.

A system is eligible when it is proc-gen, isn't tagged as core, special, hidden, abyssal or already used for a story, isn't cut off from hyperspace, has no inhabited market, isn't a chart system, and carries no theme tag (`theme_` prefix) other than vanilla's, so a system another mod themed (Nightcross's `theme_na_nightcross`, Blade Breakers' `theme_breakers`) stays that mod's. Planets and POIs tagged `not_random_mission_target` are never used. Spots keep clear of jump points, planets, every custom entity (gates, relays, buoys, derelict stations) and station fleets. Each anomaly takes distinct systems from the eligible ones, preferring the themes below, and places itself through a sector `AnomalyContentSite` built on the system's existing planets, POIs and jump points. If too few systems qualify, it places fewer and logs how many.

Every entity placed carries a sector anomaly tag beside the anomaly's own tag, so the domain switch-off cleanup can find it.

Counts scale with the sector. Each anomaly counts one vanilla feature across the whole sector once the themes have run, so a larger sector (Nexerelin's random sector, or mods adding systems) gets more:

- Excavation Sites: one per planet with widespread ruins (`Conditions.RUINS_WIDESPREAD`).
- Anomalous Debris: one field per Remnant-themed system (`Tags.THEME_REMNANT`, main and secondary).
- Spatial Breach: one per inactive gate (`Entities.INACTIVE_GATE`).

These features only set how many there are, never where they go. A debris field doesn't have to be in a Remnant system, and a breach doesn't have to be in a system with a gate. Placement follows each anomaly's own rules below. The count is capped by the eligible systems (distinct planets, for the sites), and the pass logs both numbers.

## Settings

- One LunaLib toggle per anomaly, default on, on the Star Charts settings tab through `SettingsPage`, under a "Sector anomalies" header.
- Turning a toggle off stops that anomaly generating in new games. In an existing game, the next time the save is loaded, everything it placed is removed: fields, cores, caches, dormant fleets and site records. Turning it back on brings nothing back, since sector anomalies only generate in new games.
- Each toggle's tooltip says all of this: off removes that anomaly from the current game only after the save is reloaded, and on only affects new games.
- Switching the whole Star Charts domain off removes every sector anomaly on load the same way. This follows the rule that state hooks clean up after a switch-off.

## Excavation Sites

- Placement: uninhabited solid planets, gas giants only when a system has nothing else, with no theme preference. Half the sites go on planets with ruins of any size (scattered, widespread, extensive or vast) and half on planets without ruins, so the rest of the sector gets some too. With an odd count the extra site goes on a planet without ruins. If one group runs out of planets, the other takes the rest.
- How it plays: as in charts. A site stays hidden until its planet has a full survey, then shows as an option in the planet's dialog. The way in is rolled 50/50: an open shaft with a frigate-and-destroyer fight on the cavern map, or a collapsed shaft that only a marine raid can enter. Site state lives on the sector host, and a cleared site stays cleared for good.
- Guardians: derelicts, or Remnants in Remnant-themed systems (placeholder), at tier 1. There's no chart faction to draw from, and neither choice has reputation stakes.
- Reward: tag inhibitors, the first source of them outside charts. Their `chart_only` flag in `crafting_drops.csv` stays, so ordinary sector drops still never roll them.
- Dropped in the sector: convoy deliveries (`ExcavationDeliveries`), which need a Supply Convoy.

## Anomalous Debris

- Placement: any eligible system, picked at random with no theme preference. Fields sit beside POIs or in open space, clear of jump points and each other.
- Dormant fleets: as in charts, built on vanilla's dormant fleet setup, hidden until the player is close. They stay in the save until beaten. Hulls come from `chart_factions.csv` and AI cores from the tier 1 band.
- Reputation: none. The fleets belong to `exiledSector_dormant`, which is neutral to every faction, so patrols ignore them even after one wakes. `DormantFleets.dressFaction` resets those relations only when a chart is generated today; it also runs on every game load that has sector debris, in case another mod changed them.
- Waking: a woken fleet stays hostile for good and holds its field.
- Reward: engrams. "Corrupt and engage" works as in charts, and Corrupted Nanoswarm already drops in the sector. The first won engagement against a corrupted fleet drops one engram picked at tier 1.
- The field stays as harmless debris once its fleet is beaten.

## Spatial Breach

- Placement: any eligible system, as far from the core as the eligible set allows. Its lifecycle is unchanged: it opens when the player flies over its core, grows and collapses over its timer, then removes its field, core and remaining caches.
- Replacement: when a breach finishes collapsing, the collapse itself places a new breach in an eligible system the player has never entered (`StarSystemAPI.isEnteredByPlayer`, present in 0.98a-RC8 and 0.98.5a-RC9) that holds no other breach. It's event-driven, with no daily script, so the count stays at the generated number. When no unentered eligible system remains, no new breach forms. A breach nobody has opened stays where it is forever.
- Charging: in the sector only fleets hostile to the player charge an opened breach (`BreachCharge.canCharge`). Otherwise traders, scavengers and pilgrims would dive in after it. Chart systems are unchanged.
- Caches: they roll from the sector loot context at tier 1, with no Star Charts or catalysts. Every hull item found inside the open breach is warped at the base chance (`BreachRules.warpedChance`).
- `BreachLines.contextIn(location)` assumes a chart, so it falls back to the no-tuning context outside one.

## Cost per frame

Breach fields and debris fields advance in every system each frame. Before shipping, check that an unopened breach and an already-revealed or distant debris field do only a counter check when the player isn't in their system, and move work behind `PlayerFleet.isIn` where they don't.

## Compatibility

- Nexerelin random sector: placing on the first load means its populated systems, homeworlds and random starting colonies already have markets, so the inhabited-market rule keeps them out. Breaches still sort by distance from the map's origin, which may not be the core in a random sector. Colonies founded later in play (Nexerelin's colony expeditions) can still land beside an anomaly.
- Foiler mods: no new terrain, so the existing breach and debris fields already follow the rules in `../atlas.md`.
- Other mods' special systems: hand-made ones aren't proc-gen, and proc-gen ones a mod themed carry its own theme tag, so both stay out. A mod that claims a system without a theme or special tag isn't caught.

## Text

- New strings in en and zh_CN: the LunaLib header, and the three toggle names and tooltips.
- Check every string the three anomalies show for wording that only makes sense inside a chart ("chart", "run", "the system's boss"), and give the sector its own key where one does.
- No new flavour text is expected. Any that turns up goes to the user for approval.
- `docs/docs.md`: update the three anomalies' sections to say they can also be found in the sector at tier 1. Add no new section unless something surprises players.

## Build order

1. [x] The anomaly host: a host interface with a chart run host and a sector host (system tag and memory), with every anomaly read of `ChartRun` going through it. Charts behave exactly as before. Tests: existing anomaly tests pass unchanged; a sector host stores and reads anomaly state in system memory; dialogs route through a sector host. Built: `AnomalyRun` is the host (`run == null` is a sector host), `SectorAnomalyHost` keeps the ids and state in system memory, `ChartIds.tagForRun` tags sector entities with `SECTOR_ANOMALY_TAG` instead of `ENTITY_TAG`, and the excavation helpers take the host; tests in `SectorAnomalyHostTest`.
2. [x] The generation pass and settings: the pass on a new game's first load, eligibility, the counts from widespread ruins, Remnant systems and inactive gates, the sector anomaly tag, the LunaLib toggles, and the on-load cleanup for a toggle or the domain switched off, proved with the test anomaly that places nothing. Tests: eligibility rules; counts follow the sector's features and are capped by eligible systems; toggles gate generation; placement happens only on a new game's first load; other mods' themed systems stay out; cleanup removes every entity of a switched-off anomaly and leaves the others. Built: `charts.anomaly.sector` holds the `SectorAnomaly` interface, `SectorEligibility`, `SectorFeatures` (the three counts), `SectorSites` (a sector `AnomalyContentSite` that commits through `commitToSector`) and `SectorAnomalies` (toggles, the pass on a new game's first load, and the load cleanup, both called from `StarCharts.onGameLoad`); sector guardians and dormant fleets carry `SECTOR_FLEET_MEMORY_KEY`, so `ChartFleetMarks.isRunFleet` leaves them out of chart-only rules like the transponder penalty while their tier stays; every placed entity carries `SECTOR_ANOMALY_TAG` and `SectorAnomalyHost.anomalyTag(id)`; tests in `SectorAnomaliesTest`.
3. [x] Excavation Sites in the sector: placement, derelict or Remnant guardians, tag inhibitor rewards from the sector loot context, no deliveries. Tests: placement splits the sites half on planets with ruins and half on planets without, with the extra one off ruins and a short group filled by the other; a site's dialog, shaft fight and raid work in a sector system; cleared sites stay cleared. Built: `ExcavationSectorSites` places the sites (registered in `SectorAnomalies.BUILT_IN`) and forgets held guardians on removal; `ExcavationFleets.sectorGuardianFaction` picks Remnants in Remnant systems and derelicts elsewhere; `ChartFleetLoot.sectorAnomalyLoot` gives a sector anomaly fleet (found through `ChartFleetLedger.sectorHostOf`) only its hosted anomalies' own fleet loot at tier 1, while the fleet's ordinary loot stays vanilla's; tests in `ExcavationSectorSitesTest` and `SectorAnomalyFleetLootTest`.
4. [x] Anomalous Debris in the sector: placement, tier 1 dormant fleets, `dressFaction` on load, engram drops. Tests: fleets stay neutral after load, waking turns one hostile, corrupting drops one engram. Built: `AnomalousDebrisSectorFields` (registered in `SectorAnomalies.BUILT_IN`) places one field and its tier 1 dormant fleet in each chosen random system through `AnomalousDebris.placeField`, skipping a system whose fleet comes out empty; `SectorAnomaly.onGameLoad` runs for every anomaly still hosted after the load cleanup, and the debris one calls `DormantFleets.dressFaction`; engrams come from `DormantFleetLoot.craftingItemFor` through the sector fleet loot path. Tests in `AnomalousDebrisSectorFieldsTest`.
5. [x] Spatial Breach in the sector: placement, replacement into unentered systems, hostile-only charging, sector cache loot. Tests: a collapse places one breach in an unentered system and none when every eligible system was entered; neutral fleets don't charge; caches hold no chart drops. Built: `SpatialBreachSectorBreaches` (registered in `SectorAnomalies.BUILT_IN`) places the breaches farthest from the sector's origin first, the centre vanilla's Remnant placement measures from; a sector breach's collapse drops it from its host and places one new breach in the farthest eligible system the player never entered that hosts no breach, while the toggle and domain are on; `BreachCharge.rally` takes only player-hostile fleets for a sector breach; sector caches carry the anomaly tag and `StarChartLootSource.salvageLoot` rolls no chart drops for sector anomaly entities; `shapedByRunAnomalies` reads the host's anomaly ids so hull items found inside a sector breach warp at the base chance. `BreachLines.contextIn` already fell back to no tuning outside a chart. Tests in `SpatialBreachSectorBreachesTest`.
6. [x] The per-frame check, the chart-only wording review, en and zh_CN strings, `docs/docs.md`, `tools/editor_vocabulary.json` if new effects appear. Built: per frame, an unopened breach does a counter, a one-time core check and `PlayerFleet.isIn`, a revealed debris field only checks `isInCurrentLocation`, and an unrevealed one checks `isIn` every quarter second, so nothing moved. The only chart-only line was the breach's charge line; a sector breach shows `chart.anomaly.spatial_breach.effect.chargeHostile` instead. The header and toggle strings landed with step 2. `docs/docs.md` has no sections for these three anomalies to update, and none was added. No new effects, so `tools/editor_vocabulary.json` is unchanged.
