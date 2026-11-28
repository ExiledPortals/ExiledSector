package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;

import java.util.function.Supplier;

public final class PlayerStatus {

    private final String statusKey;
    private final String iconPath;
    private final String titleKey;
    private String title;
    private String text;
    private float shownValue = Float.NaN;
    private float otherShownValue = Float.NaN;
    private String shownTextKey;

    public PlayerStatus(String statusKey, String iconPath, String titleKey) {
        this.statusKey = statusKey;
        this.iconPath = iconPath;
        this.titleKey = titleKey;
    }

    public boolean needsText() {
        return text == null;
    }

    public void setText(Supplier<String> gameText) {
        text = I18n.forGameText(gameText);
    }

    public void invalidate() {
        text = null;
    }

    public void showIfPlayer(ShipAPI ship, boolean debuff, Supplier<String> gameText) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null || engine.getPlayerShip() != ship) {
            return;
        }
        if (needsText()) {
            setText(gameText);
        }
        show(engine, debuff);
    }

    public void showIfPlayer(ShipAPI ship, boolean debuff, float shownValue, Supplier<String> gameText) {
        showIfPlayer(ship, debuff, shownValue, 0f, gameText);
    }

    public void showIfPlayer(ShipAPI ship, boolean debuff, String textKey, float shownValue, Supplier<String> gameText) {
        if (!textKey.equals(shownTextKey)) {
            shownTextKey = textKey;
            invalidate();
        }
        showIfPlayer(ship, debuff, shownValue, gameText);
    }

    public void showIfPlayer(ShipAPI ship, boolean debuff, float shownValue, float otherShownValue, Supplier<String> gameText) {
        if (Float.compare(shownValue, this.shownValue) != 0 || Float.compare(otherShownValue, this.otherShownValue) != 0) {
            this.shownValue = shownValue;
            this.otherShownValue = otherShownValue;
            invalidate();
        }
        showIfPlayer(ship, debuff, gameText);
    }

    public void show(CombatEngineAPI engine, boolean debuff) {
        if (title == null) {
            title = Translation.gameText(titleKey);
        }
        engine.maintainStatusForPlayerShip(statusKey, iconPath, title, text, debuff);
    }
}
