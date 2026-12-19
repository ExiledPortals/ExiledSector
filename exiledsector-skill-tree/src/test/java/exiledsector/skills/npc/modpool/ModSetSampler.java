package exiledsector.skills.npc.modpool;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

public final class ModSetSampler {

    static final int LARGE_SET_MODS = 10;
    static final long SEED_STRIDE = 7919L;

    public enum SetSize { SMALL, LARGE }

    public record ModSet(String name, SetSize size, List<ModProfiles.ModProfile> mods) {

        public List<String> modIds() {
            return mods.stream().map(profile -> profile.mod().id()).toList();
        }

        public Set<ModArchetype> archetypes() {
            Set<ModArchetype> archetypes = new LinkedHashSet<>();
            mods.forEach(profile -> archetypes.addAll(profile.archetypes()));
            return archetypes;
        }
    }

    private ModSetSampler() {
    }

    public static List<ModSet> sample(ModPool pool, List<ModProfiles.ModProfile> profiles, long seed, int smallSets, int largeSets) {
        List<ModSet> sets = new ArrayList<>();
        for (int index = 0; index < smallSets + largeSets; index++) {
            SetSize size = index < smallSets ? SetSize.SMALL : SetSize.LARGE;
            sets.add(draw(pool, profiles, new Random(seed * SEED_STRIDE + index), size.name().toLowerCase(Locale.ROOT) + "-" + seed + "-"
                    + (index + 1), size));
        }
        return sets;
    }

    static ModSet draw(ModPool pool, List<ModProfiles.ModProfile> profiles, Random random, String name, SetSize size) {
        List<ModProfiles.ModProfile> drawable = profiles.stream().filter(profile -> !pool.dependsOnNeverLoaded(profile.mod())
                && !ModPool.neverLoaded(profile.mod().id(), profile.mod().name())).sorted(Comparator.comparing(profile -> profile.mod().id())).toList();
        Set<ModProfiles.ModProfile> picked = new LinkedHashSet<>();
        for (ModArchetype archetype : ModArchetype.values()) {
            if (picked.stream().anyMatch(profile -> profile.archetypes().contains(archetype))) {
                continue;
            }
            List<ModProfiles.ModProfile> carrying = drawable.stream().filter(profile -> profile.archetypes().contains(archetype)).toList();
            if (!carrying.isEmpty()) {
                picked.add(carrying.get(random.nextInt(carrying.size())));
            }
        }
        List<ModProfiles.ModProfile> rest = new ArrayList<>(drawable);
        rest.removeAll(picked);
        while (size == SetSize.LARGE && picked.size() < LARGE_SET_MODS && !rest.isEmpty()) {
            picked.add(rest.remove(random.nextInt(rest.size())));
        }
        Set<String> closedIds = new LinkedHashSet<>();
        pool.withDependencies(picked.stream().map(ModProfiles.ModProfile::mod).toList()).forEach(mod -> closedIds.add(mod.id()));
        List<ModProfiles.ModProfile> closed = drawable.stream().filter(profile -> closedIds.contains(profile.mod().id())).toList();
        return new ModSet(name, size, closed);
    }
}
