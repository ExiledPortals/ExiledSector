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
import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static exiledsector.skills.TestTrees.registered;
import static exiledsector.skills.TestTrees.type;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.antimatterBlaster;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.harpoon;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.heavyAutocannon;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.lightMortar;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.lightNeedler;
import static exiledsector.skills.npc.weapon.NpcSampleWeapons.vulcan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcFittedSupplementsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @BeforeEach
    void loadWeaponRoles() throws Exception {
        game.weapons(vulcan(), lightNeedler(), harpoon(), antimatterBlaster(), lightMortar(), heavyAutocannon());
        TestCsv.serve(game.settings(), NpcJobs.JOB_COLUMN, NpcJobs.DATA_PATH, ProjectFiles.csvRows(NpcJobs.DATA_PATH));
        TestCsv.serve(game.settings(), NpcAxisTags.AXIS_COLUMN, NpcAxisTags.DATA_PATH, ProjectFiles.csvRows(NpcAxisTags.DATA_PATH));
        TestCsv.serve(game.settings(), "role", NpcRoles.DATA_PATH, new JSONArray("["
                + "{\"role\": \"brawler\", \"focus\": \"close_range:2\", \"fit\": \"small_hull:1\", \"job\": \"line\"},"
                + "{\"role\": \"support\", \"focus\": \"point_defense:2\", \"fit\": \"small_hull:1\", \"job\": \"escort\"}]"));
        NpcJobs.load();
        NpcAxisTags.load();
        NpcRoles.load();
    }

    private static NpcBuildIdentity ballisticFocus(List<String> fittedWeaponIds) {
        TestVariant variant = TestVariant.variant();
        for (int index = 0; index < fittedWeaponIds.size(); index++) {
            variant.weapon("slot_" + index, Global.getSettings().getWeaponSpec(fittedWeaponIds.get(index)));
        }
        return NpcBuildIdentity.focusOf(NpcWeaponShare.of(variant.build()), new NpcHullFrame(false, false, 0, false));
    }

    private static NpcSupplements supplementsOf(String roleId, NpcBuildQuality quality, String... fittedWeaponIds) {
        List<String> weaponIds = List.of(fittedWeaponIds);
        NpcBuildIdentity identity = ballisticFocus(weaponIds);
        assertEquals(Set.of(NpcWeaponFamily.BALLISTIC), identity.focusFamilies());
        return new NpcFittedSupplements(weaponIds, quality).supplementsFor(identity, roleId);
    }

    private static NpcSupplements.Supplement supplementFor(NpcSupplements supplements, NpcWeaponFamily family) {
        return supplements.supplements().stream().filter(supplement -> supplement.family() == family).findFirst().orElse(null);
    }

    @Test
    void anEscortsHarpoonFillsNothingItsJobWantsSoItIsNoSupplement() {
        NpcSupplements supplements = supplementsOf("support", NpcBuildQuality.FACTION, "lightneedler", "lightneedler", "harpoon");

        assertNull(supplementFor(supplements, NpcWeaponFamily.MISSILE), supplements.describe());
    }

    @Test
    void aBrawlersHarpoonCracksTheArmourItsCannonsCannotAndBecomesASupplement() {
        NpcSupplements supplements = supplementsOf("brawler", NpcBuildQuality.FACTION, "lightneedler", "lightneedler", "harpoon");

        NpcSupplements.Supplement missiles = supplementFor(supplements, NpcWeaponFamily.MISSILE);
        assertTrue(missiles != null && missiles.roles().contains(NpcWeaponAxis.ARMOUR_CRACKING.id()), supplements.describe());
        assertEquals(Set.of("harpoon"), missiles.weaponIds());
        assertTrue(missiles.tags().containsAll(NpcAxisTags.tagsFor(NpcWeaponAxis.ARMOUR_CRACKING).keySet()));
        assertEquals(NpcSupplements.SHARE_CAP, supplements.shareCap(), 1e-6f);
    }

    @Test
    void anAntimatterBlasterOnABallisticShipSupplementsTheBurstItsGunsLack() {
        NpcSupplements supplements = supplementsOf("brawler", NpcBuildQuality.FACTION, "lightmortar", "lightmortar", "amblaster");

        NpcSupplements.Supplement energy = supplementFor(supplements, NpcWeaponFamily.NON_BEAM_ENERGY);
        assertTrue(energy != null && energy.roles().contains(NpcWeaponAxis.BURST.id()), supplements.describe());
    }

    @Test
    void lowQualityFleetsCountEveryOffFocusWeaponByWhatItDoesWell() {
        NpcSupplements supplements = supplementsOf("support", NpcBuildQuality.LOW, "lightneedler", "lightneedler", "harpoon");

        NpcSupplements.Supplement missiles = supplementFor(supplements, NpcWeaponFamily.MISSILE);
        assertTrue(missiles != null && missiles.roles().contains(NpcWeaponAxis.BURST.id()), supplements.describe());
    }

    @Test
    void onlyNodesOfTheSupplementsFamilyAndRoleServeIt() {
        List<String> weaponIds = List.of("lightneedler", "lightneedler", "harpoon");
        NpcBuildIdentity identity = ballisticFocus(weaponIds).withRole(NpcRoles.byId("brawler"),
                ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).build(), false, new Random(1L),
                new NpcFittedSupplements(weaponIds, NpcBuildQuality.FACTION));
        SkillType missileArmour = registered(type("missile_he", SkillTier.SMALL).tags(List.of("missile", "high_explosive")).build());
        SkillType missileRange = registered(type("missile_range", SkillTier.SMALL).tags(List.of("missile", "long_range")).build());
        SkillType beamArmour = registered(type("beam_he", SkillTier.SMALL).tags(List.of("beam", "high_explosive")).build());

        assertEquals(NpcBuildIdentity.FamilyFit.SUPPLEMENT, identity.familyFit(missileArmour));
        assertEquals(NpcBuildIdentity.FamilyFit.OFF_FOCUS, identity.familyFit(missileRange));
        assertEquals(NpcBuildIdentity.FamilyFit.OFF_FOCUS, identity.familyFit(beamArmour));
    }

    @Test
    void noFittedWeaponsOrNoFocusMeansNoSupplements() {
        assertTrue(new NpcFittedSupplements(List.of(), NpcBuildQuality.FACTION).supplementsFor(ballisticFocus(List.of("lightneedler")), "brawler")
                .isEmpty());
        ShipVariantAPI empty = TestVariant.create();
        NpcBuildIdentity noFocus = NpcBuildIdentity.focusOf(NpcWeaponShare.of(empty), new NpcHullFrame(false, false, 0, false));
        assertTrue(new NpcFittedSupplements(List.of("harpoon"), NpcBuildQuality.FACTION).supplementsFor(noFocus, "brawler").isEmpty());
    }
}
