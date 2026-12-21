package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.npc.splash.NpcAutofitTags.CategoryTag;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.ToDoubleFunction;

public final class NpcSplashes {

    static final int LEVEL_BAND = 3;

    public record SlotToSplash(WeaponSlotAPI slot, WeaponSpecAPI desired, WeaponSpecAPI fitted) {
    }

    public record Weighted(NpcSplashPool.Candidate candidate, float weight) {
    }

    private NpcSplashes() {
    }

    public static void load() {
        NpcSplashRates.load();
        NpcSplashStops.load();
        NpcAutomatedWings.load();
        NpcOutlierWeapons.load();
        NpcSplashPool.clearCache();
        NpcWingSplashPool.clearCache();
    }

    public static List<Weighted> candidatesFor(SlotToSplash target, List<NpcSplashPool.Candidate> candidates, int maxTier) {
        WeaponSpecAPI desired = target.desired();
        WeaponSpecAPI fitted = target.fitted();
        String category = desired == null || fitted == null ? null : NpcAutofitTags.usedCategory(desired, fitted);
        CategoryTag desiredTag = NpcAutofitTags.tagIn(desired, category);
        if (desiredTag == null) {
            return List.of();
        }
        List<Weighted> matching = new ArrayList<>();
        for (NpcSplashPool.Candidate candidate : candidates) {
            WeaponSpecAPI spec = candidate.spec();
            if (spec.getTier() > maxTier || spec.getSize() != desired.getSize() || spec.getWeaponId().equals(fitted.getWeaponId())
                    || !target.slot().weaponFits(spec) || !NpcAutofitRules.rangeAllows(desired, spec) || !NpcAutofitRules.arcAllows(target.slot(), spec)) {
                continue;
            }
            CategoryTag shared = NpcAutofitTags.tagIn(spec, category);
            int levelGap = shared == null ? -1 : desiredTag.level() - shared.level();
            if (levelGap >= 0 && levelGap <= LEVEL_BAND) {
                float levelCloseness = (LEVEL_BAND + 1f - levelGap) / (LEVEL_BAND + 1f);
                matching.add(new Weighted(candidate, candidate.fit() * candidate.fit() * levelCloseness));
            }
        }
        return matching;
    }

    public static NpcSplashPool.Candidate pick(List<Weighted> weighted, Random random) {
        Weighted picked = pickWeighted(weighted, Weighted::weight, random);
        return picked == null ? null : picked.candidate();
    }

    static <T> T pickWeighted(List<T> entries, ToDoubleFunction<T> weightOf, Random random) {
        float totalWeight = 0f;
        for (T entry : entries) {
            totalWeight += (float) weightOf.applyAsDouble(entry);
        }
        if (totalWeight <= 0f) {
            return null;
        }
        float roll = random.nextFloat() * totalWeight;
        for (T entry : entries) {
            roll -= (float) weightOf.applyAsDouble(entry);
            if (roll < 0f) {
                return entry;
            }
        }
        return entries.get(entries.size() - 1);
    }
}
