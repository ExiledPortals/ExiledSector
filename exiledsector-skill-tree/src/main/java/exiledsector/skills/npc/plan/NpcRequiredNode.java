package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.ship.NpcRoleFact;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record NpcRequiredNode(String typeId, List<String> alternativeTypeIds, Conditions conditions) {

    public static final String INTEGRATED = "integrated";
    public static final String IF_ELIGIBLE = "if eligible";
    public static final String OPTIONAL = "optional";
    public static final String IF_PREFIX = "if ";
    public static final String ARC_PREFIX = "arc ";
    public static final String CHANCE_PREFIX = "chance ";
    private static final int NO_ARC_TARGET = 0;
    private static final int FULL_CIRCLE = 360;
    private static final float ALWAYS = 1f;
    private static final Pattern ENTRY = Pattern.compile("([^()]+)(?:\\(([^()]*)\\))?");
    private static final String ALTERNATIVE_SEPARATOR = "|";

    public enum Taking { REQUIRED, SOMETIMES, CONDITIONAL, OPTIONAL }

    public record Conditions(Set<HullSize> hullSizes, boolean integrated, boolean ifEligible, int arcTarget, float chance, boolean optional,
                             NpcRoleFact shipFact, NpcDefenceLayer hullLayer) {

        static final Conditions NONE = new Conditions(Set.of(), false, false, NO_ARC_TARGET, ALWAYS, false, null, null);

        public Conditions {
            hullSizes = Collections.unmodifiableSet(hullSizes.isEmpty() ? EnumSet.noneOf(HullSize.class) : EnumSet.copyOf(hullSizes));
        }

        private static Conditions parse(String conditionList) {
            Set<HullSize> hullSizes = EnumSet.noneOf(HullSize.class);
            boolean integrated = false;
            boolean ifEligible = false;
            boolean optional = false;
            int arcTarget = NO_ARC_TARGET;
            float chance = ALWAYS;
            NpcRoleFact shipFact = null;
            NpcDefenceLayer hullLayer = null;
            for (String condition : conditionList.split(",", -1)) {
                String conditionId = condition.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
                String factId = conditionId.startsWith(IF_PREFIX) ? conditionId.substring(IF_PREFIX.length()) : null;
                HullSize namedSize = NpcPlanHulls.HULL_SIZES_BY_ID.get(conditionId);
                NpcDefenceLayer namedLayer = factId == null ? null : NpcDefenceLayer.byHullConditionId(factId);
                NpcRoleFact namedFact = factId == null ? null : NpcRoleFact.byId(factId);
                if (namedSize != null) {
                    hullSizes.add(namedSize);
                } else if (INTEGRATED.equals(conditionId)) {
                    integrated = true;
                } else if (IF_ELIGIBLE.equals(conditionId)) {
                    ifEligible = true;
                } else if (OPTIONAL.equals(conditionId)) {
                    optional = true;
                } else if (namedLayer != null && hullLayer == null) {
                    hullLayer = namedLayer;
                } else if (namedLayer == null && namedFact != null && shipFact == null) {
                    shipFact = namedFact;
                } else if (conditionId.startsWith(CHANCE_PREFIX) && chanceOf(conditionId) > 0f) {
                    chance = chanceOf(conditionId);
                } else if (conditionId.startsWith(ARC_PREFIX) && arcTargetOf(conditionId) != NO_ARC_TARGET) {
                    arcTarget = arcTargetOf(conditionId);
                } else {
                    return null;
                }
            }
            boolean optionalArc = optional && arcTarget != NO_ARC_TARGET;
            return optionalArc ? null : new Conditions(hullSizes, integrated, ifEligible, arcTarget, chance, optional, shipFact, hullLayer);
        }

        private static float chanceOf(String conditionId) {
            try {
                float chance = Float.parseFloat(conditionId.substring(CHANCE_PREFIX.length()));
                return chance > 0f && chance <= ALWAYS ? chance : 0f;
            } catch (NumberFormatException e) {
                return 0f;
            }
        }

        private static int arcTargetOf(String conditionId) {
            try {
                int degrees = Integer.parseInt(conditionId.substring(ARC_PREFIX.length()));
                return degrees > 0 && degrees <= FULL_CIRCLE ? degrees : NO_ARC_TARGET;
            } catch (NumberFormatException e) {
                return NO_ARC_TARGET;
            }
        }
    }

    public NpcRequiredNode {
        alternativeTypeIds = List.copyOf(alternativeTypeIds);
    }

    public static NpcRequiredNode always(String typeId) {
        return new NpcRequiredNode(typeId, List.of(), Conditions.NONE);
    }

    public static NpcRequiredNode parse(String entryText) {
        Matcher entry = ENTRY.matcher(entryText.trim());
        if (!entry.matches()) {
            return null;
        }
        List<String> typeIds = new ArrayList<>();
        for (String typeId : entry.group(1).split(Pattern.quote(ALTERNATIVE_SEPARATOR), -1)) {
            if (typeId.isBlank()) {
                return null;
            }
            if (!typeIds.contains(typeId.trim())) {
                typeIds.add(typeId.trim());
            }
        }
        Conditions conditions = entry.group(2) == null ? Conditions.NONE : Conditions.parse(entry.group(2));
        return conditions == null ? null : new NpcRequiredNode(typeIds.get(0), typeIds.subList(1, typeIds.size()), conditions);
    }

    public List<String> typeIds() {
        List<String> typeIds = new ArrayList<>(alternativeTypeIds.size() + 1);
        typeIds.add(typeId);
        typeIds.addAll(alternativeTypeIds);
        return typeIds;
    }

    public NpcRequiredNode resolvedTo(String chosenTypeId) {
        return new NpcRequiredNode(chosenTypeId, List.of(), conditions);
    }

    public Taking taking() {
        if (conditions.optional()) {
            return Taking.OPTIONAL;
        }
        if (conditions.shipFact() != null) {
            return Taking.CONDITIONAL;
        }
        return conditions.chance() < ALWAYS ? Taking.SOMETIMES : Taking.REQUIRED;
    }

    public boolean neverTurnsHullsAway() {
        return taking() != Taking.REQUIRED || conditions.ifEligible() || conditions.hullLayer() != null;
    }

    public boolean rolls(Predicate<NpcRoleFact> shipHolds, Random random) {
        boolean shipHoldsFact = conditions.shipFact() == null || shipHolds.test(conditions.shipFact());
        return shipHoldsFact && (conditions.chance() >= ALWAYS || random.nextFloat() < conditions.chance());
    }

    public boolean appliesTo(HullSize hullSize) {
        return conditions.hullSizes().isEmpty() || conditions.hullSizes().contains(hullSize);
    }

    public boolean integrated() {
        return conditions.integrated();
    }

    public boolean ifEligible() {
        return conditions.ifEligible();
    }

    public float chance() {
        return conditions.chance();
    }

    public NpcDefenceLayer hullLayer() {
        return conditions.hullLayer();
    }

    public boolean hasArcTarget() {
        return conditions.arcTarget() != NO_ARC_TARGET;
    }

    public int arcTarget() {
        return conditions.arcTarget();
    }
}
