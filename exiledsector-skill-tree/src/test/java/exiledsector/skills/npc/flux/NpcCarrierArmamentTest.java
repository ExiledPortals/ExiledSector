package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

class NpcCarrierArmamentTest {

    private static final Set<NpcWeaponFamily> BALLISTIC_FOCUS = Set.of(NpcWeaponFamily.BALLISTIC);
    private static final String BOMBER_WING = "test_bomber_wing";
    private static final String FIGHTER_WING = "test_fighter_wing";

    @RegisterExtension
    final TestGame game = new TestGame();

    private final NpcFluxWeapons weapons = new NpcFluxWeapons();

    @BeforeEach
    void setUp() {
        game.weapons(weapons.all().toArray(new WeaponSpecAPI[0]));
        wing(BOMBER_WING, WingRole.BOMBER);
        wing(FIGHTER_WING, WingRole.FIGHTER);
    }

    private void wing(String wingId, WingRole role) {
        FighterWingSpecAPI wingSpec = game.fighterWing(wingId, TestVariant.variant().hullVariantId(wingId + "_variant")
                .hullSpec(TestHullSpec.of(HullSize.FIGHTER)).build());
        when(wingSpec.getRole()).thenReturn(role);
    }

    private static FleetMemberAPI ship(HullSize hullSize, int fighterBays, String... wingIds) {
        ShipHullSpecAPI hullSpec = TestHullSpec.hullSpec().hullSize(hullSize).fighterBays(fighterBays).build();
        return TestMember.member().hullSpec(hullSpec).variant(TestVariant.variant().hullSpec(hullSpec).wings(wingIds).build()).build();
    }

    private Set<NpcWeaponAxis> neededMix(FleetMemberAPI member, String jobId, WeaponSpecAPI... fitted) {
        return NpcFluxBalance.armamentRulesOf(member, BALLISTIC_FOCUS, jobId).neededMixAxes(List.of(fitted));
    }

    @Test
    void aGunshipOnEscortDutyNeedsFluxPressureButNoArmourCracking() {
        assertEquals(Set.of(NpcWeaponAxis.SHIELD_PRESSURE),
                neededMix(ship(HullSize.DESTROYER, 0), "escort", weapons.autocannon, weapons.autocannon, weapons.autocannon));
    }

    @Test
    void aBattlecarrierOnTheLineNeedsFluxPressureAndArmourCrackingWhenItsWingsCannotCrackArmour() {
        assertEquals(Set.of(NpcWeaponAxis.SHIELD_PRESSURE, NpcWeaponAxis.ARMOUR_CRACKING),
                neededMix(ship(HullSize.DESTROYER, 2, FIGHTER_WING, FIGHTER_WING), "line", weapons.autocannon, weapons.autocannon, weapons.autocannon));
    }

    @Test
    void aBattlecarrierWithBomberWingsLeavesArmourCrackingToThem() {
        assertEquals(Set.of(NpcWeaponAxis.SHIELD_PRESSURE),
                neededMix(ship(HullSize.DESTROYER, 2, FIGHTER_WING, BOMBER_WING), "line", weapons.autocannon, weapons.autocannon, weapons.autocannon));
    }

    @Test
    void aPureCarrierNeedsNoDamageMix() {
        assertFalse(NpcFluxBalance.armamentRulesOf(ship(HullSize.CRUISER, 3), BALLISTIC_FOCUS, "pure_carrier").needsDamageMix());
    }

    @Test
    void aFrigateWithTwoAntiShipGunsOnlyNeedsFluxPressure() {
        assertEquals(Set.of(NpcWeaponAxis.SHIELD_PRESSURE),
                neededMix(ship(HullSize.FRIGATE, 0), "line", weapons.autocannon, weapons.autocannon, weapons.pointDefenseLaser));
    }

    @Test
    void aFrigateWithThreeAntiShipGunsNeedsArmourCrackingToo() {
        assertTrue(neededMix(ship(HullSize.FRIGATE, 0), "strike", weapons.autocannon, weapons.autocannon, weapons.autocannon)
                .contains(NpcWeaponAxis.ARMOUR_CRACKING));
    }
}
