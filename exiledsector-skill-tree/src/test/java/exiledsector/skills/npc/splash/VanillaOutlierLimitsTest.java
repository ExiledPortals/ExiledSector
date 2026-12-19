package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class VanillaOutlierLimitsTest {

    private static final float TOLERANCE = 0.01f;

    @Test
    void theVanillaHighestValuesMatchTheGameDataAndFlagNoVanillaWeapon() throws Exception {
        assumeTrue(VanillaWeaponData.available(), "no vanilla game data");
        VanillaWeaponData data = VanillaWeaponData.load();
        Set<String> knownByAnyFaction = new HashSet<>();
        data.knownWeaponIdsByFaction().values().forEach(knownByAnyFaction::addAll);
        List<WeaponSpecAPI> fielded = data.specs().stream().filter(spec -> knownByAnyFaction.contains(spec.getWeaponId()) && !NpcSplashStops.stops(spec))
                .toList();
        Map<WeaponSize, float[]> gunHighest = new EnumMap<>(WeaponSize.class);
        Map<WeaponSize, float[]> missileHighest = new EnumMap<>(WeaponSize.class);
        for (WeaponSpecAPI spec : fielded) {
            float[] highest = (NpcOutlierWeapons.isMissile(spec) ? missileHighest : gunHighest).computeIfAbsent(spec.getSize(), size -> new float[3]);
            for (NpcOutlierWeapons.Stat stat : NpcOutlierWeapons.Stat.values()) {
                float value = NpcOutlierWeapons.measure(spec, stat);
                if (Float.isFinite(value)) {
                    highest[stat.ordinal()] = Math.max(highest[stat.ordinal()], value);
                }
            }
        }

        StringBuilder expected = new StringBuilder();
        StringBuilder actual = new StringBuilder();
        for (WeaponSize size : WeaponSize.values()) {
            describe(expected, "gun", size, gunHighest.get(size));
            describe(expected, "missile", size, missileHighest.get(size));
            describe(actual, "gun", size, values(NpcOutlierWeapons.GUN_HIGHEST.get(size)));
            describe(actual, "missile", size, values(NpcOutlierWeapons.MISSILE_HIGHEST.get(size)));
        }
        assertEquals(expected.toString(), actual.toString());
        for (WeaponSpecAPI spec : fielded) {
            assertTrue(NpcOutlierWeapons.flagsOf(spec).isEmpty(), spec.getWeaponId());
        }
    }

    private static float[] values(NpcOutlierWeapons.VanillaHighest highest) {
        return new float[]{highest.damagePerOp(), highest.range(), highest.burst()};
    }

    private static void describe(StringBuilder text, String kind, WeaponSize size, float[] highest) {
        text.append(String.format(Locale.ROOT, "%s %s: %.1f damage per OP, %.0f range, %.0f burst%n", size, kind, highest[0], highest[1],
                highest[2]));
    }
}
