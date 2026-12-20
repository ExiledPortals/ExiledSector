package exiledsector.ui.refit;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.LabelAPI;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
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
            return null;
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
        vanillaPlacement = () -> vanillaPlacements++;
        tooltip.beforeShowing = vanillaPlacement;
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

        dressing.keepDressed();
        tooltip.heightSoFar = 250f;
        dressing.keepDressed();

        assertEquals(2, vanillaPlacements);
    }
}
