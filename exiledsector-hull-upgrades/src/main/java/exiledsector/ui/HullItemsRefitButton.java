package exiledsector.ui;

import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import exiledsector.items.hull.HullUpgradesSetting;
import exiledsector.items.hull.ModuleHullItems;
import exiledsector.ui.refit.RefitButtonColumn;
import exiledsector.ui.refit.RefitButtonConfig;
import exiledsector.ui.refit.RefitModuleTabs;
import exiledsector.ui.refit.RefitScreenLayout;
import lunalib.backend.ui.refit.RefitButtonAdder;
import lunalib.lunaRefit.LunaRefitManager;

public class HullItemsRefitButton extends FullScreenRefitButton {

    static final String BUTTON_KEY = "ui.hullItemsRefitButton";
    public static final RefitButtonColumn.ButtonSpec COLUMN_BUTTON = new RefitButtonColumn.ButtonSpec("exiledSector_hullUpgradesButton",
            BUTTON_KEY, RefitButtonConfig::hullItemsKey, RefitButtonConfig::buttonUnderHullMods, () -> openPanel(null));
    static final String ICON_PATH = "graphics/exiledSector/ui/hull_items_button.png";

    public static void addButton() {
        LunaRefitManager.addRefitButton(new HullItemsRefitButton());
    }

    public static boolean openPanel(InputEventAPI event) {
        if (!HullUpgradesSetting.enabled()) {
            return false;
        }
        RefitButtonAdder adder = RefitPanelLauncher.refitButtonAdder();
        if (adder != null && opensOnParent(adder.getMember(), adder.getVariant())) {
            return openScreenOnModuleTabParent(HullItemsRefitButton.class);
        }
        return openScreen(HullItemsRefitButton.class, event);
    }

    @Override
    protected String buttonKey() {
        return BUTTON_KEY;
    }

    @Override
    protected String iconPath() {
        return ICON_PATH;
    }

    @Override
    protected boolean enabled() {
        return HullUpgradesSetting.enabled();
    }

    @Override
    public boolean isClickable(FleetMemberAPI member, ShipVariantAPI variant, MarketAPI market) {
        return enabled();
    }

    @Override
    public boolean shouldShow(FleetMemberAPI member, ShipVariantAPI variant, MarketAPI market) {
        return !RefitButtonConfig.buttonUnderHullMods() && enabled();
    }

    @Override
    public void onClick(FleetMemberAPI member, ShipVariantAPI variant, InputEventAPI event, MarketAPI market) {
        if (enabled() && opensOnParent(member, variant)) {
            openScreenOnModuleTabParent(HullItemsRefitButton.class);
        }
    }

    @Override
    protected boolean opensOnModuleTab(FleetMemberAPI member, ShipVariantAPI variant) {
        return holdsHullItems(member, variant);
    }

    static boolean opensOnParent(FleetMemberAPI member, ShipVariantAPI variant) {
        return member != null && !holdsHullItems(member, variant);
    }

    static boolean holdsHullItems(FleetMemberAPI member, ShipVariantAPI variant) {
        return !RefitModuleTabs.isModuleTab(member) || RefitModuleTabs.showsDockedShip(member, variant) || ModuleHullItems.ownRecordId(variant) != null;
    }

    static void adoptShownRecord(FleetMemberAPI member, ShipVariantAPI variant) {
        if (!RefitModuleTabs.isModuleTab(member)) {
            return;
        }
        if (RefitModuleTabs.showsDockedShip(member, variant)) {
            RefitModuleTabs.adoptDockedShip(member, variant);
            return;
        }
        String moduleRecordId = ModuleHullItems.ownRecordId(variant);
        if (moduleRecordId != null && !moduleRecordId.equals(member.getId())) {
            member.setId(moduleRecordId);
        }
    }

    @Override
    protected Class<HullItemsScreen> screenClass() {
        return HullItemsScreen.class;
    }

    @Override
    protected RefitPanelLauncher.Background createScreen(FleetMemberAPI member, ShipVariantAPI variant) {
        HullItemsScreen screen = new HullItemsScreen(member, variant, this, RefitScreenLayout.measure());
        return new RefitPanelLauncher.Background(screen, screen::attach);
    }
}
