package exiledsector.skills.skilleffect.fighter;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.ModSounds;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitDamageRestorer;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.TickTimer;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;

final class TerminusRelayListener extends ShipCombatListener implements AdvanceableListener {

    static final String ARC_DAMAGE_KEY = "exiledSector_terminusRelayArcDamage";
    static final float INTERVAL_SECONDS = 10f;
    static final float RANGE = 600f;
    private static final float ARC_MAX_RANGE = 100000f;
    private static final float ARC_THICKNESS = 10f;
    private static final String ARC_SOUND = "tachyon_lance_emp_impact";
    private static final Color ARC_FRINGE = new Color(60, 200, 60, 255);
    private static final Color ARC_CORE = new Color(220, 255, 220, 255);

    private final TickTimer relayTimer = new TickTimer(INTERVAL_SECONDS);

    TerminusRelayListener(ShipAPI ownerShip) {
        super(ownerShip);
    }

    @Override
    public void advance(float amount) {
        if (!relayTimer.advance(amount)) {
            return;
        }
        float arcDamage = magnitude(ARC_DAMAGE_KEY);
        CombatEngineAPI engine = Global.getCombatEngine();
        if (arcDamage <= 0f || engine == null || !ownerIsAliveNotHulk()) {
            return;
        }
        for (FighterWingAPI wing : ownerShip.getAllWings()) {
            for (ShipAPI fighter : wing.getWingMembers()) {
                if (CombatQueries.isAliveNotHulk(fighter)) {
                    relay(engine, fighter, arcDamage);
                }
            }
        }
    }

    private void relay(CombatEngineAPI engine, ShipAPI fighter, float arcDamage) {
        ShipAPI target = CombatQueries.nearestShip(fighter.getLocation(), RANGE,
                candidate -> CombatQueries.isHostile(ownerShip, candidate) && CombatQueries.isAliveNotHulk(candidate));
        if (target == null) {
            return;
        }
        HitDamageRestorer.whileDealingSideDamage(() -> engine.spawnEmpArc(fighter, new Vector2f(fighter.getLocation()), fighter, target,
                DamageType.ENERGY, arcDamage, arcDamage, ARC_MAX_RANGE, ModSounds.orSilent(ARC_SOUND), ARC_THICKNESS, ARC_FRINGE, ARC_CORE));
    }
}
