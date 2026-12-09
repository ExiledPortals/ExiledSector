package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;

import java.util.List;

final class HelixBeamSweep implements AdvanceableListener {

    private final List<HelixBeamWeapon> weapons;
    private boolean tracked;

    HelixBeamSweep(List<HelixBeamWeapon> weapons) {
        this.weapons = List.copyOf(weapons);
    }

    List<HelixBeamWeapon> weapons() {
        return weapons;
    }

    @Override
    public void advance(float amount) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null) {
            return;
        }
        if (!tracked) {
            HelixBeamRenderer.in(engine).track(weapons);
            tracked = true;
        }
        float elapsedSeconds = engine.getTotalElapsedTime(false);
        for (HelixBeamWeapon weapon : weapons) {
            weapon.sweep(amount, elapsedSeconds);
        }
    }
}
