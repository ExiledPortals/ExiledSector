package exiledsector.testkit;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.util.DynamicStatsAPI;
import com.fs.starfarer.util.DynamicStats;
import org.mockito.invocation.InvocationOnMock;
import org.mockito.stubbing.Answer;

import java.util.HashMap;
import java.util.Map;

import static org.mockito.Mockito.RETURNS_DEFAULTS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

public final class TestStats {

    private TestStats() {
    }

    public static MutableShipStatsAPI create() {
        return mock(MutableShipStatsAPI.class, TestMocks.settings().defaultAnswer(new RealStatValues(null)));
    }

    public static MutableShipStatsAPI forVariant(ShipVariantAPI variant) {
        return mock(MutableShipStatsAPI.class, TestMocks.settings().defaultAnswer(new RealStatValues(variant)));
    }

    public static MutableShipStatsAPI unrecorded() {
        return mock(MutableShipStatsAPI.class, withSettings().stubOnly().defaultAnswer(new RealStatValues(null)));
    }

    private static float multiplierBase(String getterName) {
        return getterName.contains("Mult") ? 1f : 0f;
    }

    private static final class RealStatValues implements Answer<Object> {

        private final Map<String, Object> statsByGetter = new HashMap<>();
        private final DynamicStatsAPI dynamicStats = new DynamicStats();
        private final ShipVariantAPI variant;

        private RealStatValues(ShipVariantAPI variant) {
            this.variant = variant;
        }

        @Override
        public Object answer(InvocationOnMock invocation) throws Throwable {
            String getterName = invocation.getMethod().getName();
            Class<?> returnType = invocation.getMethod().getReturnType();
            if (invocation.getMethod().getParameterCount() == 0) {
                if (returnType == MutableStat.class) {
                    return statsByGetter.computeIfAbsent(getterName, name -> new MutableStat(multiplierBase(name)));
                }
                if (returnType == StatBonus.class) {
                    return statsByGetter.computeIfAbsent(getterName, name -> new StatBonus());
                }
                if (returnType == DynamicStatsAPI.class) {
                    return dynamicStats;
                }
                if (returnType == ShipVariantAPI.class) {
                    return variant;
                }
            }
            return RETURNS_DEFAULTS.answer(invocation);
        }
    }
}
