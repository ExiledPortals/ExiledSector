package exiledsector.skills.skilleffect.fighter;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.FighterWingAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.ShipCombatListener;
import exiledsector.skills.skilleffect.SideArcs;
import exiledsector.skills.skilleffect.TickTimer;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;

final class TerminusRelayListener extends ShipCombatListener implements AdvanceableListener {

    static final String ARC_DAMAGE_KEY = "exiledSector_terminusRelayArcDamage";
    static final float INTERVAL_SECONDS = 10f;
    static final float RANGE = 600f;
    private static final SideArcs.Style ARC = new SideArcs.Style(100000f, "tachyon_lance_emp_impact", 10f,
            new Color(60, 200, 60, 255), new Color(220, 255, 220, 255));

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
                    relay(fighter, arcDamage);
                }
            }
        }
    }

    private void relay(ShipAPI fighter, float arcDamage) {
        ShipAPI target = CombatQueries.nearestShip(fighter.getLocation(), RANGE,
                candidate -> CombatQueries.isHostile(ownerShip, candidate) && CombatQueries.isAliveNotHulk(candidate));
        if (target != null) {
            SideArcs.strike(fighter, new Vector2f(fighter.getLocation()), fighter, target, arcDamage, arcDamage, ARC);
        }
    }
}
