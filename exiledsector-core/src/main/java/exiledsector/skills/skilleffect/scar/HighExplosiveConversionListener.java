package exiledsector.skills.skilleffect.scar;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.damage.ArcWeapons;
import exiledsector.skills.skilleffect.Chance;
import exiledsector.combat.CombatQueries;
import exiledsector.skills.skilleffect.damage.HitMix;
import exiledsector.skills.skilleffect.damage.HitMixListener;
import exiledsector.skills.skilleffect.damage.TypeShares;

import java.util.Random;

final class HighExplosiveConversionListener extends HitMixListener {

    static final String CHANCE_PERCENT_KEY = "exiledSector_scarHighExplosiveConversionChancePercent";

    private final Random random;
    private final ArcWeapons arcWeapons;

    HighExplosiveConversionListener(ShipAPI ownerShip) {
        this(ownerShip, new Random());
    }

    HighExplosiveConversionListener(ShipAPI ownerShip, Random random) {
        super(ownerShip);
        this.random = random;
        this.arcWeapons = new ArcWeapons(ownerShip);
    }

    static boolean converts(TypeShares shares) {
        return shares.share(DamageType.KINETIC) > 0f || shares.share(DamageType.ENERGY) > 0f;
    }

    @Override
    public void resolve(HitMix.Hit hit) {
        boolean fromWeapon = arcWeapons.weaponBehind(hit.param(), hit.target()) != null;
        if (!fromWeapon || CombatQueries.hostileShip(ownerShip, hit.target()) == null || !converts(hit.originalShares())) {
            return;
        }
        if (Chance.roll(random, magnitude(CHANCE_PERCENT_KEY))) {
            hit.convert(null, DamageType.HIGH_EXPLOSIVE, 1f);
        }
    }
}
