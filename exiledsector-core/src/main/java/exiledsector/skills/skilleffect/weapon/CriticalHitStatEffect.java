package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.i18n.StyledText;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.EffectText;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;

public record CriticalHitStatEffect(StatMode mode, StatTarget.CriticalHit target, boolean lowerIsBetter) implements EffectBacking {

    public static CriticalHitStatEffect critical(StatMode mode, WeaponScope scope, CriticalHits.Stat stat) {
        return new CriticalHitStatEffect(mode, new StatTarget.CriticalHit(scope, stat), false);
    }

    public static CriticalHitStatEffect criticalTaken(StatMode mode, CriticalHits.Stat stat) {
        return new CriticalHitStatEffect(mode, new StatTarget.CriticalHit(WeaponScope.ALL, stat), true);
    }

    @Override
    public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
        target.apply(stats, modId, mode, magnitude);
    }

    @Override
    public void applyAfterShipCreation(ShipAPI ship, String modId, float magnitude) {
        target.applyAfterShipCreation(ship);
    }

    @Override
    public boolean supportsTemporaryGating() {
        return target.supportsTemporaryGating();
    }

    @Override
    public boolean invertsDescriptionColours() {
        return false;
    }

    @Override
    public StyledText description(SkillEffect effect, float magnitude) {
        return EffectText.signed(effect, magnitude).styled();
    }
}
