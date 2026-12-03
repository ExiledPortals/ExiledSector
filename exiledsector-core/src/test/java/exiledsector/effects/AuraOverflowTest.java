package exiledsector.effects;

import exiledsector.skills.EffectContribution;
import exiledsector.skills.EffectTotals;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.aura.Aura;
import exiledsector.skills.skilleffect.aura.AuraReservations;
import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuraOverflowTest {

    private static final float EPSILON = 1e-4f;
    private static final ShipEffectSource TREE = new FakeSource(AuraSwitchOff.FIRST);
    private static final ShipEffectSource HULL_ITEMS = new FakeSource(AuraSwitchOff.SECOND);
    private static final ShipEffectSource CHART = new FakeSource(AuraSwitchOff.NEVER);

    @BeforeEach
    void setUp() throws Exception {
        AuraReservations.register(new JSONArray()
                .put(row("malfunction", 40f))
                .put(row("rate_of_fire", 40f))
                .put(row("gravity_drag", 40f)));
    }

    @AfterEach
    void tearDown() {
        AuraReservations.clear();
    }

    private static JSONObject row(String auraId, float percent) throws Exception {
        return new JSONObject().put("aura", auraId).put("percent", String.valueOf(percent));
    }

    private static AuraOverflow.SourcedContribution aura(ShipEffectSource source, SkillEffect effect) {
        return new AuraOverflow.SourcedContribution(source, EffectContribution.scaledPermanent(effect.name(), "test_",
                List.of(new SkillTypeEffect(effect, 5f))));
    }

    private static AuraOverflow resolve(AuraOverflow.SourcedContribution... contributions) {
        return AuraOverflow.resolve(List.of(contributions), remaining -> EffectTotals.of(remaining, 1f)).overflow();
    }

    @Test
    void reservingUpToTheLimitSwitchesNothingOff() {
        AuraOverflow overflow = resolve(aura(TREE, AuraSkillEffect.MALFUNCTION_AURA_PERCENT), aura(TREE, AuraSkillEffect.RATE_OF_FIRE_AURA_MULT));

        assertEquals(80f, overflow.requestedPercent(), EPSILON);
        assertFalse(overflow.overLimit());
    }

    @Test
    void theMostRecentlyAddedTreeAuraIsSwitchedOffFirst() {
        AuraOverflow overflow = resolve(aura(TREE, AuraSkillEffect.MALFUNCTION_AURA_PERCENT), aura(TREE, AuraSkillEffect.RATE_OF_FIRE_AURA_MULT),
                aura(TREE, AuraSkillEffect.GRAVITY_DRAG_TIMEFLOW_MULT));

        assertEquals(120f, overflow.requestedPercent(), EPSILON);
        assertEquals(80f, overflow.reservedPercent(), EPSILON);
        assertEquals(1, overflow.switchedOffAuras().size());
        assertSame(Aura.withMainEffect(AuraSkillEffect.GRAVITY_DRAG_TIMEFLOW_MULT), overflow.switchedOffAuras().get(0).aura());
        assertTrue(overflow.overLimit());
    }

    @Test
    void treeAurasAreSwitchedOffBeforeHullItemAuras() {
        AuraOverflow overflow = resolve(aura(HULL_ITEMS, AuraSkillEffect.GRAVITY_DRAG_TIMEFLOW_MULT),
                aura(TREE, AuraSkillEffect.MALFUNCTION_AURA_PERCENT), aura(HULL_ITEMS, AuraSkillEffect.RATE_OF_FIRE_AURA_MULT));

        AuraOverflow.SwitchedOffAura switchedOff = overflow.switchedOffAuras().get(0);
        assertSame(Aura.withMainEffect(AuraSkillEffect.MALFUNCTION_AURA_PERCENT), switchedOff.aura());
        assertSame(TREE, switchedOff.source());
    }

    @Test
    void aurasFromSourcesThatNeverSwitchOffStayOn() {
        AuraOverflow overflow = resolve(aura(CHART, AuraSkillEffect.MALFUNCTION_AURA_PERCENT), aura(CHART, AuraSkillEffect.RATE_OF_FIRE_AURA_MULT),
                aura(CHART, AuraSkillEffect.GRAVITY_DRAG_TIMEFLOW_MULT));

        assertTrue(overflow.switchedOffAuras().isEmpty());
        assertEquals(120f, overflow.reservedPercent(), EPSILON);
        assertTrue(overflow.overLimit());
    }

    @Test
    void aShipWithoutAurasHasNoOverflow() {
        assertSame(AuraOverflow.NONE, resolve());
    }

    private record FakeSource(AuraSwitchOff switchOff) implements ShipEffectSource {

        @Override
        public AuraSwitchOff auraSwitchOff() {
            return switchOff;
        }
    }
}
