package exiledsector.skills.skilleffect.fighter;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.i18n.StyledText;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.EffectText;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.WeaponScope;

record StrikecraftCritical(StatMode mode, CriticalHits.Stat stat) implements EffectBacking {

    @Override
    public void applyToFighterSpawnedByShip(ShipAPI fighter, ShipAPI parentShip, String modId, float magnitude) {
        if (fighter == null) {
            return;
        }
        new StatTarget.CriticalHit(WeaponScope.ALL, stat).apply(fighter.getMutableStats(), modId, mode, magnitude);
        CriticalHits.install(fighter);
    }

    @Override
    public boolean supportsTemporaryGating() {
        return false;
    }

    @Override
    public StyledText description(SkillEffect effect, float magnitude) {
        return EffectText.signed(effect, magnitude).styled();
    }
}
