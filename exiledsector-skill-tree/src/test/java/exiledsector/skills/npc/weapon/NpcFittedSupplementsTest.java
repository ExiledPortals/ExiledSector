package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.ProjectFiles;
import exiledsector.TestCsv;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcSupplements;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.antimatterBlaster;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.gravitonBeam;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.harpoon;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.heavyAutocannon;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.lightMortar;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.lightNeedler;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.vulcan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFittedSupplementsTest {

    private static final String BRAWLER = "brawler";
    private static final String ESCORT = "escort";
    private static final String LINE = "line";

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void loadWeaponRoles() throws Exception {
        game.weapons(vulcan(), lightNeedler(), harpoon(), antimatterBlaster(), lightMortar(), heavyAutocannon(), gravitonBeam());
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        TestCsv.serve(game.settings(), NpcAxisTags.AXIS_COLUMN, NpcAxisTags.DATA_PATH, ProjectFiles.csvRows(NpcAxisTags.DATA_PATH));
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, ProjectFiles.csvRows(NpcRoles.DATA_PATH));
        TestCsv.serve(game.settings(), NpcWeaponOverrides.WEAPON_COLUMN, NpcWeaponOverrides.DATA_PATH, ProjectFiles.csvRows(NpcWeaponOverrides.DATA_PATH));
        NpcJobs.load();
        NpcAxisTags.load();
        NpcWeaponOverrides.load();
        NpcRoles.load();
    }

    private static NpcBuildIdentity ballisticFocus(List<String> fittedWeaponIds) {
        TestVariant variant = TestVariant.variant();
        for (int index = 0; index < fittedWeaponIds.size(); index++) {
            variant.weapon("slot_" + index, Global.getSettings().getWeaponSpec(fittedWeaponIds.get(index)));
        }
        return NpcBuildIdentity.focusOf(NpcWeaponShare.of(variant.build()), new NpcHullFrame(false, false, 0, false));
    }

    private static NpcSupplements supplementsOf(String jobId, NpcBuildQuality quality, String... fittedWeaponIds) {
        List<String> weaponIds = List.of(fittedWeaponIds);
        NpcBuildIdentity identity = ballisticFocus(weaponIds);
        assertEquals(Set.of(NpcWeaponFamily.BALLISTIC), identity.focusFamilies());
        return new NpcFittedSupplements(weaponIds, quality, jobId).supplementsFor(identity, BRAWLER);
    }

    private static NpcSupplements.Supplement supplementFor(NpcSupplements supplements, NpcWeaponFamily family) {
        return supplements.supplements().stream().filter(supplement -> supplement.family() == family).findFirst().orElse(null);
    }

    @Test
    void anEscortsHarpoonFillsNothingItsJobWantsSoItIsNoSupplementWhateverItsTreeRole() {
        NpcSupplements supplements = supplementsOf(ESCORT, NpcBuildQuality.FACTION, "lightneedler", "lightneedler", "harpoon");

        assertNull(supplementFor(supplements, NpcWeaponFamily.MISSILE), supplements.describe());
    }

    @Test
    void aLineShipsHarpoonCracksTheArmourItsCannonsCannotAndBecomesASupplement() {
        NpcSupplements supplements = supplementsOf(LINE, NpcBuildQuality.FACTION, "lightneedler", "lightneedler", "harpoon");

        NpcSupplements.Supplement missiles = supplementFor(supplements, NpcWeaponFamily.MISSILE);
        assertTrue(missiles != null && missiles.roles().contains(NpcWeaponAxis.ARMOUR_CRACKING.id()), supplements.describe());
        assertEquals(Set.of("harpoon"), missiles.weaponIds());
        assertTrue(missiles.tags().containsAll(NpcAxisTags.tagsFor(NpcWeaponAxis.ARMOUR_CRACKING).keySet()));
        assertEquals(NpcSupplements.SHARE_CAP, supplements.shareCap(), 1e-6f);
    }

    @Test
    void aStrikeShipsAntimatterBlasterSupplementsTheBurstItsMortarsLack() {
        NpcSupplements supplements = supplementsOf("strike", NpcBuildQuality.FACTION, "lightmortar", "lightmortar", "amblaster");

        NpcSupplements.Supplement energy = supplementFor(supplements, NpcWeaponFamily.NON_BEAM_ENERGY);
        assertTrue(energy != null && energy.roles().contains(NpcWeaponAxis.BURST.id()), supplements.describe());
    }

    @Test
    void lowQualityFleetsCountEveryOffFocusWeaponByWhatItDoesWell() {
        NpcSupplements supplements = supplementsOf(ESCORT, NpcBuildQuality.LOW, "lightneedler", "lightneedler", "harpoon");

        NpcSupplements.Supplement missiles = supplementFor(supplements, NpcWeaponFamily.MISSILE);
        assertTrue(missiles != null && missiles.roles().contains(NpcWeaponAxis.BURST.id()), supplements.describe());
    }

    @Test
    void withoutAnAssignedJobTheTreeRolesJobFromTheRolesTableDecides() {
        List<String> weaponIds = List.of("lightneedler", "lightneedler", "harpoon");
        NpcBuildIdentity identity = ballisticFocus(weaponIds);

        assertEquals(LINE, NpcRoles.byId(BRAWLER).jobId());
        assertEquals(supplementsOf(LINE, NpcBuildQuality.FACTION, "lightneedler", "lightneedler", "harpoon").describe(),
                new NpcFittedSupplements(weaponIds, NpcBuildQuality.FACTION, null).supplementsFor(identity, BRAWLER).describe());
    }

    @Test
    void aLineShipWhoseFocusCoversShieldPressureGetsNoShieldPressureSupplementFromAnOffFocusKineticWeapon() {
        List<String> weaponIds = List.of("heavyac", "heavyac", "lightneedler", "gravitonbeam", "gravitonbeam");
        NpcLoadoutProfile ballisticLoadout = NpcWeaponProfiles.loadoutOf(weaponIds, weapon -> weapon.family() == NpcWeaponFamily.BALLISTIC);
        float wanted = NpcJobs.wantedBy(LINE).score(NpcWeaponAxis.SHIELD_PRESSURE);

        String scores = NpcWeaponProfiles.all().stream().map(weapon -> weapon.weaponId() + "=" + weapon.scores()).toList().toString();
        assertTrue(NpcJobGap.strongAxesOf(NpcWeaponProfiles.of("gravitonbeam")).contains(NpcWeaponAxis.SHIELD_PRESSURE), scores);
        assertTrue(wanted - ballisticLoadout.profile().score(NpcWeaponAxis.SHIELD_PRESSURE) >= NpcJobGap.MIN_GAP, scores);
        assertTrue(wanted - ballisticLoadout.countedProfile().score(NpcWeaponAxis.SHIELD_PRESSURE) < NpcJobGap.MIN_GAP, scores);
        NpcSupplements supplements = supplementsOf(LINE, NpcBuildQuality.FACTION, weaponIds.toArray(String[]::new));
        NpcSupplements.Supplement beams = supplementFor(supplements, NpcWeaponFamily.BEAM);
        assertTrue(beams == null || !beams.roles().contains(NpcWeaponAxis.SHIELD_PRESSURE.id()), supplements.describe());
    }

    @Test
    void onlyNodesOfTheSupplementsFamilyAndRoleServeIt() {
        List<String> weaponIds = List.of("lightneedler", "lightneedler", "harpoon");
        NpcBuildIdentity identity = ballisticFocus(weaponIds).withRole(NpcRoles.byId(BRAWLER),
                ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).build(), false, new Random(1L),
                new NpcFittedSupplements(weaponIds, NpcBuildQuality.FACTION, LINE));
        SkillType missileArmour = registered(type("missile_he", SkillTier.SMALL).tags(List.of("missile", "high_explosive")).build());
        SkillType missileRange = registered(type("missile_range", SkillTier.SMALL).tags(List.of("missile", "long_range")).build());
        SkillType beamArmour = registered(type("beam_he", SkillTier.SMALL).tags(List.of("beam", "high_explosive")).build());

        assertEquals(NpcBuildIdentity.FamilyFit.SUPPLEMENT, identity.familyFit(missileArmour));
        assertEquals(NpcBuildIdentity.FamilyFit.OFF_FOCUS, identity.familyFit(missileRange));
        assertEquals(NpcBuildIdentity.FamilyFit.OFF_FOCUS, identity.familyFit(beamArmour));
    }

    @Test
    void noFittedWeaponsOrNoFocusMeansNoSupplements() {
        assertTrue(new NpcFittedSupplements(List.of(), NpcBuildQuality.FACTION, LINE).supplementsFor(ballisticFocus(List.of("lightneedler")), BRAWLER)
                .isEmpty());
        ShipVariantAPI empty = TestVariant.create();
        NpcBuildIdentity noFocus = NpcBuildIdentity.focusOf(NpcWeaponShare.of(empty), new NpcHullFrame(false, false, 0, false));
        assertTrue(new NpcFittedSupplements(List.of("harpoon"), NpcBuildQuality.FACTION, LINE).supplementsFor(noFocus, BRAWLER).isEmpty());
    }
}
