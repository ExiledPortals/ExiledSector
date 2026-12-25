package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.MissileAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.items.ItemStore;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.ListenerEffect;
import exiledsector.skills.skilleffect.WeaponLocalMagnitudes;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.lwjgl.util.vector.Vector2f;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UnlockedWeaponCombatTest {

    private ShipAPI ownerShip;
    private WeaponAPI unlockedGun;
    private WeaponAPI plainGun;

    private static JSONObject row(String modifierId, String affix, String lines) throws Exception {
        return new JSONObject().put("id", modifierId).put("affix", affix).put("scopes", "unlocked_weapon").put("lines", lines)
                .put("name", "").put("tags", "").put("weight", "100").put("requires", "");
    }

    private WeaponAPI weapon(String weaponId) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getId()).thenReturn(weaponId);
        when(weapon.getShip()).thenReturn(ownerShip);
        return weapon;
    }

    private static String burnKey() {
        return ((ListenerEffect<?>) ((BackedSkillEffect) OnHitSkillEffect.ARMOR_BURN_DAMAGE_PERCENT).backing()).magnitudeKey();
    }

    @BeforeEach
    void setUp() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());
        UnlockedWeapons.EFFECTS.register();
        UnlockedWeapons.POOL.register(new JSONArray()
                .put(row("UW_SHIELD_DAMAGE", "prefix", "UNLOCKED_WEAPON_SHIELD_DAMAGE_PERCENT:7:12"))
                .put(row("UW_MISSILE_AND_FIGHTER_DAMAGE", "prefix", "UNLOCKED_WEAPON_MISSILE_AND_FIGHTER_DAMAGE_PERCENT:7:12"))
                .put(row("UW_ARMOR_BURN", "suffix", "UNLOCKED_WEAPON_ARMOR_BURN_PERCENT:3:5")));
        UnlockedWeapons.DEFINITIONS.register(new JSONArray());
        ownerShip = TestShip.ship().build();
        unlockedGun = weapon(UnlockedWeaponSpecs.ID_PREFIX + "aaa");
        plainGun = weapon("lightmortar");
        when(ownerShip.getAllWeapons()).thenReturn(List.of(unlockedGun, plainGun));
        UnlockedWeapon record = UnlockedWeaponFixtures.weapon(new ItemStore(), "lightmortar", "aaa");
        record.replaceExplicits(List.of(
                new RolledModifier("UW_SHIELD_DAMAGE", ModifierSlot.PREFIX, List.of(new RolledLine("UNLOCKED_WEAPON_SHIELD_DAMAGE_PERCENT", 10f))),
                new RolledModifier("UW_ARMOR_BURN", ModifierSlot.SUFFIX, List.of(new RolledLine("UNLOCKED_WEAPON_ARMOR_BURN_PERCENT", 4f)))));
        UnlockedWeaponCombat.installFrom(ownerShip, weaponUid -> "aaa".equals(weaponUid) ? record : null);
    }

    @Test
    void eachLineIsHeldForTheWeaponCarryingItAndItsListenerIsAdded() {
        assertTrue(ownerShip.hasListenerOfClass(UnlockedWeaponDamageListener.class));
        assertEquals(1, ownerShip.getListeners(UnlockedWeaponDamageListener.class).size());
        assertEquals(4f, WeaponLocalMagnitudes.of(ownerShip, unlockedGun, burnKey()));
        assertEquals(0f, WeaponLocalMagnitudes.of(ownerShip, plainGun, burnKey()));
        assertEquals(10f, WeaponLocalMagnitudes.of(ownerShip, unlockedGun, UnlockedWeaponDamageListener.SHIELD_KEY));
        assertEquals(0f, WeaponLocalMagnitudes.of(ownerShip, plainGun, UnlockedWeaponDamageListener.SHIELD_KEY));
    }

    @Test
    void theDamageBonusOnlyReachesHitsFromTheWeaponCarryingIt() {
        UnlockedWeaponDamageListener listener = ownerShip.getListeners(UnlockedWeaponDamageListener.class).get(0);
        ShipAPI enemy = TestShip.ship().enemy().build();

        assertEquals(10f, listener.damagePercent(unlockedGun, enemy, new Vector2f(), true));
        assertEquals(0f, listener.damagePercent(plainGun, enemy, new Vector2f(), true));
        assertEquals(0f, listener.damagePercent(unlockedGun, mock(MissileAPI.class), new Vector2f(), false));
    }

    @Test
    void installingTwiceAddsNothingMore() {
        UnlockedWeaponCombat.installFrom(ownerShip, weaponUid -> null);

        assertEquals(10f, WeaponLocalMagnitudes.of(ownerShip, unlockedGun, UnlockedWeaponDamageListener.SHIELD_KEY));
    }
}
