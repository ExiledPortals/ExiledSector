package exiledsector.charts.loot;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ExiledSector;
import exiledsector.PlayerFleet;
import exiledsector.Seeds;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.LootShaper;
import exiledsector.charts.anomaly.breach.EventHorizon;
import exiledsector.charts.effect.ChartEliteShips;
import exiledsector.charts.effect.ChartEnemyShipEffects;
import exiledsector.charts.content.ChartAnomalyFleets;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import exiledsector.compat.Guarded;
import exiledsector.items.drop.TechMiningItemListener;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemTypes;
import exiledsector.items.drop.ItemChances;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.loot.BattleEngagement;
import exiledsector.loot.BattleLoot;
import exiledsector.loot.BattleLootRates;
import exiledsector.loot.DropOrigin;
import exiledsector.fleet.FleetDifficulties;
import exiledsector.loot.FleetLootRules;
import exiledsector.loot.Loot;
import exiledsector.loot.LootDelivery;
import exiledsector.loot.LootMultipliers;
import exiledsector.loot.LootSource;
import exiledsector.ui.cargo.MaterialDropAnnouncer;
import org.apache.log4j.Logger;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Predicate;

public final class StarChartLootSource implements LootSource {

    public static final StarChartLootSource INSTANCE = new StarChartLootSource();
    static final long SALVAGE_SEED_SALT = 0x63686172746470L;
    static final String TECH_MINING_SEED_SUFFIX = "|starChart";
    private static final Logger LOG = Logger.getLogger(StarChartLootSource.class);

    private static final class Losses {
        private final Map<CampaignFleetAPI, Float> chartFleetDeploymentPoints = new LinkedHashMap<>();
        private final Map<CampaignFleetAPI, Float> chartFleetDifficultyWeighted = new LinkedHashMap<>();
        private final Map<CampaignFleetAPI, Float> chartFleetItemQuantityWeighted = new LinkedHashMap<>();
        private final ChartShipSalvage shipSalvage = new ChartShipSalvage();
        private float deploymentPointsDefeated;
        private float chartDpDefeated;
        private int highestDefeatedLevel;
        private List<LootShaper> battleAnomalies;
    }

    private StarChartLootSource() {
    }

    private Losses losses(BattleLoot battle) {
        return battle.state(this, Losses::new);
    }

    @Override
    public void recordEngagement(BattleLoot battle, BattleEngagement engagement) {
        Losses losses = losses(battle);
        if (losses.battleAnomalies == null) {
            losses.battleAnomalies = anomaliesHoldingBattle();
        }
        for (LootShaper anomaly : losses.battleAnomalies) {
            Guarded.run(StarChartLootSource::failed, "Recording an engagement in anomaly " + anomaly.id(),
                    () -> anomaly.engagementRecorded(battle, engagement));
        }
        float spentDeploymentPoints = 0f;
        for (Map.Entry<CampaignFleetAPI, List<FleetMemberAPI>> fleetLosses : engagement.lostEnemiesBySourceFleet().entrySet()) {
            CampaignFleetAPI sourceFleet = fleetLosses.getKey();
            List<FleetMemberAPI> members = fleetLosses.getValue();
            float deploymentPoints = BattleEngagement.deploymentPoints(members);
            boolean spent = ChartFleetLedger.lootSpent(sourceFleet);
            if (ChartFleetLedger.hasLootLedger(sourceFleet) || adoptedAsDefender(sourceFleet)) {
                losses.shipSalvage.record(sourceFleet, members);
                if (!spent) {
                    losses.chartFleetDeploymentPoints.merge(sourceFleet, deploymentPoints, Float::sum);
                    losses.chartFleetDifficultyWeighted.merge(sourceFleet,
                            deploymentPoints * BattleLootRates.difficulty(engagement.difficultyMultiplier()), Float::sum);
                    losses.chartFleetItemQuantityWeighted.merge(sourceFleet, itemQuantityWeighted(sourceFleet, members), Float::sum);
                }
            }
            if (spent) {
                spentDeploymentPoints += deploymentPoints;
                continue;
            }
            for (FleetMemberAPI member : members) {
                losses.highestDefeatedLevel = Math.max(losses.highestDefeatedLevel, FleetDifficulties.shipLevel(member));
            }
        }
        if (engagement.defeatedDeploymentPoints() > 0f) {
            losses.deploymentPointsDefeated += engagement.defeatedDeploymentPoints();
            losses.chartDpDefeated += Math.max(0f, engagement.defeatedDeploymentPoints() - spentDeploymentPoints)
                    * BattleLootRates.difficulty(engagement.difficultyMultiplier());
        }
    }

