package exiledsector.ui.socket;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CutStyle;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.ui.SkillTreeSounds;
import exiledsector.ui.VanillaText;

import java.util.ArrayList;
import java.util.List;

final class CraftingBenchOpenFlow {

    private static final float MIN_BUTTON_HEIGHT = 26f;
    private static final float CONFIRM_HEIGHT = 170f;
    private static final float CONFIRM_LINE_HEIGHT = 22f;
    private static final float DEBUG_BUTTON_SHARE = 0.32f;
    private static final float DEBUG_BUTTON_GAP = 6f;

    private enum Control {OPEN_TARGET, DEBUG_ACTION}

    private final CraftingBenchPanel bench;
    private final WormholeButtonFx openFx = new WormholeButtonFx();
    private UIComponentAPI openElement;
    private ButtonAPI embeddedOpenButton;
    private boolean openAllowed;
    private boolean targetOpened;

    CraftingBenchOpenFlow(CraftingBenchPanel bench) {
        this.bench = bench;
    }

    boolean targetOpened() {
        return targetOpened;
    }

    UIComponentAPI element() {
        return openElement;
    }

    boolean showsButton() {
        return bench.support().openTexts() != null && bench.listener().openTarget() != null;
    }

    boolean buttonPressed(Object id) {
        if (id == Control.OPEN_TARGET) {
            openPressed();
            return true;
        }
        if (id == Control.DEBUG_ACTION) {
            debugPressed();
            return true;
        }
        return false;
    }

    void advance(float amount) {
        openFx.advance(amount);
    }

    void renderEmbeddedFx(float alpha) {
        if (openElement != null && embeddedOpenButton != null) {
            PositionAPI open = embeddedOpenButton.getPosition();
            openFx.render(open.getX(), open.getY(), open.getWidth(), open.getHeight(), openAllowed, alpha);
        }
    }

    void reposition() {
        if (openElement != null) {
            openElement.getPosition().inTL(bench.geometry().detailsLeftX(), bench.geometry().openButtonTop());
        }
    }

    private BenchModeSupport.OpenCheck openBlocker() {
        BenchModeSupport.OpenTarget openTarget = bench.listener().openTarget();
        return bench.support().openCheck(Global.getSector(), bench.support().store(), bench.loaded(), openTarget == null ? null : openTarget.target());
    }

    void rebuild() {
        if (!showsButton()) {
            if (openElement != null) {
                bench.panelRoot.removeComponent(openElement);
                openElement = null;
            }
            return;
        }
        if (bench.geometry().embedded()) {
            rebuildEmbedded();
            return;
        }
        CraftingBenchGeometry geometry = bench.geometry();
        BenchModeSupport.OpenCheck blocker = openBlocker();
        BenchModeSupport.OpenTexts openTexts = bench.support().openTexts();
        float buttonWidth = BenchScene.DETAILS_WIDTH * geometry.sceneScale();
        float buttonTop = geometry.openButtonTop();
        float artBottom = geometry.artY(BenchScene.ART_HEIGHT);
        float buttonHeight = Math.min(Math.max(MIN_BUTTON_HEIGHT, BenchScene.OPEN_BUTTON_HEIGHT * geometry.sceneScale()), artBottom - buttonTop);
        BenchModeSupport.DebugAction debugAction = bench.support().debugAction();
        float debugWidth = debugAction == null ? 0f : buttonWidth * DEBUG_BUTTON_SHARE;
        float openWidth = debugAction == null ? buttonWidth : buttonWidth - debugWidth - DEBUG_BUTTON_GAP;
        TooltipMakerAPI element = bench.panelRoot.createUIElement(buttonWidth, buttonHeight, false);
        element.setButtonFontOrbitron20Bold();
        ButtonAPI openButton = element.addButton(Translation.text(openTexts.buttonKey()), Control.OPEN_TARGET, Misc.getBrightPlayerColor(),
                Misc.getDarkPlayerColor(), Alignment.MID, CutStyle.ALL, openWidth, buttonHeight, 0f);
        openButton.setEnabled(blocker.allowsOpening() && !targetOpened);
        openButton.setShowTooltipWhileInactive(true);
        String tooltipText = Translation.text(blocker.allowsOpening() ? openTexts.tooltipKey() : blocker.reasonKey());
        element.addTooltipToPrevious(GameTextTooltip.plain(CraftingBenchPanel.TOOLTIP_WIDTH, tooltipText), TooltipMakerAPI.TooltipLocation.BELOW);
        element.setButtonFontDefault();
        if (debugAction != null) {
            addDebugButton(element, debugAction, openWidth + DEBUG_BUTTON_GAP, debugWidth, buttonHeight);
        }
        openElement = bench.replaceElement(openElement, element, geometry.detailsLeftX(), buttonTop);
    }

