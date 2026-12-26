package exiledsector.charts.content;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.impl.campaign.fleets.FleetParamsV3;
import com.fs.starfarer.api.impl.campaign.ids.Abilities;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import exiledsector.charts.ChartIds;
import exiledsector.charts.effect.ChartEnemyShipEffects;
import exiledsector.charts.anomaly.RunFactionDress;
import exiledsector.charts.content.ChartContentPlan.FleetRole;
import exiledsector.charts.content.ChartContentPlan.PlannedFleet;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.generation.ChartTier;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.loot.ChartFleetLedger;
import exiledsector.charts.loot.ChartVanillaLoot;
import exiledsector.compat.VariantsLibCompat;
import exiledsector.i18n.Translation;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;
import java.util.Random;
import java.util.Set;

public final class ChartAnomalyFleets {

    public static final String HOSTILE_TO_FACTION_PREFIX = "$cfai_makeHostile_";
    static final String BOSS_REVEAL_MOD_ID = ChartIds.PREFIX + "boss_reveal";
    static final List<String> HOSTILITY_FLAGS = List.of(MemFlags.MEMORY_KEY_MAKE_HOSTILE, MemFlags.MEMORY_KEY_ALLOW_LONG_PURSUIT, MemFlags.MEMORY_KEY_NO_JUMP,
            MemFlags.MEMORY_KEY_NO_REP_IMPACT, MemFlags.MEMORY_KEY_LOW_REP_IMPACT, MemFlags.MEMORY_KEY_IGNORE_PLAYER_COMMS);
    static final List<String> REMOVED_ABILITIES = List.of(Abilities.GO_DARK, Abilities.TRANSVERSE_JUMP);
    static final Set<String> MEEK_PERSONALITIES = Set.of(Personalities.TIMID, Personalities.CAUTIOUS, Personalities.STEADY);

    public record Spec(String factionId, String fleetType, FleetStrength strength, float freighterPoints, float tankerPoints) {

        public Spec atLeast(float minCombatPoints) {
            FleetStrength raised = strength.atLeast(minCombatPoints);
            return raised == strength ? this : new Spec(factionId, fleetType, raised, freighterPoints, tankerPoints);
        }

        public Spec withCargoShips(float addedFreighterPoints, float addedTankerPoints) {
            return new Spec(factionId, fleetType, strength, freighterPoints + Math.max(0f, addedFreighterPoints),
                    tankerPoints + Math.max(0f, addedTankerPoints));
        }
    }

    private ChartAnomalyFleets() {
    }

    public static ChartTier tier(int tier, ChartGenContext context) {
        return ChartTiers.adjusted(tier, context);
    }

    public static Spec combat(String factionId, String fleetType, ChartTier tier, float sizePercent) {
        return combat(factionId, fleetType, tier, sizePercent, ChartContentPlanner.FLEET_SIZE_CAP);
    }

    public static Spec combat(String factionId, String fleetType, ChartTier tier, float sizePercent, float sizeCap) {
        return new Spec(factionId, fleetType, FleetStrength.regular(tier, sizePercent, sizeCap), 0f, 0f);
    }

    public static Spec bossCombat(String factionId, String fleetType, ChartTier tier, float sizePercent) {
        return new Spec(factionId, fleetType, FleetStrength.boss(tier, sizePercent), 0f, 0f);
    }

    static FleetParamsV3 params(Spec spec, Random random) {
        FleetParamsV3 params = spec.strength().toParams(spec.factionId(), spec.fleetType(), random);
        params.freighterPts = spec.freighterPoints();
        params.tankerPts = spec.tankerPoints();
        params.withOfficers = spec.strength().combatPoints() > 0f;
        return params;
    }

    public static CampaignFleetAPI create(Spec spec, Random random) {
        return create(params(spec, random));
    }

    public static CampaignFleetAPI create(Spec spec, Random random, int maxShipSize, boolean withOfficers) {
        FleetParamsV3 params = params(spec, random);
        params.maxShipSize = maxShipSize;
        params.withOfficers = params.withOfficers && withOfficers;
        return create(params);
    }

