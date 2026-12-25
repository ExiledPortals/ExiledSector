package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import exiledsector.items.ItemStore;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.WeaponScope;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UnlockedWeaponCritAndAffinityTest {

    private static final float TOLERANCE = 0.0001f;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private final ShipAPI ownerShip = TestShip.ship().build();
    private final ShipAPI enemy = TestShip.ship().enemy().build();
    private UnlockedWeapon record;

    private static JSONObject row(String modifierId, String affix, String lines) throws Exception {
        return new JSONObject().put("id", modifierId).put("affix", affix).put("scopes", "unlocked_weapon").put("lines", lines)
                .put("name", "").put("tags", "").put("weight", "100").put("requires", "");
    }

    private static RolledModifier rolled(String modifierId, ModifierSlot slot, String effectName, float value) {
        return new RolledModifier(modifierId, slot, List.of(new RolledLine(effectName, value)));
    }

    private WeaponAPI weapon(String weaponId) {
        WeaponAPI weapon = mock(WeaponAPI.class);
        when(weapon.getId()).thenReturn(weaponId);
        when(weapon.getShip()).thenReturn(ownerShip);
        when(weapon.getType()).thenReturn(WeaponType.BALLISTIC);
        return weapon;
    }

    @BeforeEach
    void setUp() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());
        UnlockedWeapons.EFFECTS.register();
        UnlockedWeapons.POOL.register(new JSONArray()
                .put(row("UW_CRIT_CHANCE", "prefix", "UNLOCKED_WEAPON_CRITICAL_STRIKE_CHANCE_FLAT:2:4"))
                .put(row("UW_HIGH_TECH", "prefix", "UNLOCKED_WEAPON_HIGH_TECH_AFFINITY_FLAT:5:10"))
                .put(row("UW_EACH", "prefix", "UNLOCKED_WEAPON_EACH_AFFINITY_FLAT:4:6"))
                .put(row("UW_CRIT_MULTIPLIER", "suffix", "UNLOCKED_WEAPON_CRITICAL_STRIKE_MULTIPLIER_FLAT:5:10")));
        UnlockedWeapons.DEFINITIONS.register(new JSONArray());
        record = UnlockedWeaponFixtures.weapon(new ItemStore(), "lightmortar", "aaa");
        record.replaceExplicits(List.of(
                rolled("UW_HIGH_TECH", ModifierSlot.PREFIX, "UNLOCKED_WEAPON_HIGH_TECH_AFFINITY_FLAT", 7f),
                rolled("UW_EACH", ModifierSlot.PREFIX, "UNLOCKED_WEAPON_EACH_AFFINITY_FLAT", 5f),
                rolled("UW_CRIT_MULTIPLIER", ModifierSlot.SUFFIX, "UNLOCKED_WEAPON_CRITICAL_STRIKE_MULTIPLIER_FLAT", 8f)));
    }

    @Test
    void criticalStrikeLinesJoinTheShipsSumsForTheirWeaponOnly() {
        CriticalHits.Stat.CHANCE.bonus(ownerShip.getMutableStats(), WeaponScope.ALL).modifyFlat("tree", 5f);
        CriticalHits.Stat.CHANCE.bonus(ownerShip.getMutableStats(), WeaponScope.ALL).modifyPercent("tree", 20f);
        WeaponAPI unlockedGun = weapon(UnlockedWeaponSpecs.ID_PREFIX + "aaa");
        WeaponAPI plainGun = weapon("lightmortar");

        UnlockedWeaponModifier.UNLOCKED_WEAPON_CRITICAL_STRIKE_CHANCE_FLAT.combatLine().install(ownerShip, unlockedGun, 3f);
        UnlockedWeaponModifier.UNLOCKED_WEAPON_CRITICAL_STRIKE_CHANCE_PERCENT.combatLine().install(ownerShip, unlockedGun, 30f);
        UnlockedWeaponModifier.UNLOCKED_WEAPON_CRITICAL_STRIKE_MULTIPLIER_FLAT.combatLine().install(ownerShip, unlockedGun, 8f);

        assertEquals(8f * 1.5f, CriticalHits.chancePercent(ownerShip.getMutableStats(), unlockedGun, enemy), TOLERANCE);
        assertEquals(5f * 1.2f, CriticalHits.chancePercent(ownerShip.getMutableStats(), plainGun, enemy), TOLERANCE);
        assertEquals(CriticalHits.BASE_DAMAGE_BONUS_PERCENT + 8f, CriticalHits.damageBonusPercent(ownerShip.getMutableStats(), unlockedGun), TOLERANCE);
        assertEquals(CriticalHits.BASE_DAMAGE_BONUS_PERCENT, CriticalHits.damageBonusPercent(ownerShip.getMutableStats(), plainGun), TOLERANCE);
        assertTrue(ownerShip.hasListenerOfClass(DamageDealtModifier.class));
    }

    @Test
    void aMountedWeaponsAffinityLinesAddToItsShipsFlatAffinity() {
        ShipVariantAPI variant = TestVariant.variant().weapon("WS0", TestWeaponSpec.weapon(record.specId()).build()).build();

        List<EffectContribution> contributions = UnlockedWeaponAffinity.contributions(variant, weaponUid -> "aaa".equals(weaponUid) ? record : null);
        Map<SkillEffect, Float> totals = AffinitySteps.totals(contributions);

        assertEquals(1, contributions.size());
        assertEquals(12f, totals.get(SpecialSkillEffect.HIGH_TECH_AFFINITY_FLAT), TOLERANCE);
        assertEquals(5f, totals.get(SpecialSkillEffect.LOW_TECH_AFFINITY_FLAT), TOLERANCE);
        assertEquals(5f, totals.get(SpecialSkillEffect.MIDLINE_AFFINITY_FLAT), TOLERANCE);
    }

    @Test
    void anUnmountedOrUnknownWeaponGrantsNoAffinity() {
        ShipVariantAPI emptyVariant = TestVariant.variant().build();
        ShipVariantAPI mountingVariant = TestVariant.variant().weapon("WS0", TestWeaponSpec.weapon(record.specId()).build()).build();

        assertTrue(UnlockedWeaponAffinity.contributions(emptyVariant, weaponUid -> record).isEmpty());
        assertTrue(UnlockedWeaponAffinity.contributions(mountingVariant, weaponUid -> null).isEmpty());
    }
}
