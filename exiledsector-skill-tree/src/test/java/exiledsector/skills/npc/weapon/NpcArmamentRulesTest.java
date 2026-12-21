package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcArmamentRules.Rule;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Set;

import static exiledsector.skills.npc.weapon.NpcSampleWeapons.harpoon;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.heavyAutocannon;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.heavyMauler;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.lightMortar;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.lightNeedler;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.pulseLaser;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.vulcan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcArmamentRulesTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private final WeaponSpecAPI needler = lightNeedler();
    private final WeaponSpecAPI mortar = lightMortar();
    private final WeaponSpecAPI laser = pulseLaser();
    private final WeaponSpecAPI mauler = heavyMauler();
    private final WeaponSpecAPI autocannon = heavyAutocannon();
    private final WeaponSpecAPI pointDefense = vulcan();
    private final WeaponSpecAPI missile = harpoon();
    private final WeaponSpecAPI shortKinetic = TestWeaponSpec.weapon("shortkinetic").range(350f).damagePerShot(40f).dps(150f)
            .fluxPerDamage(0.8f).build();

    private NpcArmamentRules ballisticLine() {
        game.weapons(needler, mortar, laser, mauler, autocannon, pointDefense, missile, shortKinetic);
        return NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), "line", NpcWeaponRange.UNMODIFIED);
    }

    @Test
    void aShipWithoutAStoredJobNeedsNoDamageMix() {
        NpcArmamentRules rules = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), null, NpcWeaponRange.UNMODIFIED);

        assertFalse(rules.needsDamageMix());
    }

    @Test
    void pointDefenseAndMissilesNeverCountAgainstTheRangeSpread() {
        NpcArmamentRules rules = ballisticLine();

        assertEquals(0f, rules.spreadExcess(List.of(needler, mortar, pointDefense, missile)));
        assertEquals(Set.of(), rules.broken(List.of(needler, mortar, pointDefense, missile)));
    }

    @Test
    void antiShipGunsMoreThanTheSpreadApartBreakTheRangeRule() {
        NpcArmamentRules rules = ballisticLine();

        assertEquals(350f - NpcArmamentRules.RANGE_SPREAD, rules.spreadExcess(List.of(needler, shortKinetic, mortar)), 0.01f);
        assertTrue(rules.broken(List.of(needler, shortKinetic, mortar)).contains(Rule.RANGE_SPREAD));
    }

    @Test
    void theRangeAnchorIsTheMountWeightedRangeOfTheFocusWeapons() {
        NpcArmamentRules rules = ballisticLine();

        float anchor = rules.anchor(List.of(autocannon, needler, laser));

        float mediumWeight = NpcWeaponShare.mountWeight(autocannon.getSize());
        float smallWeight = NpcWeaponShare.mountWeight(needler.getSize());
        assertEquals((800f * mediumWeight + 700f * smallWeight) / (mediumWeight + smallWeight), anchor, 0.01f);
        assertTrue(rules.inWindow(mortar, 700f));
        assertFalse(rules.inWindow(shortKinetic, 700f));
    }

    @Test
    void aLineShipNeedsBothShieldPressureAndArmourCracking() {
        NpcArmamentRules rules = ballisticLine();

        assertTrue(rules.broken(List.of(autocannon, autocannon)).contains(Rule.DAMAGE_MIX));
        assertFalse(rules.broken(List.of(autocannon, mauler)).contains(Rule.DAMAGE_MIX));
    }

    @Test
    void anEscortNeedsFluxPressureButNoArmourCracking() {
        ballisticLine();
        NpcArmamentRules escort = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), "escort", NpcWeaponRange.UNMODIFIED);

        assertEquals(Set.of(), escort.mixMissing(List.of(autocannon, autocannon, pointDefense)));
        assertEquals(Set.of(NpcWeaponAxis.SHIELD_PRESSURE), escort.mixMissing(List.of(mauler, pointDefense)));
    }

    @Test
    void everyJobWithAntiShipGunsNeedsFluxPressure() {
        ballisticLine();
        for (String jobId : List.of("line", "anchor", "strike", "escort", "support", "artillery", "distraction")) {
            NpcArmamentRules rules = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), jobId, NpcWeaponRange.UNMODIFIED);

            assertTrue(rules.mixMissing(List.of(mauler, mauler)).contains(NpcWeaponAxis.SHIELD_PRESSURE), jobId);
        }
    }

    @Test
    void onlyLineAnchorAndStrikeShipsNeedArmourCracking() {
        ballisticLine();
        for (String jobId : List.of("line", "anchor", "strike")) {
            NpcArmamentRules rules = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), jobId, NpcWeaponRange.UNMODIFIED);
            assertTrue(rules.mixMissing(List.of(autocannon, autocannon)).contains(NpcWeaponAxis.ARMOUR_CRACKING), jobId);
        }
        for (String jobId : List.of("escort", "support", "artillery", "distraction")) {
            NpcArmamentRules rules = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), jobId, NpcWeaponRange.UNMODIFIED);
            assertEquals(Set.of(), rules.mixMissing(List.of(autocannon, autocannon)), jobId);
        }
    }

    @Test
    void fluxPressureIsTheFirstDamageMixAxisToRepairAndTheLastToGiveUp() {
        NpcArmamentRules rules = ballisticLine();

        assertEquals(NpcWeaponAxis.SHIELD_PRESSURE, NpcArmamentRules.DAMAGE_MIX_AXES_BY_PRIORITY.get(0));
        assertTrue(rules.keepsAllButArmourCracking(List.of(mauler), List.of(autocannon)));
        assertFalse(rules.keepsAllButArmourCracking(List.of(autocannon), List.of(mauler)));
    }

    @Test
    void aShipWithoutAntiShipGunsNeedsNoDamageMix() {
        game.weapons(pointDefense, missile);
        NpcArmamentRules line = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), "line", NpcWeaponRange.UNMODIFIED);

        assertEquals(Set.of(), line.broken(List.of(pointDefense, pointDefense, missile)));
    }

    @Test
    void aPureCarrierNeedsNoDamageMix() {
        game.weapons(needler, pointDefense);
        NpcArmamentRules carrier = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), "pure_carrier", NpcWeaponRange.UNMODIFIED);

        assertFalse(carrier.needsDamageMix());
        assertEquals(Set.of(), carrier.broken(List.of(needler, needler, pointDefense)));
    }

    @Test
    void aHighExplosiveMissileCracksArmourButNeverPressuresShields() {
        NpcArmamentRules rules = ballisticLine();

        assertEquals(Set.of(), rules.mixMissing(List.of(autocannon, missile, missile)));
        assertEquals(Set.of(NpcWeaponAxis.ARMOUR_CRACKING), NpcArmamentRules.mixAxesOf(missile));
        assertTrue(rules.mixMissing(List.of(mauler, missile)).contains(NpcWeaponAxis.SHIELD_PRESSURE));
    }

    @Test
    void aHighHitStrengthEnergyGunCracksArmour() {
        WeaponSpecAPI antimatterBlaster = NpcSampleWeapons.antimatterBlaster();
        game.weapons(needler, mortar, pointDefense, shortKinetic, antimatterBlaster, NpcSampleWeapons.infraredPulseLaser());
        NpcArmamentRules rules = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), "line", NpcWeaponRange.UNMODIFIED);

        assertTrue(NpcArmamentRules.mixAxesOf(antimatterBlaster).contains(NpcWeaponAxis.ARMOUR_CRACKING));
        assertEquals(Set.of(), rules.mixMissing(List.of(needler, antimatterBlaster)));
    }

    @Test
    void beamsDealOnlySoftFluxSoTheyNeverMeetFluxPressure() {
        WeaponSpecAPI graviton = NpcSampleWeapons.gravitonBeam();
        game.weapons(autocannon, mauler, laser, graviton, NpcSampleWeapons.ionBeam());
        NpcArmamentRules escort = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BEAM), "escort", NpcWeaponRange.UNMODIFIED);

        assertTrue(NpcWeaponProfiles.of(graviton.getWeaponId()).score(NpcWeaponAxis.SHIELD_PRESSURE) >= NpcJobGap.FILL_SCORE);
        assertEquals(Set.of(NpcWeaponAxis.SHIELD_PRESSURE), escort.mixMissing(List.of(graviton, graviton)));
    }

    @Test
    void aFrigateWithTwoOrFewerAntiShipGunsOnlyNeedsFluxPressure() {
        ballisticLine();
        NpcArmamentRules frigate = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), "line", NpcWeaponRange.UNMODIFIED,
                new NpcArmamentRules.ShipFacts(true, false, false));

        assertEquals(Set.of(), frigate.mixMissing(List.of(autocannon, autocannon, pointDefense, missile)));
        assertEquals(Set.of(NpcWeaponAxis.ARMOUR_CRACKING), frigate.mixMissing(List.of(autocannon, autocannon, autocannon)));
    }

    @Test
    void aShipWhoseBombersCrackArmourOnlyNeedsFluxPressure() {
        ballisticLine();
        NpcArmamentRules bomberCarrier = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), "line", NpcWeaponRange.UNMODIFIED,
                new NpcArmamentRules.ShipFacts(false, true, true));

        assertEquals(Set.of(), bomberCarrier.mixMissing(List.of(autocannon, autocannon, autocannon)));
        assertEquals(Set.of(NpcWeaponAxis.SHIELD_PRESSURE), bomberCarrier.mixMissing(List.of(mauler, mauler)));
    }

    @Test
    void onlyAnOffFocusGunCoveringAMissingAxisFillsTheMixGap() {
        WeaponSpecAPI heBlaster = TestWeaponSpec.weapon("heblaster").type(WeaponType.ENERGY)
                .damageType(DamageType.HIGH_EXPLOSIVE).range(650f).damagePerShot(300f).dps(200f)
                .fluxPerDamage(1f).build();
        WeaponSpecAPI kineticBlaster = TestWeaponSpec.weapon("kineticblaster").type(WeaponType.ENERGY)
                .range(700f).damagePerShot(50f).dps(150f).fluxPerDamage(1f).build();
        game.weapons(needler, mortar, laser, autocannon, mauler, heBlaster, kineticBlaster);
        NpcArmamentRules line = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), "line", NpcWeaponRange.UNMODIFIED);

        assertTrue(line.fillsMixGap(heBlaster, List.of(autocannon, heBlaster)));
        assertFalse(line.fillsMixGap(kineticBlaster, List.of(autocannon, kineticBlaster)));
    }

    @Test
    void offFocusGunsBelowTheMainFamilyShareBreakTheFocusRule() {
        NpcArmamentRules rules = ballisticLine();

        assertTrue(rules.broken(List.of(needler, laser, laser, pointDefense)).contains(Rule.MAIN_FAMILY));
        assertFalse(rules.broken(List.of(needler, needler, mortar, laser)).contains(Rule.MAIN_FAMILY));
    }

    @Test
    void aGunThatFillsTheDamageMixGapDoesNotCountAgainstTheFocusShare() {
        WeaponSpecAPI heBlaster = TestWeaponSpec.weapon("heblaster").type(WeaponType.ENERGY)
                .damageType(DamageType.HIGH_EXPLOSIVE).range(650f).damagePerShot(300f).dps(200f)
                .fluxPerDamage(1f).build();
        game.weapons(needler, mortar, laser, autocannon, mauler, heBlaster);
        NpcArmamentRules rules = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), "line", NpcWeaponRange.UNMODIFIED);

        assertTrue(rules.fillsMixGap(heBlaster, List.of(autocannon, heBlaster)));
        assertEquals(1f, rules.focusShare(List.of(autocannon, heBlaster)));
    }

    @Test
    void aSwapThatDropsTheOnlyArmourCrackerIsNotKept() {
        NpcArmamentRules rules = ballisticLine();

        assertFalse(rules.keeps(List.of(autocannon, mauler), List.of(autocannon, autocannon)));
        assertTrue(rules.keeps(List.of(needler, mortar), List.of(autocannon, mortar)));
    }

    @Test
    void aSwapThatWidensTheRangeSpreadIsNotKept() {
        NpcArmamentRules rules = ballisticLine();

        assertFalse(rules.keeps(List.of(needler, mortar), List.of(shortKinetic, mortar)));
    }

    @Test
    void aGunWithoutAProfileIsNeverAFocusWeapon() {
        NpcArmamentRules rules = ballisticLine();
        WeaponSpecAPI unprofiled = TestWeaponSpec.weapon("unprofiled").range(600f).damagePerShot(100f).dps(120f).fluxPerDamage(1f).build();
        NpcArmamentRules noFocus = NpcArmamentRules.of(Set.of(), "line", NpcWeaponRange.UNMODIFIED);

        assertFalse(rules.isFocus(unprofiled));
        assertFalse(noFocus.isFocus(unprofiled));
        assertFalse(NpcArmamentRules.NONE.isFocus(unprofiled));
    }

    @Test
    void theEmptyRuleSetKeepsEverySwap() {
        ballisticLine();

        assertTrue(NpcArmamentRules.NONE.keeps(List.of(needler, mortar), List.of(shortKinetic, laser)));
        assertEquals(Set.of(), NpcArmamentRules.NONE.broken(List.of(shortKinetic, needler, laser)));
    }

    @Test
    void aBeamSlotCountsSustainedBeamFireAsFluxPressureAndNeedsNoArmourCrackingWithoutAFinisher() {
        WeaponSpecAPI graviton = NpcSampleWeapons.gravitonBeam();
        game.weapons(autocannon, mauler, laser, graviton);
        NpcSlotArmament beamAnchor = new NpcSlotArmament(Set.of(NpcWeaponFamily.BEAM, NpcWeaponFamily.MISSILE), Set.of(NpcWeaponFamily.BEAM),
                Set.of(), 0f, Float.MAX_VALUE);
        NpcArmamentRules rules = NpcArmamentRules.forSlot(Set.of(NpcWeaponFamily.BEAM), beamAnchor, NpcWeaponRange.UNMODIFIED,
                NpcArmamentRules.ShipFacts.GUNSHIP);

        assertTrue(rules.needsDamageMix());
        assertEquals(Set.of(), rules.mixMissing(List.of(graviton, graviton)));
        assertEquals(Set.of(NpcWeaponAxis.SHIELD_PRESSURE), rules.mixMissing(List.of(mauler, mauler)));
    }

    @Test
    void aSlotNeedsArmourCrackingOnlyFromItsFinisherGroups() {
        ballisticLine();
        NpcSlotArmament ballisticFinisher = new NpcSlotArmament(Set.of(NpcWeaponFamily.BALLISTIC), Set.of(NpcWeaponFamily.BALLISTIC),
                Set.of(NpcWeaponFamily.BALLISTIC), 0f, Float.MAX_VALUE);
        NpcArmamentRules rules = NpcArmamentRules.forSlot(Set.of(NpcWeaponFamily.BALLISTIC), ballisticFinisher, NpcWeaponRange.UNMODIFIED,
                NpcArmamentRules.ShipFacts.GUNSHIP);

        assertEquals(Set.of(NpcWeaponAxis.ARMOUR_CRACKING), rules.mixMissing(List.of(autocannon, autocannon, autocannon)));
        assertEquals(Set.of(), rules.mixMissing(List.of(autocannon, mauler)));
    }

    @Test
    void aCarrierSlotWhoseWingsAreItsPressureNeedsNoGunPressure() {
        ballisticLine();
        NpcSlotArmament carrier = new NpcSlotArmament(Set.of(NpcWeaponFamily.STRIKECRAFT, NpcWeaponFamily.BALLISTIC),
                Set.of(NpcWeaponFamily.STRIKECRAFT), Set.of(), 0f, Float.MAX_VALUE);

        NpcArmamentRules withWings = NpcArmamentRules.forSlot(Set.of(NpcWeaponFamily.STRIKECRAFT), carrier, NpcWeaponRange.UNMODIFIED,
                new NpcArmamentRules.ShipFacts(false, true, false));
        NpcArmamentRules withoutWings = NpcArmamentRules.forSlot(Set.of(NpcWeaponFamily.STRIKECRAFT), carrier, NpcWeaponRange.UNMODIFIED,
                NpcArmamentRules.ShipFacts.GUNSHIP);

        assertFalse(withWings.needsDamageMix());
        assertTrue(withoutWings.needsDamageMix());
    }

    @Test
    void gunsOutsideTheSlotsGroupsAreOffSlotAndASwapMayNotAddMoreOfThem() {
        ballisticLine();
        NpcSlotArmament ballisticOnly = new NpcSlotArmament(Set.of(NpcWeaponFamily.BALLISTIC), Set.of(), Set.of(), 0f, Float.MAX_VALUE);
        NpcArmamentRules rules = NpcArmamentRules.forSlot(Set.of(NpcWeaponFamily.BALLISTIC), ballisticOnly, NpcWeaponRange.UNMODIFIED,
                NpcArmamentRules.ShipFacts.GUNSHIP);

        assertTrue(rules.isOffSlot(laser));
        assertFalse(rules.isOffSlot(autocannon));
        assertFalse(rules.isOffSlot(pointDefense));
        assertEquals(NpcWeaponShare.mountWeight(laser.getSize()), rules.offSlotWeight(List.of(autocannon, laser, pointDefense)));
        assertFalse(rules.keeps(List.of(autocannon, autocannon), List.of(autocannon, laser)));
        assertTrue(rules.keeps(List.of(autocannon, laser), List.of(autocannon, autocannon)));
        assertTrue(NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), null, NpcWeaponRange.UNMODIFIED).keepsSlotGroups(List.of(autocannon),
                List.of(laser)));
    }

    @Test
    void theRangeAnchorStaysInsideTheSlotsRangeBand() {
        ballisticLine();
        NpcSlotArmament longRange = new NpcSlotArmament(Set.of(NpcWeaponFamily.BALLISTIC), Set.of(), Set.of(), 900f, Float.MAX_VALUE);
        NpcArmamentRules rules = NpcArmamentRules.forSlot(Set.of(NpcWeaponFamily.BALLISTIC), longRange, NpcWeaponRange.UNMODIFIED,
                NpcArmamentRules.ShipFacts.GUNSHIP);

        assertEquals(900f, rules.anchor(List.of(autocannon, autocannon)), 0.01f);
        assertEquals(0f, rules.anchor(List.of()));
    }
}
