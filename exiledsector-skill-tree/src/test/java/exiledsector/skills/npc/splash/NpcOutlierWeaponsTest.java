package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.TestCsv;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcOutlierWeaponsTest {

    private static final float JUST_ABOVE = 1.01f;
    private static final float JUST_BELOW = 0.99f;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private static NpcOutlierWeapons.VanillaHighest mediumGun() {
        return NpcOutlierWeapons.GUN_HIGHEST.get(WeaponSize.MEDIUM);
    }

    @Test
    void aWeaponJustAboveThreeTimesTheVanillaHighestRangeIsFlaggedAndOneJustBelowIsNot() {
        float limit = NpcOutlierWeapons.OUTLIER_MULT * mediumGun().range();
        WeaponSpecAPI farReaching = TestWeaponSpec.weapon("farreaching").size(WeaponSize.MEDIUM).range(limit * JUST_ABOVE).build();
        WeaponSpecAPI longReaching = TestWeaponSpec.weapon("longreaching").size(WeaponSize.MEDIUM).range(limit * JUST_BELOW).build();

        List<NpcOutlierWeapons.Flag> flags = NpcOutlierWeapons.flagsOf(farReaching);

        assertEquals(1, flags.size(), flags.toString());
        assertEquals(NpcOutlierWeapons.Stat.RANGE, flags.get(0).stat());
        assertEquals(NpcOutlierWeapons.OUTLIER_MULT * JUST_ABOVE, flags.get(0).timesVanillaHighest(), 1e-3f);
        assertTrue(NpcOutlierWeapons.flagsOf(longReaching).isEmpty());
    }

    @Test
    void damagePerOpCountsSustainedDamageForGunsAndAWholeEngagementForMissiles() {
        float gunDamagePerSecond = NpcOutlierWeapons.OUTLIER_MULT * mediumGun().damagePerOp() * JUST_ABOVE;
        WeaponSpecAPI gun = TestWeaponSpec.weapon("cheapgun").size(WeaponSize.MEDIUM).dps(gunDamagePerSecond).ordnancePoints(1f).build();
        float missileDamage = NpcOutlierWeapons.OUTLIER_MULT * NpcOutlierWeapons.MISSILE_HIGHEST.get(WeaponSize.MEDIUM).damagePerOp() * JUST_ABOVE;
        int ammo = 10;
        WeaponSpecAPI missile = TestWeaponSpec.weapon("cheapmissile").size(WeaponSize.MEDIUM).type(WeaponType.MISSILE).missile(missileDamage / ammo)
                .damagePerShot(missileDamage / ammo).ammo(ammo, 0f).ordnancePoints(1f).range(1000f).build();

        assertEquals(NpcOutlierWeapons.Stat.DAMAGE_PER_OP, NpcOutlierWeapons.flagsOf(gun).get(0).stat());
        assertTrue(NpcOutlierWeapons.flagsOf(missile).stream().anyMatch(flag -> flag.stat() == NpcOutlierWeapons.Stat.DAMAGE_PER_OP),
                NpcOutlierWeapons.flagsOf(missile).toString());
    }

    @Test
    void aWeaponCostingNoOrdnancePointsIsNotMeasuredOnDamagePerOp() {
        WeaponSpecAPI builtIn = TestWeaponSpec.weapon("builtinbeam").size(WeaponSize.LARGE).dps(100000f).build();

        assertTrue(NpcOutlierWeapons.flagsOf(builtIn).stream().noneMatch(flag -> flag.stat() == NpcOutlierWeapons.Stat.DAMAGE_PER_OP));
    }

    @Test
    void theAllowListReleasesAFlaggedWeapon() throws Exception {
        float range = NpcOutlierWeapons.OUTLIER_MULT * mediumGun().range() * 2f;
        WeaponSpecAPI released = TestWeaponSpec.weapon("releasedgun").size(WeaponSize.MEDIUM).range(range).build();
        WeaponSpecAPI kept = TestWeaponSpec.weapon("keptgun").size(WeaponSize.MEDIUM).range(range).build();
        TestCsv.serve(game.settings(), NpcOutlierWeapons.WEAPON_COLUMN, NpcOutlierWeapons.DATA_PATH,
                new JSONArray().put(new JSONObject().put(NpcOutlierWeapons.WEAPON_COLUMN, released.getWeaponId())));
        NpcOutlierWeapons.load();

        assertFalse(NpcOutlierWeapons.keptOut(released));
        assertTrue(NpcOutlierWeapons.keptOut(kept));
    }
}
