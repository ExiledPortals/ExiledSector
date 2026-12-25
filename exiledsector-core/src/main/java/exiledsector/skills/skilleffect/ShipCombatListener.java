package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.combat.CombatQueries;

public abstract class ShipCombatListener {

    protected final ShipAPI ownerShip;
    protected final String modId;
    private final ShipAPI magnitudeHolder;

    protected ShipCombatListener(ShipAPI ownerShip) {
        this(ownerShip, ownerShip, null);
    }

    protected ShipCombatListener(ShipAPI ownerShip, String modIdPrefix) {
        this(ownerShip, ownerShip, modIdPrefix);
    }

    protected ShipCombatListener(ShipAPI ownerShip, ShipAPI magnitudeHolder, String modIdPrefix) {
        this.ownerShip = ownerShip;
        this.magnitudeHolder = magnitudeHolder;
        this.modId = modIdPrefix == null ? null : modIdPrefix + ownerShip.getId();
    }

    protected final float magnitude(String key) {
        return magnitudeHolder.getMutableStats().getDynamic().getValue(key, 0f);
    }

    protected final float magnitude(String key, WeaponAPI weapon) {
        return magnitude(key) + localMagnitude(key, weapon);
    }

    protected final float localMagnitude(String key, WeaponAPI weapon) {
        return WeaponLocalMagnitudes.of(magnitudeHolder, weapon, key);
    }

    protected final boolean anyMagnitude(String key) {
        return magnitude(key) != 0f || WeaponLocalMagnitudes.any(magnitudeHolder, key);
    }

    protected final boolean ownerIsAliveNotHulk() {
        return CombatQueries.isAliveNotHulk(ownerShip);
    }
}
