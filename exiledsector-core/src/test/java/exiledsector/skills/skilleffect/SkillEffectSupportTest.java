package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.HullModEffect;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import exiledsector.skills.skilleffect.flux.FluxSkillEffect;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SkillEffectSupportTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    @Test
    void multFromConvertsAPercentMagnitudeIntoAMultiplier() {
        assertEquals(1.1f, SkillEffectSupport.multFrom(10f), 0.0001f);
        assertEquals(0.9f, SkillEffectSupport.multFrom(-10f), 0.0001f);
        assertEquals(1f, SkillEffectSupport.multFrom(0f), 0.0001f);
    }

    @Test
    void reductionMultStopsAtNoDamageTaken() {
        assertEquals(0.25f, SkillEffectSupport.reductionMult(75f), 0.0001f);
        assertEquals(0f, SkillEffectSupport.reductionMult(150f), 0.0001f);
    }

    @Test
    void theInverseMultUndoesAReductionAndStaysFiniteAtAFullOne() {
        assertEquals(2f, SkillEffectSupport.inverseMultFrom(-50f), 0.0001f);
        assertEquals(100f, StatMode.MULT.inverse(-50f), 0.01f);
        assertEquals(1f / SkillEffectSupport.MIN_INVERTED_MULT, SkillEffectSupport.inverseMultFrom(-100f), 0.0001f);
    }

    @Test
    void applyMultOnAMutableStatUsesTheConvertedMultiplier() {
        MutableStat stat = mock(MutableStat.class);

        SkillEffectSupport.applyMult(stat, "mod_id", 25f);

        verify(stat).modifyMult("mod_id", 1.25f);
    }

    @Test
    void applyMultOnAStatBonusUsesTheConvertedMultiplier() {
        StatBonus stat = mock(StatBonus.class);

        SkillEffectSupport.applyMult(stat, "mod_id", -25f);

        verify(stat).modifyMult("mod_id", 0.75f);
    }

    @Test
    void applyDModEffectMultSetsTheVanillaStatAndReappliesOnlyDMods() {
        MutableShipStatsAPI stats = TestStats.create();
        ShipVariantAPI variant = TestVariant.variant().hullSize(HullSize.CRUISER).mods("degraded_engines", "heavyarmor").build();
        when(stats.getVariant()).thenReturn(variant);
        HullModEffect dmodEffect = mock(HullModEffect.class);
        HullModEffect otherEffect = mock(HullModEffect.class);
        game.dMods("degraded_engines");
        when(game.hullMod("degraded_engines").getEffect()).thenReturn(dmodEffect);
        when(game.hullMod("heavyarmor").getEffect()).thenReturn(otherEffect);

        SkillEffectSupport.applyDModEffectMult(stats, "mod_id", -5f);

        assertEquals(0.95f, stats.getDynamic().getStat(Stats.DMOD_EFFECT_MULT).getMultStatMod("mod_id").getValue(), 0.0001f);
        verify(dmodEffect).applyEffectsBeforeShipCreation(HullSize.CRUISER, stats, "degraded_engines");
        verifyNoInteractions(otherEffect);
    }

    private float compoundMultWithDMods(int dModCount, float magnitudePerDMod) {
        TestVariant variantBuilder = TestVariant.variant();
        for (int index = 0; index < dModCount; index++) {
            String dModId = "dmod_" + index;
            variantBuilder.mods(dModId);
            game.dMods(dModId);
        }
        ShipVariantAPI variant = variantBuilder.build();
        MutableShipStatsAPI stats = TestStats.create();
        when(stats.getVariant()).thenReturn(variant);
        return SkillEffectSupport.compoundMultPerDMod(stats, magnitudePerDMod);
    }

    @Test
    void perDModMultipliersCompoundForEachDModUpToTheCap() {
        assertEquals((float) Math.pow(1.02, 3), compoundMultWithDMods(3, 2f), 0.0001f);
    }

    @Test
    void perDModMultipliersCountAtMostFiveDMods() {
        assertEquals(5, SkillEffectSupport.MAX_COUNTED_DMODS);
        assertEquals((float) Math.pow(1.02, 5), compoundMultWithDMods(7, 2f), 0.0001f);
        assertEquals((float) Math.pow(0.98, 5), compoundMultWithDMods(7, -2f), 0.0001f);
    }

    @Test
    void pctMoreDescribesAPositiveMagnitudeAsMore() {
        assertEquals("<good>30%</good> more beam weapon damage.", StatMode.MULT.description(30f, "beam weapon damage").toMarkup());
    }

    @Test
    void pctMoreDescribesANegativeMagnitudeAsLess() {
        assertEquals("<bad>20%</bad> less flux dissipation.", StatMode.MULT.description(-20f, "flux dissipation").toMarkup());
    }

    @Test
    void multAndPercentEffectsOnTheSameStatDescribeThemselvesDifferently() {
        String percentText = FluxSkillEffect.FLUX_DISSIPATION_PERCENT.description(30f).plain();
        String multText = FluxSkillEffect.FLUX_DISSIPATION_MULT.description(30f).plain();

        assertEquals("30% increased flux dissipation.", percentText);
        assertEquals("30% more flux dissipation.", multText);
    }
}
