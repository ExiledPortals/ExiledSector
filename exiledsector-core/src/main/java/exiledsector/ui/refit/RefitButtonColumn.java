package exiledsector.ui.refit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BaseCustomUIPanelPlugin;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.CutStyle;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ExiledSector;
import exiledsector.compat.ExoticaCompat;
import exiledsector.domain.DomainContributions;
import exiledsector.i18n.Translation;
import exiledsector.ui.bench.CraftingBenchRefitButton;
import exiledsector.ui.bench.HullCraftingBench;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

import static exiledsector.ui.refit.UiReflection.call;

public final class RefitButtonColumn {

    public record ButtonSpec(String id, String labelKey, IntSupplier hotkey, BooleanSupplier wanted, Runnable press) {
    }

    static final ButtonSpec BENCH_BUTTON = new ButtonSpec("exiledSector_craftingBenchButton", CraftingBenchRefitButton.BUTTON_KEY,
            RefitButtonConfig::benchKey, () -> RefitButtonConfig.buttonUnderHullMods() && HullCraftingBench.offered(),
            () -> CraftingBenchRefitButton.openPanel(null));
    static final float GAP_BELOW_BUILD_IN = 3f;
    static final float GAP_BETWEEN_BUTTONS = 3f;
    static final float X_ALIGN_OFFSET = -5f;
    static final float HIDDEN_OFFSET = -10000f;
    static final String MAGICLIB_PAINTJOB_BUTTON_ID = "PAINTJOB_BUTTON";
    private static final DomainContributions<ButtonSpec> DOMAIN_BUTTONS = DomainContributions.fromEveryDomain(domain -> domain.refitButtons().stream()
            .map(button -> new ButtonSpec(button.id(), button.labelKey(), button.hotkey(),
                    () -> domain.enabled() && button.wanted().getAsBoolean(), button.press()))
            .toList());

    private static final InjectionGuard GUARD = new InjectionGuard(RefitButtonColumn.class,
            ExiledSector.LOG_PREFIX + "Could not add the buttons under the hull mods in the refit screen; they stay off until the game restarts");

    private static boolean attachedToRefitScreen;

    private RefitButtonColumn() {
    }

    static List<ButtonSpec> buttons() {
        List<ButtonSpec> buttons = new ArrayList<>(DOMAIN_BUTTONS.all());
        buttons.add(BENCH_BUTTON);
        return buttons;
    }

    public static boolean working() {
        return !GUARD.failed() && attachedToRefitScreen;
    }

    public static boolean attachable() {
        return !GUARD.failed();
    }

    public static void attachToRefitScreen(CampaignUIAPI campaignUI) {
        if (GUARD.failed()) return;
        Object refitMods;
        try {
            Object refitPanel = call(call(UiReflection.coreUI(campaignUI), "getCurrentTab"), "getRefitPanel");
            refitMods = call(call(refitPanel, "getModDisplay"), "getMods");
        } catch (Throwable e) {
            GUARD.disable(e);
            return;
        }
        attach(refitMods);
    }

    public static void attach(Object modWidget) {
        attachedToRefitScreen = false;
        if (GUARD.failed() || !(modWidget instanceof UIPanelAPI widget)) return;
        try {
            List<CustomPanelAPI> attachedContainers = UiReflection.childPanelsWithPlugin(widget, ColumnButton.class);
            if (!attachedContainers.isEmpty()) {
                attachedToRefitScreen = true;
                boolean changed = false;
                for (CustomPanelAPI container : attachedContainers) {
                    changed |= ((ColumnButton) container.getPlugin()).showWanted(container);
                }
                if (call(widget, "getPerm") instanceof ButtonAPI buildIn) {
                    if (changed) stack(attachedContainers, buildIn);
                    placeMagicLibPaintjobButton(widget, attachedContainers, buildIn);
                }
                return;
            }
            if (!RefitButtonConfig.buttonUnderHullMods() || !(call(widget, "getPerm") instanceof ButtonAPI buildIn)) return;
            PositionAPI buildInPosition = buildIn.getPosition();
            float buttonWidth = buildInPosition.getWidth();
            float buttonHeight = buildInPosition.getHeight();
            List<CustomPanelAPI> containers = new ArrayList<>();
            for (ButtonSpec button : buttons()) {
                CustomPanelAPI container = create(button, buttonWidth, buttonHeight);
                ColumnButton plugin = (ColumnButton) container.getPlugin();
                plugin.placement = widget.addComponent(container);
                plugin.showWanted(container);
                containers.add(container);
            }
            stack(containers, buildIn);
            placeMagicLibPaintjobButton(widget, containers, buildIn);
            attachedToRefitScreen = true;
        } catch (Throwable e) {
            GUARD.disable(e);
        }
    }

