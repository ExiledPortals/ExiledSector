package exiledsector.skills.skilleffect.shipsystem;

import exiledsector.skills.EffectContribution;
import exiledsector.skills.SkillTypeEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class SystemSwaps {

    public record Swap(Object origin, String systemId) {
    }

    private SystemSwaps() {
    }

    public static boolean anySwap(Collection<SkillTypeEffect> effects) {
        for (SkillTypeEffect effect : effects) {
            if (SystemSwapBacking.systemOf(effect.effect()) != null) {
                return true;
            }
        }
        return false;
    }

    public static List<Swap> of(List<EffectContribution> contributions) {
        List<Swap> swaps = new ArrayList<>(1);
        for (EffectContribution contribution : contributions) {
            for (SkillTypeEffect effect : contribution.effects()) {
                String systemId = SystemSwapBacking.systemOf(effect.effect());
                Swap swap = new Swap(contribution.origin(), systemId);
                if (systemId != null && !swaps.contains(swap)) {
                    swaps.add(swap);
                }
            }
        }
        return swaps;
    }

    public static String appliedSystem(List<Swap> swaps) {
        return swaps.isEmpty() || conflicting(swaps) ? null : swaps.get(0).systemId();
    }

    public static boolean conflicting(List<Swap> swaps) {
        for (Swap swap : swaps) {
            if (!swap.systemId().equals(swaps.get(0).systemId())) {
                return true;
            }
        }
        return false;
    }
}
