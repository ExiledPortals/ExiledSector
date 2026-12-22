package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

public record NpcRequiredNode(String typeId, Set<HullSize> hullSizes, boolean integrated, boolean ifEligible) {

    public static final String INTEGRATED = "integrated";
    public static final String IF_ELIGIBLE = "if eligible";
    private static final String CONDITIONS_OPEN = "(";
    private static final String CONDITIONS_CLOSE = ")";

    public NpcRequiredNode {
        hullSizes = Collections.unmodifiableSet(hullSizes.isEmpty() ? EnumSet.noneOf(HullSize.class) : EnumSet.copyOf(hullSizes));
    }

    public static NpcRequiredNode always(String typeId) {
        return new NpcRequiredNode(typeId, Set.of(), false, false);
    }

    public static NpcRequiredNode parse(String entry) {
        int openIndex = entry.indexOf(CONDITIONS_OPEN);
        if (openIndex < 0) {
            return entry.isBlank() ? null : always(entry.trim());
        }
        if (!entry.trim().endsWith(CONDITIONS_CLOSE)) {
            return null;
        }
        String typeId = entry.substring(0, openIndex).trim();
        String conditionList = entry.substring(openIndex + 1, entry.lastIndexOf(CONDITIONS_CLOSE));
        Set<HullSize> hullSizes = EnumSet.noneOf(HullSize.class);
        boolean integrated = false;
        boolean ifEligible = false;
        for (String condition : conditionList.split(",")) {
            String conditionId = condition.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
            HullSize hullSize = NpcPlanHulls.HULL_SIZES_BY_ID.get(conditionId);
            if (INTEGRATED.equals(conditionId)) {
                integrated = true;
            } else if (IF_ELIGIBLE.equals(conditionId)) {
                ifEligible = true;
            } else if (hullSize != null) {
                hullSizes.add(hullSize);
            } else {
                return null;
            }
        }
        return typeId.isEmpty() ? null : new NpcRequiredNode(typeId, hullSizes, integrated, ifEligible);
    }

    public boolean appliesTo(HullSize hullSize) {
        return hullSizes.isEmpty() || hullSizes.contains(hullSize);
    }
}
