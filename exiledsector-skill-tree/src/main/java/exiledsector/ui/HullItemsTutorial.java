package exiledsector.ui;

import com.fs.starfarer.api.Global;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTypes;
import exiledsector.items.hull.HullUpgradesSetting;
import exiledsector.ui.socket.SocketPanelTab;
import exiledsector.ui.tutorial.Tutorial;
import exiledsector.ui.tutorial.TutorialFocus;
import exiledsector.ui.tutorial.TutorialStep;

import java.util.List;
import java.util.function.Supplier;

final class HullItemsTutorial {

    static final String ID = "hullItems";
    static final int VERSION = 1;
    private static final String KEY_PREFIX = "ui.tutorial.hullItems.";

    private final HullItemsTutorialScreen screen;

    HullItemsTutorial(HullItemsTutorialScreen screen) {
        this.screen = screen;
    }

    Tutorial build() {
        return new Tutorial(ID, VERSION, List.of(
                step("upgrades", this::upgradesBody, screen::upgradesBounds).onEntering(() -> screen.showTab(SocketPanelTab.HULL_UPGRADES)),
                step("sections", () -> body("sections"), screen::shipBounds),
                step("storage", () -> body("storage"), screen::storageBounds).onEntering(() -> screen.showTab(SocketPanelTab.HULL_ITEMS)),
                step("craftingBench", () -> body("craftingBench"), screen::craftingBenchButtonBounds),
                step("patterns", () -> body("patterns"), screen::patternsBounds).onEntering(() -> screen.showTab(SocketPanelTab.HULL_PATTERNS))));
    }

    static boolean due() {
        return Global.getSector() != null && HullUpgradesSetting.hullItemDropsOpen(Global.getSector()) && ItemTypes.anyHullItem(ItemStore.get().owned());
    }

    private static TutorialStep step(String name, Supplier<List<StyledText>> paragraphs, TutorialFocus focus) {
        return TutorialStep.of(() -> Translation.text(KEY_PREFIX + name + ".title"), paragraphs, focus);
    }

    private static List<StyledText> body(String name) {
        return List.of(Translation.styled(KEY_PREFIX + name + ".body"));
    }

    private List<StyledText> upgradesBody() {
        String pointsKey = HullUpgradesSetting.pointsMode() == HullUpgradesSetting.PointsMode.STAR_CHART_PROGRESS ? "points.charts" : "points.schematics";
        return List.of(Translation.styled(KEY_PREFIX + "upgrades.body"), Translation.styled(KEY_PREFIX + "upgrades." + pointsKey));
    }
}
