package exiledsector.ui;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import exiledsector.items.crafting.material.ArachnophobiaMode;
import exiledsector.items.crafting.material.Nanoswarm;
import lunalib.lunaRefit.LunaRefitManager;

public class CraftingBenchRefitButton extends FullScreenRefitButton {

    public static final String BUTTON_KEY = "ui.craftingBench.refitButton";
    static final String ICON_PATH = "graphics/exiledSector/items/crafting/augmentation_nanoswarm.png";

    public static void addButton() {
        LunaRefitManager.addRefitButton(new CraftingBenchRefitButton());
    }

    public static boolean openPanel(InputEventAPI event) {
        return openScreen(CraftingBenchRefitButton.class, event);
    }

    @Override
    protected String buttonKey() {
        return BUTTON_KEY;
    }

    @Override
    protected String iconPath() {
        return ArachnophobiaMode.iconPath(Nanoswarm.AUGMENTATION.itemId(), ICON_PATH);
    }

    @Override
    protected Class<CraftingBenchScreen> screenClass() {
        return CraftingBenchScreen.class;
    }

    @Override
    protected RefitPanelLauncher.Background createScreen(FleetMemberAPI member, ShipVariantAPI variant) {
        CraftingBenchScreen screen = new CraftingBenchScreen(new CraftingBenchScreen.RefitHost(this));
        return new RefitPanelLauncher.Background(screen, screen::attach);
    }
}