    private void rebuildEmbedded() {
        BenchModeSupport.OpenCheck blocker = openBlocker();
        BenchModeSupport.OpenTexts openTexts = bench.support().openTexts();
        BenchLayout.Rect open = bench.geometry().embeddedLayout().openButton();
        openAllowed = blocker.allowsOpening() && !targetOpened;
        TooltipMakerAPI element = bench.panelRoot.createUIElement(open.width(), open.height(), false);
        element.setButtonFontOrbitron20Bold();
        ButtonAPI openButton = element.addButton(Translation.text(openTexts.buttonKey()), Control.OPEN_TARGET, WormholeButtonFx.TEXT_COLOR,
                WormholeButtonFx.BACKGROUND_COLOR, Alignment.MID, CutStyle.ALL, open.width(), open.height(), 0f);
        embeddedOpenButton = openButton;
        openButton.setEnabled(openAllowed);
        openButton.setShowTooltipWhileInactive(true);
        String tooltipText = Translation.text(blocker.allowsOpening() ? openTexts.tooltipKey() : blocker.reasonKey());
        element.addTooltipToPrevious(GameTextTooltip.plain(CraftingBenchPanel.TOOLTIP_WIDTH, tooltipText), TooltipMakerAPI.TooltipLocation.ABOVE);
        element.setButtonFontDefault();
        openElement = bench.replaceElement(openElement, element, open.left(), open.top());
    }

    private void addDebugButton(TooltipMakerAPI element, BenchModeSupport.DebugAction debugAction, float left, float width, float height) {
        ButtonAPI debugButton = element.addButton(Translation.text(debugAction.buttonKey()), Control.DEBUG_ACTION, Misc.getNegativeHighlightColor(),
                Misc.getDarkPlayerColor(), Alignment.MID, CutStyle.ALL, width, height, 0f);
        debugButton.setEnabled(!targetOpened);
        debugButton.getPosition().inTL(left, 0f);
        element.addTooltipToPrevious(GameTextTooltip.plain(CraftingBenchPanel.TOOLTIP_WIDTH, Translation.text(debugAction.tooltipKey())),
                TooltipMakerAPI.TooltipLocation.BELOW);
    }

    void debugPressed() {
        bench.hoverTooltip.hide();
        BenchModeSupport.OpenTarget openTarget = bench.listener().openTarget();
        if (openTarget == null || bench.support().debugAction() == null) {
            return;
        }
        bench.support().runDebugAction(Global.getSector(), bench.loaded(), openTarget.target());
        SkillTreeSounds.panelOpened();
        bench.listener().debugActionApplied();
    }

    private void openPressed() {
        bench.hoverTooltip.hide();
        if (bench.reshaping()) {
            return;
        }
        BenchModeSupport.OpenCheck blocker = openBlocker();
        if (!blocker.allowsOpening()) {
            SkillTreeSounds.refused();
            refuse(Translation.text(blocker.reasonKey()));
            return;
        }
        BenchModeSupport.OpenTarget openTarget = bench.listener().openTarget();
        Item openedItem = bench.loaded();
        Object openedTarget = openTarget == null ? null : openTarget.target();
        List<String> confirmLines = bench.support().confirmLines(openedItem, openTarget);
        List<BenchModeSupport.OpenChoice> choices = bench.support().openChoices(openedItem, openTarget);
        if (choices.isEmpty() && bench.geometry().embedded()) {
            confirmOpen(openedItem, openedTarget);
        } else if (choices.isEmpty()) {
            showOpenConfirm(openedItem, openedTarget, confirmLines);
        } else {
            showChoiceConfirm(openedItem, confirmLines, choices);
        }
    }

