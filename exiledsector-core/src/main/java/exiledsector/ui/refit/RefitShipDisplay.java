package exiledsector.ui.refit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignUIAPI;
import com.fs.starfarer.api.campaign.CoreUITabId;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import exiledsector.compat.FirstFailureLog;
import org.apache.log4j.Logger;

public final class RefitShipDisplay {

    static final String GET_SHIP_DISPLAY = "getShipDisplay";
    static final String GET_MEMBER = "getMember";
    static final String GET_CURRENT_VARIANT = "getCurrentVariant";
    static final String SET_FLEET_MEMBER = "setFleetMember";
    static final String SET_FORCE_SET_MEMBER_NEXT_CALL = "setForceSetMemberNextCall";
    private static final FirstFailureLog FAILURES = FirstFailureLog.warnings(Logger.getLogger(RefitShipDisplay.class));

    private RefitShipDisplay() {
    }

    // java:S1181: UiReflection calls declare Throwable, and a changed refit screen may only cost the slot refresh, never the edit
    @SuppressWarnings("java:S1181")
    public static void rebuildSlots(FleetMemberAPI member, ShipVariantAPI variant) {
        try {
            Object refitTab = currentRefitTab();
            if (refitTab != null) {
                rebuildSlots(refitPanelOf(refitTab), member, variant);
            }
        } catch (Throwable e) {
            FAILURES.report(ExiledSector.LOG_PREFIX + "Couldn't rebuild the refit screen's weapon slots; they update once the ship is reselected", e);
        }
    }

    static boolean rebuildSlots(Object refitPanel, FleetMemberAPI member, ShipVariantAPI variant) throws Throwable {
        Object shipDisplay = UiReflection.call(refitPanel, GET_SHIP_DISPLAY);
        if (shipDisplay == null || member == null || variant == null || UiReflection.call(refitPanel, GET_MEMBER) != member
                || UiReflection.call(shipDisplay, GET_CURRENT_VARIANT) != variant) {
            return false;
        }
        UiReflection.call(refitPanel, SET_FORCE_SET_MEMBER_NEXT_CALL, true);
        try {
            UiReflection.call(shipDisplay, SET_FLEET_MEMBER, member, variant);
        } finally {
            UiReflection.call(refitPanel, SET_FORCE_SET_MEMBER_NEXT_CALL, false);
        }
        return true;
    }

    public static Object currentRefitTab() throws Throwable {
        SectorAPI sector = Global.getSector();
        CampaignUIAPI campaignUI = sector == null ? null : sector.getCampaignUI();
        if (campaignUI == null || campaignUI.getCurrentCoreTab() != CoreUITabId.REFIT) {
            return null;
        }
        return UiReflection.call(UiReflection.coreUI(campaignUI), "getCurrentTab");
    }

    public static Object currentShipDisplay() throws Throwable {
        Object refitTab = currentRefitTab();
        return refitTab == null ? null : UiReflection.call(refitPanelOf(refitTab), GET_SHIP_DISPLAY);
    }

    // java:S1181: UiReflection calls declare Throwable, and a changed refit screen may only cost tooltips their refit ship numbers
    @SuppressWarnings("java:S1181")
    public static ShipAPI shownShip() {
        try {
            Object shipDisplay = currentShipDisplay();
            return shipDisplay != null && UiReflection.call(shipDisplay, "getShip") instanceof ShipAPI displayedShip ? displayedShip : null;
        } catch (Throwable e) {
            FAILURES.report("shownShip", ExiledSector.LOG_PREFIX + "Couldn't read the refit screen's ship; tooltips show numbers for a ship without bonuses", e);
            return null;
        }
    }

    // java:S1181: UiReflection calls declare Throwable, and a changed refit screen may only cost previews their refit ship's tree
    @SuppressWarnings("java:S1181")
    public static FleetMemberAPI shownMember() {
        try {
            Object refitTab = currentRefitTab();
            return refitTab != null && UiReflection.call(refitPanelOf(refitTab), GET_MEMBER) instanceof FleetMemberAPI refitMember ? refitMember : null;
        } catch (Throwable e) {
            FAILURES.report("shownMember", ExiledSector.LOG_PREFIX + "Couldn't read the refit screen's ship; weapon previews show it without its skill tree", e);
            return null;
        }
    }

    public static Object refitPanelOf(Object refitTab) throws Throwable {
        Object refitPanel = UiReflection.call(refitTab, "getRefitPanel");
        return refitPanel != null ? refitPanel : UiReflection.childWithMethod(refitTab, GET_SHIP_DISPLAY, 0);
    }
}
