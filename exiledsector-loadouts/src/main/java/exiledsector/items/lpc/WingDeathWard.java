package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.listeners.DamageTakenModifier;
import exiledsector.LiveCombat;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import org.lwjgl.util.vector.Vector2f;

final class WingDeathWard implements DamageTakenModifier {

    static final float WARD_RANGE = 1000f;
    static final float WARD_SECONDS = 10f;
    private static final String MOD_ID = "exiledSector_unlockedLpcDeathWard";
    private static final String WARDED_UNTIL_KEY = "exiledSector_unlockedLpcWardedUntil";

    private final FighterWingAPI wing;
    private final float reductionPercent;

    WingDeathWard(FighterWingAPI wing, float reductionPercent) {
        this.wing = wing;
        this.reductionPercent = reductionPercent;
    }

    static StrikecraftLine line() {
        return (strikecraft, carrier, modId, value) -> {
            FighterWingAPI wing = strikecraft.getWing();
            if (value <= 0f || wing == null || strikecraft.hasListenerOfClass(WingDeathWard.class)) {
                return;
            }
            strikecraft.addListener(new WingDeathWard(wing, value));
            WingDeathWatch.watch(wing);
        };
    }

    static void ward(FighterWingAPI wing, float nowSeconds) {
        wing.getCustomData().put(WARDED_UNTIL_KEY, nowSeconds + WARD_SECONDS);
    }

    static boolean warded(FighterWingAPI wing, float nowSeconds) {
        return wing.getCustomData().get(WARDED_UNTIL_KEY) instanceof Float wardedUntil && nowSeconds < wardedUntil;
    }

    @Override
    public String modifyDamageTaken(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (!warded(wing, LiveCombat.elapsedSeconds())) {
            return null;
        }
        damage.getModifier().modifyMult(MOD_ID, SkillEffectSupport.reductionMult(reductionPercent));
        return MOD_ID;
    }
}