    private static CampaignFleetAPI create(FleetParamsV3 params) {
        CampaignFleetAPI fleet = ChartContentGenerator.engine().createFleet(params);
        return fleet == null || fleet.isEmpty() ? null : fleet;
    }

    public static CampaignFleetAPI station(String factionId, String variantId, ChartTier tier, Random random) {
        CampaignFleetAPI station = ChartContentGenerator.engine().createStation(factionId, variantId,
                ChartContentPlanner.STATION_OFFICER_LEVEL + tier.officerLevelBonus(), random);
        return station == null || station.isEmpty() ? null : station;
    }

    public static String stationVariant(String factionId, int tier, Random random) {
        return ChartBosses.pickStation(factionId, tier, random);
    }

    public static CampaignFleetAPI emptyFleet(String factionId, String fleetType) {
        return ChartContentGenerator.engine().createEmptyFleet(factionId, fleetType);
    }

    public static boolean addCoreFlagship(CampaignFleetAPI fleet, String variantId, String aiCoreId, Random random) {
        return fleet != null && ChartContentGenerator.engine().addCoreFlagship(fleet, variantId, aiCoreId, random);
    }

    public static boolean addCoreShip(CampaignFleetAPI fleet, String variantId, String aiCoreId, Random random) {
        return fleet != null && ChartContentGenerator.engine().addCoreShip(fleet, variantId, aiCoreId, random);
    }

    public static void prepare(CampaignFleetAPI fleet, String runId, int tier, long fleetSeed, boolean lootable, ChartGenContext context) {
        prepareForRole(fleet, runId, tier, FleetRole.PATROL, 0, fleetSeed);
        ChartFleetMarks.markAnomalyFleet(fleet);
        if (!lootable) {
            ChartFleetLedger.forgetStart(fleet);
            ChartEnemyShipEffects.grant(fleet, context);
            return;
        }
        arm(fleet, false, context, tier);
    }

    public static CampaignFleetAPI planned(String factionId, PlannedFleet planned, Random random, String runId, int tier, long fleetSeed) {
        CampaignFleetAPI fleet = create(fleetParams(factionId, planned, random));
        if (fleet != null) {
            prepareForRole(fleet, runId, tier, planned.role(), planned.strengthBonus(), fleetSeed);
            ChartFleetMarks.markAnomalyFleet(fleet);
        }
        return fleet;
    }

    static FleetParamsV3 fleetParams(String factionId, PlannedFleet planned, Random fleetRandom) {
        FleetParamsV3 params = planned.strength().toParams(factionId, fleetType(planned.role()), fleetRandom);
        if (planned.role().bossFleet()) {
            params.forceAllowPhaseShipsEtc = true;
        }
        return params;
    }

    static String fleetType(FleetRole role) {
        return switch (role) {
            case GUARD -> FleetTypes.PATROL_MEDIUM;
            case PATROL -> FleetTypes.PATROL_LARGE;
            case BOSS, STATION_GUARD -> FleetTypes.TASK_FORCE;
        };
    }

    static void prepareForRole(CampaignFleetAPI fleet, String runId, int tier, FleetRole role, int strengthBonus, long fleetSeed) {
        markContent(fleet, runId, tier, strengthBonus, fleetSeed, role.bossFleet());
        if (role == FleetRole.STATION_GUARD) {
            fleet.getMemoryWithoutUpdate().unset(MemFlags.MEMORY_KEY_ALLOW_LONG_PURSUIT);
        }
        fleet.setTransponderOn(true);
        for (String abilityId : REMOVED_ABILITIES) {
            if (fleet.hasAbility(abilityId)) {
                fleet.removeAbility(abilityId);
            }
        }
        if (role.bossFleet()) {
            fleet.setName(Translation.gameText(role == FleetRole.STATION_GUARD ? "chart.fleet.bossDefenders.name" : "chart.fleet.boss.name"));
        }
        PersonAPI commander = fleet.getCommander();
        if (commander != null && commander.getPersonalityAPI() != null && MEEK_PERSONALITIES.contains(commander.getPersonalityAPI().getId())) {
            commander.setPersonality(Personalities.AGGRESSIVE);
        }
    }

