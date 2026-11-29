package exiledsector.skills.skilleffect.shield;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.VariantSource;
import exiledsector.skills.skilleffect.CloneableTestHullSpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.awt.Color;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ConcordShieldSwapTest {

    private static final String PHASE_HULL_ID = "phase_cruiser";
    private static final String SHIELD_HULL_ID = "shield_cruiser";
    private static final Color PHASE_RING = Color.WHITE;
    private static final Color PHASE_INNER = Color.BLUE;
    private static final Color CONCORD_RING = Color.PINK;
    private static final Color CONCORD_INNER = Color.MAGENTA;

    private MockedStatic<Global> global;
    private CloneableTestHullSpec stockPhaseHull;
    private CloneableTestHullSpec stockShieldHull;

    @BeforeEach
    void installSettings() {
        stockPhaseHull = hull(PHASE_HULL_ID, HullSize.CRUISER, phaseShield(), EnumSet.noneOf(ShipTypeHints.class), new LinkedHashSet<>());
        stockShieldHull = hull(SHIELD_HULL_ID, HullSize.CRUISER, new SettableTestShieldSpec(ShieldType.FRONT, 90f, 0.5f, 1f, PHASE_RING, PHASE_INNER),
                EnumSet.noneOf(ShipTypeHints.class), new LinkedHashSet<>());
        CloneableTestHullSpec pledge = hull("sotf_pledge", HullSize.DESTROYER,
                new SettableTestShieldSpec(ShieldType.OMNI, 150f, 0.4f, 0.6f, CONCORD_RING, CONCORD_INNER), EnumSet.noneOf(ShipTypeHints.class),
                new LinkedHashSet<>());
        SettingsAPI settings = mock(SettingsAPI.class);
        when(settings.getHullSpec(PHASE_HULL_ID)).thenReturn(stockPhaseHull);
        when(settings.getHullSpec(SHIELD_HULL_ID)).thenReturn(stockShieldHull);
        when(settings.getHullSpec("sotf_pledge")).thenReturn(pledge);
        global = Mockito.mockStatic(Global.class);
        global.when(Global::getSettings).thenReturn(settings);
    }

    @AfterEach
    void removeSettings() {
        global.close();
    }

    private static SettableTestShieldSpec phaseShield() {
        return new SettableTestShieldSpec(ShieldType.PHASE, 0f, 0f, 1f, PHASE_RING, PHASE_INNER);
    }

    private static CloneableTestHullSpec hull(String hullId, HullSize hullSize, SettableTestShieldSpec shield, EnumSet<ShipTypeHints> hints,
                                              Set<String> tags) {
        CloneableTestHullSpec spec = mock(CloneableTestHullSpec.class);
        when(spec.getHullId()).thenReturn(hullId);
        when(spec.getHullSize()).thenReturn(hullSize);
        when(spec.getShieldSpec()).thenReturn(shield);
        when(spec.getShieldType()).thenAnswer(call -> shield.getType());
        when(spec.getHints()).thenReturn(hints);
        when(spec.isPhase()).thenAnswer(call -> hints.contains(ShipTypeHints.PHASE) || shield.getType() == ShieldType.PHASE);
        when(spec.getTags()).thenReturn(tags);
        doAnswer(call -> tags.add(call.getArgument(0))).when(spec).addTag(anyString());
        when(spec.clone()).thenAnswer(call -> hull(hullId, hullSize, shield.copy(), EnumSet.copyOf(hints), new LinkedHashSet<>(tags)));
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
    void aPhaseShipGetsItsOwnHullWithTheConcordShieldInPlaceOfItsCloak() {
        ShipVariantAPI variant = variant(stockPhaseHull, VariantSource.REFIT);

        ConcordShieldSwap.sync(variant, true);

        ShipHullSpecAPI swapped = variant.getHullSpec();
        assertNotSame(stockPhaseHull, swapped);
        assertTrue(ConcordShieldSwap.swapped(swapped));
        assertEquals(ShieldType.OMNI, swapped.getShieldSpec().getType());
        assertEquals(ConcordShieldSwap.LARGE_HULL_ARC, swapped.getShieldSpec().getArc());
        assertEquals(ConcordShieldSwap.UPKEEP, swapped.getShieldSpec().getUpkeepCost());
        assertEquals(ConcordShieldSwap.EFFICIENCY, swapped.getShieldSpec().getFluxPerDamageAbsorbed());
        assertEquals(CONCORD_RING, swapped.getShieldSpec().getRingColor());
        assertEquals(CONCORD_INNER, swapped.getShieldSpec().getInnerColor());
        assertTrue(swapped.isPhase());
        assertEquals(ShieldType.PHASE, stockPhaseHull.getShieldSpec().getType());
    }

    @Test
    void removingTheItemPutsThePhaseCloakBackAsTheHullHadIt() {
        ShipVariantAPI variant = variant(stockPhaseHull, VariantSource.REFIT);
        ConcordShieldSwap.sync(variant, true);

        ConcordShieldSwap.restore(variant);

        ShipHullSpecAPI restored = variant.getHullSpec();
        assertFalse(ConcordShieldSwap.swapped(restored));
        assertEquals(ShieldType.PHASE, restored.getShieldSpec().getType());
        assertEquals(PHASE_RING, restored.getShieldSpec().getRingColor());
        assertFalse(restored.getHints().contains(ShipTypeHints.PHASE));
        assertTrue(restored.isPhase());
    }

    @Test
    void syncingAgainLeavesTheSwappedHullAlone() {
        ShipVariantAPI variant = variant(stockPhaseHull, VariantSource.REFIT);
        ConcordShieldSwap.sync(variant, true);
        ShipHullSpecAPI swapped = variant.getHullSpec();

        ConcordShieldSwap.sync(variant, true);

        assertSame(swapped, variant.getHullSpec());
    }

    @Test
    void shipsWithShieldsAndStockVariantsKeepTheirHull() {
        ShipVariantAPI shielded = variant(stockShieldHull, VariantSource.REFIT);
        ShipVariantAPI stock = variant(stockPhaseHull, VariantSource.STOCK);

        ConcordShieldSwap.sync(shielded, true);
        ConcordShieldSwap.sync(stock, true);

        assertSame(stockShieldHull, shielded.getHullSpec());
        assertSame(stockPhaseHull, stock.getHullSpec());
    }

    @Test
    void smallHullsGetTheNarrowerConcordArc() {
        assertEquals(ConcordShieldSwap.SMALL_HULL_ARC, ConcordShieldSwap.arc(HullSize.FRIGATE));
        assertEquals(ConcordShieldSwap.SMALL_HULL_ARC, ConcordShieldSwap.arc(HullSize.DESTROYER));
        assertEquals(ConcordShieldSwap.LARGE_HULL_ARC, ConcordShieldSwap.arc(HullSize.CAPITAL_SHIP));
    }
}
