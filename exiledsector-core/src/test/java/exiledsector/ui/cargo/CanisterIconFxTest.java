package exiledsector.ui.cargo;

import exiledsector.items.crafting.material.CraftingInhibitor;
import exiledsector.items.crafting.material.MaterialTier;
import exiledsector.items.crafting.material.Nanoswarm;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CanisterIconFxTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void everyNanoswarmShowsItsCanisterInItsOwnColourAndTier() {
        for (Nanoswarm nanoswarm : Nanoswarm.values()) {
            CargoIconLook look = CargoIconLooks.forMaterial(nanoswarm.itemId());
            CanisterLook canister = assertInstanceOf(CanisterLook.class, look.art(), nanoswarm.name());

            assertEquals(nanoswarm.tier(), canister.tier(), nanoswarm.name());
            assertEquals(nanoswarm.color(), look.color(), nanoswarm.name());
            assertTrue(CargoIconLooks.celebratesDrop(look), nanoswarm.name() + " vents when it drops");
        }
    }

    @Test
    void otherCraftingItemsKeepTheirOwnLooks() {
        assertNull(CargoIconLooks.forMaterial(CraftingInhibitor.PREFIX.itemId()).art());
    }

    @Test
    void eachNanoswarmGetsItsOwnNanites() {
        assertEquals(CanisterNanites.RISING, CargoIconLooks.nanitesFor(Nanoswarm.AUGMENTATION));
        assertEquals(CanisterNanites.RISING, CargoIconLooks.nanitesFor(Nanoswarm.TUNING));
        assertEquals(CanisterNanites.FERAL, CargoIconLooks.nanitesFor(Nanoswarm.CORRUPTION));
        assertEquals(CanisterNanites.SPLITTING, CargoIconLooks.nanitesFor(Nanoswarm.REPLICATION));
        assertEquals(CanisterNanites.SHIFTING, CargoIconLooks.nanitesFor(Nanoswarm.METAMORPH));
        assertEquals(CanisterNanites.FROZEN, CargoIconLooks.nanitesFor(Nanoswarm.IMMUTABLE));
        assertEquals(CanisterNanites.SWIRLING, CargoIconLooks.nanitesFor(Nanoswarm.RESHAPING));
    }

    @Test
    void theFluidSloshesWithoutLeavingTheWindow() {
        for (CanisterNanites nanites : new CanisterNanites[]{CanisterNanites.RISING, CanisterNanites.FERAL}) {
            float lowest = Float.MAX_VALUE;
            float highest = -Float.MAX_VALUE;
            for (float seconds = 0f; seconds < 60f; seconds += 0.05f) {
                float drop = CanisterIconFx.surfaceDrop(nanites, seconds, 17);
                lowest = Math.min(lowest, drop);
                highest = Math.max(highest, drop);
            }
            assertTrue(lowest >= 0f && highest <= CanisterIconFx.MAX_SURFACE_DROP, nanites.name());
            assertTrue(highest - lowest > 1f, nanites + " sloshes");
            assertTrue(CanisterIconFx.WINDOW_BOTTOM - CanisterIconFx.WINDOW_TOP - highest > 10f, nanites + " keeps most of the window full");
        }
    }

    @Test
    void statusLightsBlinkFasterAtHigherTiers() {
        assertTrue(CanisterIconFx.blinkPeriod(MaterialTier.COMMON) > CanisterIconFx.blinkPeriod(MaterialTier.RARE));
        assertTrue(CanisterIconFx.blinkPeriod(MaterialTier.RARE) > CanisterIconFx.blinkPeriod(MaterialTier.UNIQUE));
        assertTrue(CanisterIconFx.blinkPeriod(MaterialTier.UNIQUE) > CanisterIconFx.blinkPeriod(MaterialTier.MYTHIC));
    }

    @Test
    void aBlinkLightsBrieflyThenRestsUntilTheNextPeriod() {
        assertEquals(1f, CanisterIconFx.blink(0.175f, 2f, 0.35f, 0f), 1e-3f);
        assertEquals(0f, CanisterIconFx.blink(1f, 2f, 0.35f, 0f));
        assertEquals(CanisterIconFx.blink(0.1f, 2f, 0.35f, 0f), CanisterIconFx.blink(4.1f, 2f, 0.35f, 0f), 1e-4f);
        assertEquals(1f, CanisterIconFx.blink(1.175f, 2f, 0.35f, 1f), 1e-3f, "the offset shifts the blink");
    }

    @Test
    void uniqueCanistersPulseWithTheHeartbeat() {
        CanisterLook unique = new CanisterLook(MaterialTier.UNIQUE, CanisterNanites.RISING);

        assertEquals(1f, CanisterIconFx.lightLevel(unique, 0.12f, 3), 1e-3f);
        assertEquals(0.6f, CanisterIconFx.lightLevel(unique, 1.5f, 3), 1e-3f);
    }
}
