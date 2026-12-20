package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import exiledsector.LiveCombat;
import exiledsector.skills.skilleffect.CombatQueries;
import org.lwjgl.util.vector.Vector2f;

import java.util.IdentityHashMap;
import java.util.Map;

final class WingMarkListener implements DamageDealtModifier {

    static final float MAX_DAMAGE_PERCENT = 10f;
    static final float RESET_AFTER_SECONDS = 2f;
    private static final int PRUNE_ABOVE_MARKS = 16;
    private static final String MOD_ID = "exiledSector_unlockedLpcWingMark";
    private static final String WING_DATA_KEY = "exiledSector_unlockedLpcWingMarks";

    private final ShipAPI strikecraft;
    private final WingMarks wingMarks;
    private final float percentPerHit;

    WingMarkListener(ShipAPI strikecraft, float percentPerHit) {
        this.strikecraft = strikecraft;
        this.wingMarks = marksOf(strikecraft.getWing());
        this.percentPerHit = percentPerHit;
    }

    static StrikecraftLine line() {
        return (strikecraft, carrier, modId, value) -> {
            if (value > 0f && strikecraft.getWing() != null && !strikecraft.hasListenerOfClass(WingMarkListener.class)) {
                strikecraft.addListener(new WingMarkListener(strikecraft, value));
            }
        };
    }

    static WingMarks marksOf(FighterWingAPI wing) {
        if (wing == null) {
            return new WingMarks();
        }
        if (!(wing.getCustomData().get(WING_DATA_KEY) instanceof WingMarks marks)) {
            WingMarks created = new WingMarks();
            wing.getCustomData().put(WING_DATA_KEY, created);
            return created;
        }
        return marks;
    }

    @Override
    public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        ShipAPI targetShip = CombatQueries.hostileShip(strikecraft, target);
        WeaponAPI weapon = CombatQueries.weaponBehind(param);
        if (targetShip == null || weapon == null || weapon.getShip() != strikecraft) {
            return null;
        }
        float appliedPercent = wingMarks.hit(targetShip, percentPerHit * (damage.isDps() ? damage.getDpsDuration() : 1f), LiveCombat.elapsedSeconds());
        if (appliedPercent <= 0f) {
            return null;
        }
        damage.getModifier().modifyPercent(MOD_ID, appliedPercent);
        return MOD_ID;
    }

    static final class WingMarks {

        private final Map<ShipAPI, Mark> marksByTarget = new IdentityHashMap<>();

        float hit(ShipAPI target, float addedPercent, float nowSeconds) {
            Mark mark = marksByTarget.computeIfAbsent(target, ignored -> new Mark());
            if (nowSeconds - mark.lastHitSeconds > RESET_AFTER_SECONDS) {
                mark.percent = 0f;
            }
            float appliedPercent = mark.percent;
            mark.percent = Math.min(MAX_DAMAGE_PERCENT, mark.percent + addedPercent);
            mark.lastHitSeconds = nowSeconds;
            if (marksByTarget.size() > PRUNE_ABOVE_MARKS) {
                marksByTarget.values().removeIf(other -> nowSeconds - other.lastHitSeconds > RESET_AFTER_SECONDS);
            }
            return appliedPercent;
        }
    }

    private static final class Mark {
        private float percent;
        private float lastHitSeconds = Float.NEGATIVE_INFINITY;
    }
}
