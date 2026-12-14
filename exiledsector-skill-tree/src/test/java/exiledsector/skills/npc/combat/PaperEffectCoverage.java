package exiledsector.skills.npc.combat;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import exiledsector.skills.skilleffect.battle.BattleSkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.fighter.FighterSkillEffect;
import exiledsector.skills.skilleffect.flux.FluxSkillEffect;
import exiledsector.skills.skilleffect.movement.MovementSkillEffect;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;
import exiledsector.skills.skilleffect.phase.PhaseSkillEffect;
import exiledsector.skills.skilleffect.scar.ScarSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.skilleffect.shipsystem.ShipSystemSkillEffect;
import exiledsector.skills.skilleffect.special.SpecialSkillEffect;
import exiledsector.skills.skilleffect.stationmodule.StationModuleSkillEffect;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.ScopedWeaponEffect;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestStats;
import exiledsector.testkit.TestVariant;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class PaperEffectCoverage {

    public enum Reach {
        MODELLED,
        STAT_NOT_MODELLED,
        NO_STAT
    }

    private static final String PROBE_MOD_ID = "paper_probe";
    private static final float PROBE_MAGNITUDE = 10f;
    private static final float PROBE_BASE = 100f;
    private static final float CHANGE_EPSILON = 1e-4f;

    private PaperEffectCoverage() {
    }

    public static Map<Reach, Set<String>> probe() {
        Map<Reach, Set<String>> effectsByReach = new TreeMap<>();
        for (Reach reach : Reach.values()) {
            effectsByReach.put(reach, new TreeSet<>());
        }
        for (SkillEffect effect : treeEffects()) {
            effectsByReach.get(reachOf(effect)).add(effect.name());
        }
        return effectsByReach;
    }

    private static List<SkillEffect> treeEffects() {
        List<SkillEffect> effects = new ArrayList<>();
        SkillEffect[][] groups = {MovementSkillEffect.values(), FluxSkillEffect.values(), DefenseSkillEffect.values(), ShieldSkillEffect.values(),
                PhaseSkillEffect.values(), ShipSystemSkillEffect.values(), WeaponSkillEffect.values(), OnHitSkillEffect.values(),
                FighterSkillEffect.values(), AuraSkillEffect.values(), StationModuleSkillEffect.values(), BattleSkillEffect.values(),
                SpecialSkillEffect.values(), ScarSkillEffect.values()};
        for (SkillEffect[] group : groups) {
            effects.addAll(Arrays.asList(group));
        }
        effects.addAll(ScopedWeaponEffect.all());
        return effects;
    }

    private static Reach reachOf(SkillEffect effect) {
        MutableShipStatsAPI stats = probeStats();
        Map<String, Float> before = fingerprint(stats);
        try {
            effect.apply(stats, PROBE_MOD_ID, PROBE_MAGNITUDE);
        } catch (RuntimeException | LinkageError e) {
            return Reach.NO_STAT;
        }
        Map<String, Float> after = fingerprint(stats);
        boolean changedModelled = false;
        boolean changedAny = false;
        for (Map.Entry<String, Float> entry : after.entrySet()) {
            if (Math.abs(entry.getValue() - before.getOrDefault(entry.getKey(), entry.getValue())) > CHANGE_EPSILON) {
                changedAny = true;
                changedModelled |= PaperStatSheet.modelled(entry.getKey());
            }
        }
        if (changedModelled) {
            return Reach.MODELLED;
        }
        return changedAny ? Reach.STAT_NOT_MODELLED : Reach.NO_STAT;
    }

    private static MutableShipStatsAPI probeStats() {
        ShipVariantAPI variant = TestVariant.create();
        FleetMemberAPI member = TestMember.create();
        MutableShipStatsAPI stats = TestStats.create();
        when(stats.getVariant()).thenReturn(variant);
        when(stats.getFleetMember()).thenReturn(member);
        for (Method getter : MutableShipStatsAPI.class.getMethods()) {
            if (getter.getParameterCount() == 0 && getter.getReturnType() == MutableStat.class) {
                try {
                    ((MutableStat) getter.invoke(stats)).setBaseValue(PROBE_BASE);
                } catch (ReflectiveOperationException | RuntimeException e) {
                    continue;
                }
            }
        }
        return stats;
    }

    private static Map<String, Float> fingerprint(MutableShipStatsAPI stats) {
        Map<String, Float> values = new TreeMap<>();
        for (Method getter : MutableShipStatsAPI.class.getMethods()) {
            if (getter.getParameterCount() != 0) {
                continue;
            }
            try {
                if (getter.getReturnType() == MutableStat.class) {
                    values.put(getter.getName(), ((MutableStat) getter.invoke(stats)).getModifiedValue());
                } else if (getter.getReturnType() == StatBonus.class) {
                    values.put(getter.getName(), ((StatBonus) getter.invoke(stats)).computeEffective(PROBE_BASE));
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                values.remove(getter.getName());
            }
        }
        for (WeaponAPI.WeaponType type : List.of(WeaponAPI.WeaponType.BALLISTIC, WeaponAPI.WeaponType.ENERGY, WeaponAPI.WeaponType.MISSILE)) {
            for (boolean beam : new boolean[]{false, true}) {
                WeaponAPI weapon = mock(WeaponAPI.class);
                when(weapon.getType()).thenReturn(type);
                when(weapon.isBeam()).thenReturn(beam);
                String key = PaperStatSheet.CRITICAL_STAT_PREFIX + type + (beam ? "_BEAM" : "");
                values.put(key + "_CHANCE", CriticalHits.chancePercent(stats, weapon, null));
                values.put(key + "_DAMAGE", CriticalHits.damageBonusPercent(stats, weapon));
            }
        }
        return values;
    }
}
