package exiledsector.items.weapon;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.skills.skilleffect.Chance;
import exiledsector.combat.CombatQueries;
import exiledsector.skills.skilleffect.damage.HitDamageRestorer;
import exiledsector.skills.skilleffect.damage.HitSideEffectListener;
import exiledsector.skills.skilleffect.NearestShipPart;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.Random;

final class UnlockedWeaponArcListener extends HitSideEffectListener {

    static final String CHANCE_PERCENT_KEY = "exiledSector_unlockedWeaponHullHitArcChancePercent";
    static final float ARC_EMP = 150f;
    static final Color PROJECTILE_FRINGE = new Color(110, 170, 255, 255);
    static final Color PROJECTILE_CORE = new Color(215, 235, 255, 155);
    private static final float ARC_THICKNESS = 10f;
    private static final Color ARC_FRINGE = new Color(80, 140, 255, 255);
    private static final Color ARC_CORE = new Color(225, 240, 255, 255);

    private final Random random;

    UnlockedWeaponArcListener(ShipAPI ownerShip) {
        this(ownerShip, new Random());
    }

    UnlockedWeaponArcListener(ShipAPI ownerShip, Random random) {
        super(ownerShip);
        this.random = random;
    }

    @Override
    protected void onHit(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        ShipAPI hitShip = CombatQueries.hostileLiveShip(ownerShip, target);
        WeaponAPI weapon = CombatQueries.weaponBehind(param);
        if (shieldHit || hitShip == null || hitShip.isFighter() || weapon == null || weapon.getShip() != ownerShip || !ownerIsAliveNotHulk()) {
            return;
        }
        float chancePercent = localMagnitude(CHANCE_PERCENT_KEY, weapon);
        if (chancePercent <= 0f || !Chance.roll(random, chancePercent)) {
            return;
        }
        NearestShipPart nearestPart = NearestShipPart.of(hitShip, point);
        if (nearestPart != null) {
            arc(hitShip, new Vector2f(point), new Vector2f(nearestPart.location()));
        }
    }

    private void arc(ShipAPI hitShip, Vector2f from, Vector2f partLocation) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null) {
            return;
        }
        engine.spawnEmpArcVisual(from, hitShip, partLocation, hitShip, ARC_THICKNESS, ARC_FRINGE, ARC_CORE);
        HitDamageRestorer.whileDealingSideDamage(() -> {
            engine.applyDamage(hitShip, partLocation, 0f, DamageType.ENERGY, ARC_EMP, true, false, ownerShip);
            return null;
        });
    }
}
