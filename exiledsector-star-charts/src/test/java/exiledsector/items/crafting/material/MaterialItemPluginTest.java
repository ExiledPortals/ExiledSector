package exiledsector.items.crafting.material;

import exiledsector.charts.StarChartSettings;
import exiledsector.items.ItemUnlock;
import exiledsector.items.crafting.ItemDisassembly;
import exiledsector.testkit.TestLuna;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MaterialItemPluginTest {

    @BeforeEach
    void setUp() {
        StarChartCipher.registerAll();
    }

    @Test
    void onlyKernelsThatAlsoWorkOnChartsSayTheyDo() {
        for (Nanoswarm kernel : Nanoswarm.values()) {
            assertEquals(StarChartCipher.KERNELS_ON_CHARTS.contains(kernel), MaterialItemPlugin.alsoWorksOnStarCharts(kernel.itemId()),
                    kernel.name());
        }
        for (StarChartCipher cipher : StarChartCipher.values()) {
            assertFalse(MaterialItemPlugin.alsoWorksOnStarCharts(cipher.itemId()), cipher.name());
        }
        assertFalse(MaterialItemPlugin.alsoWorksOnStarCharts("exiledSector_nanite_feedstock"));
    }

    @Test
    void withStarChartsOffNoKernelMentionsThem() {
        switchStarChartsOff();

        for (Nanoswarm kernel : Nanoswarm.values()) {
            assertFalse(MaterialItemPlugin.alsoWorksOnStarCharts(kernel.itemId()), kernel.name());
        }
    }

    @Test
    void ciphersAreUsableOnlyWhileStarChartsAreOn() {
        for (StarChartCipher cipher : StarChartCipher.values()) {
            assertTrue(ItemUnlock.craftingItemUsable(cipher.itemId(), null), cipher.name());
        }

        switchStarChartsOff();

        for (StarChartCipher cipher : StarChartCipher.values()) {
            assertFalse(ItemUnlock.craftingItemUsable(cipher.itemId(), null), cipher.name());
        }
    }

    @Test
    void infusedFeedstocksAreCraftingMaterialsInTheirOwnColourEvenWithStarChartsOff() {
        switchStarChartsOff();

        for (InfusedFeedstock feedstock : InfusedFeedstock.values()) {
            assertTrue(MaterialItems.isMaterial(feedstock.itemId()), feedstock.name());
            assertEquals(feedstock.color(), MaterialItems.color(feedstock.itemId()), feedstock.name());
            assertTrue(MaterialItems.isFeedstock(feedstock.itemId()), feedstock.name());
        }
    }

    @Test
    void nanoswarmsAreNotFeedstock() {
        assertTrue(MaterialItems.isFeedstock(ItemDisassembly.FEEDSTOCK_ITEM_ID));
        assertFalse(MaterialItems.isFeedstock(Nanoswarm.TUNING.itemId()));
    }

    private static void switchStarChartsOff() {
        try (TestLuna luna = new TestLuna()) {
            luna.set(StarChartSettings.ENABLED_FIELD_ID, false);
            StarChartSettings.reloadSettings();
        }
    }
}
