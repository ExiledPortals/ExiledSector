package exiledsector.charts.officer.reward;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.ExiledSector;
import exiledsector.charts.atlas.AtlasData;
import exiledsector.charts.atlas.AtlasRuntime;
import exiledsector.charts.atlas.AtlasUnlocks;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.loot.ChartLootContext;
import exiledsector.charts.officer.AtlasOfficer;
import exiledsector.charts.officer.OfficerRanks;
import exiledsector.charts.run.ChartRun;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemUnlock;
import exiledsector.loot.LootMultipliers;

import java.util.function.Predicate;
import java.util.function.UnaryOperator;

public record RewardContext(int tier, String factionId, String commandCentreBiomeId, Predicate<String> biomeOpen,
                            Predicate<ItemDefinition> itemAllowed, Predicate<String> craftingItemAllowed, LootMultipliers lootMultipliers) {

    public static RewardContext forSector(SectorAPI sector, int tier, String factionId, String commandCentreBiomeId, LootMultipliers lootMultipliers) {
        AtlasUnlocks unlocks = AtlasData.unlocksFor(sector);
        return new RewardContext(tier, factionId, commandCentreBiomeId, biomeId -> AtlasData.regionOpen(biomeId, unlocks), itemAllowedIn(sector),
                craftingItemAllowedIn(sector), lootMultipliers);
    }

    public static RewardContext forOfficer(SectorAPI sector, AtlasOfficer officer) {
        return forOfficer(sector, officer, null, UnaryOperator.identity());
    }

    public static RewardContext forOfficer(SectorAPI sector, AtlasOfficer officer, String commandCentreBiomeId,
                                           UnaryOperator<LootMultipliers> adjustMultipliers) {
        int tier = OfficerRanks.rewardTier(officer.rankId());
        LootMultipliers rankMultipliers = LootMultipliers.atTierCraftingRarity(ChartTiers.craftingRarity(tier));
        return forSector(sector, tier, officer.factionId(), commandCentreBiomeId, adjustMultipliers.apply(rankMultipliers));
    }

    public static Predicate<ItemDefinition> itemAllowedIn(SectorAPI sector) {
        return definition -> ExiledSector.domainEnabledFor(definition.type()) && ItemUnlock.available(definition.type(), sector)
                && ItemUnlock.canDrop(definition, sector);
    }

    public static Predicate<String> craftingItemAllowedIn(SectorAPI sector) {
        return itemId -> ItemUnlock.craftingItemUsable(itemId, sector);
    }

    public static RewardContext forRun(SectorAPI sector, ChartRun run, String officerFactionId) {
        return forSector(sector, run.tier(), officerFactionId, AtlasRuntime.regionOf(sector, run.atlasNode()),
                ChartLootContext.of(run).multipliers(1f));
    }
}
