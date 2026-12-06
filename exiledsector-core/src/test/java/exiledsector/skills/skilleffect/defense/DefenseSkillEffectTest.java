package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.impl.combat.dweller.AssayingRiftEffect;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DefenseSkillEffectTest {

    @Test
    void hungeringRiftHealingAddsPercentagePointsOfTheRiftsHeal() {
        MutableShipStatsAPI stats = TestStats.create();

        DefenseSkillEffect.HUNGERING_RIFT_HEALING_PERCENT.apply(stats, "mod_id", 25f);

        assertEquals(0.25f, stats.getDynamic().getMod(AssayingRiftEffect.HUNGERING_RIFT_HEAL_MOD_HUMAN_SHIPS).computeEffective(0f), 1e-4f);
    }
}
