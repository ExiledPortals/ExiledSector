package exiledsector.skills.npc.report;

import com.fs.starfarer.api.impl.campaign.ids.Skills;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcShipPlanTest {

    private static final float TOLERANCE = 0.0001f;

    @Test
    void theDominantGroupAndDedicationComeFromTheOffenceWeights() {
        NpcShipPlan plan = NpcShipPlan.of(List.of(item(NpcWeaponFamily.BEAM, 300f), item(NpcWeaponFamily.BEAM, 100f),
                item(NpcWeaponFamily.MISSILE, 100f), item(NpcWeaponFamily.BALLISTIC, 100f)));

        assertEquals(NpcWeaponFamily.BEAM, plan.dominant());
        assertEquals(400f / 600f, plan.dedication(), TOLERANCE);
    }

    @Test
    void aBeamShipCountsItsMissilesAndBlastersAsItsComplementButNotItsBallistics() {
        NpcShipPlan plan = NpcShipPlan.of(List.of(item(NpcWeaponFamily.BEAM, 400f), item(NpcWeaponFamily.MISSILE, 100f),
                item(NpcWeaponFamily.NON_BEAM_ENERGY, 100f), item(NpcWeaponFamily.BALLISTIC, 100f)));

        assertEquals(600f / 700f, plan.withComplement(), TOLERANCE);
    }

    @Test
    void aMissileShipHasNoComplement() {
        NpcShipPlan plan = NpcShipPlan.of(List.of(item(NpcWeaponFamily.MISSILE, 300f), item(NpcWeaponFamily.BALLISTIC, 100f)));

        assertEquals(plan.dedication(), plan.withComplement(), TOLERANCE);
    }

    @Test
    void aShipWithoutOffenceHasNoPlan() {
        NpcShipPlan plan = NpcShipPlan.of(List.of());

        assertNull(plan.dominant());
        assertTrue(Float.isNaN(plan.dedication()));
        assertTrue(Float.isNaN(plan.withComplement()));
    }

    @Test
    void groupsUnderATenthOfTheOffenceCountAsUnused() {
        NpcShipPlan plan = NpcShipPlan.of(List.of(item(NpcWeaponFamily.BALLISTIC, 950f), item(NpcWeaponFamily.MISSILE, 50f)));

        assertEquals(Set.of(NpcWeaponFamily.BALLISTIC), plan.usedFamilies());
    }

    @Test
    void amplificationIsTheWeightedMeanGain() {
        float amplification = NpcShipPlan.amplification(List.of(new NpcShipPlan.Item(NpcWeaponFamily.BEAM, 300f, 0.4f),
                new NpcShipPlan.Item(NpcWeaponFamily.MISSILE, 100f, 0f)));

        assertEquals(0.3f, amplification, TOLERANCE);
    }

    @Test
    void spillCountsTheOwnBonusOfGroupsTheShipBarelyUses() {
        NpcShipPlan beamShip = NpcShipPlan.of(List.of(item(NpcWeaponFamily.BEAM, 500f)));
        Map<NpcShipPlan.BonusChannel, Float> gains = Map.of(NpcShipPlan.BonusChannel.BALLISTIC, 0.3f, NpcShipPlan.BonusChannel.ENERGY, 0.2f,
                NpcShipPlan.BonusChannel.BEAM, 0.1f, NpcShipPlan.BonusChannel.MISSILE, 0.1f, NpcShipPlan.BonusChannel.STRIKECRAFT, 0f);

        assertEquals(0.1f / 0.4f, beamShip.spill(gains), TOLERANCE);
    }

    @Test
    void energyBonusesServeABeamShipBecauseEnergyIsTheParentGroup() {
        NpcShipPlan beamShip = NpcShipPlan.of(List.of(item(NpcWeaponFamily.BEAM, 500f)));
        Map<NpcShipPlan.BonusChannel, Float> gains = Map.of(NpcShipPlan.BonusChannel.ENERGY, 0.2f, NpcShipPlan.BonusChannel.BEAM, 0.1f);

        assertEquals(0f, beamShip.spill(gains), TOLERANCE);
    }

    @Test
    void bonusesBothGunTypesShareServeAnyGunShipButSpillOnACarrier() {
        NpcShipPlan ballisticShip = NpcShipPlan.of(List.of(item(NpcWeaponFamily.BALLISTIC, 500f)));
        NpcShipPlan carrier = NpcShipPlan.of(List.of(item(NpcWeaponFamily.STRIKECRAFT, 500f)));
        Map<NpcShipPlan.BonusChannel, Float> gunGains = Map.of(NpcShipPlan.BonusChannel.BALLISTIC, 0.2f, NpcShipPlan.BonusChannel.ENERGY, 0.2f);

        assertEquals(0f, ballisticShip.spill(gunGains), TOLERANCE);
        assertEquals(1f, carrier.spill(gunGains), TOLERANCE);
    }

    @Test
    void aBonusEveryWeaponGetsSplitsIntoTheSharedPartOnly() {
        Map<NpcShipPlan.BonusPart, Float> parts = NpcShipPlan.bonusParts(Map.of(NpcShipPlan.BonusChannel.BALLISTIC, 0.3f,
                NpcShipPlan.BonusChannel.ENERGY, 0.1f, NpcShipPlan.BonusChannel.MISSILE, 0.1f));

        assertEquals(0.1f, parts.get(NpcShipPlan.BonusPart.ALL_WEAPONS), TOLERANCE);
        assertEquals(0f, parts.get(NpcShipPlan.BonusPart.GUNS), TOLERANCE);
        assertEquals(0.2f, parts.get(NpcShipPlan.BonusPart.BALLISTIC), TOLERANCE);
        assertEquals(0f, parts.get(NpcShipPlan.BonusPart.MISSILE), TOLERANCE);
    }

    @Test
    void aBuildWithNoWeaponGainHasNoSpill() {
        NpcShipPlan plan = NpcShipPlan.of(List.of(item(NpcWeaponFamily.BALLISTIC, 500f)));

        assertTrue(Float.isNaN(plan.spill(Map.of())));
    }

    @Test
    void officerFitCountsWeaponSkillsForUsedGroupsAndLeavesDefenceSkillsOut() {
        NpcShipPlan ballisticShip = NpcShipPlan.of(List.of(item(NpcWeaponFamily.BALLISTIC, 500f)));

        assertEquals(2f / 3f, ballisticShip.officerFit(List.of(Skills.BALLISTIC_MASTERY, Skills.TARGET_ANALYSIS, Skills.ENERGY_WEAPON_MASTERY,
                Skills.HELMSMANSHIP, Skills.IMPACT_MITIGATION)), TOLERANCE);
        assertTrue(Float.isNaN(ballisticShip.officerFit(List.of(Skills.HELMSMANSHIP, Skills.FIELD_MODULATION))));
    }

    @Test
    void carrierOfficersServeTheDeckWithSurvivalSkills() {
        NpcShipPlan carrier = NpcShipPlan.of(List.of(item(NpcWeaponFamily.STRIKECRAFT, 500f), item(NpcWeaponFamily.BALLISTIC, 20f)));

        assertEquals(0.5f, carrier.officerFit(List.of(Skills.HELMSMANSHIP, Skills.GUNNERY_IMPLANTS, Skills.FIELD_MODULATION)), TOLERANCE);
    }

    private static NpcShipPlan.Item item(NpcWeaponFamily family, float weight) {
        return new NpcShipPlan.Item(family, weight, 0f);
    }
}
