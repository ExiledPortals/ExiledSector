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
    void anEscortNeedsAHullFinisherButNoShieldPressure() {
        ballisticLine();
        NpcArmamentRules escort = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), "escort", NpcWeaponRange.UNMODIFIED);

        assertEquals(Set.of(NpcWeaponAxis.ARMOUR_CRACKING), escort.mixMissing(List.of(autocannon, autocannon, pointDefense)));
        assertEquals(Set.of(), escort.mixMissing(List.of(mauler, pointDefense)));
    }

    @Test
    void aShipWithoutAntiShipGunsNeedsNoHullFinisher() {
        game.weapons(pointDefense, missile);
        NpcArmamentRules escort = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), "escort", NpcWeaponRange.UNMODIFIED);

        assertEquals(Set.of(), escort.broken(List.of(pointDefense, pointDefense, missile)));
    }

    @Test
    void aPureCarrierNeedsNoHullFinisher() {
        game.weapons(needler, pointDefense);
        NpcArmamentRules carrier = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), "pure_carrier", NpcWeaponRange.UNMODIFIED);

        assertFalse(carrier.needsDamageMix());
        assertEquals(Set.of(), carrier.broken(List.of(needler, needler, pointDefense)));
    }

    @Test
    void missilesDoNotFinishAHull() {
        NpcArmamentRules rules = ballisticLine();

        assertEquals(Set.of(NpcWeaponAxis.ARMOUR_CRACKING), rules.mixMissing(List.of(autocannon, missile, missile)));
        assertFalse(rules.keeps(List.of(autocannon, mauler, missile), List.of(autocannon, autocannon, missile)));
    }

    @Test
    void onlyAnOffFocusHullFinisherFillsAnEscortsMixGap() {
        WeaponSpecAPI heBlaster = TestWeaponSpec.weapon("heblaster").type(WeaponType.ENERGY)
                .damageType(DamageType.HIGH_EXPLOSIVE).range(650f).damagePerShot(300f).dps(200f)
                .fluxPerDamage(1f).build();
        WeaponSpecAPI kineticBlaster = TestWeaponSpec.weapon("kineticblaster").type(WeaponType.ENERGY)
                .range(700f).damagePerShot(50f).dps(150f).fluxPerDamage(1f).build();
        game.weapons(needler, mortar, laser, autocannon, mauler, heBlaster, kineticBlaster);
        NpcArmamentRules escort = NpcArmamentRules.of(Set.of(NpcWeaponFamily.BALLISTIC), "escort", NpcWeaponRange.UNMODIFIED);

        assertTrue(escort.fillsMixGap(heBlaster, List.of(autocannon, heBlaster)));
        assertFalse(escort.fillsMixGap(kineticBlaster, List.of(mauler, kineticBlaster)));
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
    void theEmptyRuleSetKeepsEverySwap() {
        ballisticLine();

        assertTrue(NpcArmamentRules.NONE.keeps(List.of(needler, mortar), List.of(shortKinetic, laser)));
        assertEquals(Set.of(), NpcArmamentRules.NONE.broken(List.of(shortKinetic, needler, laser)));
    }
}
