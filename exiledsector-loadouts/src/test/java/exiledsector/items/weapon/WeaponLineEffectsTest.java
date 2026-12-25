package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.items.modifier.ModifierEffects;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WeaponLineEffectsTest {

    private static final String DISABLE_CHANCE = UnlockedWeaponModifier.UNLOCKED_WEAPON_DISABLE_CHANCE_PERCENT.name();

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final WeaponSpecAPI hellbore = TestWeaponSpec.weapon("hellbore").rateOfFire(1f / 3f).build();

    private static String described(ModifierEffects effects, String effectName, float magnitude) {
        return effects.byName(effectName).description(magnitude).plain();
    }

    @Test
    void theDisableChanceReadsAsTheChanceOnThisWeapon() {
        WeaponLineEffects effects = new WeaponLineEffects(UnlockedWeapons.EFFECTS, hellbore, null);

        assertEquals("Hits on an enemy ship's armor or hull have a 30% chance to disable the weapon or engine nearest the impact. "
                + "This chance is scaled by weapon rate of fire.", described(effects, DISABLE_CHANCE, 10f));
    }

    @Test
    void aShipThatFiresFasterLowersTheShownChance() {
        MutableShipStatsAPI shipStats = TestShip.ship().build().getMutableStats();
        shipStats.getBallisticRoFMult().modifyMult("test", 1.5f);

        WeaponLineEffects effects = new WeaponLineEffects(UnlockedWeapons.EFFECTS, hellbore, shipStats);

        assertEquals("Hits on an enemy ship's armor or hull have a 20% chance to disable the weapon or engine nearest the impact. "
                + "This chance is scaled by weapon rate of fire.", described(effects, DISABLE_CHANCE, 10f));
    }

    @Test
    void otherLinesReadAsTheyDoAnywhereElse() {
        String rangeLine = UnlockedWeaponModifier.UNLOCKED_WEAPON_RANGE_PERCENT.name();
        WeaponLineEffects effects = new WeaponLineEffects(UnlockedWeapons.EFFECTS, hellbore, null);

        assertEquals(described(UnlockedWeapons.EFFECTS, rangeLine, 10f), described(effects, rangeLine, 10f));
    }

    @Test
    void awayFromAWeaponTheLineExplainsTheScaling() {
        assertEquals("Hits on an enemy ship's armor or hull have a 10% chance to disable the weapon or engine nearest the impact. "
                + "This chance is scaled by weapon rate of fire. Slower firing weapons have a higher chance.",
                described(UnlockedWeapons.EFFECTS, DISABLE_CHANCE, 10f));
    }
}
