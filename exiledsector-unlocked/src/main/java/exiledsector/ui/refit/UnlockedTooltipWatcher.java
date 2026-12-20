package exiledsector.ui.refit;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.SectorAPI;

import java.util.List;

public final class UnlockedTooltipWatcher implements EveryFrameScript {

    static final InjectionGuard GUARD = new InjectionGuard(UnlockedTooltipWatcher.class,
            "[ExiledSector] DRM-unlocked weapon and LPC tooltips show without their modifier section and rarity border until the game restarts");
    static final String EXPANDABLE_TOOLTIP_CLASS = "com.fs.starfarer.ui.impl.StandardTooltipV2Expandable";

    private Class<?> tooltipClass;
    private VanillaTooltipBorder border;
    private Object screenPanel;
    private List<?> screenChildren;
    private Object topScreenChild;
    private UnlockedTooltipDressing shownDressing;

    public static void register(SectorAPI sector) {
        if (!sector.hasTransientScript(UnlockedTooltipWatcher.class)) {
            sector.addTransientScript(new UnlockedTooltipWatcher());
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
                shownDressing = UnlockedTooltipDressing.attachTo(topChild, tooltipClass, border);
            }
            if (shownDressing != null) {
                shownDressing.keepDressed();
            }
        } catch (Throwable e) {
            shownDressing = null;
            GUARD.disable(e);
        }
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
}
