package exiledsector.charts.anomaly.forge;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.characters.PersonAPI;
import exiledsector.charts.anomaly.AnomalyDialog;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.ui.SierraLines;
import exiledsector.ui.VanillaText;

public class ConcordForgeDialog extends AnomalyDialog {

    static final String KEY_PREFIX = "chart.anomaly.concord_forge.";

    enum Step {
        OPEN_CHANNEL("openChannel", "greeting"),
        ASK("ask", "song"),
        DOCK("dock", "entering"),
        TAKE("take", "found");

        private final String optionKey;
        private final String textKey;

        Step(String optionKey, String textKey) {
            this.optionKey = optionKey;
            this.textKey = textKey;
        }

        String optionKey() {
            return KEY_PREFIX + "option." + optionKey;
        }

        String textKey() {
            return KEY_PREFIX + textKey;
        }

        Step next() {
            int next = ordinal() + 1;
            return next < values().length ? values()[next] : null;
        }
    }

    private SectorEntityToken forge;

    @Override
    protected void open() {
        forge = dialog().getInteractionTarget();
        showEntityVisual(forge);
        if (ConcordForge.found()) {
            narrate("silent");
        } else if (!SecretsOfTheFrontierCompat.playerHasSierra() || ConcordForge.emitter() == null) {
            narrate("description");
            narrate("unanswered");
        } else {
            narrate("description");
            narrate("request");
            offer(Step.OPEN_CHANNEL);
            return;
        }
        options().clearOptions();
        addLeaveOption();
    }

    @Override
    public void optionSelected(String optionText, Object optionData) {
        if (!(optionData instanceof Step step)) {
            dialog().dismiss();
            return;
        }
        switch (step) {
            case OPEN_CHANNEL -> showSierra();
            case DOCK -> showEntityVisual(forge);
            default -> {
            }
        }
        if (step == Step.TAKE) {
            takeEmitter();
            return;
        }
        speak(step.textKey());
        offer(step.next());
    }

    private void showSierra() {
        PersonAPI sierra = SecretsOfTheFrontierCompat.sierra();
        if (sierra != null) {
            dialog().getVisualPanel().showPersonInfo(sierra, true);
        }
    }

    private void takeEmitter() {
        options().clearOptions();
        if (!ConcordForge.grant(text(), forge == null ? null : forge.getContainingLocation())) {
            narrate("silent");
            addLeaveOption();
            return;
        }
        speak(Step.TAKE.textKey());
        narrate("ghostsLeave");
        speak(KEY_PREFIX + "farewell");
        addLeaveOption();
    }

    private void offer(Step step) {
        options().clearOptions();
        if (step != null) {
            options().addOption(Translation.gameText(step.optionKey()), step);
        }
        addLeaveOption();
    }

    private void narrate(String key) {
        VanillaText.plainPara(text(), Translation.gameText(KEY_PREFIX + key));
    }

    private void speak(String key) {
        SierraLines.add(text(), I18n.forGameText(() -> Translation.msg(key)
                .arg("kindred", SecretsOfTheFrontierCompat.kindred(false, Translation.text(KEY_PREFIX + "kindred")))
                .arg("Kindred", SecretsOfTheFrontierCompat.kindred(true, Translation.text(KEY_PREFIX + "kindredCapitalised"))).text()));
    }
}