    static void stack(List<CustomPanelAPI> containers, ButtonAPI buildIn) {
        CustomPanelAPI above = null;
        for (CustomPanelAPI container : containers) {
            ColumnButton plugin = (ColumnButton) container.getPlugin();
            if (plugin.placement == null || !plugin.buttonShown) continue;
            if (above == null) {
                plugin.placement.belowMid(buildIn, gapBelowBuildIn(buildIn.getPosition().getHeight())).setXAlignOffset(X_ALIGN_OFFSET);
            } else {
                plugin.placement.belowMid(above, GAP_BETWEEN_BUTTONS);
            }
            above = container;
        }
        if (above == null) return;
        for (CustomPanelAPI container : containers) {
            ColumnButton plugin = (ColumnButton) container.getPlugin();
            if (plugin.placement != null && !plugin.buttonShown) plugin.placement.inTL(HIDDEN_OFFSET, HIDDEN_OFFSET);
        }
    }

    static void placeMagicLibPaintjobButton(UIPanelAPI widget, List<CustomPanelAPI> containers, ButtonAPI buildIn) throws Throwable {
        CustomPanelAPI lowestShown = null;
        for (CustomPanelAPI container : containers) {
            if (((ColumnButton) container.getPlugin()).buttonShown) lowestShown = container;
        }
        for (Object child : UiReflection.children(widget)) {
            if (child instanceof ButtonAPI paintjobButton && MAGICLIB_PAINTJOB_BUTTON_ID.equals(paintjobButton.getCustomData())) {
                if (lowestShown != null) {
                    paintjobButton.getPosition().belowMid(lowestShown, GAP_BETWEEN_BUTTONS).setXAlignOffset(0f);
                } else {
                    paintjobButton.getPosition().belowMid(buildIn, gapBelowBuildIn(buildIn.getPosition().getHeight())).setXAlignOffset(X_ALIGN_OFFSET);
                }
            }
        }
    }

    static float gapBelowBuildIn(float buttonHeight) {
        return ExoticaCompat.isModEnabled() ? GAP_BELOW_BUILD_IN + buttonHeight + GAP_BELOW_BUILD_IN : GAP_BELOW_BUILD_IN;
    }

    private static CustomPanelAPI create(ButtonSpec button, float buttonWidth, float buttonHeight) {
        ColumnButton plugin = new ColumnButton(button);
        CustomPanelAPI container = Global.getSettings().createCustom(buttonWidth, buttonHeight, plugin);
        TooltipMakerAPI element = container.createUIElement(buttonWidth, buttonHeight, false);
        element.setButtonFontOrbitron20();
        ButtonAPI buttonApi = element.addButton(Translation.gameText(button.labelKey()), button.id(), Misc.getBasePlayerColor(),
                Misc.getDarkPlayerColor(), Alignment.MID, CutStyle.BOTTOM, buttonWidth, buttonHeight, 0f);
        int hotkey = button.hotkey().getAsInt();
        if (hotkey > 0) buttonApi.setShortcut(hotkey, true);
        plugin.buttonApi = buttonApi;
        container.addUIElement(element);
        return container;
    }

    static final class ColumnButton extends BaseCustomUIPanelPlugin {

        private final ButtonSpec button;
        private ButtonAPI buttonApi;
        private PositionAPI placement;
        private boolean buttonShown = true;

        ColumnButton(ButtonSpec button) {
            this.button = button;
        }

        boolean showWanted(CustomPanelAPI container) {
            boolean visible = button.wanted().getAsBoolean();
            if (visible == buttonShown) return false;
            buttonShown = visible;
            container.setOpacity(visible ? 1f : 0f);
            if (buttonApi != null) buttonApi.setEnabled(visible);
            return true;
        }

        @Override
        public void buttonPressed(Object buttonId) {
            if (!buttonShown || !button.id().equals(buttonId)) return;
            try {
                button.press().run();
            } catch (RuntimeException | LinkageError e) {
                GUARD.disable(e);
            }
        }
    }
}
