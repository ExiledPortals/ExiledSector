package exiledsector.charts.loot;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.charts.StarChartSettings;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.ChartAnomalies;
import exiledsector.charts.anomaly.LootShaper;
import exiledsector.charts.content.ChartContentPlanner;
import exiledsector.charts.content.ChartFleetSpread;
import exiledsector.charts.effect.ChartModifier;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.generation.ChartTier;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.run.ChartRun;
import exiledsector.data.RandomRounding;
import exiledsector.items.ItemData;
import exiledsector.items.ItemType;
import exiledsector.items.ItemTypes;
import exiledsector.items.ItemUnlock;
import exiledsector.items.drop.ItemQuantity;
import exiledsector.items.modifier.ItemOvercharge;
import exiledsector.items.weapon.UnlockedWeaponDrops;
import exiledsector.loot.BattleLootRates;
import exiledsector.loot.DropType;
import exiledsector.loot.Loot;
import exiledsector.loot.LootSources;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class ChartFleetLoot {

    static final String MODSPEC_CACHE_RATE = "modspec_cache";
    static final String UNLOCKED_WEAPON_RATE = "unlocked_weapon";
    static final int TWINNED_BOSS_FLEETS = 2;

    private ChartFleetLoot() {
    }

    public record Battle(float deploymentPoints, float difficultyMultiplier, List<LootShaper> anomalies, float itemQuantityMult,
                         Map<String, Integer> destroyedWeaponMounts) {

        public Battle {
            anomalies = anomalies == null ? List.of() : List.copyOf(anomalies);
            itemQuantityMult = itemQuantityMult > 0f ? itemQuantityMult : 1f;
            destroyedWeaponMounts = destroyedWeaponMounts == null ? Map.of() : Map.copyOf(destroyedWeaponMounts);
        }

        public Battle(float deploymentPoints, float difficultyMultiplier, List<LootShaper> anomalies, float itemQuantityMult) {
            this(deploymentPoints, difficultyMultiplier, anomalies, itemQuantityMult, Map.of());
        }
    }

    public static Loot roll(SectorAPI sector, CampaignFleetAPI fleet, float defeatedDeploymentPoints, Battle battle, Random random) {
        if (!ChartFleetLedger.hasLootLedger(fleet)) {
            return Loot.NONE;
        }
        ChartRun run = ChartFleetLedger.liveRunOf(fleet);
        if (run == null) {
            return sectorAnomalyLoot(fleet, ChartFleetLedger.sectorHostOf(fleet), defeatedDeploymentPoints, battle, random);
        }
        return roll(sector, fleet, run, ChartLootContext.of(run), defeatedDeploymentPoints, battle, random);
    }

    static Loot sectorAnomalyLoot(CampaignFleetAPI fleet, AnomalyRun host, float defeatedDeploymentPoints, Battle battle, Random random) {
        FleetClaim claim = host == null ? null : ChartFleetLedger.claim(fleet, null, defeatedDeploymentPoints);
        if (claim == null) {
            return Loot.NONE;
        }
        Loot anomalyLoot = Loot.NONE;
        for (LootShaper anomaly : ChartAnomalies.among(host.anomalyIds(), LootShaper.class)) {
            anomalyLoot = anomalyLoot.plus(anomaly.fleetLoot(claim, host.loot(), battle, random));
        }
        return anomalyLoot;
    }

    static Loot roll(SectorAPI sector, CampaignFleetAPI fleet, ChartRun run, ChartLootContext loot, float defeatedDeploymentPoints, Battle battle,
                     Random random) {
        FleetClaim claim = ChartFleetLedger.claim(fleet, run, defeatedDeploymentPoints);
        if (claim == null) {
            return Loot.NONE;
        }
        ChartLootContext fleetLoot = fleetLootContext(loot, battle.anomalies(), claim.boss());
        Loot claimedLoot = modspecCaches(fleetLoot, claim.lootDeploymentPoints(), battle, random)
                .plus(List.of(), List.of(), craftingItems(fleetLoot, claim.lootDeploymentPoints() * battle.itemQuantityMult(), battle, random))
                .plus(chartDrops(run, fleetLoot, claim, random))
                .plus(unlockedWeapons(sector, fleet, fleetLoot, claim.lootDeploymentPoints(), battle, random))
                .plus(anomalyFleetLoot(run, fleetLoot, claim, battle, random));
        if (overchargesHullItems(fleet, run)) {
            claimedLoot = overcharged(claimedLoot, random);
        }
        return claim.boss() ? claimedLoot.plus(doctrineArchives(sector, run, fleetLoot, claim, battle, random)) : claimedLoot;
    }

    static ChartLootContext fleetLootContext(ChartLootContext loot, List<LootShaper> battleAnomalies, boolean boss) {
        float battleQuantityPercent = 0f;
        float battleCraftingItemPercent = 0f;
        float battleHullItemPercent = BlackHoleHullItems.percentWherePlayerIs();
        for (LootShaper anomaly : battleAnomalies) {
            battleQuantityPercent += anomaly.battleQuantityPercent(loot.effects());
            battleCraftingItemPercent += anomaly.battleCraftingItemPercent(loot.effects());
            battleHullItemPercent += anomaly.battleHullItemPercent(loot.effects());
        }
        List<ChartGenContext.AppliedEffect> battleEffects = new ArrayList<>();
        if (battleCraftingItemPercent != 0f) {
            battleEffects.add(new ChartGenContext.AppliedEffect(ChartModifier.CHART_CRAFTING_ITEM_PERCENT, battleCraftingItemPercent));
        }
        if (battleHullItemPercent != 0f) {
            battleEffects.add(new ChartGenContext.AppliedEffect(ChartModifier.CHART_ITEM_PERCENT, battleHullItemPercent));
        }
        return loot.forFleetLoot(boss).plusQuantityPercent(battleQuantityPercent).withEffects(battleEffects);
    }

    private static Loot anomalyFleetLoot(ChartRun run, ChartLootContext loot, FleetClaim claim, Battle battle, Random random) {
        Loot anomalyLoot = Loot.NONE;
        for (LootShaper anomaly : ChartAnomalies.inRun(run, LootShaper.class)) {
            anomalyLoot = anomalyLoot.plus(anomaly.fleetLoot(claim, loot, battle, random));
        }
        return anomalyLoot;
    }

    private static Loot doctrineArchives(SectorAPI sector, ChartRun run, ChartLootContext bossLoot, FleetClaim claim, Battle battle, Random random) {
        ItemQuantity quantity = doctrineArchiveQuantity(bossLoot, claim.mergedFleetShare() * battle.itemQuantityMult());
        List<ItemData> archives = LootSources.bossDrops(run.tier(), run.contentFaction(), quantity, random,
                definition -> ItemUnlock.available(definition, sector) && ItemUnlock.canDrop(definition, sector));
        return archives.isEmpty() ? Loot.NONE : new Loot(archives, List.of(), Map.of());
    }

    static ItemQuantity doctrineArchiveQuantity(ChartLootContext bossLoot, float share) {
        return new ItemQuantity(bossLoot.itemChances().increasedPercent(DropType.DOCTRINE_ARCHIVE), share);
    }

    public static boolean overchargesHullItems(CampaignFleetAPI fleet, ChartRun run) {
        return ChartAnomalies.inRun(run, LootShaper.class).stream().anyMatch(anomaly -> anomaly.overchargesHullItems(fleet));
    }

    private static Loot overcharged(Loot fleetLoot, Random random) {
        List<ItemData> items = fleetLoot.items().stream().map(item -> ItemOvercharge.overchargeHullItem(item, random)).toList();
        return new Loot(items, fleetLoot.schematics(), fleetLoot.materials());
    }

    public static float expectedFleetPoints(int tier, boolean twinnedBoss) {
        ChartTier base = ChartTiers.forTier(tier);
        int fleetLimit = StarChartSettings.fleetLimit();
        float fleets = (spreadFleetPoints(base.fleetsMin(), base, fleetLimit) + spreadFleetPoints(base.fleetsMax(), base, fleetLimit)) / 2f;
        float boss = base.boss() ? ChartTier.fleetPoints(Math.min(ChartContentPlanner.BOSS_SIZE_CAP, base.bossSize())) : 0f;
        return fleets + boss * (twinnedBoss ? TWINNED_BOSS_FLEETS : 1);
    }

    private static float spreadFleetPoints(int rolledFleets, ChartTier base, int fleetLimit) {
        ChartFleetSpread spread = ChartFleetSpread.of(rolledFleets, base.fleetSize(), 0, fleetLimit);
        return spread.fleets() * ChartTier.fleetPoints(spread.cappedFleetSize());
    }

    static Loot modspecCaches(ChartLootContext loot, float lootDeploymentPoints, Battle battle, Random random) {
        BattleLootRates.Rate rate = BattleLootRates.rate(MODSPEC_CACHE_RATE);
        if (rate == null) {
            return Loot.NONE;
        }
        float expectedCacheRolls = rate.expectedAtDifficulty(lootDeploymentPoints, battle.deploymentPoints(), battle.difficultyMultiplier());
        List<ItemData> caches = ItemTypes.rollSalvage(random, expectedCacheRolls * loot.quantityMult(DropType.SUBROUTINE) * battle.itemQuantityMult());
        return caches.isEmpty() ? Loot.NONE : new Loot(caches, List.of(), Map.of());
    }

    static Loot unlockedWeapons(SectorAPI sector, CampaignFleetAPI fleet, ChartLootContext loot, float lootDeploymentPoints, Battle battle,
                                Random random) {
        BattleLootRates.Rate rate = BattleLootRates.rate(UNLOCKED_WEAPON_RATE);
        if (rate == null || !ItemUnlock.available(ItemType.WEAPON, sector)) {
            return Loot.NONE;
        }
        float expectedDrops = rate.expectedAtDifficulty(lootDeploymentPoints, battle.deploymentPoints(), battle.difficultyMultiplier())
                * loot.quantityMult(DropType.UNLOCKED_WEAPON) * battle.itemQuantityMult();
        int dropCount = RandomRounding.round(expectedDrops, random);
        if (dropCount <= 0) {
            return Loot.NONE;
        }
        String factionId = fleet.getFaction() == null ? null : fleet.getFaction().getId();
        List<ItemData> weapons = UnlockedWeaponDrops.roll(dropCount, new UnlockedWeaponDrops.Source(battle.destroyedWeaponMounts(), factionId),
                loot.itemChances(), definition -> ItemUnlock.canDrop(definition, sector), random);
        return weapons.isEmpty() ? Loot.NONE : new Loot(weapons, List.of(), Map.of());
    }

    private static Loot chartDrops(ChartRun run, ChartLootContext loot, FleetClaim claim, Random random) {
        float chartShare = claim.chartShare(loot);
        float chartMult = claim.boss() ? loot.effects().bossStarChartMult(ChartAnomalies.bossStarChartPercent(run)) : loot.quantityMult(DropType.STAR_CHART);
        ChartDrops.Mults mults = new ChartDrops.Mults(chartMult * chartShare, 0f, loot.quantityMult(DropType.CATALYST) * chartShare);
        ChartDrops.Rolled chartLoot = ChartDrops.roll(claim.boss() ? ChartDrops.Source.CHART_BOSS : ChartDrops.Source.CHART_FLEET, loot, mults,
                random);
        return chartLoot.isEmpty() ? Loot.NONE : chartLoot.asLoot();
    }

    static Map<String, Integer> craftingItems(ChartLootContext loot, float lootDeploymentPoints, Battle battle, Random random) {
        BattleLootRates.Rate rate = BattleLootRates.rate(BattleLootRates.CRAFTING_ITEM_RATE);
        float baseCount = rate == null ? 0f : rate.expectedAtDifficulty(lootDeploymentPoints, battle.deploymentPoints(), battle.difficultyMultiplier());
        return loot.craftingItems(baseCount, ChartCraftingPools.ANY_ITEM, random);
    }
}
