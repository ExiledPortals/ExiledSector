package exiledsector.ui.refit;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.ui.PositionAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import exiledsector.items.ItemStore;
import exiledsector.items.weapon.UnlockedWeapon;
import exiledsector.items.weapon.UnlockedWeaponFixtures;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

class UnlockedTooltipDressingTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    public abstract static class ShownWeaponTooltip implements TooltipMakerAPI {

        private WeaponSpecAPI shownWeapon;
        private Runnable beforeShowing;
        private float heightSoFar;
        private Object prev;
        private boolean expandable;
        private TooltipBox box;
        private TooltipContents contents;

        public TooltipContents getContents() {
            return contents;
        }

        public boolean isExpandable() {
            return expandable;
        }

        @Override
        public PositionAPI getPosition() {
            return box;
        }

        public Runnable getBeforeShowing() {
            return beforeShowing;
        }

        public void setBeforeShowing(Runnable runnable) {
            beforeShowing = runnable;
        }

        @Override
        public float getHeightSoFar() {
            return heightSoFar;
        }

        @Override
        public LabelAPI addSectionHeading(String str, Color textColor, Color bgColor, Alignment align, float pad) {
            prev = str;
            contents.children.add(str);
            return null;
        }
    }

    public static class TooltipContents {

        private final List<Object> children = new ArrayList<>();

        public List<Object> getChildrenNonCopy() {
            return children;
        }
    }

    public abstract static class TooltipBox implements PositionAPI {

        private float bottom;
        private float height;

        @Override
        public float getY() {
            return bottom;
        }

        @Override
        public float getHeight() {
            return height;
        }

        @Override
        public PositionAPI inBL(float xPad, float yPad) {
            bottom = yPad;
            return this;
        }
    }

    private final VanillaTooltipBorder border = mock(VanillaTooltipBorder.class);
    private int vanillaPlacements;
    private Runnable vanillaPlacement;
    private ShownWeaponTooltip tooltip;

    @BeforeEach
    void showAnUnlockedWeaponTooltip() throws Exception {
        game.settings();
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").name("Light Mortar").build());
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(ItemStore.get(), "lightmortar", "aaa");
        tooltip = mock(ShownWeaponTooltip.class, CALLS_REAL_METHODS);
        tooltip.shownWeapon = TestWeaponSpec.weapon(weapon.specId()).build();
        tooltip.heightSoFar = 300f;
        tooltip.contents = new TooltipContents();
        vanillaPlacement = () -> vanillaPlacements++;
        tooltip.beforeShowing = vanillaPlacement;
        tooltip.box = mock(TooltipBox.class, CALLS_REAL_METHODS);
    }

    @Test
    void dressingLeavesVanillasBeforeShowingRunnableInPlace() throws Throwable {
        UnlockedTooltipDressing dressing = UnlockedTooltipDressing.attachTo(tooltip, ShownWeaponTooltip.class, border);

        assertNotNull(dressing);
        assertSame(vanillaPlacement, tooltip.getBeforeShowing());
        assertEquals(1, vanillaPlacements);
    }

    @Test
    void otherModsStillFindVanillasLastBlockAsThePreviousComponent() throws Throwable {
        Object vanillaStatsBlock = new Object();
        tooltip.prev = vanillaStatsBlock;

        UnlockedTooltipDressing.attachTo(tooltip, ShownWeaponTooltip.class, border);

        assertSame(vanillaStatsBlock, tooltip.prev);
    }

    @Test
    void theTooltipIsDressedAgainOnlyWhenVanillaRebuildsIt() throws Throwable {
        UnlockedTooltipDressing dressing = UnlockedTooltipDressing.attachTo(tooltip, ShownWeaponTooltip.class, border);

        tooltip.heightSoFar = 250f;
        dressing.keepDressed();
        assertEquals(1, vanillaPlacements);

        tooltip.contents.children.clear();
        dressing.keepDressed();
        assertEquals(2, vanillaPlacements);
    }

    @Test
    void aTooltipThatGrewPastTheScreenTopMovesDownUntilItsNameIsOnScreen() throws Throwable {
        UnlockedTooltipDressing dressing = UnlockedTooltipDressing.attachTo(tooltip, ShownWeaponTooltip.class, border);
        tooltip.box.bottom = 376f;
        tooltip.box.height = 725f;

        dressing.keepOnScreen(1080f, 0f, 0f);

        assertEquals(355f, tooltip.box.bottom);
        assertFalse(dressing.scrollsOn(1080f));
    }

    @Test
    void aTooltipThatFitsStaysWhereVanillaPutIt() throws Throwable {
        UnlockedTooltipDressing dressing = UnlockedTooltipDressing.attachTo(tooltip, ShownWeaponTooltip.class, border);
        tooltip.box.bottom = 200f;
        tooltip.box.height = 400f;

        dressing.keepOnScreen(1080f, 0f, 0f);

        assertEquals(200f, tooltip.box.bottom);
    }

    @Test
    void aTooltipTallerThanTheScreenOpensAtItsNameAndScrollsDownToItsFooter() throws Throwable {
        tooltip.expandable = true;
        UnlockedTooltipDressing dressing = UnlockedTooltipDressing.attachTo(tooltip, ShownWeaponTooltip.class, border);
        tooltip.box.bottom = 100f;
        tooltip.box.height = 760f;

        dressing.keepOnScreen(720f, 0f, 0f);
        float openedBottom = tooltip.box.bottom;
        dressing.scrollBy(-1f);
        dressing.keepOnScreen(720f, 0f, 0f);
        float scrolledBottom = tooltip.box.bottom;
        dressing.scrollBy(-10f);
        dressing.keepOnScreen(720f, 0f, 0f);

        assertTrue(dressing.scrollsOn(720f));
        assertEquals(720f - 760f, openedBottom);
        assertEquals(720f - 760f + UnlockedTooltipDressing.SCROLL_STEP, scrolledBottom);
        assertEquals(TooltipFit.EXPANDABLE_FOOTER_HEIGHT, tooltip.box.bottom);
    }

    @Test
    void scrollingBackUpStopsWithTheNameAtTheScreenTop() throws Throwable {
        UnlockedTooltipDressing dressing = UnlockedTooltipDressing.attachTo(tooltip, ShownWeaponTooltip.class, border);
        tooltip.box.bottom = 100f;
        tooltip.box.height = 760f;

        dressing.scrollBy(-10f);
        dressing.keepOnScreen(720f, 0f, 0f);
        dressing.scrollBy(10f);
        dressing.keepOnScreen(720f, 0f, 0f);

        assertEquals(720f - 760f, tooltip.box.bottom);
    }
}
