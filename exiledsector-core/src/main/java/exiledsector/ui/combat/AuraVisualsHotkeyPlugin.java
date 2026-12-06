package exiledsector.ui.combat;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatUIAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.aura.AuraVisuals;

import java.util.List;

public class AuraVisualsHotkeyPlugin extends BaseEveryFrameCombatPlugin {

    private CombatEngineAPI engine;

    @Override
    public void init(CombatEngineAPI engine) {
        this.engine = engine;
    }

    @Override
    public void advance(float amount, List<InputEventAPI> events) {
        int toggleKey = AuraVisuals.toggleKey();
        if (toggleKey <= 0 || engine == null || Global.getCurrentState() != GameState.COMBAT) {
            return;
        }
        for (InputEventAPI event : events) {
            if (!event.isConsumed() && event.isKeyDownEvent() && event.getEventValue() == toggleKey) {
                event.consume();
                announce(AuraVisuals.toggleShown());
            }
        }
    }

    private void announce(boolean shown) {
        CombatUIAPI combatUI = engine.getCombatUI();
        if (combatUI != null) {
            combatUI.addMessage(0, Misc.getTextColor(), Translation.gameText(shown ? "combat.auraVisuals.shown" : "combat.auraVisuals.hidden"));
        }
    }
}
