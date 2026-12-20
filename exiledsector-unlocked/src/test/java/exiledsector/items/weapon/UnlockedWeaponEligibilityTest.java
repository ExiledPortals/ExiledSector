package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnlockedWeaponEligibilityTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void ordinaryBallisticEnergyAndMissileWeaponsCanBeWrapped() {
        assertTrue(UnlockedWeaponEligibility.canWrap(TestWeaponSpec.weapon("lightmortar").type(WeaponType.BALLISTIC).build()));
        assertTrue(UnlockedWeaponEligibility.canWrap(TestWeaponSpec.weapon("pulselaser").type(WeaponType.ENERGY).build()));
        assertTrue(UnlockedWeaponEligibility.canWrap(TestWeaponSpec.weapon("harpoon").type(WeaponType.MISSILE).build()));
    }

    @Test
    void systemDecorativeAndNoDropWeaponsAreNeverWrapped() {
        assertFalse(UnlockedWeaponEligibility.canWrap(TestWeaponSpec.weapon("flare").type(WeaponType.SYSTEM).build()));
        assertFalse(UnlockedWeaponEligibility.canWrap(TestWeaponSpec.weapon("lights").type(WeaponType.DECORATIVE).build()));
        assertFalse(UnlockedWeaponEligibility.canWrap(TestWeaponSpec.weapon("hinted").hints(AIHints.SYSTEM).build()));
        assertFalse(UnlockedWeaponEligibility.canWrap(TestWeaponSpec.weapon("secret").tags(Tags.NO_DROP).build()));
    }

    @Test
    void anUnlockedWeaponIsNeverWrappedAgain() {
        assertFalse(UnlockedWeaponEligibility.canWrap(TestWeaponSpec.weapon(UnlockedWeaponSpecs.specId("aaa")).build()));
    }

    @Test
    void weaponsOnTheExclusionListAreNeverWrapped() throws Exception {
        UnlockedWeaponEligibility.register(new JSONArray().put(new JSONObject().put("weapon", "scripted_gun").put("mod", "Other").put("reason", "")));

        assertFalse(UnlockedWeaponEligibility.canWrap(TestWeaponSpec.weapon("scripted_gun").build()));
        assertTrue(UnlockedWeaponEligibility.canWrap(TestWeaponSpec.weapon("lightmortar").build()));
    }
}
