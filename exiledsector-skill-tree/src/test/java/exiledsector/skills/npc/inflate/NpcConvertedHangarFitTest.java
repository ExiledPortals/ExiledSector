package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.GameSpecs;
import exiledsector.TestCsv;
import exiledsector.skills.npc.build.NpcCohesionData;
import exiledsector.skills.npc.identity.NpcConvertedHangar;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWingSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcConvertedHangarFitTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final FighterWingSpecAPI talon = wing("talon_wing", WingRole.INTERCEPTOR, 2f);
    private final FighterWingSpecAPI wasp = wing("wasp_wing", WingRole.INTERCEPTOR, 5f);
    private final FighterWingSpecAPI gladius = wing("gladius_wing", WingRole.FIGHTER, 6f);
    private final FighterWingSpecAPI broadsword = wing("broadsword_wing", WingRole.FIGHTER, 8f);
    private final FighterWingSpecAPI dagger = wing("dagger_wing", WingRole.BOMBER, 18f);

    @BeforeEach
    void setUp() throws Exception {
        TestCsv.serve(game.settings(), NpcConvertedHangar.HULL_SIZE_COLUMN, NpcConvertedHangar.DATA_PATH,
                NpcCohesionData.rows(NpcConvertedHangar.DATA_PATH));
        NpcConvertedHangar.load();
        game.fighterWings(talon, wasp, gladius, broadsword, dagger);
    }

    private static FighterWingSpecAPI wing(String wingId, WingRole role, float opCost) {
        return TestWingSpec.wing(wingId).role(role).opCost(opCost).tier(1).build();
    }

    private static ShipVariantAPI destroyer() {
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec().hullSize(HullSize.DESTROYER).ordnancePoints(80).build();
        return TestVariant.variant().hullSpec(hullSpec).build();
    }

    private static FighterWingSpecAPI pick(List<FighterWingSpecAPI> fleetWings, List<FighterWingSpecAPI> knownWings) {
        return NpcConvertedHangarFit.pickWing(fleetWings, knownWings, HullSize.DESTROYER, new Random(1L));
    }

    @Test
    void installingPutsTheHullModAndAWingIntoTheConvertedBayBeforeTheAutofitFitsWeapons() {
        ShipVariantAPI variant = destroyer();

        assertTrue(NpcConvertedHangarFit.install(variant, List.of(talon), List.of(talon, dagger), new Random(1L)));

        assertTrue(variant.hasHullMod(HullMods.CONVERTED_HANGAR));
        assertEquals(talon.getId(), variant.getWingId(0));
        assertTrue(NpcConvertedHangar.carries(variant));
        assertTrue(NpcConvertedHangar.isConvertedBay(variant, 0));
    }

    @Test
    void aWingOverTheCapIsSwappedForTheDearestCheaperWingOfTheSameRole() {
        assertEquals(gladius, pick(List.of(broadsword), List.of(talon, wasp, gladius, broadsword, dagger)));
    }

    @Test
    void withoutACheaperWingOfTheSameRoleTheDearestCheaperKnownWingIsTaken() {
        assertEquals(wasp, pick(List.of(dagger), List.of(talon, wasp, dagger)));
    }

    @Test
    void withNoKnownWingUnderTheCapTheShipKeepsItsHangar() {
        ShipVariantAPI variant = destroyer();

        assertNull(pick(List.of(dagger), List.of(dagger)));
        assertFalse(NpcConvertedHangarFit.install(variant, List.of(dagger), List.of(dagger), new Random(1L)));
        assertFalse(variant.hasHullMod(HullMods.CONVERTED_HANGAR));
        assertFalse(NpcConvertedHangar.carries(variant));
    }

    @Test
    void settlingDropsAHangarWhoseWingEndedUpOverTheCap() {
        ShipVariantAPI variant = destroyer();
        NpcConvertedHangarFit.install(variant, List.of(talon), List.of(talon), new Random(1L));
        variant.setWingId(0, dagger.getId());

        NpcConvertedHangarFit.settle(variant);

        assertFalse(variant.hasHullMod(HullMods.CONVERTED_HANGAR));
        assertNull(variant.getWingId(0));
        assertFalse(NpcConvertedHangar.carries(variant));
    }

    @Test
    void settlingARequiredHangarAlwaysLeavesItWithAWingUnderTheCap() {
        List<FighterWingSpecAPI> knownWings = List.of(talon, wasp, gladius, broadsword, dagger);
        ShipVariantAPI upgradedPastTheCap = destroyer();
        NpcConvertedHangarFit.install(upgradedPastTheCap, List.of(talon), knownWings, new Random(1L));
        upgradedPastTheCap.setWingId(0, broadsword.getId());
        ShipVariantAPI withoutAWing = destroyer();
        withoutAWing.addMod(HullMods.CONVERTED_HANGAR);

        NpcConvertedHangarFit.settleRequired(upgradedPastTheCap, knownWings, new Random(1L));
        NpcConvertedHangarFit.settleRequired(withoutAWing, knownWings, new Random(1L));

        assertTrue(upgradedPastTheCap.hasHullMod(HullMods.CONVERTED_HANGAR));
        assertEquals(gladius.getId(), upgradedPastTheCap.getWingId(0));
        assertTrue(NpcConvertedHangar.withinWingCap(GameSpecs.wingOrNull(withoutAWing.getWingId(0)), HullSize.DESTROYER));
        assertTrue(NpcConvertedHangar.carries(withoutAWing));
    }

    @Test
    void settlingKeepsAHangarWithACheapWing() {
        ShipVariantAPI variant = destroyer();
        NpcConvertedHangarFit.install(variant, List.of(gladius), List.of(gladius), new Random(1L));

        NpcConvertedHangarFit.settle(variant);

        assertTrue(variant.hasHullMod(HullMods.CONVERTED_HANGAR));
        assertEquals(gladius.getId(), variant.getWingId(0));
    }
}
