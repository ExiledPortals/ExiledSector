package exiledsector.skills.npc.build;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcSupplements;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.ship.NpcWeaponShare.FittedWeapon;
import exiledsector.skills.tags.ShipProfileFixture;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcIdentitySharesTest {

    private static final NpcWeaponShare CANNONS = NpcWeaponShare.of(List.of(
            new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC),
            new FittedWeapon(WeaponType.ENERGY, WeaponSize.SMALL, true, true, DamageType.ENERGY)), NpcWeaponShare.WingShares.NONE);

    private static NpcBuildIdentity ballisticShieldIdentity(NpcSupplements.Source supplements) {
        return NpcBuildIdentity.focusOf(CANNONS, new NpcHullFrame(false, false, 0, false))
                .withRole(null, ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).build(), false, new Random(1L), supplements);
    }

    private static SkillType tagged(String typeId, String... tags) {
        return registered(type(typeId, SkillTier.SMALL).tags(List.of(tags)).build());
    }

    private static void recordTimes(NpcIdentityShares shares, SkillType type, int times) {
        for (int i = 0; i < times; i++) {
            shares.record(type);
        }
    }

    @Test
    void eachMissingFocusOrLayerNodeRaisesThePressureOnNodesThatServeIt() {
        NpcBuildIdentity identity = ballisticShieldIdentity(NpcSupplements.Source.NO_GAPS);
        NpcIdentityShares shares = new NpcIdentityShares(identity);
        SkillType ballistic = tagged("ballistic_node", "ballistic");
        SkillType shield = tagged("shield_node", "shield");
        SkillType hull = tagged("hull_node", "hull");

        recordTimes(shares, hull, 4);

        float focusDeficit = identity.focusShares().get(NpcWeaponFamily.BALLISTIC) * 4;
        float layerDeficit = identity.layerShares().get(NpcDefenceLayer.SHIELD) * 4;
        assertEquals(1f + NpcIdentityShares.DEFICIT_PRESSURE_PER_NODE * focusDeficit, shares.pressure(ballistic), 1e-6f);
        assertEquals(1f + NpcIdentityShares.DEFICIT_PRESSURE_PER_NODE * layerDeficit, shares.pressure(shield), 1e-6f);
        assertEquals(1f, shares.pressure(hull), 1e-6f);
    }

    @Test
    void anUnmetFloorAdmitsOnlyGoalsServingTheShortAxisUntilEveryShareIsMet() {
        NpcIdentityShares shares = new NpcIdentityShares(ballisticShieldIdentity(NpcSupplements.Source.NO_GAPS));
        SkillType ballistic = tagged("ballistic_node", "ballistic");
        SkillType shield = tagged("shield_node", "shield");
        SkillType hull = tagged("hull_node", "hull");

        recordTimes(shares, hull, 4);

        assertTrue(shares.floorUnmet());
        assertTrue(shares.servesUnmetFloor(ballistic));
        assertTrue(shares.servesUnmetFloor(shield));
        assertFalse(shares.servesUnmetFloor(hull));

        recordTimes(shares, ballistic, 8);
        recordTimes(shares, shield, 3);

        assertFalse(shares.floorUnmet());
        assertFalse(shares.servesUnmetFloor(ballistic));
    }

    @Test
    void anAxisThatHoldsItsShareFeelsNoPressureAndPressureIsCapped() {
        NpcIdentityShares held = new NpcIdentityShares(ballisticShieldIdentity(NpcSupplements.Source.NO_GAPS));
        NpcIdentityShares starved = new NpcIdentityShares(ballisticShieldIdentity(NpcSupplements.Source.NO_GAPS));
        SkillType ballistic = tagged("ballistic_node", "ballistic");
        SkillType hull = tagged("hull_node", "hull");

        recordTimes(held, hull, 2);
        recordTimes(held, ballistic, 2);
        recordTimes(starved, hull, 40);

        assertEquals(1f, held.pressure(ballistic), 1e-6f);
        assertEquals(NpcIdentityShares.MAX_DEFICIT_PRESSURE, starved.pressure(ballistic), 1e-6f);
    }

    @Test
    void supplementNodesStayWithinTheirShareOfTheChargedNodes() {
        NpcIdentityShares shares = new NpcIdentityShares(ballisticShieldIdentity(beamSupplement()));
        SkillType beam = tagged("beam_node", "beam", "flux_pressure");
        SkillType hull = tagged("hull_node", "hull");

        assertFalse(shares.supplementRoomLeft());
        recordTimes(shares, hull, 19);
        assertTrue(shares.supplementRoomLeft());

        recordTimes(shares, beam, 2);
        assertTrue(shares.supplementRoomLeft());
        shares.record(beam);
        assertFalse(shares.supplementRoomLeft());
    }

    @Test
    void aRouteIsAdmittedOnlyIfItsSupplementNodesStayWithinTheShareOnceItIsPlaced() {
        NpcIdentityShares shares = new NpcIdentityShares(ballisticShieldIdentity(beamSupplement()));
        recordTimes(shares, tagged("hull_node", "hull"), 14);

        assertTrue(shares.admitsRoute(6, 3));
        assertFalse(shares.admitsRoute(6, 4));
        assertFalse(shares.admitsRoute(1, 3));
        assertTrue(shares.isSupplement(tagged("beam_node", "beam", "flux_pressure")));
        assertFalse(shares.isSupplement(tagged("hull_node", "hull")));
    }

    private static NpcSupplements.Source beamSupplement() {
        return (identity, roleId) -> new NpcSupplements(List.of(new NpcSupplements.Supplement(NpcWeaponFamily.BEAM,
                Set.of("gravitonbeam"), Set.of("shield_pressure"), Set.of("flux_pressure"))), NpcSupplements.SHARE_CAP);
    }
}
