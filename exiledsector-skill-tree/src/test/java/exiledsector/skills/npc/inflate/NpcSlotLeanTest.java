package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.plan.NpcPlanHulls;
import exiledsector.skills.npc.plan.NpcPlanRange;
import exiledsector.skills.npc.plan.NpcPlanShare;
import exiledsector.skills.npc.plan.NpcPlanSlot;
import exiledsector.skills.npc.plan.NpcShipBuild;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcSlotLeanTest {

    private static final NpcShipBuild BEAM_ARTILLERY = new NpcShipBuild("beam_artillery", new NpcPlanHulls(Set.of(), Set.of(), Set.of()),
            NpcWeaponFamily.BEAM, Set.of(NpcWeaponFamily.MISSILE), NpcPlanRange.LONG, null, null, Set.of(NpcWeaponFamily.BEAM), Set.of(), Set.of(),
            Map.of(), Map.of());
    private static final NpcSlotBuild BEAM_ANCHOR = new NpcPlanSlot("beam_anchor", new NpcPlanShare(0.3f, false, false), List.of(BEAM_ARTILLERY),
            Map.of(), Map.of(), List.of(), false).with(BEAM_ARTILLERY);

    @RegisterExtension
    final TestGame game = new TestGame();

    private final WeaponSpecAPI gravitonBeam = TestWeaponSpec.weapon("slot_graviton").type(WeaponType.ENERGY).beam().build();
    private final WeaponSpecAPI harpoon = TestWeaponSpec.weapon("slot_harpoon").type(WeaponType.MISSILE).build();
    private final WeaponSpecAPI autocannon = TestWeaponSpec.weapon("slot_autocannon").type(WeaponType.BALLISTIC).build();
    private final WeaponSpecAPI pointDefenseLaser = TestWeaponSpec.weapon("slot_pd_laser").type(WeaponType.ENERGY).beam().hints(AIHints.PD)
            .build();

    @BeforeEach
    void setUp() {
        game.weapons(gravitonBeam, harpoon, autocannon, pointDefenseLaser);
    }

    @Test
    void theSlotsMainGroupLeadsItsComplementFollowsAndOtherGroupsAndPointDefenceStayNeutral() {
        NpcSlotLean lean = NpcSlotLean.of(BEAM_ANCHOR);

        assertEquals(NpcSlotLean.MAIN_GROUP, lean.preferenceFor(gravitonBeam));
        assertEquals(NpcSlotLean.COMPLEMENT_GROUP, lean.preferenceFor(harpoon));
        assertEquals(NpcPaletteBias.NEUTRAL, lean.preferenceFor(autocannon));
        assertEquals(NpcPaletteBias.NEUTRAL, lean.preferenceFor(pointDefenseLaser));
        assertEquals(NpcPaletteBias.NEUTRAL, lean.preferenceFor(TestWeaponSpec.weapon("slot_unprofiled").type(WeaponType.MISSILE).build()));
        assertTrue(NpcSlotLean.MAIN_GROUP > NpcSlotLean.COMPLEMENT_GROUP);
    }

    @Test
    void aSlottedShipsPaletteLeansOnItsSlotFirstAndAnUnslottedShipHasNoSlotLean() {
        List<NpcPaletteBias> slotted = NpcPaletteBiases.forShip(new NpcPaletteBiases.ShipToFit(TestMember.create(), null, null, NpcBuildQuality.FACTION,
                null, BEAM_ANCHOR, false));
        List<NpcPaletteBias> unslotted = NpcPaletteBiases.forShip(new NpcPaletteBiases.ShipToFit(TestMember.create(), null, null,
                NpcBuildQuality.FACTION, null));

        assertInstanceOf(NpcSlotLean.class, slotted.get(0));
        assertTrue(unslotted.stream().noneMatch(NpcSlotLean.class::isInstance));
        assertNull(NpcSlotLean.of(null));
    }
}
