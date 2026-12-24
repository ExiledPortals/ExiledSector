package exiledsector.ui.refit;

import exiledsector.ExiledSector;
import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.SectorAPI;

public final class DamageSplitTooltips implements EveryFrameScript {

    static final InjectionGuard GUARD = new InjectionGuard(DamageSplitTooltips.class,
            ExiledSector.LOG_PREFIX + "Weapon tooltips show damage without the split from damage conversions until the game restarts");
    static final String EXPANDABLE_TOOLTIP_CLASS = "com.fs.starfarer.ui.impl.StandardTooltipV2Expandable";

    private final ScreenPanelChildren screenChildren = new ScreenPanelChildren();
    private Class<?> tooltipClass;
    private Object topScreenChild;
    private DamageSplitLayout shownLayout;

    private DamageSplitTooltips() {
    }

    public static void register(SectorAPI sector) {
        if (!sector.hasTransientScript(DamageSplitTooltips.class)) {
            sector.addTransientScript(new DamageSplitTooltips());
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
            }
            Object topChild = screenChildren.top();
            if (topChild != topScreenChild) {
                topScreenChild = topChild;
                if (shownLayout == null || shownLayout.tooltip() != topChild) {
                    DamageSplitLayout topLayout = DamageSplitLayout.attachTo(topChild, tooltipClass);
                    if (topLayout != null) {
                        shownLayout = topLayout;
                    }
                }
            }
            if (shownLayout != null && !screenChildren.shows(shownLayout.tooltip())) {
                shownLayout = null;
            }
            if (shownLayout != null) {
                shownLayout.keepApplied();
            }
        } catch (Throwable e) {
            shownLayout = null;
            GUARD.disable(e);
        }
    }
}
