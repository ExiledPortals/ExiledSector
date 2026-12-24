package exiledsector.skills.npc.weapon;

import exiledsector.SpecTraits;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.DerivedWeaponStatsAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.ProjectileSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;

import java.util.Set;

public record NpcFireTraits(boolean pointDefense, boolean beam, boolean missileType, float projectileSpeed, boolean recoilSpread,
                            boolean usesAmmo, boolean regeneratesAmmo, float sustainedFluxPerSecond, float hitStrengthPercentile) {

    public static final NpcFireTraits NONE = new NpcFireTraits(false, false, false, 0f, false, false, false, 0f, 0f);

    static NpcFireTraits of(WeaponSpecAPI spec) {
        Set<AIHints> hints = NpcWeaponMeasures.hintsOf(spec);
        boolean pointDefense = SpecTraits.isPointDefense(spec);
        boolean usesAmmo = spec.usesAmmo() && spec.getMaxAmmo() > 0;
        DerivedWeaponStatsAPI derived = spec.getDerivedStats();
        float sustainedFluxPerSecond = derived == null ? 0f : positive(derived.getSustainedFluxPerSecond());
        return new NpcFireTraits(pointDefense, spec.isBeam(), spec.getType() == WeaponType.MISSILE, projectileSpeedOf(spec),
                !spec.isBeam() && spec.getSpreadBuildup() > 0f, usesAmmo, usesAmmo && spec.getAmmoPerSecond() > 0f, sustainedFluxPerSecond, 0f);
    }

    private static float projectileSpeedOf(WeaponSpecAPI spec) {
        if (spec.isBeam() || spec.isUnaffectedByProjectileSpeedBonuses() || !(spec.getProjectileSpec() instanceof ProjectileSpecAPI shotSpec)) {
            return 0f;
        }
        return positive(shotSpec.getMoveSpeed(null, null));
    }

    private static float positive(float value) {
        return Float.isNaN(value) || Float.isInfinite(value) || value < 0f ? 0f : value;
    }

    public boolean countsHitStrength() {
        return !beam && !pointDefense;
    }

    NpcFireTraits withHitStrengthPercentile(float percentile) {
        return new NpcFireTraits(pointDefense, beam, missileType, projectileSpeed, recoilSpread, usesAmmo, regeneratesAmmo, sustainedFluxPerSecond,
                percentile);
    }
}
