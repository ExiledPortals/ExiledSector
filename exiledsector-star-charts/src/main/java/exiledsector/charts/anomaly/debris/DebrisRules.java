package exiledsector.charts.anomaly.debris;

import com.fs.starfarer.api.impl.campaign.ids.Commodities;
import exiledsector.Seeds;
import exiledsector.charts.content.ChartContentPlanner;
import exiledsector.charts.generation.ChartTier;
import exiledsector.data.WeightedPick;
import exiledsector.data.RandomRounding;

import java.util.List;
import java.util.Random;

public final class DebrisRules {

    static final int MIN_FIELDS = 1;
    static final int MAX_FIELDS = 4;
    static final float MIN_FIELD_RADIUS = 300f;
    static final float MAX_FIELD_RADIUS = 450f;
    static final float REVEAL_MARGIN = 600f;
    static final float BOSS_SHARE = 0.5f;
    static final float CORRUPTED_SIZE_MULT = 1.5f;
    static final float CORRUPTED_QUALITY_PERCENT = 30f;
    static final int CORRUPTED_CORE_STEPS = 1;
    static final int CORRUPTED_STRENGTH_BONUS_PERCENT = 20;
    static final int CRAFTING_ITEM_PER_FLEET = 1;
    public static final int MOST_CORRUPTIONS = 2;
    static final float MAX_QUALITY = 1f;
    static final List<String> CORE_LEVELS = List.of(Commodities.GAMMA_CORE, Commodities.BETA_CORE, Commodities.ALPHA_CORE);
    static final List<CoreBand> CORE_BANDS = List.of(
            new CoreBand(1, List.of(3f, 1f, 0f)),
            new CoreBand(5, List.of(1f, 2f, 1f)),
            new CoreBand(10, List.of(0f, 1f, 3f)));

    record CoreBand(int fromTier, List<Float> weights) {
    }

    private DebrisRules() {
    }

    public static int fieldCount(Random random, int extraFields) {
        return MIN_FIELDS + random.nextInt(MAX_FIELDS - MIN_FIELDS + 1) + Math.max(0, extraFields);
    }

    public static int fieldCount(Random random, int extraFields, boolean singleField) {
        int count = fieldCount(random, extraFields);
        return singleField ? MIN_FIELDS : count;
    }

    public static float fieldRadius(Random random) {
        return Seeds.between(random, MIN_FIELD_RADIUS, MAX_FIELD_RADIUS);
    }

    public static float revealRange(float fieldRadius) {
        return fieldRadius + REVEAL_MARGIN;
    }

    public static boolean reveals(float distance, float fleetRadius, float fieldRadius) {
        return distance - Math.max(0f, fleetRadius) <= revealRange(fieldRadius);
    }

    static int corruptionSteps(int corruptions) {
        return Math.max(0, Math.min(MOST_CORRUPTIONS, corruptions));
    }

    static float fleetSize(ChartTier adjustedTier, int corruptions, float increasedSizePercent) {
        float increasedSize = Math.max(0f, 1f + increasedSizePercent / ChartTier.PERCENT);
        return Math.max(adjustedTier.bossSize(), adjustedTier.fleetSize()) * BOSS_SHARE * (float) Math.pow(CORRUPTED_SIZE_MULT, corruptionSteps(corruptions))
                * increasedSize;
    }

    public static float fleetPoints(ChartTier adjustedTier, int corruptions, float increasedSizePercent) {
        return ChartTier.fleetPoints(Math.min(ChartContentPlanner.BOSS_SIZE_CAP, fleetSize(adjustedTier, corruptions, increasedSizePercent)));
    }

    public static int strengthBonus(ChartTier adjustedTier, int corruptions, float increasedSizePercent) {
        return ChartContentPlanner.overflowStrength(fleetSize(adjustedTier, corruptions, increasedSizePercent), ChartContentPlanner.BOSS_SIZE_CAP)
                + corruptionSteps(corruptions) * CORRUPTED_STRENGTH_BONUS_PERCENT;
    }

    public static float quality(ChartTier adjustedTier, int corruptions) {
        float percent = ChartContentPlanner.bossQuality(ChartContentPlanner.fleetQuality(adjustedTier)) + corruptionSteps(corruptions) * CORRUPTED_QUALITY_PERCENT;
        return Math.max(0f, Math.min(MAX_QUALITY, percent / ChartTier.PERCENT));
    }

    static CoreBand bandFor(int tier) {
        CoreBand chosen = CORE_BANDS.get(0);
        for (CoreBand band : CORE_BANDS) {
            if (tier >= band.fromTier()) {
                chosen = band;
            }
        }
        return chosen;
    }

    public static int craftingItemCount(int engrams, float quantityMult, Random random) {
        return RandomRounding.roundWithOneDraw(Math.max(0, engrams) * Math.max(0f, quantityMult), random);
    }

    public static int coreLevel(int tier, Random random) {
        List<Float> weights = bandFor(tier).weights();
        List<Integer> levels = List.of(0, 1, 2);
        return WeightedPick.pick(levels, level -> weights.get(level), random);
    }

    public static String coreId(int coreLevel, int corruptions) {
        int level = Math.max(0, Math.min(CORE_LEVELS.size() - 1, coreLevel + corruptionSteps(corruptions) * CORRUPTED_CORE_STEPS));
        return CORE_LEVELS.get(level);
    }
}