    private float itemQuantityWeighted(CampaignFleetAPI sourceFleet, List<FleetMemberAPI> members) {
        float weighted = 0f;
        for (FleetMemberAPI member : members) {
            weighted += member.getDeploymentPointsCost() * itemQuantityMult(sourceFleet, member);
        }
        return weighted;
    }

    @Override
    public float itemQuantityMult(CampaignFleetAPI sourceFleet, FleetMemberAPI member) {
        return Guarded.get(StarChartLootSource::failed, "Reading whether a destroyed ship was elite",
                () -> ChartEliteShips.itemQuantityMult(ChartEnemyShipEffects.isElite(sourceFleet, member)), 1f);
    }

    private static List<LootShaper> anomaliesHoldingBattle() {
        return Guarded.get(StarChartLootSource::failed, "Checking which anomalies hold a battle", ChartAnomalies::holdingPlayerBattle, List.of());
    }

    private static boolean adoptedAsDefender(CampaignFleetAPI sourceFleet) {
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        if (sourceFleet == null || playerFleet == null) {
            return false;
        }
        return Guarded.get(StarChartLootSource::failed, "Checking whether a fleet defends a Star Chart site",
                () -> ChartFleetLedger.adoptDefender(sourceFleet, playerFleet.getContainingLocation()), false);
    }

    @Override
    public void addEncounterLoot(BattleLoot battle, CargoAPI loot) {
        LootDelivery.toLootScreen(loot, battleLoot(battle), DropOrigin.BATTLE);
        Guarded.run(StarChartLootSource::failed, "Adding Star Chart salvage from destroyed ships",
                () -> losses(battle).shipSalvage.addTo(loot, battle.encounterSalvage(), battle.random()));
    }

    @Override
    public boolean claimsDroppedPods(SectorEntityToken pods) {
        ChartRun run = ChartRuns.liveIn(pods.getContainingLocation());
        if (run == null) {
            return false;
        }
        ChartAnomalyFleets.tag(pods, run.runId());
        return true;
    }

    private Loot battleLoot(BattleLoot battle) {
        Losses losses = losses(battle);
        SectorAPI sector = Global.getSector();
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        if (sector == null || playerFleet == null || !(losses.deploymentPointsDefeated > 0f)) {
            return Loot.NONE;
        }
        Loot chartLoot = Loot.NONE;
        if (battle.playerWon()) {
            chartLoot = Guarded.get(StarChartLootSource::failed, "Rolling Star Chart battle drops",
                    () -> ChartDrops.forBattle(playerFleet.getContainingLocation(), losses.chartDpDefeated,
                            losses.highestDefeatedLevel, battle.independentRandom()).asLoot(), Loot.NONE);
        }
        for (Map.Entry<CampaignFleetAPI, Float> fleetLosses : losses.chartFleetDeploymentPoints.entrySet()) {
            chartLoot = chartLoot.plus(Guarded.get(StarChartLootSource::failed, "Rolling Star Chart fleet loot for fleet " + fleetLosses.getKey().getId(),
                    () -> fleetLoot(sector, losses, fleetLosses.getKey(), fleetLosses.getValue(), battle), Loot.NONE));
        }
        recordWin(battle, playerFleet.getContainingLocation());
        return chartLoot;
    }

