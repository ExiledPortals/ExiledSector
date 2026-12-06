package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScopedWeaponEffectTest {

    @Test
    void autofireAimAccuracyAddsTheMagnitudeAsAFraction() {
        MutableShipStatsAPI stats = TestStats.create();

        SkillEffect.byName("WEAPON_AUTOFIRE_ACCURACY_PERCENT").apply(stats, "mod_id", 50f);

        assertEquals(0.5f, stats.getAutofireAimAccuracy().getFlatStatMod("mod_id").getValue());
    }

    @Test
    void missileGuidanceDescribesTheImprovedAlgorithmInsteadOfARawNumber() {
        assertEquals("Significantly improved missile guidance algorithm.",
                SkillEffect.byName("MISSILE_WEAPON_GUIDANCE_FLAT").description(1f).plain());
    }

    @Test
    void weaponTurnRateDescriptionsCoverAllWeapons() {
        assertEquals("50% increased weapon turn rate.", SkillEffect.byName("WEAPON_TURN_RATE_PERCENT").description(50f).plain());
        assertEquals("25% less weapon turn rate.", SkillEffect.byName("WEAPON_TURN_RATE_MULT").description(-25f).plain());
    }
}
