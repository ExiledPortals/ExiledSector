package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.damage.ArcWeapons;
import exiledsector.skills.skilleffect.Chance;
import exiledsector.skills.skilleffect.damage.HitMix;
import exiledsector.skills.skilleffect.damage.HitMixListener;
import exiledsector.skills.skilleffect.damage.TypeShares;

import java.util.List;
import java.util.Random;

final class DamageConversionListener extends HitMixListener {

    static final String ADAPTIVE_CHANCE_PERCENT_KEY = "exiledSector_adaptiveDamageTypeChancePercent";

    private final List<DamageConversion> conversions = OnHitSkillEffect.damageConversions();
    private final Random random;
    private final ArcWeapons arcWeapons;

    DamageConversionListener(ShipAPI ownerShip) {
        this(ownerShip, new Random());
    }

    DamageConversionListener(ShipAPI ownerShip, Random random) {
        super(ownerShip);
        this.random = random;
        this.arcWeapons = new ArcWeapons(ownerShip);
    }

    @Override
    public void resolve(HitMix.Hit hit) {
        WeaponAPI weapon = arcWeapons.weaponBehind(hit.param(), hit.target());
        if (weapon == null) {
            return;
        }
        DamageType sourceType = hit.param() instanceof BeamAPI ? weapon.getDamageType() : hit.originalType();
        DamageConversion conversion = DamageConversion.first(weapon, WeaponDroneFactory.mountOf(weapon), sourceType, conversions, this::magnitude);
        if (conversion != null && conversion.toEmp()) {
            if (hit.target() instanceof ShipAPI) {
                hit.convertToEmp(conversion.fromType(), conversion.share());
            }
        } else if (conversion != null) {
            hit.convert(conversion.fromType(), conversion.toType(), conversion.share());
        }
        adaptDamageType(hit, weapon);
    }

    private void adaptDamageType(HitMix.Hit hit, WeaponAPI weapon) {
        DamageType adapted = hit.shieldHit() ? DamageType.KINETIC : DamageType.HIGH_EXPLOSIVE;
        float chancePercent = magnitude(ADAPTIVE_CHANCE_PERCENT_KEY, weapon);
        if (hit.target() instanceof ShipAPI && !hit.originalShares().equals(TypeShares.single(adapted)) && Chance.roll(random, chancePercent)) {
            hit.convert(null, adapted, 1f);
        }
    }
}