    static void prepareStation(CampaignFleetAPI station, String runId, int tier, long stationSeed) {
        markContent(station, runId, tier, 0, stationSeed, true);
        station.setName(Translation.gameText("chart.fleet.bossStation.name"));
    }

    public static void markRunFleet(CampaignFleetAPI fleet, String runId, int tier, long fleetSeed) {
        ChartFleetMarks.markRunFleet(fleet.getMemoryWithoutUpdate(), runId, tier, fleetSeed);
        VariantsLibCompat.leaveFleetAlone(fleet);
        ChartFleetLedger.recordStart(fleet);
        fleet.setNoAutoDespawn(true);
        ChartIds.tagContent(fleet, runId);
    }

    private static void markContent(CampaignFleetAPI fleet, String runId, int tier, int strengthBonus, long fleetSeed, boolean boss) {
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        ChartFleetMarks.setStrengthBonus(memory, strengthBonus);
        for (String flag : HOSTILITY_FLAGS) {
            memory.set(flag, true);
        }
        if (boss) {
            memory.set(MemFlags.MEMORY_KEY_MAKE_AGGRESSIVE, true);
            memory.set(MemFlags.FLEET_FIGHT_TO_THE_LAST, true);
            ChartFleetMarks.markBoss(memory);
        }
        markRunFleet(fleet, runId, tier, fleetSeed);
    }

    public static void applyEnemySensorRange(CampaignFleetAPI fleet, float sensorRangeBonus) {
        if (sensorRangeBonus > 0f && fleet.getStats() != null) {
            fleet.getStats().getSensorRangeMod().modifyFlat(ChartIds.ENEMY_SENSOR_MOD_ID, sensorRangeBonus);
        }
    }

    public static void arm(CampaignFleetAPI fleet, boolean boss, ChartGenContext context, int tier) {
        ChartGenContext armingContext = ChartGenContext.orNone(context);
        applyEnemySensorRange(fleet, armingContext.enemySensorRangeBonus());
        ChartEnemyShipEffects.grant(fleet, armingContext);
        ChartVanillaLoot.addToFleet(fleet, boss, armingContext, ChartTiers.clamp(tier));
    }

    public static void named(CampaignFleetAPI fleet, String nameKey) {
        fleet.setName(Translation.gameText(nameKey));
        fleet.setNoFactionInName(true);
    }

    public static void makeHostileTo(CampaignFleetAPI fleet, String enemyFactionId) {
        fleet.getMemoryWithoutUpdate().set(HOSTILE_TO_FACTION_PREFIX + enemyFactionId, true);
    }

    public static void revealBoss(CampaignFleetAPI boss) {
        ChartFleetVisibility.reveal(boss, BOSS_REVEAL_MOD_ID);
    }

    public static void unmarkBossStation(CampaignFleetAPI station) {
        ChartFleetVisibility.conceal(station, BOSS_REVEAL_MOD_ID);
        station.setName(Translation.gameText("chart.fleet.unnamed.station"));
    }

    public static String dress(String runFactionId, RunFactionDress dress) {
        return ChartContentGenerator.engine().dress(runFactionId, dress);
    }

    public static List<ChartSpot> openSpots(StarSystemAPI system, Vector2f entry, Random random) {
        return ChartContentGenerator.clearSpots(ChartContentGenerator.engine().spots(system, random, null, ChartContentGenerator.POI_GAP),
                ChartContentGenerator.hazards(system), entry, ChartContentGenerator.FLEET_WORMHOLE_CLEARANCE);
    }

    public static Vector2f farSideOf(Vector2f entry) {
        return ChartContentGenerator.farSideOf(entry);
    }

    public static CampaignFleetAPI aliveWithTag(LocationAPI location, String tag) {
        if (location == null) {
            return null;
        }
        for (CampaignFleetAPI fleet : location.getFleets()) {
            if (fleet.hasTag(tag) && fleet.isAlive()) {
                return fleet;
            }
        }
        return null;
    }
}
