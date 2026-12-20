package exiledsector.skills.npc.combat;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Skills;
import exiledsector.npc.combat.PaperShip;
import exiledsector.npc.combat.PaperWeapon;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class PaperStatSheetTest {

    private static final float TOLERANCE = 0.01f;
    private static final String SLOT_ID = "WS 001";

    private static VanillaCombatData data;
    private static VanillaHullModEffects hullModEffects;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @BeforeAll
    static void loadVanillaData() throws Exception {
        assumeTrue(VanillaWeaponData.available(), "no vanilla game data");
        data = VanillaCombatData.load();
        hullModEffects = VanillaHullModEffects.load(data);
    }

    @AfterAll
    static void releaseVanillaData() {
        data = null;
        hullModEffects = null;
    }

    private PaperShip snapshot(String hullId, HullSize hullSize, ShipVariantAPI variant, Map<String, Float> captainSkills) {
        FleetMemberAPI member = TestMember.member(hullId).hullSize(hullSize).variant(variant).build();
        game.settings();
        PaperStatSheet sheet = new PaperStatSheet(data, hullModEffects);
        PaperShip ship = sheet.snapshot(member, hullId, new PaperStatSheet.Options(false, captainSkills));
        assertEquals(Set.of(), sheet.failedEffects(), hullModEffects.unavailable().toString());
        return ship;
    }

    private static ShipVariantAPI variant(String hullId, HullSize hullSize, TestVariant builder) {
        return builder.hullSpec(TestHullSpec.hullSpec(hullId).hullSize(hullSize).build()).build();
    }

    @Test
    void ventsAndCapacitorsAddFlatFluxOnTopOfTheHull() {
        VanillaCombatData.HullRow hull = data.hull("enforcer");
        ShipVariantAPI variant = variant("enforcer", HullSize.DESTROYER, TestVariant.variant().flux(20, 19));

        PaperShip ship = snapshot("enforcer", HullSize.DESTROYER, variant, Map.of());

        assertEquals(hull.maxFlux() + 19 * PaperStatSheet.FLUX_PER_CAPACITOR, ship.flux().capacity(), TOLERANCE);
        assertEquals(hull.dissipation() + 20 * PaperStatSheet.DISSIPATION_PER_VENT, ship.flux().dissipation(), TOLERANCE);
        assertEquals(hull.shieldUpkeep() * hull.dissipation(), ship.shield().upkeepPerSecond(), TOLERANCE);
        assertEquals(hull.hitpoints(), ship.structure().hitpoints(), TOLERANCE);
        assertEquals(hull.armour(), ship.structure().armourRating(), TOLERANCE);
    }

    @Test
    void hullModsAndOfficerSkillsReachTheWeaponsThroughTheShipStats() {
        VanillaCombatData.WeaponRow mauler = data.weapon("heavymauler");
        ShipVariantAPI variant = variant("enforcer", HullSize.DESTROYER, TestVariant.variant().mods("targetingunit")
                .weapon(SLOT_ID, TestWeaponSpec.weapon("heavymauler").build()));

        PaperShip ship = snapshot("enforcer", HullSize.DESTROYER, variant, Map.of(Skills.BALLISTIC_MASTERY, 2f));

        PaperWeapon weapon = ship.weapons().get(0);
        PaperWeapon.Projectile firing = (PaperWeapon.Projectile) weapon.firing();
        assertEquals(mauler.range() * (1f + 0.2f + 0.1f), weapon.range(), TOLERANCE);
        assertEquals(mauler.damagePerShot() * (1f + 0.1f + 0.05f), firing.damagePerProjectile(), TOLERANCE);
    }

    @Test
    void hullsWithAPhaseDefenceSlotButNoPhaseCloakDoNotPhase() {
        for (String hullId : List.of("vanguard", "invictus")) {
            assertEquals("PHASE", data.hull(hullId).shieldType(), hullId);
            assertFalse(data.hull(hullId).phase(), hullId);
        }
        assertTrue(data.hull("afflictor").phase());
    }

    @Test
    void phaseHullsPayTheirCloakFromTheirBaseFluxAndRunAtTripleTime() {
        VanillaCombatData.HullRow hull = data.hull("afflictor");
        ShipVariantAPI variant = variant("afflictor", HullSize.FRIGATE, TestVariant.variant());

        PaperShip ship = snapshot("afflictor", HullSize.FRIGATE, variant, Map.of());

        assertNull(ship.shield());
        assertNotNull(ship.phase());
        assertEquals(hull.phaseCost() * hull.maxFlux(), ship.phase().activationCost(), TOLERANCE);
        assertEquals(hull.phaseUpkeep() * hull.maxFlux(), ship.phase().upkeepPerSecond(), TOLERANCE);
        assertEquals(3f, ship.phase().timeMult(), TOLERANCE);
    }

    @Test
    void safetyOverridesCutRangeBeyondItsThreshold() {
        VanillaCombatData.WeaponRow mauler = data.weapon("heavymauler");
        ShipVariantAPI variant = variant("enforcer", HullSize.DESTROYER, TestVariant.variant().mods("safetyoverrides")
                .weapon(SLOT_ID, TestWeaponSpec.weapon("heavymauler").build()));

        PaperShip ship = snapshot("enforcer", HullSize.DESTROYER, variant, Map.of());

        assertEquals(450f + (mauler.range() - 450f) * 0.25f, ship.weapons().get(0).range(), TOLERANCE);
    }

    @Test
    void shieldShuntRemovesTheShieldAndTheMakeshiftGeneratorAddsAFrontOne() {
        ShipVariantAPI shunted = variant("enforcer", HullSize.DESTROYER, TestVariant.variant().mods("shield_shunt"));
        ShipVariantAPI makeshift = variant("hound", HullSize.FRIGATE, TestVariant.variant().mods("frontshield"));

        PaperShip shuntedShip = snapshot("enforcer", HullSize.DESTROYER, shunted, Map.of());
        PaperShip makeshiftShip = snapshot("hound", HullSize.FRIGATE, makeshift, Map.of());

        assertNull(shuntedShip.shield());
        assertFalse(makeshiftShip.shield().omni());
        assertEquals(90f, makeshiftShip.shield().arc(), TOLERANCE);
        assertEquals(1.2f, makeshiftShip.shield().fluxPerDamage(), TOLERANCE);
        assertEquals(0.5f * data.hull("hound").dissipation(), makeshiftShip.shield().upkeepPerSecond(), TOLERANCE);
    }

    @Test
    void rangeListenersMoveTheBaseRangeBeforePercentBonuses() {
        VanillaCombatData.WeaponRow autocannon = data.weapon("lightac");
        VanillaCombatData.WeaponRow graviton = data.weapon("gravitonbeam");
        ShipVariantAPI variant = variant("enforcer", HullSize.DESTROYER, TestVariant.variant().mods("ballistic_rangefinder", "high_scatter_amp")
                .weapon(SLOT_ID, TestWeaponSpec.weapon("lightac").build()).weapon("WS 002", TestWeaponSpec.weapon("gravitonbeam").build()));

        PaperShip ship = snapshot("enforcer", HullSize.DESTROYER, variant, Map.of());

        assertEquals(Math.min(800f, autocannon.range() + 100f), ship.weapons().get(0).range(), TOLERANCE);
        assertEquals(200f + (graviton.range() - 200f) * 0.5f, ship.weapons().get(1).range(), TOLERANCE);
        assertTrue(ship.dealt().beamsHardFlux());
    }
}
