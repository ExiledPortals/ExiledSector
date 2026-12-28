package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.ship.NpcRoleFact;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

public record NpcRequiredNode(String typeId, Set<HullSize> hullSizes, boolean integrated, boolean ifEligible, int arcTarget,
                              List<String> alternativeTypeIds, float chance, boolean optional, NpcRoleFact shipFact,
                              NpcDefenceLayer hullLayer) {

    public static final String INTEGRATED = "integrated";
    public static final String IF_ELIGIBLE = "if eligible";
    public static final String OPTIONAL = "optional";
    public static final String IF_PREFIX = "if ";
    public static final String ARC_PREFIX = "arc ";
    public static final int NO_ARC_TARGET = 0;
    public static final String CHANCE_PREFIX = "chance ";
    public static final float ALWAYS = 1f;
    private static final int FULL_CIRCLE = 360;
    private static final String CONDITIONS_OPEN = "(";
    private static final String CONDITIONS_CLOSE = ")";
    private static final String ALTERNATIVE_SEPARATOR = "|";

    public NpcRequiredNode {
        hullSizes = Collections.unmodifiableSet(hullSizes.isEmpty() ? EnumSet.noneOf(HullSize.class) : EnumSet.copyOf(hullSizes));
        alternativeTypeIds = alternativeTypeIds == null ? List.of() : List.copyOf(alternativeTypeIds);
    }

    public NpcRequiredNode(String typeId, Set<HullSize> hullSizes, boolean integrated, boolean ifEligible, int arcTarget,
                           List<String> alternativeTypeIds, float chance, boolean optional) {
        this(typeId, hullSizes, integrated, ifEligible, arcTarget, alternativeTypeIds, chance, optional, null, null);
    }

    public NpcRequiredNode(String typeId, Set<HullSize> hullSizes, boolean integrated, boolean ifEligible, int arcTarget,
                           List<String> alternativeTypeIds, float chance) {
        this(typeId, hullSizes, integrated, ifEligible, arcTarget, alternativeTypeIds, chance, false);
    }

    public NpcRequiredNode(String typeId, Set<HullSize> hullSizes, boolean integrated, boolean ifEligible, int arcTarget,
                           List<String> alternativeTypeIds) {
        this(typeId, hullSizes, integrated, ifEligible, arcTarget, alternativeTypeIds, ALWAYS);
    }

    public NpcRequiredNode(String typeId, Set<HullSize> hullSizes, boolean integrated, boolean ifEligible, int arcTarget) {
        this(typeId, hullSizes, integrated, ifEligible, arcTarget, List.of());
    }

    public NpcRequiredNode(String typeId, Set<HullSize> hullSizes, boolean integrated, boolean ifEligible) {
        this(typeId, hullSizes, integrated, ifEligible, NO_ARC_TARGET);
    }

    public static NpcRequiredNode always(String typeId) {
        return new NpcRequiredNode(typeId, Set.of(), false, false);
    }

    public static NpcRequiredNode parse(String entry) {
        int openIndex = entry.indexOf(CONDITIONS_OPEN);
        if (openIndex < 0) {
            return withTypeIds(entry, Set.of(), false, false, NO_ARC_TARGET, ALWAYS, false, null, null);
        }
        if (!entry.trim().endsWith(CONDITIONS_CLOSE)) {
            return null;
        }
        String conditionList = entry.substring(openIndex + 1, entry.lastIndexOf(CONDITIONS_CLOSE));
        Set<HullSize> hullSizes = EnumSet.noneOf(HullSize.class);
        boolean integrated = false;
        boolean ifEligible = false;
        int arcTarget = NO_ARC_TARGET;
        float chance = ALWAYS;
        boolean optional = false;
        NpcRoleFact shipFact = null;
        NpcDefenceLayer hullLayer = null;
        for (String condition : conditionList.split(",")) {
            String conditionId = condition.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
            HullSize hullSize = NpcPlanHulls.HULL_SIZES_BY_ID.get(conditionId);
            if (INTEGRATED.equals(conditionId)) {
                integrated = true;
            } else if (IF_ELIGIBLE.equals(conditionId)) {
                ifEligible = true;
            } else if (OPTIONAL.equals(conditionId)) {
                optional = true;
            } else if (hullSize != null) {
                hullSizes.add(hullSize);
            } else if (conditionId.startsWith(IF_PREFIX)) {
                String factId = conditionId.substring(IF_PREFIX.length()).trim();
                NpcDefenceLayer namedLayer = NpcDefenceLayer.byHullConditionId(factId);
                NpcRoleFact namedFact = NpcRoleFact.byId(factId);
                if (namedLayer == null && namedFact == null) {
                    return null;
                }
                hullLayer = namedLayer == null ? hullLayer : namedLayer;
                shipFact = namedFact == null ? shipFact : namedFact;
            } else if (conditionId.startsWith(CHANCE_PREFIX)) {
                chance = chanceOf(conditionId.substring(CHANCE_PREFIX.length()));
                if (Float.isNaN(chance)) {
                    return null;
                }
            } else if (conditionId.startsWith(ARC_PREFIX)) {
                arcTarget = arcTargetOf(conditionId.substring(ARC_PREFIX.length()));
                if (arcTarget == NO_ARC_TARGET) {
                    return null;
                }
            } else {
                return null;
            }
        }
        return withTypeIds(entry.substring(0, openIndex), hullSizes, integrated, ifEligible, arcTarget, chance, optional, shipFact,
                hullLayer);
    }

    private static NpcRequiredNode withTypeIds(String typeIdText, Set<HullSize> hullSizes, boolean integrated, boolean ifEligible, int arcTarget,
                                               float chance, boolean optional, NpcRoleFact shipFact, NpcDefenceLayer hullLayer) {
        List<String> typeIds = new ArrayList<>();
        for (String typeId : typeIdText.split(Pattern.quote(ALTERNATIVE_SEPARATOR), -1)) {
            if (typeId.isBlank()) {
                return null;
            }
            if (!typeIds.contains(typeId.trim())) {
                typeIds.add(typeId.trim());
            }
        }
        return new NpcRequiredNode(typeIds.get(0), hullSizes, integrated, ifEligible, arcTarget, typeIds.subList(1, typeIds.size()), chance,
                optional, shipFact, hullLayer);
    }

    public List<String> typeIds() {
        List<String> typeIds = new ArrayList<>(alternativeTypeIds.size() + 1);
        typeIds.add(typeId);
        typeIds.addAll(alternativeTypeIds);
        return typeIds;
    }

    public NpcRequiredNode resolvedTo(String chosenTypeId) {
        return new NpcRequiredNode(chosenTypeId, hullSizes, integrated, ifEligible, arcTarget, List.of(), chance, optional, shipFact, hullLayer);
    }

    public boolean conditional() {
        return shipFact != null;
    }

    public boolean onlyOnSomeHullLayer() {
        return hullLayer != null;
    }

    public boolean takenBy(Predicate<NpcRoleFact> shipHolds) {
        return shipFact == null || shipHolds.test(shipFact);
    }

    public boolean sometimes() {
        return chance < ALWAYS;
    }

    public boolean appliesTo(HullSize hullSize) {
        return hullSizes.isEmpty() || hullSizes.contains(hullSize);
    }

    public boolean hasArcTarget() {
        return arcTarget != NO_ARC_TARGET;
    }

    private static float chanceOf(String chanceText) {
        try {
            float parsedChance = Float.parseFloat(chanceText.trim());
            return parsedChance > 0f && parsedChance <= ALWAYS ? parsedChance : Float.NaN;
        } catch (NumberFormatException e) {
            return Float.NaN;
        }
    }

    private static int arcTargetOf(String degreesText) {
        try {
            int degrees = Integer.parseInt(degreesText.trim());
            return degrees > 0 && degrees <= FULL_CIRCLE ? degrees : NO_ARC_TARGET;
        } catch (NumberFormatException e) {
            return NO_ARC_TARGET;
        }
    }
}