    private static Loot fleetLoot(SectorAPI sector, Losses losses, CampaignFleetAPI sourceFleet, float deploymentPoints, BattleLoot battle) {
        float difficulty = deploymentPoints > 0f ? losses.chartFleetDifficultyWeighted.getOrDefault(sourceFleet, 0f) / deploymentPoints : 1f;
        float itemQuantityMult = deploymentPoints > 0f
                ? losses.chartFleetItemQuantityWeighted.getOrDefault(sourceFleet, deploymentPoints) / deploymentPoints : 1f;
        ChartFleetLoot.Battle fleetBattle = new ChartFleetLoot.Battle(losses.deploymentPointsDefeated, difficulty,
                losses.battleAnomalies == null ? List.of() : losses.battleAnomalies, itemQuantityMult);
        return ChartFleetLoot.roll(sector, sourceFleet, deploymentPoints, fleetBattle, battle.independentRandom());
    }

    static void recordWin(BattleLoot battle, LocationAPI location) {
        if (!battle.playerWon() || battle.unfought()) {
            return;
        }
        Guarded.run(StarChartLootSource::failed, "Recording a won battle for the run's anomalies", () -> ChartAnomalies.battleWon(location));
    }

    @Override
    public FleetLootRules fleetLootRules(CampaignFleetAPI fleet) {
        return Guarded.get(StarChartLootSource::failed, "Reading the loot rules of a defeated fleet", () -> chartFleetLootRules(fleet), null);
    }

    private static FleetLootRules chartFleetLootRules(CampaignFleetAPI fleet) {
        ChartRun run = fleet == null ? null : ChartFleetLedger.liveRunOf(fleet);
        if (run == null) {
            return null;
        }
        if (ChartFleetLedger.lootSpent(fleet)) {
            return FleetLootRules.SPENT;
        }
        if (fleet.getMemoryWithoutUpdate().getBoolean(ChartIds.FEEDSTOCK_ONLY_MEMORY_KEY)) {
            return FleetLootRules.FEEDSTOCK_ONLY;
        }
        if (!ChartFleetLedger.hasLootLedger(fleet)) {
            return null;
        }
        ChartLootContext loot = ChartLootContext.of(run);
        List<LootShaper> battleAnomalies = anomaliesHoldingBattle();
        ChartLootContext fleetLoot = ChartFleetLoot.fleetLootContext(loot, battleAnomalies, ChartFleetLedger.isBoss(fleet, run));
        FleetLootRules rules = FleetLootRules.ownLedger(fleetLoot.multipliers(1f));
        return ChartFleetLoot.overchargesHullItems(fleet, run) ? rules.overchargingHullItems() : rules;
    }

    @Override
    public LootMultipliers lootMultipliersAt(LocationAPI location) {
        LootMultipliers multipliers = Guarded.get(StarChartLootSource::failed, "Reading the Star Chart loot bonuses",
                () -> ChartLootContext.at(location).multipliers(1f), LootMultipliers.NONE);
        return BlackHoleHullItems.withBonus(multipliers, location);
    }

    @Override
    public LootMultipliers lootMultipliersFor(SectorEntityToken site) {
        LootMultipliers multipliers = site == null ? null : lootMultipliersAt(site.getContainingLocation());
        MemoryAPI memory = site == null ? null : site.getMemoryWithoutUpdate();
        if (multipliers == null || memory == null) {
            return multipliers;
        }
        ItemChances chances = multipliers.chances();
        for (LootShaper anomaly : ChartAnomalies.with(LootShaper.class)) {
            chances = anomaly.siteChances(memory, chances);
        }
        return chances == multipliers.chances() ? multipliers : multipliers.withChances(chances);
    }

    @Override
    public void addSalvageLoot(SectorAPI sector, SectorEntityToken salvageEntity, CargoAPI loot) {
        ChartDrops.Rolled chartLoot = salvageLoot(sector, salvageEntity);
        LootDelivery.toLootScreen(loot, chartLoot.asLoot(), DropOrigin.site(salvageEntity));
        MaterialDropAnnouncer.announceOnLootScreen(chartLoot.ciphers());
    }

    public static ChartDrops.Rolled salvageLoot(SectorAPI sector, SectorEntityToken salvageEntity) {
        if (sector == null || salvageEntity == null || salvageEntity.hasTag(ChartIds.SECTOR_ANOMALY_TAG)) {
            return ChartDrops.Rolled.NONE;
        }
        return Guarded.get(StarChartLootSource::failed, "Rolling Star Chart salvage drops", () -> {
            Random chartRandom = new Random(Misc.getSalvageSeed(salvageEntity) ^ SALVAGE_SEED_SALT);
            return ChartDrops.forSalvage(sector, salvageEntity.getContainingLocation(), chartRandom);
        }, ChartDrops.Rolled.NONE);
    }

