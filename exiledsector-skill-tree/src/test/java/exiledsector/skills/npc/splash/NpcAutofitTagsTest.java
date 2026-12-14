package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.splash.NpcAutofitTags.CategoryTag;
import exiledsector.skills.npc.weapon.NpcRoleProfile;
import exiledsector.skills.npc.weapon.NpcWeaponProfile;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcAutofitTagsTest {

    private static NpcWeaponProfile profile(NpcWeaponFamily family, boolean missileLike) {
        return new NpcWeaponProfile("weapon", WeaponSize.MEDIUM, family, NpcRoleProfile.NONE, missileLike, false, false);
    }

    private static WeaponSpecAPI weapon(AIHints[] hints, String... tags) {
        return TestWeaponSpec.weapon("weapon").hints(hints).tags(tags).build();
    }

    private static boolean agree(NpcWeaponFamily family, boolean missileLike, AIHints[] hints, String... tags) {
        return NpcAutofitTags.agreeWith(weapon(hints, tags), profile(family, missileLike));
    }

    private static AIHints[] hints(AIHints... hints) {
        return hints;
    }

    @Test
    void onlyTagsTheGamesAutofitCanReadAreCategoryTags() {
        assertEquals(new CategoryTag("kinetic", 14), NpcAutofitTags.parse("kinetic14"));
        assertEquals(new CategoryTag("pd", 0), NpcAutofitTags.parse("pd0"));
        assertNull(NpcAutofitTags.parse("PD4"));
        assertNull(NpcAutofitTags.parse("energ7"));
        assertNull(NpcAutofitTags.parse("utlity15"));
        assertNull(NpcAutofitTags.parse("kinetic"));
        assertNull(NpcAutofitTags.parse("kinetic05"));
        assertNull(NpcAutofitTags.parse("kinetic100"));
        assertNull(NpcAutofitTags.parse("hist1t"));
        assertNull(NpcAutofitTags.parse("base_bp"));
    }

    @Test
    void categoriesFollowTheGamesPriorityOrderWithTiesInTagOrder() {
        WeaponSpecAPI pdLaser = weapon(hints(AIHints.PD), "pd8", "beam8", "hist1t");
        WeaponSpecAPI mixed = weapon(hints(), "LR", "kinetic11", "beam12", "hightech_bp");

        assertEquals(List.of("pd", "beam"), NpcAutofitTags.categoriesInPriorityOrder(pdLaser));
        assertEquals(List.of("beam", "kinetic"), NpcAutofitTags.categoriesInPriorityOrder(mixed));
        assertEquals(new CategoryTag("kinetic", 11), NpcAutofitTags.tagIn(mixed, "kinetic"));
        assertNull(NpcAutofitTags.tagIn(mixed, "energy"));
    }

    @Test
    void theUsedCategoryIsTheFirstOfTheTemplatesThatTheFittedWeaponShares() {
        WeaponSpecAPI pdLaser = weapon(hints(AIHints.PD), "pd8", "beam8");
        WeaponSpecAPI tacticalLaser = weapon(hints(), "beam9", "energy3");
        WeaponSpecAPI vulcan = weapon(hints(AIHints.PD), "pd9", "kinetic2");

        assertEquals("pd", NpcAutofitTags.usedCategory(pdLaser, pdLaser));
        assertEquals("pd", NpcAutofitTags.usedCategory(pdLaser, vulcan));
        assertEquals("beam", NpcAutofitTags.usedCategory(pdLaser, tacticalLaser));
        assertNull(NpcAutofitTags.usedCategory(tacticalLaser, weapon(hints(), "missile4")));
    }

    @Test
    void aWeaponWithoutAReadableCategoryTagDisagrees() {
        assertFalse(agree(NpcWeaponFamily.BALLISTIC, false, hints(), "PD4", "energ7", "base_bp"));
        assertFalse(agree(NpcWeaponFamily.BALLISTIC, false, hints(), "kinetic0"));
    }

    @Test
    void aBeamNeedsABeamOrPointDefenseTag() {
        assertFalse(agree(NpcWeaponFamily.BEAM, false, hints(), "kinetic11"));
        assertTrue(agree(NpcWeaponFamily.BEAM, false, hints(), "beam12", "kinetic11"));
        assertTrue(agree(NpcWeaponFamily.BEAM, false, hints(AIHints.PD), "pd7"));
    }

    @Test
    void aProjectileTaggedBeamDisagrees() {
        assertFalse(agree(NpcWeaponFamily.NON_BEAM_ENERGY, false, hints(), "beam10", "energy12"));
        assertTrue(agree(NpcWeaponFamily.NON_BEAM_ENERGY, false, hints(), "kinetic11"));
        assertTrue(agree(NpcWeaponFamily.BALLISTIC, false, hints(), "energy18", "he17", "kinetic17"));
    }

    @Test
    void missileTagsBelongOnMissileLikeWeapons() {
        assertFalse(agree(NpcWeaponFamily.BALLISTIC, false, hints(), "missile8", "kinetic8"));
        assertFalse(agree(NpcWeaponFamily.MISSILE, true, hints(), "he8"));
        assertTrue(agree(NpcWeaponFamily.MISSILE, true, hints(), "missile8", "strike3"));
        assertTrue(agree(NpcWeaponFamily.MISSILE, true, hints(), "strike8", "rocket3"));
        assertTrue(agree(NpcWeaponFamily.NON_BEAM_ENERGY, false, hints(), "strike10"));
    }

    @Test
    void aPointDefenseTagNeedsAPointDefenseHint() {
        assertFalse(agree(NpcWeaponFamily.BALLISTIC, false, hints(), "pd10", "kinetic11"));
        assertTrue(agree(NpcWeaponFamily.BALLISTIC, false, hints(AIHints.PD, AIHints.PD_ALSO), "pd10", "kinetic11"));
    }
}
