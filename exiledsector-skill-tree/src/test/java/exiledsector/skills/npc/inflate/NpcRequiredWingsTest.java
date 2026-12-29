package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWingSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcRequiredWingsTest {

    private static final float SPARE_ORDNANCE = 50f;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final FighterWingSpecAPI talon = TestWingSpec.wing("talon_wing").role(WingRole.INTERCEPTOR).opCost(2f).tier(1).build();
    private final FighterWingSpecAPI xyphos = TestWingSpec.wing("xyphos_wing").role(WingRole.SUPPORT).opCost(10f).tier(1).build();
    private final FighterWingSpecAPI piranha = TestWingSpec.wing("piranha_wing").role(WingRole.BOMBER).opCost(8f).tier(1).build();
    private final FighterWingSpecAPI longbow = TestWingSpec.wing("longbow_wing").role(WingRole.BOMBER).opCost(14f).tier(2).build();
    private final NpcOrdnance ordnance = new NpcOrdnance() {
        @Override
        public float weaponCost(WeaponSpecAPI weapon, ShipVariantAPI variant) {
            return 0f;
        }

        @Override
        public float spareOrdnance(ShipVariantAPI variant) {
            return SPARE_ORDNANCE;
        }

        @Override
        public void spendSpareOnFlux(ShipVariantAPI variant) {
        }
    };

    @BeforeEach
    void setUp() {
        game.fighterWings(talon, xyphos, piranha, longbow);
    }

    private static ShipVariantAPI carrier(String... wingIds) {
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec().fighterBays(2).build();
        return TestVariant.variant().hullSpec(hullSpec).wings(wingIds).build();
    }

    @Test
    void aRequiredWingFillsAnEmptyBayAndLeavesTheFittedWingAlone() {
        ShipVariantAPI variant = carrier(talon.getId());

        NpcRequiredWings.install(ordnance, variant, List.of(xyphos.getId()));

        assertEquals(talon.getId(), variant.getWingId(0));
        assertEquals(xyphos.getId(), variant.getWingId(1));
    }

    @Test
    void aRequiredWingAlreadyCarriedIsNotFittedTwice() {
        ShipVariantAPI variant = carrier(xyphos.getId(), talon.getId());

        NpcRequiredWings.install(ordnance, variant, List.of(xyphos.getId()));

        assertEquals(List.of(xyphos.getId(), talon.getId()), variant.getWings());
    }

    @Test
    void anEveryBayWingReplacesEveryWingExceptBuiltInOnesAndOneOfEachOtherRequiredWing() {
        ShipHullSpecAPI carrierSpec = TestHullSpec.hullSpec().fighterBays(5).builtInWings(talon.getId()).build();
        ShipVariantAPI variant = TestVariant.variant().hullSpec(carrierSpec)
                .wings(piranha.getId(), xyphos.getId(), xyphos.getId()).build();

        NpcRequiredWings.fillBays(ordnance, variant, longbow.getId(), List.of(xyphos.getId(), longbow.getId()));

        assertEquals(List.of(talon.getId(), longbow.getId(), xyphos.getId(), longbow.getId(), longbow.getId()),
                IntStream.range(0, 5).mapToObj(variant::getWingId).toList());
    }

    @Test
    void withoutAnEveryBayWingTheBaysStayAsTheyAre() {
        ShipVariantAPI variant = carrier(talon.getId(), piranha.getId());

        NpcRequiredWings.fillBays(ordnance, variant, null, List.of());

        assertEquals(List.of(talon.getId(), piranha.getId()), variant.getWings());
    }

    @Test
    void aWingRoleFillsEveryOtherBayWithTheFirstFittedWingOfThatRole() {
        ShipVariantAPI variant = carrier(talon.getId(), piranha.getId());

        NpcRequiredWings.installRole(ordnance, variant, WingRole.BOMBER, List.of(longbow));

        assertEquals(List.of(piranha.getId(), piranha.getId()), variant.getWings());
    }

    @Test
    void aWingRoleWithNoneFittedTakesTheFactionsHighestTierWingOfThatRole() {
        ShipVariantAPI variant = carrier(talon.getId());

        NpcRequiredWings.installRole(ordnance, variant, WingRole.BOMBER, List.of(talon, piranha, longbow));

        assertEquals(List.of(longbow.getId(), longbow.getId()), variant.getWings());
    }
}
