package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import com.fs.starfarer.api.impl.combat.dweller.AssayingRiftEffect;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import exiledsector.testkit.TestGame;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefenseSkillEffectTest {

    private static final float EPSILON = 1e-4f;

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private MutableShipStatsAPI stats;

    private DynamicStatsAPI dynamic;

    private ShipAPI ship;

    @BeforeEach
    void setUp() {
        stats = mock(MutableShipStatsAPI.class);
        dynamic = mock(DynamicStatsAPI.class);
        ship = mock(ShipAPI.class);
        when(stats.getDynamic()).thenReturn(dynamic);
        when(ship.getMutableStats()).thenReturn(stats);
    }

    private void giveDMods(int count) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        String[] dModIds = IntStream.range(0, count).mapToObj(i -> "dmod_" + i).toArray(String[]::new);
        game.dMods(dModIds);
        when(variant.getHullMods()).thenReturn(List.of(dModIds));
        when(stats.getVariant()).thenReturn(variant);
    }

    @Test
    void perDModReductionOfDModEffectsCompoundsWithEachDMod() {
        giveDMods(2);
        MutableStat dModEffect = new MutableStat(1f);
        when(dynamic.getStat(Stats.DMOD_EFFECT_MULT)).thenReturn(dModEffect);

        DefenseSkillEffect.DMOD_EFFECT_MULT_PER_DMOD.apply(stats, "mod_id", -10f);

        assertEquals(0.81f, dModEffect.getModifiedValue(), EPSILON);
        assertTrue(DefenseSkillEffect.DMOD_EFFECT_MULT_PER_DMOD.lowerIsBetter());
    }

    @Test
    void weaponDamageTakenPoolsWithTheStatsOtherPercentSources() {
        MutableStat weaponDamageTaken = new MutableStat(1f);
        weaponDamageTaken.modifyPercent("other_source", 20f);
        when(stats.getWeaponDamageTakenMult()).thenReturn(weaponDamageTaken);

        DefenseSkillEffect.WEAPON_DAMAGE_TAKEN_PERCENT.apply(stats, "mod_id", 50f);

        assertEquals(1.7f, weaponDamageTaken.getModifiedValue(), EPSILON);
        assertTrue(DefenseSkillEffect.WEAPON_DAMAGE_TAKEN_PERCENT.lowerIsBetter());
    }

    @Test
    void perDModHullDamageTakenReductionCompoundsWithEachDMod() {
        giveDMods(2);
        MutableStat hullDamageTaken = new MutableStat(1f);
        when(stats.getHullDamageTakenMult()).thenReturn(hullDamageTaken);

        DefenseSkillEffect.HULL_DAMAGE_TAKEN_MULT_PER_DMOD.apply(stats, "mod_id", -10f);

        assertEquals(0.81f, hullDamageTaken.getModifiedValue(), EPSILON);
        assertTrue(DefenseSkillEffect.HULL_DAMAGE_TAKEN_MULT_PER_DMOD.lowerIsBetter());
    }

    @Test
    void hungeringRiftHealingAddsPercentagePointsOfTheRiftsHeal() {
        StatBonus healShare = new StatBonus();
        when(dynamic.getMod(AssayingRiftEffect.HUNGERING_RIFT_HEAL_MOD_HUMAN_SHIPS)).thenReturn(healShare);

        DefenseSkillEffect.HUNGERING_RIFT_HEALING_PERCENT.apply(stats, "mod_id", 25f);

        assertEquals(0.25f, healShare.computeEffective(0f), EPSILON);
    }
}
