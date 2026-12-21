package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NpcShipSlotTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void registerPlans() throws Exception {
        NpcTestPlans.register(game.settings());
    }

    @Test
    void aStoredSlotIsReadBackFromTheVariantAndStoringAgainReplacesIt() {
        ShipVariantAPI variant = TestVariant.create();

        NpcShipSlot.store(variant, NpcTestPlans.GAZE, "beam_anchor");
        NpcShipSlot.store(variant, NpcTestPlans.GAZE, "line_holder");

        assertEquals("line_holder", NpcShipSlot.of(variant).id());
        assertEquals(NpcTestPlans.GAZE, NpcShipSlot.planIdOf(variant));
        assertEquals(1, variant.getTags().stream().filter(tag -> tag.startsWith(NpcShipSlot.TAG_PREFIX)).count());
    }

    @Test
    void aShipWithoutATagOrWhosePlanOrSlotIsGoneHasNoSlot() {
        ShipVariantAPI untagged = TestVariant.create();
        ShipVariantAPI goneSlot = TestVariant.create();
        ShipVariantAPI gonePlan = TestVariant.create();
        NpcShipSlot.store(goneSlot, NpcTestPlans.GAZE, "removed_slot");
        NpcShipSlot.store(gonePlan, "removed_plan", "beam_anchor");

        assertNull(NpcShipSlot.of(untagged));
        assertNull(NpcShipSlot.planIdOf(untagged));
        assertNull(NpcShipSlot.of(goneSlot));
        assertNull(NpcShipSlot.of(gonePlan));
    }

    @Test
    void clearingTakesTheSlotTagOffAndLeavesOtherTags() {
        ShipVariantAPI variant = TestVariant.variant().tags("other_tag").build();
        NpcShipSlot.store(variant, NpcTestPlans.GAZE, "beam_anchor");

        NpcShipSlot.clear(variant);

        assertNull(NpcShipSlot.of(variant));
        assertEquals(1, variant.getTags().size());
    }
}
