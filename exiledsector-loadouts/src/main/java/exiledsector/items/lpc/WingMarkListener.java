package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import exiledsector.combat.CombatData;
import exiledsector.combat.CombatQueries;
import exiledsector.combat.HitMarks;
import exiledsector.combat.LiveCombat;
import org.lwjgl.util.vector.Vector2f;

final class WingMarkListener implements DamageDealtModifier {

    static final float MAX_DAMAGE_PERCENT = 10f;
    private static final String MOD_ID = "exiledSector_unlockedLpcWingMark";
    private static final String WING_DATA_KEY = "exiledSector_unlockedLpcWingMarks";

    private final ShipAPI strikecraft;
    private final HitMarks wingMarks;
    private final float percentPerHit;

    WingMarkListener(ShipAPI strikecraft, float percentPerHit) {
        this.strikecraft = strikecraft;
        this.wingMarks = CombatData.getOrCreate(strikecraft.getWing(), WING_DATA_KEY, HitMarks.class, HitMarks::new);
        this.percentPerHit = percentPerHit;
    }

    static StrikecraftLine line() {
        return StrikecraftLine.listener(WingMarkListener.class, (strikecraft, carrier, value) -> new WingMarkListener(strikecraft, value));
    }

    @Override
    public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        ShipAPI targetShip = CombatQueries.hostileShip(strikecraft, target);
        WeaponAPI weapon = CombatQueries.weaponBehind(param);
        if (targetShip == null || weapon == null || weapon.getShip() != strikecraft) {
            return null;
        }
        float appliedPercent = wingMarks.hit(targetShip, percentPerHit * (damage.isDps() ? damage.getDpsDuration() : 1f), MAX_DAMAGE_PERCENT,
                LiveCombat.elapsedSeconds());
        if (appliedPercent <= 0f) {
            return null;
        }
        damage.getModifier().modifyPercent(MOD_ID, appliedPercent);
        return MOD_ID;
    }
}
