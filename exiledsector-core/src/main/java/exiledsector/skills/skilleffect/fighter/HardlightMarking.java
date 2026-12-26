package exiledsector.skills.skilleffect.fighter;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import exiledsector.combat.CombatQueries;
import exiledsector.combat.HitMarks;
import exiledsector.combat.LiveCombat;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import org.lwjgl.util.vector.Vector2f;

final class HardlightMarking extends ShipCombatListener {

    static final String PERCENT_PER_HIT_KEY = "exiledSector_fighterFocusFirePercentPerHit";
    static final String MAX_PERCENT_KEY = "exiledSector_fighterFocusFireMaxPercent";
    private static final String MOD_ID_PREFIX = "exiledSector_fighterFocusFire_";

    private final HitMarks hitMarks = new HitMarks();

    HardlightMarking(ShipAPI carrier) {
        super(carrier, MOD_ID_PREFIX);
    }

    static HardlightMarking of(ShipAPI carrier) {
        return SkillEffectSupport.ensureListener(carrier, HardlightMarking.class, HardlightMarking::new);
    }

    static FighterListenerEffect<FighterHits> backing(String magnitudeKey) {
        return new FighterListenerEffect<>(magnitudeKey, FighterHits.class, (fighter, carrier) -> new FighterHits(of(carrier)));
    }

    float hit(ShipAPI target, float hitsWorth) {
        return hitMarks.hit(target, magnitude(PERCENT_PER_HIT_KEY) * hitsWorth, magnitude(MAX_PERCENT_KEY), LiveCombat.elapsedSeconds());
    }

    static final class FighterHits implements DamageDealtModifier {

        private final HardlightMarking marks;

        FighterHits(HardlightMarking marks) {
            this.marks = marks;
        }

        @Override
        public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
            ShipAPI targetShip = CombatQueries.hostileShip(marks.ownerShip, target);
            if (targetShip == null) {
                return null;
            }
            float appliedPercent = marks.hit(targetShip, damage.isDps() ? damage.getDpsDuration() : 1f);
            if (appliedPercent <= 0f) {
                return null;
            }
            damage.getModifier().modifyPercent(marks.modId, appliedPercent);
            return marks.modId;
        }
    }
}