    @Override
    public void addTechMiningFinds(TechMiningItemListener.Find find) {
        find.items().addAll(techMiningCharts(find.sector(), find.market().getId(), find.minedMonths(), find.chanceMult()));
    }

    public static List<ItemData> techMiningCharts(SectorAPI sector, String marketId, int minedMonths, float chanceMult) {
        return Guarded.get(StarChartLootSource::failed, "Rolling Star Chart tech mining finds", () -> {
            Random chartRandom = Seeds.forSector(sector, marketId + "|" + minedMonths + TECH_MINING_SEED_SUFFIX);
            return ChartDrops.forTechMining(sector, minedMonths == 0, chanceMult, chartRandom).charts();
        }, List.of());
    }

    @Override
    public ItemData shape(ItemData item, DropOrigin origin, LocationAPI location) {
        if (!shapeable(item)) {
            return item;
        }
        return switch (origin.kind()) {
            case ANYWHERE -> shapedWhereFound(item, location);
            case BATTLE -> shapedAfterBattle(item, location);
            case SITE -> immutableAtSite(item, origin.site());
        };
    }

    private static boolean shapeable(ItemData item) {
        ItemDefinition definition = item.definition();
        return definition == null || ItemTypes.supportOf(definition).shapedByChartRuns();
    }

    private static ItemData shapedWhereFound(ItemData item, LocationAPI location) {
        SectorAPI sector = Global.getSector();
        return shapedByRunAnomalies(sector, withBiomeModifier(sector, item, location), location, rolled -> false);
    }

    private static ItemData shapedAfterBattle(ItemData item, LocationAPI location) {
        SectorAPI sector = Global.getSector();
        ItemData shaped = withBiomeModifier(sector, item, location);
        Predicate<RolledModifier> alreadyLucky = rolled -> false;
        for (LootShaper anomaly : anomaliesHoldingBattle()) {
            try {
                shaped = anomaly.shapeBattleDrop(sector, shaped, location);
                alreadyLucky = alreadyLucky.or(anomaly.battleLuckyModifiers());
            } catch (RuntimeException e) {
                failed("Shaping a battle drop in anomaly " + anomaly.id(), e);
            }
        }
        return shapedByRunAnomalies(sector, shaped, location, alreadyLucky);
    }

    private static ItemData withBiomeModifier(SectorAPI sector, ItemData item, LocationAPI location) {
        return Guarded.get(StarChartLootSource::failed, "Adding a biome modifier to a dropped item", () -> BiomeModifiers.onDrop(sector, item, location), item);
    }

    private static ItemData shapedByRunAnomalies(SectorAPI sector, ItemData item, LocationAPI location, Predicate<RolledModifier> alreadyLucky) {
        List<LootShaper> anomalies = Guarded.get(StarChartLootSource::failed, "Checking which anomalies shape a drop", () -> {
            AnomalyRun host = AnomalyRun.in(location);
            return host == null ? List.<LootShaper>of() : ChartAnomalies.among(host.anomalyIds(), LootShaper.class);
        }, List.of());
        ItemData shaped = item;
        for (LootShaper anomaly : anomalies) {
            ItemData unshaped = shaped;
            shaped = Guarded.get(StarChartLootSource::failed, "Shaping a drop in anomaly " + anomaly.id(),
                    () -> anomaly.shapeDrop(sector, unshaped, location, alreadyLucky), unshaped);
        }
        return shaped;
    }

    private static ItemData immutableAtSite(ItemData item, SectorEntityToken site) {
        return Guarded.get(StarChartLootSource::failed, "Making a modifier of a salvaged item immutable", () -> {
            MemoryAPI memory = site.getMemoryWithoutUpdate();
            return ImmutableDrops.onSiteDrop(EventHorizon.onSiteDrop(item, memory), memory);
        }, item);
    }

    private static void failed(String what, Throwable cause) {
        LOG.error(ExiledSector.LOG_PREFIX + what + " failed", cause);
    }
}
