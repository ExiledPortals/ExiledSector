package exiledsector.charts.effect;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.BaseEveryFrameCombatPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.ui.combat.PlayerAutopilot;

import java.util.List;

public class ChartAutopilotPlugin extends BaseEveryFrameCombatPlugin {

    static final String TURN_OFF_SETTING = "shipControlsTurnOffAutopilot";
    static final String TOGGLE_CONTROL = "C2_TOGGLE_AUTOPILOT";
    static final int NO_KEY = -1;
    private static Boolean savedTurnOffSetting;

    private CombatEngineAPI engine;
    private boolean active;
    private boolean announced;
    private int toggleKey = NO_KEY;

    @Override
    public void init(CombatEngineAPI engine) {
        this.engine = engine;
        announced = false;
        active = ChartCombatPlugins.isCampaignBattle(engine) && ChartPlayerModifiers.battleRules().autopilotForced();
        holdTurnOffSetting(Global.getSettings(), active);
        toggleKey = active ? toggleKeyCode(Global.getSettings()) : NO_KEY;
    }

    static void holdTurnOffSetting(SettingsAPI settings, boolean forced) {
        if (forced) {
            if (savedTurnOffSetting == null) {
                savedTurnOffSetting = settings.getBoolean(TURN_OFF_SETTING);
            }
            settings.setBoolean(TURN_OFF_SETTING, false);
        } else if (savedTurnOffSetting != null) {
            settings.setBoolean(TURN_OFF_SETTING, savedTurnOffSetting);
            savedTurnOffSetting = null;
        }
    }

    static int toggleKeyCode(SettingsAPI settings) {
        try {
            String keyName = settings.getControlStringForEnumName(TOGGLE_CONTROL);
            return keyName == null || keyName.isEmpty() ? NO_KEY : settings.getCodeFor(keyName);
        } catch (RuntimeException e) {
            return NO_KEY;
        }
    }

    @Override
    public void processInputPreCoreControls(float amount, List<InputEventAPI> events) {
        if (!active || toggleKey == NO_KEY || events == null) {
            return;
        }
        for (InputEventAPI event : events) {
            if (!event.isConsumed() && (event.isKeyDownEvent() || event.isKeyUpEvent()) && event.getEventValue() == toggleKey) {
                event.consume();
            }
        }
    }

    @Override
    public void advance(float amount, List<InputEventAPI> events) {
        if (!active || !PlayerAutopilot.needsAutopilot(engine.getPlayerShip())) {
            return;
        }
        active = PlayerAutopilot.turnOn(engine);
        if (active && !announced) {
            announced = true;
            engine.getCombatUI().addMessage(0, Misc.getNegativeHighlightColor(),
                    I18n.forGameText(() -> Translation.msg("chart.combat.autopilotLocked").text()));
        }
    }
}
