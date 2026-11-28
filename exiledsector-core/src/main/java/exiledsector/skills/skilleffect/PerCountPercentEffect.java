package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import exiledsector.i18n.StyledText;

import java.util.function.ToIntFunction;

public record PerCountPercentEffect(StatTarget target, String statKey, boolean lowerIsBetter, ToIntFunction<MutableShipStatsAPI> counted)
        implements EffectBacking {

    public static PerCountPercentEffect perDMod(StatTarget target, String statKey, boolean lowerIsBetter) {
        return new PerCountPercentEffect(target, statKey, lowerIsBetter, stats -> SkillEffectSupport.countedDMods(stats.getVariant()));
    }

    @Override
    public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
        target.apply(stats, modId, StatMode.PERCENT, magnitude * counted.applyAsInt(stats));
    }

    @Override
    public boolean supportsTemporaryGating() {
        return target.supportsTemporaryGating();
    }

    @Override
    public StyledText description(SkillEffect effect, float magnitude) {
        return StatMode.PERCENT.describeStat(magnitude, statKey);
    }
}
