package exiledsector.charts.anomaly.convoy;

import exiledsector.charts.generation.ChartTier;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.data.RandomRounding;

import java.util.Random;

public final class ConvoyRules {

    public static final String FACTION_ID = "exiledSector_convoy";
    public static final String LOOT_SCOPE = "convoy";
    public static final String CARGO_SITE = "exiledSector_chart_convoy";
    static final int MIN_WAYPOINTS = 2;
    static final int MAX_WAYPOINTS = 4;
    static final int MAX_CONVOYS = 3;
    static final float EDGE_MARGIN = 2000f;
    static final float DEPARTURE_DAYS = 5f;
    static final float STOP_DAYS = 1f;
    static final float UNLOAD_DAYS = 3f;
    static final float CHECK_DAYS = 0.05f;
    static final float SPAWN_SPREAD = 300f;
    static final float ESCORT_BOSS_SHARE = 1.7f;
    static final float FREIGHTER_POINTS = 40f;
    static final float FREIGHTER_POINTS_PER_TIER = 10f;
    static final float TANKER_SHARE = 0.25f;
    static final float FREIGHTER_GUARD_POINTS = 5f;
    static final float CARGO_STEPS_PER_FREIGHTER_POINT = 0.03f;
    static final float POD_SHARE = 1f;
    static final float ITEM_CHANCE_PER_TIER = 0.1f;
    static final float TERRAIN_BURN = 0.8f;
    static final float DELIVERED_SHARE = 0.8f;
    static final float PULSE_REPEAT_DAYS = 0.15f;
    static final float PERCENT = 100f;

    /*
     * @sps convoy-rules.constructor
     * @what Restrict construction of the static convoy rules utility to this class.
     * @params none
     * @sideEffects none
     */
    private ConvoyRules() {
    }

    static float freighterPoints(int tier) {
        return FREIGHTER_POINTS + FREIGHTER_POINTS_PER_TIER * (ChartTiers.clamp(tier) - 1);
    }

    static float escortSize(ChartTier tier, float escortMult) {
        return Math.max(tier.bossSize(), tier.fleetSize()) * ESCORT_BOSS_SHARE * Math.max(0f, escortMult);
    }

    static int convoyCount(float extraConvoys) {
        return Math.max(1, Math.min(MAX_CONVOYS, 1 + Math.round(extraConvoys)));
    }

    static int convoyCount(float extraConvoys, float extraConvoyChancePercent, Random random) {
        float chance = Math.max(0f, extraConvoyChancePercent) / PERCENT;
        int chanced = RandomRounding.roundWithOneDraw(chance, random);
        return convoyCount(Math.round(extraConvoys) + (float) chanced);
    }

    static float escortMult(float escortPercent, float fleetSizePercent) {
        return Math.max(0f, 1f + (escortPercent + fleetSizePercent) / PERCENT);
    }

    static float cargoSteps(float freighterPoints) {
        return Math.max(0f, freighterPoints) * CARGO_STEPS_PER_FREIGHTER_POINT;
    }

    static float itemChanceMult(int tier) {
        return 1f + ITEM_CHANCE_PER_TIER * (ChartTiers.clamp(tier) - 1);
    }
}
