package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipSystemSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.skills.skilleffect.CloneableTestHullSpec;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ShipSystemSwapTest {

    private static final String CONCORD_SHIFT = SecretsOfTheFrontierCompat.CONCORD_SHIFT_SYSTEM_ID;
    private static final String BURN_DRIVE = "burndrive";

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void installSettings() {
        SettingsAPI settings = game.settings();
        when(settings.getShipSystemSpec(CONCORD_SHIFT)).thenReturn(mock(ShipSystemSpecAPI.class));
        when(settings.getShipSystemSpec(BURN_DRIVE)).thenReturn(mock(ShipSystemSpecAPI.class));
    }

    private static CloneableTestHullSpec hull(Set<String> tags, String systemId) {
        CloneableTestHullSpec spec = mock(CloneableTestHullSpec.class);
        String[] currentSystem = {systemId};
        when(spec.getTags()).thenReturn(tags);
        when(spec.getShipSystemId()).thenAnswer(call -> currentSystem[0]);
        doAnswer(call -> currentSystem[0] = call.getArgument(0)).when(spec).setShipSystemId(any());
        doAnswer(call -> tags.add(call.getArgument(0))).when(spec).addTag(anyString());
        when(spec.clone()).thenAnswer(call -> hull(new LinkedHashSet<>(tags), currentSystem[0]));
        return spec;
    }

    private static ShipVariantAPI variant(ShipHullSpecAPI hullSpec, VariantSource source) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        ShipHullSpecAPI[] currentHull = {hullSpec};
        when(variant.getHullSpec()).thenAnswer(call -> currentHull[0]);
        doAnswer(call -> currentHull[0] = call.getArgument(0)).when(variant).setHullSpecAPI(any());
        when(variant.getSource()).thenReturn(source);
        return variant;
    }

    @Test
    void syncGivesTheVariantItsOwnHullWithTheNewSystemAndRemembersTheOriginal() {
        CloneableTestHullSpec shared = hull(new LinkedHashSet<>(), BURN_DRIVE);
        ShipVariantAPI variant = variant(shared, VariantSource.REFIT);

        ShipSystemSwap.sync(variant, CONCORD_SHIFT);

        assertNotSame(shared, variant.getHullSpec());
        assertEquals(CONCORD_SHIFT, variant.getHullSpec().getShipSystemId());
        assertEquals(BURN_DRIVE, ShipSystemSwap.originalSystemId(variant.getHullSpec()));
        assertTrue(ShipSystemSwap.swapped(variant.getHullSpec()));
        assertEquals(BURN_DRIVE, shared.getShipSystemId());
        assertTrue(shared.getTags().isEmpty());
    }

    @Test
    void restorePutsTheOriginalSystemBackAndForgetsTheSwap() {
        ShipVariantAPI variant = variant(hull(new LinkedHashSet<>(), BURN_DRIVE), VariantSource.REFIT);
        ShipSystemSwap.sync(variant, CONCORD_SHIFT);

        ShipSystemSwap.restore(variant);

        assertEquals(BURN_DRIVE, variant.getHullSpec().getShipSystemId());
        assertFalse(ShipSystemSwap.swapped(variant.getHullSpec()));
        assertTrue(variant.getHullSpec().getTags().isEmpty());
    }

    @Test
    void aHullWithoutASystemGainsOneAndLosesItAgainOnRestore() {
        ShipVariantAPI variant = variant(hull(new LinkedHashSet<>(), null), VariantSource.REFIT);

        ShipSystemSwap.sync(variant, CONCORD_SHIFT);
        assertEquals(CONCORD_SHIFT, variant.getHullSpec().getShipSystemId());
        assertNull(ShipSystemSwap.originalSystemId(variant.getHullSpec()));

        ShipSystemSwap.restore(variant);
        assertNull(variant.getHullSpec().getShipSystemId());
        assertFalse(ShipSystemSwap.swapped(variant.getHullSpec()));
    }

    @Test
    void aBlankOriginalSystemComesBackBlank() {
        ShipVariantAPI variant = variant(hull(new LinkedHashSet<>(), ""), VariantSource.REFIT);

        ShipSystemSwap.sync(variant, CONCORD_SHIFT);
        ShipSystemSwap.restore(variant);

        assertEquals("", variant.getHullSpec().getShipSystemId());
    }

    @Test
    void anUnchangedSwapMakesNoNewCopy() {
        ShipVariantAPI variant = variant(hull(new LinkedHashSet<>(), BURN_DRIVE), VariantSource.REFIT);
        ShipSystemSwap.sync(variant, CONCORD_SHIFT);
        ShipHullSpecAPI swapped = variant.getHullSpec();

        ShipSystemSwap.sync(variant, CONCORD_SHIFT);

        assertSame(swapped, variant.getHullSpec());
        verify(variant, times(1)).setHullSpecAPI(any());
    }

    @Test
    void anUnswappedHullIsLeftAloneWhenNoSwapIsWanted() {
        CloneableTestHullSpec shared = hull(new LinkedHashSet<>(), BURN_DRIVE);
        ShipVariantAPI variant = variant(shared, VariantSource.REFIT);

        ShipSystemSwap.restore(variant);

        assertSame(shared, variant.getHullSpec());
        verify(variant, never()).setHullSpecAPI(any());
    }

    @Test
    void stockVariantsMissingSystemsAndTheHullsOwnSystemCauseNoSwap() {
        CloneableTestHullSpec stockHull = hull(new LinkedHashSet<>(), BURN_DRIVE);
        ShipVariantAPI stock = variant(stockHull, VariantSource.STOCK);
        ShipSystemSwap.sync(stock, CONCORD_SHIFT);
        assertSame(stockHull, stock.getHullSpec());

        CloneableTestHullSpec refitHull = hull(new LinkedHashSet<>(), BURN_DRIVE);
        ShipVariantAPI missingSystem = variant(refitHull, VariantSource.REFIT);
        ShipSystemSwap.sync(missingSystem, "uninstalled_system");
        assertSame(refitHull, missingSystem.getHullSpec());

        CloneableTestHullSpec concordHull = hull(new LinkedHashSet<>(), CONCORD_SHIFT);
        ShipVariantAPI ownSystem = variant(concordHull, VariantSource.REFIT);
        ShipSystemSwap.sync(ownSystem, CONCORD_SHIFT);
        assertSame(concordHull, ownSystem.getHullSpec());
    }

    @Test
    void concordShiftChecksReadTheHullsOwnSystemThroughASwap() {
        ShipVariantAPI variant = variant(hull(new LinkedHashSet<>(), BURN_DRIVE), VariantSource.REFIT);

        ShipSystemSwap.sync(variant, CONCORD_SHIFT);

        assertFalse(SecretsOfTheFrontierCompat.hasConcordShift(variant.getHullSpec()));
        assertTrue(SecretsOfTheFrontierCompat.hasConcordShift(hull(new LinkedHashSet<>(), CONCORD_SHIFT)));
    }

    @Test
    void twoOriginsSwappingToTheSameSystemApplyItAndOnlyDifferentSystemsConflict() {
        List<SystemSwaps.Swap> sameSystem = List.of(new SystemSwaps.Swap("node", "fortressshield"), new SystemSwaps.Swap("item", "fortressshield"));
        List<SystemSwaps.Swap> differentSystems = List.of(new SystemSwaps.Swap("node", "fortressshield"), new SystemSwaps.Swap("item", "phasecloak"));

        assertEquals("fortressshield", SystemSwaps.appliedSystem(sameSystem));
        assertFalse(SystemSwaps.conflicting(sameSystem));
        assertNull(SystemSwaps.appliedSystem(differentSystems));
        assertTrue(SystemSwaps.conflicting(differentSystems));
        assertNull(SystemSwaps.appliedSystem(List.of()));
    }
}