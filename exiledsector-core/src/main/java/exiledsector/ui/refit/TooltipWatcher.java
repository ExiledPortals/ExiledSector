package exiledsector.ui.refit;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.listeners.CampaignInputListener;
import com.fs.starfarer.api.input.InputEventAPI;
import exiledsector.TransientScripts;
import exiledsector.domain.DomainContributions;
import exiledsector.domain.ExiledSectorDomain;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class TooltipWatcher implements EveryFrameScript, CampaignInputListener {

    static final String EXPANDABLE_TOOLTIP_CLASS = "com.fs.starfarer.ui.impl.StandardTooltipV2Expandable";
    static final int INPUT_PRIORITY = 0;

    private static final DomainContributions<TooltipDresser> DOMAIN_DRESSERS = new DomainContributions<>(ExiledSectorDomain::tooltipDressers);

    private final ScreenPanelChildren screenChildren = new ScreenPanelChildren();
    private final Map<TooltipDresser, TooltipDresser.Dressing> shownDressings = new IdentityHashMap<>();
    private List<TooltipDresser> domainDressers;
    private List<TooltipDresser> orderedDressers = List.of();
    private Class<?> tooltipClass;
    private Object topScreenChild;

    TooltipWatcher() {
    }

    public static void register(SectorAPI sector) {
        TooltipWatcher watcher = TransientScripts.addIfMissing(sector, TooltipWatcher.class, TooltipWatcher::new);
        if (watcher != null) {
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
        List<TooltipDresser> dressers = dressers();
        if (!anyWorking(dressers)) return;
        Object topChild;
        try {
            if (tooltipClass == null) {
                tooltipClass = Class.forName(EXPANDABLE_TOOLTIP_CLASS);
            }
            topChild = screenChildren.top();
        } catch (Throwable e) {
            for (int index = 0; index < dressers.size(); index++) {
                TooltipDresser dresser = dressers.get(index);
                if (!dresser.guard().failed()) {
                    disable(dresser, e);
                }
            }
            return;
        }
        boolean topChanged = topChild != topScreenChild;
        topScreenChild = topChild;
        for (int index = 0; index < dressers.size(); index++) {
            TooltipDresser dresser = dressers.get(index);
            if (!dresser.guard().failed()) {
                keepDressed(dresser, topChild, topChanged);
            }
        }
    }

    // java:S1181: tooltips are vanilla panels reached by reflection; any failure leaves them as vanilla draws them
    @SuppressWarnings("java:S1181")
    private void keepDressed(TooltipDresser dresser, Object topChild, boolean topChanged) {
        try {
            TooltipDresser.Dressing shownDressing = shownDressings.get(dresser);
            if (topChanged && (shownDressing == null || shownDressing.tooltip() != topChild)) {
                TooltipDresser.Dressing topDressing = dresser.attachTo(topChild, tooltipClass);
                if (topDressing != null) {
                    shownDressing = topDressing;
                }
            }
            if (shownDressing != null && !screenChildren.shows(shownDressing.tooltip())) {
                shownDressing = null;
            }
            if (shownDressing != null) {
                shownDressing.keepShown(screenChildren.screenPanel());
            }
            shownDressings.put(dresser, shownDressing);
        } catch (Throwable e) {
            disable(dresser, e);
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
        List<TooltipDresser> dressers = orderedDressers;
        for (int index = 0; index < dressers.size(); index++) {
            TooltipDresser dresser = dressers.get(index);
            TooltipDresser.Dressing shownDressing = shownDressings.get(dresser);
            if (shownDressing == null || dresser.guard().failed()) continue;
            try {
                scroll(shownDressing, events);
            } catch (Throwable e) {
                disable(dresser, e);
            }
        }
    }

    @Override
    public void processCampaignInputPreFleetControl(List<InputEventAPI> events) {
    }

    @Override
    public void processCampaignInputPostCore(List<InputEventAPI> events) {
    }

    private static void scroll(TooltipDresser.Dressing shownDressing, List<InputEventAPI> events) {
        if (!shownDressing.scrollsOn(Global.getSettings().getScreenHeight())) return;
        for (InputEventAPI event : events) {
            if (!event.isConsumed() && event.isMouseScrollEvent()) {
                shownDressing.scrollBy(Math.signum(event.getEventValue()));
                event.consume();
            }
        }
    }

    List<TooltipDresser> dressers() {
        List<TooltipDresser> contributed = DOMAIN_DRESSERS.all();
        if (contributed != domainDressers) {
            domainDressers = contributed;
            List<TooltipDresser> dressers = new ArrayList<>(contributed);
            dressers.add(DamageSplitDresser.INSTANCE);
            orderedDressers = List.copyOf(dressers);
            shownDressings.keySet().retainAll(orderedDressers);
        }
        return orderedDressers;
    }

    private static boolean anyWorking(List<TooltipDresser> dressers) {
        for (int index = 0; index < dressers.size(); index++) {
            if (!dressers.get(index).guard().failed()) {
                return true;
            }
        }
        return false;
    }

    private void disable(TooltipDresser dresser, Throwable e) {
        shownDressings.remove(dresser);
        dresser.guard().disable(e);
    }
}
