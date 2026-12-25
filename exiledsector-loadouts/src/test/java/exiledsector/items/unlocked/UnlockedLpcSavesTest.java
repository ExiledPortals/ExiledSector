package exiledsector.items.unlocked;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.items.ItemStore;
import exiledsector.items.lpc.FakeWingSpec;
import exiledsector.items.lpc.UnlockedLpc;
import exiledsector.items.lpc.UnlockedLpcFixtures;
import exiledsector.items.lpc.UnlockedLpcSpecs;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlockedLpcSavesTest {

    private static final String UID = "aaa";
    private static final String SPEC_ID = UnlockedLpcSpecs.ID_PREFIX + UID;
    private static final String BASE_ID = "talon_wing";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final ItemStore store = new ItemStore();

    @BeforeEach
    void installWings() throws Exception {
        UnlockedLpcFixtures.install(FakeWingSpec.wing(BASE_ID, WingRole.INTERCEPTOR));
    }

    private static ShipVariantAPI carrierWith(String builtInWingId, String... wingIds) {
        return TestVariant.variant().hullSpec(TestHullSpec.hullSpec("carrier").builtInWings(builtInWingId).build()).wings(wingIds).build();
    }

    @Test
    void aMountedLpcIsSavedAsItsBaseWingInItsBayAndComesBackAfterTheSave() {
        UnlockedLpc lpc = UnlockedLpcFixtures.lpc(store, BASE_ID, UID);
        ShipVariantAPI carrier = carrierWith("built_in_wing", BASE_ID, SPEC_ID);
        FleetMemberAPI ship = TestMember.member("ship").variant(carrier).build();

        UnlockedItemSaves.strip(store, new UnlockedItemSaves.Scope(List.of(ship), List.of(), Map.of(), List.of()));

        assertEquals(BASE_ID, carrier.getWingId(2));
        assertEquals("ship", lpc.mountedOnShipId());

        UnlockedItemSaves.restore(store, Map.of("ship", ship), Map.of());

        assertEquals(SPEC_ID, carrier.getWingId(2));
        assertEquals(BASE_ID, carrier.getWingId(1));
        assertTrue(lpc.takeStrippedMounts().isEmpty());
    }

    @Test
    void custodyRecordsTheHostAndClearsAPrivateWingWithoutARecord() {
        UnlockedLpc lpc = UnlockedLpcFixtures.lpc(store, BASE_ID, UID);
        ShipVariantAPI carrier = carrierWith("built_in_wing", SPEC_ID, UnlockedLpcSpecs.ID_PREFIX + "stranger");

        UnlockedItemCustody.reconcile(List.of(TestMember.member("ship").variant(carrier).build()), Set.of(), store, unlocked -> {
        });

        assertEquals("ship", lpc.mountedOnShipId());
        assertEquals(SPEC_ID, carrier.getWingId(1));
        assertNull(carrier.getWingId(2));
    }
}
