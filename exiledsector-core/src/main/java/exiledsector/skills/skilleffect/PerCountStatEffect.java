package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.i18n.StyledText;

import java.util.function.ToIntFunction;

public record PerCountStatEffect(StatMode mode, StatTarget target, String statKey, boolean lowerIsBetter,
                                 ToIntFunction<MutableShipStatsAPI> counted, float floor) implements EffectBacking {

    private static final float NO_FLOOR = Float.NEGATIVE_INFINITY;

    public PerCountStatEffect(StatMode mode, StatTarget target, String statKey, boolean lowerIsBetter, ToIntFunction<MutableShipStatsAPI> counted) {
        this(mode, target, statKey, lowerIsBetter, counted, NO_FLOOR);
    }

    public static PerCountStatEffect perDMod(StatMode mode, StatTarget target, String statKey, boolean lowerIsBetter) {
        return new PerCountStatEffect(mode, target, statKey, lowerIsBetter, stats -> SkillEffectSupport.countedDMods(stats.getVariant()));
    }

    public static PerCountStatEffect perFighterBay(StatMode mode, StatTarget target, String statKey, boolean lowerIsBetter) {
        return new PerCountStatEffect(mode, target, statKey, lowerIsBetter, stats -> Math.round(stats.getNumFighterBays().getBaseValue()));
    }

    public static PerCountStatEffect perFluxVent(StatMode mode, StatTarget target, String statKey, boolean lowerIsBetter) {
        return new PerCountStatEffect(mode, target, statKey, lowerIsBetter, stats -> {
            ShipVariantAPI variant = stats.getVariant();
            return variant == null ? 0 : variant.getNumFluxVents();
        });
    }

    public PerCountStatEffect withFloor(float totalFloor) {
        return new PerCountStatEffect(mode, target, statKey, lowerIsBetter, counted, totalFloor);
    }

    @Override
    public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
        target.apply(stats, modId, mode, Math.max(magnitude * counted.applyAsInt(stats), floor));
    }

    @Override
    public boolean supportsTemporaryGating() {
        return target.supportsTemporaryGating();
    }

    @Override
    public StyledText description(SkillEffect effect, float magnitude) {
        return mode.describeStat(magnitude, statKey);
    }
}
