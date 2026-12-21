package exiledsector.ui.refit;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.listeners.CampaignInputListener;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.UIComponentAPI;

import java.util.List;

public final class UnlockedTooltipWatcher implements EveryFrameScript, CampaignInputListener {

    static final InjectionGuard GUARD = new InjectionGuard(UnlockedTooltipWatcher.class,
            "[ExiledSector] DRM-unlocked weapon and LPC tooltips show without their modifier section and rarity border until the game restarts");
    static final String EXPANDABLE_TOOLTIP_CLASS = "com.fs.starfarer.ui.impl.StandardTooltipV2Expandable";
    static final int INPUT_PRIORITY = 0;

    private Class<?> tooltipClass;
    private VanillaTooltipBorder border;
    private Object screenPanel;
    private List<?> screenChildren;
    private Object topScreenChild;
    private UnlockedTooltipDressing shownDressing;

    public static void register(SectorAPI sector) {
        if (!sector.hasTransientScript(UnlockedTooltipWatcher.class)) {
            UnlockedTooltipWatcher watcher = new UnlockedTooltipWatcher();
            sector.addTransientScript(watcher);
            sector.getListenerManager().addListener(watcher, true);
        }
    }

    @Override
    public boolean isDone() {
        return false;
    }

    @Override
    public boolean runWhilePaused() {
        return true;
    }

    // java:S1181: tooltips are vanilla panels reached by reflection; any failure leaves them as vanilla draws them
    @SuppressWarnings("java:S1181")
    @Override
    public void advance(float amount) {
        if (GUARD.failed()) return;
        try {
            if (tooltipClass == null) {
                tooltipClass = Class.forName(EXPANDABLE_TOOLTIP_CLASS);
                border = VanillaTooltipBorder.resolve();
            }
            followScreenPanel();
            int childCount = screenChildren.size();
            Object topChild = childCount == 0 ? null : screenChildren.get(childCount - 1);
            if (topChild != topScreenChild) {
                topScreenChild = topChild;
                if (shownDressing == null || shownDressing.tooltip() != topChild) {
                    UnlockedTooltipDressing topDressing = UnlockedTooltipDressing.attachTo(topChild, tooltipClass, border);
                    if (topDressing != null) {
                        shownDressing = topDressing;
                    }
                }
            }
            if (shownDressing != null && !onScreen(shownDressing.tooltip())) {
                shownDressing = null;
            }
            if (shownDressing != null) {
                shownDressing.keepDressed();
                PositionAPI screenPosition = ((UIComponentAPI) screenPanel).getPosition();
                shownDressing.keepOnScreen(Global.getSettings().getScreenHeight(), screenPosition.getX(), screenPosition.getY());
            }
        } catch (Throwable e) {
            shownDressing = null;
            GUARD.disable(e);
        }
    }

    private boolean onScreen(Object tooltip) {
        for (int index = screenChildren.size() - 1; index >= 0; index--) {
            if (screenChildren.get(index) == tooltip) return true;
        }
        return false;
    }

    private void followScreenPanel() throws Throwable {
        Object currentScreenPanel = UiReflection.call(UiReflection.currentAppState(), "getScreenPanel");
        if (currentScreenPanel == null) {
            throw new IllegalStateException("the campaign has no screen panel");
        }
        if (currentScreenPanel != screenPanel) {
            screenPanel = currentScreenPanel;
            screenChildren = UiReflection.children(currentScreenPanel);
        }
    }

    @Override
    public int getListenerInputPriority() {
        return INPUT_PRIORITY;
    }

    // java:S1181: the shown tooltip is a vanilla panel reached by reflection; any failure hands the wheel back to vanilla
    @SuppressWarnings("java:S1181")
    @Override
    public void processCampaignInputPreCore(List<InputEventAPI> events) {
        UnlockedTooltipDressing dressing = shownDressing;
        if (dressing == null || GUARD.failed()) return;
        try {
            if (!dressing.scrollsOn(Global.getSettings().getScreenHeight())) return;
            for (InputEventAPI event : events) {
                if (!event.isConsumed() && event.isMouseScrollEvent()) {
                    dressing.scrollBy(Math.signum(event.getEventValue()));
                    event.consume();
                }
            }
        } catch (Throwable e) {
            shownDressing = null;
            GUARD.disable(e);
        }
    }

    @Override
    public void processCampaignInputPreFleetControl(List<InputEventAPI> events) {
    }

    @Override
    public void processCampaignInputPostCore(List<InputEventAPI> events) {
    }
}