    private void refuse(String warning) {
        bench.showWarning(warning);
        rebuild();
        bench.refreshOpacity();
    }

    private void showChoiceConfirm(Item confirmedItem, List<String> confirmLines, List<BenchModeSupport.OpenChoice> choices) {
        int entries = bench.support().openEntries(confirmedItem);
        BenchModeSupport.OpenTexts openTexts = bench.support().openTexts();
        List<String> lines = new ArrayList<>(confirmLines);
        List<String> labels = new ArrayList<>();
        List<Runnable> choiceActions = new ArrayList<>();
        for (BenchModeSupport.OpenChoice choice : choices) {
            if (choice.description() != null && !choice.description().isEmpty()) {
                lines.add(choice.description());
            }
            labels.add(choice.label());
            choiceActions.add(() -> confirmOpen(confirmedItem, choice.target()));
        }
        bench.openChoiceConfirm(element -> writeConfirm(element, openTexts, confirmedItem, entries, lines), labels, choiceActions,
                openTexts.confirmNoKey());
    }

    private void showOpenConfirm(Item confirmedItem, Object openedTarget, List<String> confirmLines) {
        int entries = bench.support().openEntries(confirmedItem);
        BenchModeSupport.OpenTexts openTexts = bench.support().openTexts();
        bench.openConfirm(CONFIRM_HEIGHT + confirmLines.size() * CONFIRM_LINE_HEIGHT,
                element -> writeConfirm(element, openTexts, confirmedItem, entries, confirmLines), openTexts.confirmYesKey(),
                openTexts.confirmNoKey(), () -> confirmOpen(confirmedItem, openedTarget));
    }

    private static void writeConfirm(TooltipMakerAPI element, BenchModeSupport.OpenTexts openTexts, Item openedItem, int entries,
                                     List<String> confirmLines) {
        VanillaText.plainPara(element, Translation.msg(openTexts.confirmTitleKey()).arg("name", openedItem.name()).text(), 0f,
                openedItem.rarity().color());
        if (openTexts.confirmBodyKey() != null) {
            VanillaText.plainPara(element, Translation.text(openTexts.confirmBodyKey()), HoloPanel.LINE_PAD * 2f, Misc.getTextColor());
        }
        for (String line : confirmLines) {
            VanillaText.plainPara(element, line, HoloPanel.LINE_PAD, Misc.getHighlightColor());
        }
        if (openTexts.confirmEntriesKey() != null) {
            VanillaText.plainPara(element, Translation.msg(openTexts.confirmEntriesKey()).count(entries).text(), HoloPanel.LINE_PAD * 2f,
                    Misc.getGrayColor());
        }
    }

    void confirmOpen(Item openedItem, Object openedTarget) {
        if (openedItem == null || openedItem != bench.loaded()) {
            return;
        }
        BenchModeSupport support = bench.support();
        BenchModeSupport.OpenOutcome outcome = support.openAt(Global.getSector(), support.store(), openedItem, support.openEntries(openedItem),
                bench.craftingRandom(), openedTarget);
        String message = Translation.msg(outcome.messageKey()).arg("name", openedItem.name()).text();
        if (!outcome.opened()) {
            SkillTreeSounds.refused();
            refuse(message);
            return;
        }
        targetOpened = true;
        if (outcome.destroyedItem()) {
            bench.burstDestroyedItem(message);
            return;
        }
        support.playOpened();
        if (outcome.itemAfter() != null) {
            bench.showOpenedItem(outcome.itemAfter());
        } else {
            rebuild();
            bench.refreshOpacity();
        }
        bench.listener().targetOpened(message);
    }
}
