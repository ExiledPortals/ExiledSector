package exiledsector.skills.skilleffect.defense;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import exiledsector.skills.skilleffect.CsvIdList;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class LogisticsDModEffectsTest {

    private static final float EPSILON = 0.001f;
    private static final String STORAGE_DMOD = "comp_storage";
    private static final String ENGINE_DMOD = "degraded_engines";

    @RegisterExtension
    final TestGame game = new TestGame();

    private MutableShipStatsAPI stats;
    private StatBonus cargo;
    private MutableStat maxSpeed;
    private MutableStat suppliesToRecover;
    private MutableStat suppliesPerMonth;
    private MutableStat maxBurn;

    private static final class StorageDMod extends BaseHullMod {
        @Override
        public void applyEffectsBeforeShipCreation(HullSize hullSize, MutableShipStatsAPI stats, String id) {
            float effect = stats.getDynamic().getValue(Stats.DMOD_EFFECT_MULT);
            stats.getCargoMod().modifyPercent(id, -10f * effect);
            stats.getMaxBurnLevel().modifyFlat(id, -1f);
            stats.getSuppliesToRecover().modifyMult(id, 0.8f);
        }
    }

    private static final class EngineDMod extends BaseHullMod {
        @Override
        public void applyEffectsBeforeShipCreation(HullSize hullSize, MutableShipStatsAPI stats, String id) {
            float effect = stats.getDynamic().getValue(Stats.DMOD_EFFECT_MULT);
            stats.getMaxSpeed().modifyPercent(id, -10f * effect);
            stats.getSuppliesToRecover().modifyMult(id, 0.8f);
        }
    }

    @BeforeEach
    void setUp() throws Exception {
        SettingsAPI settings = game.settings();
        when(settings.getMergedSpreadsheetDataForMod(anyString(), anyString(), anyString())).thenReturn(new JSONArray());
        when(settings.getMergedSpreadsheetDataForMod("hullmod", "data/config/exiledSector/logistics_dmods.csv", "exiledSector"))
                .thenReturn(new JSONArray().put(new JSONObject().put("hullmod", STORAGE_DMOD)));
        CsvIdList.loadAll();

        dModSpec(STORAGE_DMOD, new StorageDMod());
        dModSpec(ENGINE_DMOD, new EngineDMod());
        buildShip();
    }

    private void buildShip() {
        stats = TestShip.ship().variant(TestVariant.variant().hullSize(HullSize.CRUISER).mods(STORAGE_DMOD, ENGINE_DMOD).build())
                .build().getMutableStats();
        cargo = stats.getCargoMod();
        maxSpeed = stats.getMaxSpeed();
        suppliesToRecover = stats.getSuppliesToRecover();
        suppliesPerMonth = stats.getSuppliesPerMonth();
        maxBurn = stats.getMaxBurnLevel();
        maxSpeed.setBaseValue(100f);
        suppliesToRecover.setBaseValue(10f);
        suppliesPerMonth.setBaseValue(10f);
        maxBurn.setBaseValue(9f);
        new StorageDMod().applyEffectsBeforeShipCreation(HullSize.CRUISER, stats, STORAGE_DMOD);
        new EngineDMod().applyEffectsBeforeShipCreation(HullSize.CRUISER, stats, ENGINE_DMOD);
    }

    private void dModSpec(String id, BaseHullMod effect) {
        game.dMods(id);
        when(game.hullMod(id).getEffect()).thenReturn(effect);
    }

    private float cargoPenaltyPercent() {
        return cargo.computeEffective(100f) - 100f;
    }

    private float speedPenaltyPercent() {
        return maxSpeed.getModifiedValue() - 100f;
    }

    @Test
    void theLogisticsEffectWorsensOnlyLogisticsDMods() {
        DefenseSkillEffect.LOGISTICS_DMOD_EFFECT_MULT_PER_DMOD.apply(stats, "mod_id", 30f);

        assertEquals(-10f * 1.3f * 1.3f, cargoPenaltyPercent(), EPSILON);
        assertEquals(-10f, speedPenaltyPercent(), EPSILON);
    }

    @Test
    void theNonLogisticsEffectWorsensOnlyCombatDMods() {
        DefenseSkillEffect.COMBAT_DMOD_EFFECT_MULT_PER_DMOD.apply(stats, "mod_id", 10f);

        assertEquals(-10f, cargoPenaltyPercent(), EPSILON);
        assertEquals(-10f * 1.1f * 1.1f, speedPenaltyPercent(), EPSILON);
    }

    @Test
    void bothEffectsGiveTheSameResultWhicheverAppliesFirst() {
        DefenseSkillEffect.COMBAT_DMOD_EFFECT_MULT_PER_DMOD.apply(stats, "combat", 10f);
        DefenseSkillEffect.LOGISTICS_DMOD_EFFECT_MULT_PER_DMOD.apply(stats, "logistics", 30f);
        float cargoCombatFirst = cargoPenaltyPercent();
        float speedCombatFirst = speedPenaltyPercent();

        buildShip();
        DefenseSkillEffect.LOGISTICS_DMOD_EFFECT_MULT_PER_DMOD.apply(stats, "logistics", 30f);
        DefenseSkillEffect.COMBAT_DMOD_EFFECT_MULT_PER_DMOD.apply(stats, "combat", 10f);

        assertEquals(-10f * 1.3f * 1.3f, cargoCombatFirst, EPSILON);
        assertEquals(-10f * 1.1f * 1.1f, speedCombatFirst, EPSILON);
        assertEquals(cargoCombatFirst, cargoPenaltyPercent(), EPSILON);
        assertEquals(speedCombatFirst, speedPenaltyPercent(), EPSILON);
    }

    @Test
    void anEarlierCopyIsClearedOnceBothEffectsMatch() {
        DefenseSkillEffect.LOGISTICS_DMOD_EFFECT_MULT_PER_DMOD.apply(stats, "logistics", 30f);
        DefenseSkillEffect.COMBAT_DMOD_EFFECT_MULT_PER_DMOD.apply(stats, "combat", 30f);

        assertEquals(-10f * 1.3f * 1.3f, cargoPenaltyPercent(), EPSILON);
        assertEquals(-10f * 1.3f * 1.3f, speedPenaltyPercent(), EPSILON);
    }

    @Test
    void theExtraCopyNeverAddsRecoveryCostDiscountsOrBurnLevelPenalties() {
        DefenseSkillEffect.LOGISTICS_DMOD_EFFECT_MULT_PER_DMOD.apply(stats, "mod_id", 30f);

        assertEquals(10f * 0.8f * 0.8f, suppliesToRecover.getModifiedValue(), EPSILON);
        assertEquals(8f, maxBurn.getModifiedValue(), EPSILON);
        assertEquals(10f, suppliesPerMonth.getModifiedValue(), EPSILON);
    }
}
