package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.items.ItemStore;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class UnlockedLpcFittingTest {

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
    void wingIdsAreKeyedByTheirBayIndexAfterTheBuiltInBays() {
        ShipVariantAPI carrier = carrierWith("built_in_wing", "", SPEC_ID);

        assertEquals(Map.of("0", "built_in_wing", "2", SPEC_ID), UnlockedLpcFitting.INSTANCE.fittedIdsBySlot(carrier));
        assertEquals(SPEC_ID, UnlockedLpcFitting.INSTANCE.fittedId(carrier, "2"));

        UnlockedLpcFitting.INSTANCE.fit(carrier, "1", BASE_ID);
        UnlockedLpcFitting.INSTANCE.clear(carrier, "2");

        assertEquals(BASE_ID, carrier.getWingId(1));
        assertNull(carrier.getWingId(2));
        assertEquals("built_in_wing", carrier.getWingId(0));
    }
}
