package exiledsector.charts.anomaly.debris;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.AICoreOfficerPlugin;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FleetAssignment;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.RepLevel;
import com.fs.starfarer.api.campaign.FactionAPI.ShipPickMode;
import com.fs.starfarer.api.campaign.FactionAPI.ShipPickParams;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.fleet.ShipRolePick;
import com.fs.starfarer.api.impl.campaign.DModManager;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.ids.Abilities;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.ShipRoles;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.impl.campaign.procgen.themes.RemnantSeededFleetManager;
import com.fs.starfarer.api.loading.VariantSource;
import com.fs.starfarer.api.util.Misc;
import exiledsector.data.WeightedPick;
import exiledsector.i18n.Translation;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.RunFactionDress;
import exiledsector.charts.content.ChartAnomalyFleets;
import exiledsector.charts.content.ChartFleetOrders;
import exiledsector.charts.content.ChartFaction;
import exiledsector.charts.content.ChartFactions;
import exiledsector.charts.content.ChartFleetMarks;
import exiledsector.charts.effect.ChartEnemyShipEffects;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.generation.ChartTier;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.loot.ChartFleetLedger;
import exiledsector.charts.loot.ChartVanillaLoot;
import exiledsector.loot.DropType;
import exiledsector.fleet.FleetFactions;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class DormantFleets {

    public static final String FACTION_ID = "exiledSector_dormant";
    public static final String FLEET_TAG = ChartIds.PREFIX + "dormant_fleet";
    public static final String DORMANT_KEY = "$exiledSector_debrisDormant";
    public static final String CORRUPTED_KEY = "$exiledSector_debrisCorrupted";
    public static final String CORRUPTIONS_KEY = "$exiledSector_debrisCorruptions";
    public static final String CRAFTING_ITEM_DROPPED_KEY = "$exiledSector_debrisCraftingItemDropped";
    static final String BUILD_SEED_KEY = "$exiledSector_debrisBuildSeed";
    static final String HIDDEN_MOD_ID = AnomalousDebris.TERRAIN_ID + "_hidden";
    static final List<Map.Entry<String, Float>> ROLES = List.of(Map.entry(ShipRoles.COMBAT_SMALL, 4f), Map.entry(ShipRoles.COMBAT_MEDIUM, 3f),
            Map.entry(ShipRoles.COMBAT_LARGE, 2f), Map.entry(ShipRoles.COMBAT_CAPITAL, 1f));
    static final List<String> REMOVED_ABILITIES = List.of(Abilities.GO_DARK, Abilities.TRANSVERSE_JUMP, Abilities.EMERGENCY_BURN,
            Abilities.SENSOR_BURST);
    static final int MOST_SHIPS = 30;
    static final int MOST_PICKS = 150;
    static final int MOST_FAILED_PICKS = 6;
    static final int SEED_RADIX = Character.MAX_RADIX;
    static final Set<DropType> WITHHELD_DROPS = Set.of(DropType.AI_CORE);

    record HullFaction(FactionAPI faction, float weight) {
    }

    private DormantFleets() {
    }

    public static CampaignFleetAPI create(String runId, int tier, ChartGenContext context, long seed) {
        SectorAPI sector = Global.getSector();
        dressFaction(sector.getFaction(FACTION_ID), sector.getAllFactions());
        CampaignFleetAPI fleet = Global.getFactory().createEmptyFleet(FACTION_ID, Translation.gameText("chart.anomaly.anomalous_debris.fleet.name"), true);
        fleet.setInflater(null);
        int corruptions = DebrisTuning.of(context).forcedCorruptions();
        populate(fleet, hullFactions(sector), tier, context, seed, corruptions);
        if (fleet.isEmpty()) {
            return null;
        }
        prepare(fleet, runId, tier, seed, new Random(seed));
        if (corruptions > 0) {
            markCorrupted(fleet, corruptions);
        }
        setStrengthBonus(fleet, tier, context, corruptions);
        ChartVanillaLoot.addToFleet(fleet, false, ChartGenContext.orNone(context), tier, WITHHELD_DROPS);
        ChartEnemyShipEffects.grant(fleet, context);
        return fleet;
    }

    static void dressFaction(FactionAPI faction, List<FactionAPI> others) {
        if (faction == null) {
            throw new IllegalStateException("the " + FACTION_ID + " faction is not loaded");
        }
        new RunFactionDress(null, Translation.gameText("chart.anomaly.anomalous_debris.faction.name"), Translation.gameText("chart.anomaly.anomalous_debris.faction.article"),
                Translation.gameText("chart.anomaly.anomalous_debris.faction.isOrAre"), RepLevel.NEUTRAL, true).apply(faction, null, others);
    }

    static List<HullFaction> hullFactions(SectorAPI sector) {
        List<HullFaction> factions = new ArrayList<>();
        for (ChartFaction chartFaction : ChartFactions.all()) {
            FactionAPI faction = chartFaction.weight() > 0f ? sector.getFaction(chartFaction.factionId()) : null;
            if (faction != null) {
                factions.add(new HullFaction(faction, chartFaction.weight()));
            }
        }
        if (factions.isEmpty()) {
            factions.add(new HullFaction(sector.getFaction(Factions.INDEPENDENT), 1f));
        }
        return factions;
    }

    static void setStrengthBonus(CampaignFleetAPI fleet, int tier, ChartGenContext context, int corruptions) {
        float increasedSizePercent = DebrisTuning.of(context).increasedSizePercent(corruptions);
        ChartFleetMarks.setStrengthBonus(fleet.getMemoryWithoutUpdate(), DebrisRules.strengthBonus(ChartTiers.adjusted(tier, context), corruptions,
                increasedSizePercent));
    }

    static void populate(CampaignFleetAPI fleet, List<HullFaction> factions, int tier, ChartGenContext context, long seed, int corruptions) {
        Random random = new Random(seed);
        ChartTier adjusted = ChartTiers.adjusted(tier, context);
        DebrisTuning tuning = DebrisTuning.of(context);
        float points = DebrisRules.fleetPoints(adjusted, corruptions, tuning.increasedSizePercent(corruptions));
        float averageDMods = DefaultFleetInflater.getAverageDmodsForQuality(DebrisRules.quality(adjusted, corruptions));
        ShipPickParams pickParams = new ShipPickParams(ShipPickMode.ALL);
        pickParams.blockFallback = true;
        pickParams.maxFP = Integer.MAX_VALUE;
        float spent = 0f;
        int failedPicks = 0;
        for (int picks = 0; picks < MOST_PICKS && spent < points && failedPicks < MOST_FAILED_PICKS; picks++) {
            FactionAPI faction = WeightedPick.pick(factions, HullFaction::weight, random).faction();
            String role = WeightedPick.pick(ROLES, Map.Entry::getValue, random).getKey();
            FleetMemberAPI member = addShip(fleet, faction, role, pickParams, random);
            if (member == null) {
                failedPicks++;
                continue;
            }
            spent += member.getFleetPointCost();
            if (fleet.getFleetData().getNumMembers() > MOST_SHIPS) {
                spent -= removeSmallest(fleet);
            }
        }
        Map<FleetMemberAPI, String> replaced = SleeperShips.replace(fleet, tuning.sleeperShares(), random);
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            crew(member, SleeperShips.crewedByCore(replaced.get(member)), tier, corruptions, averageDMods, random);
        }
        FleetFactions.recordMemberFactions(fleet, replaced);
        fleet.getFleetData().sort();
        fleet.getFleetData().ensureHasFlagship();
        FleetMemberAPI flagship = fleet.getFlagship();
        if (flagship != null && flagship.getCaptain() != null && !flagship.getCaptain().isDefault()) {
            fleet.setCommander(flagship.getCaptain());
        }
        fleet.getFleetData().setSyncNeeded();
        fleet.getFleetData().syncIfNeeded();
    }

    private static FleetMemberAPI addShip(CampaignFleetAPI fleet, FactionAPI faction, String role, ShipPickParams pickParams, Random random) {
        for (ShipRolePick pick : faction.pickShip(role, pickParams, null, random)) {
            FleetMemberAPI member = fleet.getFleetData().addFleetMember(pick.variantId);
            if (member != null) {
                return member;
            }
        }
        return null;
    }

    private static int removeSmallest(CampaignFleetAPI fleet) {
        FleetMemberAPI smallest = null;
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            if (smallest == null || member.getFleetPointCost() < smallest.getFleetPointCost()) {
                smallest = member;
            }
        }
        if (smallest == null) {
            return 0;
        }
        fleet.getFleetData().removeFleetMember(smallest);
        return smallest.getFleetPointCost();
    }

    static void crew(FleetMemberAPI member, boolean withCore, int tier, int corruptions, float averageDMods, Random random) {
        ShipVariantAPI variant = ownCorelessVariant(member);
        int dMods = DefaultFleetInflater.getNumDModsToAdd(variant, averageDMods, random);
        if (dMods > 0) {
            DModManager.addDMods(member, false, dMods, random);
        }
        if (withCore) {
            crewWithCore(member, tier, corruptions, FACTION_ID, random);
        } else {
            member.getRepairTracker().setCR(member.getRepairTracker().getMaxCR());
        }
    }

    public static void crewWithCore(FleetMemberAPI member, int tier, int corruptions, String factionId, Random random) {
        String coreId = DebrisRules.coreId(DebrisRules.coreLevel(tier, random), corruptions);
        AICoreOfficerPlugin core = Misc.getAICoreOfficerPlugin(coreId);
        if (core != null) {
            member.setCaptain(core.createPerson(coreId, factionId, random));
        }
        member.getRepairTracker().setCR(member.getRepairTracker().getMaxCR());
    }

    static ShipVariantAPI ownCorelessVariant(FleetMemberAPI member) {
        ShipVariantAPI variant = member.getVariant().clone();
        variant.setSource(VariantSource.REFIT);
        variant.addTag(Tags.VARIANT_DO_NOT_DROP_AI_CORE_FROM_CAPTAIN);
        member.setVariant(variant, false, false);
        return variant;
    }

    static void prepare(CampaignFleetAPI fleet, String runId, int tier, long seed, Random random) {
        RemnantSeededFleetManager.initRemnantFleetProperties(random, fleet, true);
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        memory.unset(MemFlags.FLEET_INTERACTION_DIALOG_CONFIG_OVERRIDE_GEN);
        ChartAnomalyFleets.markRunFleet(fleet, runId, tier, seed);
        ChartFleetMarks.markAnomalyFleet(fleet);
        memory.set(BUILD_SEED_KEY, Long.toString(seed, SEED_RADIX));
        memory.set(DORMANT_KEY, true);
        memory.set(MemFlags.MEMORY_KEY_NO_REP_IMPACT, true);
        memory.set(MemFlags.FLEET_IGNORED_BY_OTHER_FLEETS, true);
        for (String abilityId : REMOVED_ABILITIES) {
            if (fleet.hasAbility(abilityId)) {
                fleet.removeAbility(abilityId);
            }
        }
        fleet.setNullAIActionText(Translation.gameText("chart.anomaly.anomalous_debris.fleet.dormant"));
        fleet.addTag(FLEET_TAG);
        hide(fleet);
    }

    public static boolean isDebrisFleet(Object entity) {
        return entity instanceof CampaignFleetAPI fleet && fleet.hasTag(FLEET_TAG);
    }

    public static boolean isDormant(CampaignFleetAPI fleet) {
        return isDebrisFleet(fleet) && fleet.getMemoryWithoutUpdate().getBoolean(DORMANT_KEY);
    }

    public static boolean isCorrupted(CampaignFleetAPI fleet) {
        return isDebrisFleet(fleet) && fleet.getMemoryWithoutUpdate().getBoolean(CORRUPTED_KEY);
    }

    public static int corruptionsOf(CampaignFleetAPI fleet) {
        if (!isCorrupted(fleet)) {
            return 0;
        }
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        return memory.contains(CORRUPTIONS_KEY) ? Math.max(1, memory.getInt(CORRUPTIONS_KEY)) : 1;
    }

    public static int corruptionsLeft(CampaignFleetAPI fleet, ChartGenContext context) {
        return isDormant(fleet) ? Math.max(0, DebrisTuning.of(context).mostCorruptions() - corruptionsOf(fleet)) : 0;
    }

    static void markCorrupted(CampaignFleetAPI fleet, int corruptions) {
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        memory.set(CORRUPTED_KEY, true);
        memory.set(CORRUPTIONS_KEY, corruptions);
        fleet.setName(Translation.gameText("chart.anomaly.anomalous_debris.fleet.corrupted.name"));
    }

    public static void hide(CampaignFleetAPI fleet) {
        fleet.getDetectedRangeMod().modifyMult(HIDDEN_MOD_ID, 0f);
    }

    public static void reveal(CampaignFleetAPI fleet) {
        if (fleet != null) {
            fleet.getDetectedRangeMod().unmodifyMult(HIDDEN_MOD_ID);
        }
    }

    public static boolean corrupt(CampaignFleetAPI fleet, ChartGenContext context, int times) {
        if (times <= 0 || corruptionsLeft(fleet, context) < times) {
            return false;
        }
        int corruptions = corruptionsOf(fleet) + times;
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        int tier = ChartFleetMarks.tierOf(memory, ChartTiers.LOWEST_TIER);
        long seed = buildSeed(memory);
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            fleet.getFleetData().removeFleetMember(member);
        }
        populate(fleet, hullFactions(Global.getSector()), tier, context, seed, corruptions);
        markCorrupted(fleet, corruptions);
        setStrengthBonus(fleet, tier, context, corruptions);
        ChartFleetLedger.recordStart(fleet);
        ChartEnemyShipEffects.grant(fleet, context);
        return true;
    }

    static long buildSeed(MemoryAPI memory) {
        try {
            return Long.parseLong(memory.getString(BUILD_SEED_KEY), SEED_RADIX);
        } catch (RuntimeException e) {
            return 0L;
        }
    }

    public static boolean wake(CampaignFleetAPI fleet) {
        return wake(fleet, false);
    }

    public static boolean wake(CampaignFleetAPI fleet, boolean roams) {
        if (!isDormant(fleet)) {
            return false;
        }
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        memory.unset(DORMANT_KEY);
        memory.unset(MemFlags.FLEET_IGNORED_BY_OTHER_FLEETS);
        memory.unset(MemFlags.MEMORY_KEY_MAKE_ALLOW_DISENGAGE);
        memory.unset(MemFlags.MEMORY_KEY_ALLOW_LONG_PURSUIT);
        memory.set(MemFlags.MEMORY_KEY_MAKE_HOSTILE, true);
        memory.set(MemFlags.MEMORY_KEY_NO_REP_IMPACT, true);
        memory.set(MemFlags.MEMORY_KEY_IGNORE_PLAYER_COMMS, true);
        reveal(fleet);
        Vector2f home = new Vector2f(fleet.getLocation());
        if (fleet.getAI() == null) {
            fleet.setAI(Global.getFactory().createFleetAI(fleet));
            fleet.setLocation(home.x, home.y);
        }
        fleet.clearAssignments();
        LocationAPI location = fleet.getContainingLocation();
        if (roams && location instanceof StarSystemAPI system) {
            ChartFleetOrders.patrolSystem(fleet, system);
        } else if (location != null) {
            fleet.addAssignment(FleetAssignment.ORBIT_AGGRESSIVE, location.createToken(home.x, home.y), ChartFleetOrders.ASSIGNMENT_DAYS);
        }
        return true;
    }
}
