package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.DockedStorage;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemStore;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.items.schematic.MasterSchematicRules;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.ui.util.FramedPanelPlugin;
import org.lwjgl.input.Keyboard;

import java.util.List;

final class MasterSchematicOffer extends BaseCustomUIPanelPlugin {

    private static final float DIALOG_WIDTH = 460f;
    private static final float DIALOG_HEIGHT = 170f;
    private static final float PAD = 12f;
    private static final float GAP = 6f;
    private static final float LINE_PAD = 3f;
    private static final float BUTTON_HEIGHT = 26f;

    enum Choice {USE, DECLINE}

    private final String ownerShipId;
    private final Runnable used;
    private final Runnable declined;
    private CustomPanelAPI hostPanel;
    private CustomPanelAPI offerPanel;
    private Choice pendingChoice;

    private MasterSchematicOffer(String ownerShipId, Runnable used, Runnable declined) {
        this.ownerShipId = ownerShipId;
        this.used = used;
        this.declined = declined;
    }

    static MasterSchematicOffer open(CustomPanelAPI hostPanel, String ownerShipId, Runnable used, Runnable declined) {
        MasterSchematicOffer offer = new MasterSchematicOffer(ownerShipId, used, declined);
        offer.attach(hostPanel, heldAfterMovingCargo());
        return offer;
    }

    private static int heldAfterMovingCargo() {
        ItemStore store = ItemStore.get();
        for (CargoAPI cargo : DockedStorage.withPlayerFleetCargo()) {
            for (CargoStackAPI stack : cargo.getStacksCopy()) {
                MasterSchematic.STACK_ABSORBER.absorb(store, cargo, stack);
            }
        }
        return store.masterSchematicCount();
    }

    private void attach(CustomPanelAPI hostPanel, int held) {
        this.hostPanel = hostPanel;
        PositionAPI hostPosition = hostPanel.getPosition();
        offerPanel = Global.getSettings().createCustom(hostPosition.getWidth(), hostPosition.getHeight(), this);
        hostPanel.addComponent(offerPanel).inTL(0f, 0f);
        CustomPanelAPI dialogPanel = Global.getSettings().createCustom(DIALOG_WIDTH, DIALOG_HEIGHT,
                new FramedPanelPlugin(this::buttonChosen));
        TooltipMakerAPI element = dialogPanel.createUIElement(DIALOG_WIDTH - PAD * 2f, DIALOG_HEIGHT - PAD * 2f, false);
        I18n.forGameText(() -> {
            if (held > 0) {
                writeOffer(element, held);
            } else {
                writeRefusal(element);
            }
        });
        dialogPanel.addUIElement(element).inTL(PAD, PAD);
        offerPanel.addComponent(dialogPanel).inTL((hostPosition.getWidth() - DIALOG_WIDTH) / 2f, (hostPosition.getHeight() - DIALOG_HEIGHT) / 2f);
    }

    private static void writeOffer(TooltipMakerAPI element, int held) {
        VanillaText.plainPara(element, Translation.text("masterSchematic.confirm.title"), 0f, MasterSchematic.COLOR);
        VanillaText.plainPara(element, Translation.msg("masterSchematic.confirm.body").count(held).text(), LINE_PAD * 2f, Misc.getTextColor());
        float buttonWidth = (DIALOG_WIDTH - PAD * 2f - GAP) / 2f;
        ButtonAPI useButton = element.addButton(Translation.text("masterSchematic.confirm.use"), Choice.USE, buttonWidth, BUTTON_HEIGHT, 0f);
        useButton.setShortcut(Keyboard.KEY_RETURN, false);
        useButton.getPosition().inBR(0f, 0f);
        element.addButton(Translation.text("masterSchematic.confirm.cancel"), Choice.DECLINE, buttonWidth, BUTTON_HEIGHT, 0f)
                .getPosition().inBL(0f, 0f);
    }

    private static void writeRefusal(TooltipMakerAPI element) {
        VanillaText.plainPara(element, Translation.text("masterSchematic.refusal.title"), 0f, Misc.getNegativeHighlightColor());
        VanillaText.plainPara(element, Translation.text("masterSchematic.refusal.body"), LINE_PAD * 2f, Misc.getTextColor());
        ButtonAPI closeButton = element.addButton(Translation.text("masterSchematic.refusal.close"), Choice.DECLINE, DIALOG_WIDTH - PAD * 2f,
                BUTTON_HEIGHT, 0f);
        closeButton.setShortcut(Keyboard.KEY_RETURN, false);
        closeButton.getPosition().inBL(0f, 0f);
    }

    private void buttonChosen(Object buttonId) {
        if (buttonId instanceof Choice choice && pendingChoice == null) {
            pendingChoice = choice;
        }
    }

    @Override
    public void processInput(List<InputEventAPI> events) {
        for (InputEventAPI event : events) {
            if (event.isConsumed()) {
                continue;
            }
            if (event.isKeyboardEvent() && event.getEventValue() == Keyboard.KEY_ESCAPE) {
                if (event.isKeyDownEvent()) {
                    buttonChosen(Choice.DECLINE);
                }
                event.consume();
            } else if (event.isMouseDownEvent() || event.isMouseScrollEvent()) {
                event.consume();
            }
        }
    }

    @Override
    public void advance(float amount) {
        Choice choice = pendingChoice;
        if (choice == null || offerPanel == null) {
            return;
        }
        pendingChoice = null;
        dismiss();
        if (choice == Choice.USE && MasterSchematicRules.use(ShipSkillDataManager.get(ownerShipId), ItemStore.get())) {
            SkillTreeSounds.socketed();
            used.run();
        } else {
            declined.run();
        }
    }

    void dismiss() {
        if (offerPanel != null) {
            hostPanel.removeComponent(offerPanel);
            offerPanel = null;
        }
    }
}
