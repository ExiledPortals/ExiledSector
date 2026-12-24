package exiledsector.ui.refit;

import exiledsector.ExiledSector;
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
            ExiledSector.LOG_PREFIX + "DRM-unlocked weapon and LPC tooltips show without their modifier section and rarity border until the game restarts");
    static final String EXPANDABLE_TOOLTIP_CLASS = "com.fs.starfarer.ui.impl.StandardTooltipV2Expandable";
    static final int INPUT_PRIORITY = 0;

    private final ScreenPanelChildren screenChildren = new ScreenPanelChildren();
    private Class<?> tooltipClass;
    private VanillaTooltipBorder border;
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
            Object topChild = screenChildren.top();
            if (topChild != topScreenChild) {
                topScreenChild = topChild;
                if (shownDressing == null || shownDressing.tooltip() != topChild) {
                    UnlockedTooltipDressing topDressing = UnlockedTooltipDressing.attachTo(topChild, tooltipClass, border);
                    if (topDressing != null) {
                        shownDressing = topDressing;
                    }
                }
            }
            if (shownDressing != null && !screenChildren.shows(shownDressing.tooltip())) {
                shownDressing = null;
            }
            if (shownDressing != null) {
                shownDressing.keepDressed();
                PositionAPI screenPosition = ((UIComponentAPI) screenChildren.screenPanel()).getPosition();
                shownDressing.keepOnScreen(Global.getSettings().getScreenHeight(), screenPosition.getX(), screenPosition.getY());
            }
        } catch (Throwable e) {
            shownDressing = null;
            GUARD.disable(e);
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
