package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.npc.identity.NpcWeaponFamily;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public record NpcPlanHulls(Set<HullSize> hullSizes, Set<NpcPlanHullFact> requiredFacts, Set<NpcPlanHullFact> excludedFacts) {

    public static final float MIN_MAIN_GROUP_SLOT_SHARE = 0.3f;
    public static final Map<String, HullSize> HULL_SIZES_BY_ID = hullSizesById();

    public NpcPlanHulls {
        hullSizes = Collections.unmodifiableSet(hullSizes.isEmpty() ? EnumSet.noneOf(HullSize.class) : EnumSet.copyOf(hullSizes));
        requiredFacts = Collections.unmodifiableSet(requiredFacts.isEmpty() ? EnumSet.noneOf(NpcPlanHullFact.class) : EnumSet.copyOf(requiredFacts));
        excludedFacts = Collections.unmodifiableSet(excludedFacts.isEmpty() ? EnumSet.noneOf(NpcPlanHullFact.class) : EnumSet.copyOf(excludedFacts));
    }

    public static NpcPlanHulls parse(List<String> tokens, List<String> unknownTokens) {
        Set<HullSize> hullSizes = EnumSet.noneOf(HullSize.class);
        Set<NpcPlanHullFact> requiredFacts = EnumSet.noneOf(NpcPlanHullFact.class);
        Set<NpcPlanHullFact> excludedFacts = EnumSet.noneOf(NpcPlanHullFact.class);
        for (String token : tokens) {
            boolean excluded = token.startsWith(NpcPlanHullFact.NOT_PREFIX);
            NpcPlanHullFact fact = NpcPlanHullFact.byId(excluded ? token.substring(NpcPlanHullFact.NOT_PREFIX.length()) : token);
            HullSize hullSize = HULL_SIZES_BY_ID.get(token);
            if (hullSize != null) {
                hullSizes.add(hullSize);
            } else if (fact == null) {
                unknownTokens.add(token);
            } else if (excluded) {
                excludedFacts.add(fact);
            } else {
                requiredFacts.add(fact);
            }
        }
        return new NpcPlanHulls(hullSizes, requiredFacts, excludedFacts);
    }

    public boolean admits(NpcPlanHull hull, NpcWeaponFamily mainGroup) {
        return allows(hull) && hull.mountShare(mainGroup) >= MIN_MAIN_GROUP_SLOT_SHARE;
    }

    public boolean allows(NpcPlanHull hull) {
        if (!hullSizes.isEmpty() && !hullSizes.contains(hull.hullSize())) {
            return false;
        }
        for (NpcPlanHullFact fact : requiredFacts) {
            if (!fact.heldBy(hull)) {
                return false;
            }
        }
        for (NpcPlanHullFact fact : excludedFacts) {
            if (fact.heldBy(hull)) {
                return false;
            }
        }
        return true;
    }

    private static Map<String, HullSize> hullSizesById() {
        Map<String, HullSize> hullSizes = new LinkedHashMap<>();
        hullSizes.put("frigate", HullSize.FRIGATE);
        hullSizes.put("destroyer", HullSize.DESTROYER);
        hullSizes.put("cruiser", HullSize.CRUISER);
        hullSizes.put("capital", HullSize.CAPITAL_SHIP);
        return Collections.unmodifiableMap(hullSizes);
    }
}
