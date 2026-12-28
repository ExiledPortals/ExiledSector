package exiledsector.skills.npc.identity;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.combat.DamageType;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.build.NpcArchetypes;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.ship.NpcWeaponShare.FittedWeapon;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcBuildIdentityTest {

    private static final ShipProfile SHIELDED_CRUISER = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).build();
    private static final NpcRole BASTION = role("bastion", Map.of("tank", 2f));
    private static final NpcRole CARRIER = role("carrier", Map.of("strikecraft", 2f, "point_defense", 1f));
    private static final NpcRole SUPPORT = role("support", Map.of("fleet_support", 2f));

    private static NpcRole role(String id, Map<String, Float> focus) {
        return new NpcRole(id, focus, Map.of(), List.of(), List.of(), List.of(), null);
    }

    private static NpcWeaponShare weapons(int ballisticMediums, int energyMediums, int pointDefenseSmalls) {
        List<FittedWeapon> fitted = new ArrayList<>();
        for (int i = 0; i < ballisticMediums; i++) {
            fitted.add(new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC));
        }
        for (int i = 0; i < energyMediums; i++) {
            fitted.add(new FittedWeapon(WeaponType.ENERGY, WeaponSize.MEDIUM, false, false, DamageType.ENERGY));
        }
        for (int i = 0; i < pointDefenseSmalls; i++) {
            fitted.add(new FittedWeapon(WeaponType.ENERGY, WeaponSize.SMALL, true, true, DamageType.ENERGY));
        }
        return NpcWeaponShare.of(fitted, NpcWeaponShare.WingShares.NONE);
    }

    private static NpcHullFrame frame(boolean carrierHint, boolean combatHint, int fighterBays) {
        return new NpcHullFrame(carrierHint, combatHint, fighterBays, false);
    }

    private static NpcBuildIdentity identity(NpcWeaponShare weaponShare, NpcHullFrame hullFrame, NpcRole role) {
        return NpcBuildIdentity.focusOf(weaponShare, hullFrame).withRole(role, SHIELDED_CRUISER, false, new Random(1L),
                NpcSupplements.Source.NO_GAPS);
    }

    private static SkillType tagged(String id, String... tags) {
        return registered(type(id, SkillTier.SMALL).tags(List.of(tags)).build());
    }

    @Test
    void theHeaviestOffensiveMountFamilyBecomesTheFocusOfAGunship() {
        NpcBuildIdentity identity = NpcBuildIdentity.focusOf(weapons(3, 1, 2), frame(false, false, 0));

        assertEquals(NpcBuildIdentity.Frame.GUNSHIP, identity.frame());
        assertEquals(Set.of(NpcWeaponFamily.BALLISTIC), identity.focusFamilies());
    }

    @Test
    void aCarrierHintWithGunsAndACombatHintMakesABattlecarrierWithTwoFocusFamilies() {
        NpcBuildIdentity identity = NpcBuildIdentity.focusOf(weapons(2, 0, 0), frame(true, true, 2));

        assertEquals(NpcBuildIdentity.Frame.BATTLECARRIER, identity.frame());
        assertEquals(Set.of(NpcWeaponFamily.BALLISTIC, NpcWeaponFamily.STRIKECRAFT), identity.focusFamilies());
    }

    @Test
    void aCarrierHintWithoutACombatHintMakesAPureCarrierFocusedOnStrikecraft() {
        NpcBuildIdentity identity = NpcBuildIdentity.focusOf(weapons(2, 0, 0), frame(true, false, 2));

        assertEquals(NpcBuildIdentity.Frame.PURE_CARRIER, identity.frame());
        assertEquals(Set.of(NpcWeaponFamily.STRIKECRAFT), identity.focusFamilies());
    }

    @Test
    void anUnhintedHullWithFewBaysAgainstManyGunsStaysAGunship() {
        NpcBuildIdentity identity = NpcBuildIdentity.focusOf(weapons(6, 0, 0), frame(false, false, 1));

        assertEquals(NpcBuildIdentity.Frame.GUNSHIP, identity.frame());
    }

    @Test
    void anUnhintedHullWhoseBaysOutweighItsGunsReadsAsACarrier() {
        NpcBuildIdentity identity = NpcBuildIdentity.focusOf(weapons(1, 0, 0), frame(false, false, 3));

        assertEquals(NpcBuildIdentity.Frame.PURE_CARRIER, identity.frame());
    }

    @Test
    void offFocusFamilyNodesAreCutWhileFocusAndPointDefenseNodesStay() {
        NpcBuildIdentity identity = identity(weapons(3, 0, 2), frame(false, false, 0), BASTION);

        assertEquals(NpcBuildIdentity.FamilyFit.FOCUS, identity.familyFit(tagged("ballistic_damage", "ballistic")));
        assertEquals(NpcBuildIdentity.FamilyFit.OFF_FOCUS, identity.familyFit(tagged("beam_damage", "beam")));
        assertEquals(NpcBuildIdentity.FamilyFit.GENERAL, identity.familyFit(tagged("beam_point_defense", "beam", "point_defense")));
        assertEquals(NpcBuildIdentity.FamilyFit.GENERAL, identity.familyFit(tagged("hull_plating", "hull")));
    }

    @Test
    void aShieldedShipWithLightArmourDefendsWithItsShieldAndHullIsNeverALayer() {
        NpcBuildIdentity identity = identity(weapons(3, 0, 0), frame(false, false, 0), BASTION);

        assertEquals(Set.of(NpcDefenceLayer.SHIELD), identity.layers());
        assertEquals(NpcBuildIdentity.Fit.ON, identity.layerFit(tagged("shield_efficiency", "shield")));
        assertEquals(NpcBuildIdentity.Fit.OFF, identity.layerFit(tagged("armour_plating", "armour")));
        assertEquals(NpcBuildIdentity.Fit.NEUTRAL, identity.layerFit(tagged("hull_bulkheads", "hull")));
    }

    @Test
    void aSafetyOverridesBuildFightsCloseAndOtherGunshipsLong() {
        NpcBuildIdentity overridden = NpcBuildIdentity.focusOf(weapons(3, 0, 0), frame(false, false, 0))
                .withRole(BASTION, SHIELDED_CRUISER, true, new Random(1L), NpcSupplements.Source.NO_GAPS);
        NpcBuildIdentity line = identity(weapons(3, 0, 0), frame(false, false, 0), BASTION);
        NpcBuildIdentity carrier = identity(weapons(1, 0, 0), frame(true, false, 3), CARRIER);

        assertEquals(NpcRangeBand.CLOSE, overridden.band());
        assertEquals(NpcRangeBand.LONG, line.band());
        assertEquals(NpcRangeBand.NONE, carrier.band());
    }

    @Test
    void supportNeedsARealPointDefenseShareOnAGunship() {
        NpcBuildIdentity withoutPointDefense = NpcBuildIdentity.focusOf(weapons(4, 0, 0), frame(false, false, 0));
        NpcBuildIdentity withPointDefense = NpcBuildIdentity.focusOf(weapons(1, 0, 4), frame(false, false, 0));

        assertFalse(withoutPointDefense.admitsRole(SUPPORT, weapons(4, 0, 0)));
        assertTrue(withPointDefense.admitsRole(SUPPORT, weapons(1, 0, 4)));
    }

    @Test
    void aRoleLedByAWeaponFamilyNeedsThatFamilyInTheFocus() {
        NpcBuildIdentity gunship = NpcBuildIdentity.focusOf(weapons(4, 0, 0), frame(false, false, 0));
        NpcBuildIdentity carrier = NpcBuildIdentity.focusOf(weapons(1, 0, 0), frame(true, false, 3));

        assertFalse(gunship.admitsRole(CARRIER, weapons(4, 0, 0)));
        assertTrue(carrier.admitsRole(CARRIER, weapons(1, 0, 0)));
        assertTrue(gunship.admitsRole(BASTION, weapons(4, 0, 0)));
    }

    @Test
    void aPayoffAnchorsOnlyOnTheFocusAndTheDefenceLayer() {
        NpcBuildIdentity identity = identity(weapons(3, 0, 0), frame(false, false, 0), BASTION);

        assertTrue(identity.anchorsOn(tagged("ballistic_payoff", "ballistic")));
        assertFalse(identity.anchorsOn(tagged("energy_payoff", "non_beam_energy")));
        assertFalse(identity.anchorsOn(tagged("armour_payoff", "armour")));
    }

    private static NpcHullFrame slots(int fighterBays, Map<WeaponType, Float> slotWeightByType) {
        return new NpcHullFrame(false, false, fighterBays, false, slotWeightByType);
    }

    private static NpcBuildIdentity vanilla(String archetypeName) {
        NpcArchetypes.Archetype archetype = NpcArchetypes.named(archetypeName);
        return NpcBuildIdentity.focusOf(archetype.weaponShare(), archetype.hullFrame());
    }

    @Test
    void missileMountsCountAtHalfWeightSoMissileRacksDoNotOutweighTheGuns() {
        NpcBuildIdentity legion = vanilla("capital_battlecarrier");
        NpcBuildIdentity mora = vanilla("cruiser_battlecarrier_railguns");
        NpcBuildIdentity gryphon = vanilla("cruiser_missile");

        assertEquals(NpcBuildIdentity.Frame.BATTLECARRIER, legion.frame());
        assertEquals(Set.of(NpcWeaponFamily.BALLISTIC, NpcWeaponFamily.STRIKECRAFT), legion.focusFamilies());
        assertEquals(Set.of(NpcWeaponFamily.BALLISTIC, NpcWeaponFamily.STRIKECRAFT), mora.focusFamilies());
        assertEquals(Set.of(NpcWeaponFamily.MISSILE), gryphon.focusFamilies());
    }

    @Test
    void equalMountWeightsBreakByMountSizeThenByTheSlotTypesThenByTheFixedOrder() {
        NpcWeaponShare cannonAndBlaster = NpcWeaponShare.of(List.of(
                new FittedWeapon(WeaponType.BALLISTIC, WeaponSize.MEDIUM, false, false, DamageType.KINETIC),
                new FittedWeapon(WeaponType.ENERGY, WeaponSize.MEDIUM, false, false, DamageType.ENERGY)), NpcWeaponShare.WingShares.NONE);

        assertEquals(Set.of(NpcWeaponFamily.BEAM), vanilla("cruiser_phase_beam").focusFamilies());
        assertEquals(Set.of(NpcWeaponFamily.NON_BEAM_ENERGY), vanilla("cruiser_phase").focusFamilies());
        assertEquals(Set.of(NpcWeaponFamily.BEAM), vanilla("cruiser_midline").focusFamilies());
        assertEquals(Set.of(NpcWeaponFamily.NON_BEAM_ENERGY), vanilla("cruiser_hightech").focusFamilies());
        assertEquals(Set.of(NpcWeaponFamily.BALLISTIC), NpcBuildIdentity.focusOf(cannonAndBlaster, frame(false, false, 0)).focusFamilies());
        assertEquals(Set.of(NpcWeaponFamily.NON_BEAM_ENERGY), NpcBuildIdentity.focusOf(cannonAndBlaster,
                slots(0, Map.of(WeaponType.BALLISTIC, 2f, WeaponType.ENERGY, 4f))).focusFamilies());
    }

    @Test
    void aPointDefenseOnlyFitTakesItsFocusFromTheHullsSlotTypes() {
        NpcBuildIdentity withSlots = NpcBuildIdentity.focusOf(weapons(0, 0, 4), slots(0, Map.of(WeaponType.BALLISTIC, 8f, WeaponType.ENERGY, 2f)));
        NpcBuildIdentity withoutSlots = NpcBuildIdentity.focusOf(weapons(0, 0, 4), frame(false, false, 0));

        assertEquals(Set.of(NpcWeaponFamily.BALLISTIC), withSlots.focusFamilies());
        assertEquals(Set.of(), withoutSlots.focusFamilies());
    }

    @Test
    void anUnhintedHullWeighsItsBaysAgainstEveryMountPointDefenseIncluded() {
        NpcBuildIdentity fittedOnly = NpcBuildIdentity.focusOf(weapons(1, 0, 4), frame(false, false, 2));
        NpcBuildIdentity heron = NpcBuildIdentity.focusOf(weapons(1, 0, 0), slots(3, Map.of(WeaponType.ENERGY, 6f, WeaponType.UNIVERSAL, 2f)));
        NpcBuildIdentity fewMounts = NpcBuildIdentity.focusOf(weapons(1, 0, 0), slots(3, Map.of(WeaponType.BALLISTIC, 5f)));
        NpcBuildIdentity tempest = NpcBuildIdentity.focusOf(weapons(1, 0, 0), slots(1, Map.of(WeaponType.ENERGY, 4f, WeaponType.MISSILE, 1f)));

        assertEquals(NpcBuildIdentity.Frame.BATTLECARRIER, fittedOnly.frame());
        assertEquals(NpcBuildIdentity.Frame.BATTLECARRIER, heron.frame());
        assertEquals(NpcBuildIdentity.Frame.PURE_CARRIER, fewMounts.frame());
        assertEquals(NpcBuildIdentity.Frame.GUNSHIP, tempest.frame());
    }

    @Test
    void aPhaseShipDefendsWithPhaseAndArmourAndAShieldlessShipWithArmour() {
        ShipProfile phase = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.PHASE).phaseHull(true).build();
        ShipProfile shieldless = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.NONE).build();

        assertEquals(Set.of(NpcDefenceLayer.PHASE, NpcDefenceLayer.ARMOUR), withLayers(phase, BASTION, 1L).layers());
        assertEquals(Set.of(NpcDefenceLayer.ARMOUR), withLayers(shieldless, BASTION, 1L).layers());
    }

    @Test
    void aHeavilyArmouredShieldedShipPicksOneLayerLeaningTheRolesWay() {
        ShipProfile heavilyArmoured = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).baseArmor(1400f).build();
        NpcRole armourRole = role("armour_lean", Map.of("armour", 20f));
        NpcRole shieldRole = role("shield_lean", Map.of("shield", 20f));
        int armourPicks = 0;
        int shieldPicks = 0;
        for (long seed = 1; seed <= 20; seed++) {
            Set<NpcDefenceLayer> armourLeaning = withLayers(heavilyArmoured, armourRole, seed).layers();
            Set<NpcDefenceLayer> shieldLeaning = withLayers(heavilyArmoured, shieldRole, seed).layers();
            assertEquals(1, armourLeaning.size());
            armourPicks += armourLeaning.contains(NpcDefenceLayer.ARMOUR) ? 1 : 0;
            shieldPicks += shieldLeaning.contains(NpcDefenceLayer.SHIELD) ? 1 : 0;
        }

        assertTrue(armourPicks >= 15, "armour picked " + armourPicks + " of 20");
        assertTrue(shieldPicks >= 15, "shield picked " + shieldPicks + " of 20");
    }

    @Test
    void aBalancedShieldedHullSplitsItsLayerBetweenShieldAndArmour() {
        NpcBuildIdentity balanced = NpcBuildIdentity.focusOf(weapons(2, 0, 0), frame(false, false, 0)).withRole(BASTION, SHIELDED_CRUISER, false,
                new Random(1L), NpcSupplements.Source.NO_GAPS, true);
        ShipProfile shieldless = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.NONE).build();
        NpcBuildIdentity shieldlessBalanced = NpcBuildIdentity.focusOf(weapons(2, 0, 0), frame(false, false, 0)).withRole(BASTION, shieldless,
                false, new Random(1L), NpcSupplements.Source.NO_GAPS, true);

        float splitShare = NpcBuildIdentity.LAYER_SHARE * NpcLayerBalance.SPLIT_LAYER_SHARE;
        assertEquals(Map.of(NpcDefenceLayer.SHIELD, splitShare, NpcDefenceLayer.ARMOUR, splitShare), balanced.layerShares());
        assertEquals(Set.of(NpcDefenceLayer.ARMOUR), shieldlessBalanced.layers());
    }

    @Test
    void aBuildaroundsLayerReplacesTheRolledOneAndPhaseShipsKeepTheirSplit() {
        ShipProfile phaseCruiser = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.PHASE).build();
        NpcBuildIdentity phaseIdentity = withLayers(phaseCruiser, BASTION, 1L);

        assertEquals(Set.of(NpcDefenceLayer.ARMOUR), withLayers(SHIELDED_CRUISER, BASTION, 1L).withMainLayer(NpcDefenceLayer.ARMOUR).layers());
        assertEquals(phaseIdentity.layerShares(), phaseIdentity.withMainLayer(NpcDefenceLayer.PHASE).layerShares());
        assertEquals(Set.of(NpcDefenceLayer.SHIELD), withLayers(SHIELDED_CRUISER, BASTION, 1L).withMainLayer(null).layers());
    }

    private static NpcBuildIdentity withLayers(ShipProfile profile, NpcRole role, long seed) {
        return NpcBuildIdentity.focusOf(weapons(2, 0, 0), frame(false, false, 0)).withRole(role, profile, false, new Random(seed),
                NpcSupplements.Source.NO_GAPS);
    }
}
