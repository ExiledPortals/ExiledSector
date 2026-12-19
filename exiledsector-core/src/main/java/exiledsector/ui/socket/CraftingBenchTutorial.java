package exiledsector.ui.socket;

import com.fs.starfarer.api.ui.CustomPanelAPI;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTypes;
import exiledsector.ui.ScreenRect;
import exiledsector.ui.tutorial.Tutorial;
import exiledsector.ui.tutorial.TutorialFocus;
import exiledsector.ui.tutorial.TutorialOverlay;
import exiledsector.ui.tutorial.TutorialPanel;
import exiledsector.ui.tutorial.TutorialStep;
import exiledsector.ui.tutorial.TutorialsSeen;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

final class CraftingBenchTutorial {

    interface Screen {

        boolean storageBeside();

        ScreenRect loadingBounds();

        CraftingBenchPanel bench();
    }

    static final String ID = "craftingBench";
    static final int VERSION = 1;
    private static final String KEY_PREFIX = "ui.tutorial.craftingBench.";

    private final CustomPanelAPI hostPanel;
    private final Screen screen;
    private final TutorialOverlay overlay;
    private TutorialPanel cover;

    CraftingBenchTutorial(CustomPanelAPI hostPanel, BooleanSupplier closing, Screen screen) {
        this.hostPanel = hostPanel;
        this.screen = screen;
        this.overlay = new TutorialOverlay(TutorialsSeen.standard(), closing);
    }

    static boolean offeredIn(BenchMode mode) {
        return mode == BenchMode.HULL_ITEMS;
    }

    void benchOpened(BenchMode mode) {
        Tutorial shown = build();
        if (offeredIn(mode) && ItemTypes.anySectionItem(ItemStore.get().owned()) && overlay.shouldShow(shown)) {
            start(shown);
        }
    }

    void replay() {
        start(build());
    }

    void stop() {
        overlay.stop();
    }

    private void start(Tutorial shown) {
        if (overlay.isRunning() || screen.bench() == null) {
            return;
        }
        cover = TutorialPanel.cover(hostPanel, overlay);
        if (!overlay.start(shown, this::removeCover)) {
            removeCover();
        }
    }

    private void removeCover() {
        if (cover != null) {
            cover.remove();
            cover = null;
        }
    }

    Tutorial build() {
        return new Tutorial(ID, VERSION, List.of(
                step("loading", () -> body(screen.storageBeside() ? "loading.beside" : "loading.drawer"), () -> orNone(screen.loadingBounds())),
                step("details", () -> body("details"), () -> benchBounds(CraftingBenchPanel::detailsBounds)),
                step("nanoswarms", () -> body("nanoswarms"), () -> benchBounds(CraftingBenchPanel::orbitBounds))));
    }

    private ScreenRect benchBounds(Function<CraftingBenchPanel, ScreenRect> bounds) {
        CraftingBenchPanel bench = screen.bench();
        return orNone(bench == null ? null : bounds.apply(bench));
    }

    private static ScreenRect orNone(ScreenRect bounds) {
        return bounds == null ? ScreenRect.NONE : bounds;
    }

    private static TutorialStep step(String name, Supplier<List<StyledText>> paragraphs, TutorialFocus focus) {
        return TutorialStep.of(() -> Translation.text(KEY_PREFIX + name + ".title"), paragraphs, focus);
    }

    private static List<StyledText> body(String name) {
        return List.of(Translation.styled(KEY_PREFIX + name + ".body"));
    }
}
