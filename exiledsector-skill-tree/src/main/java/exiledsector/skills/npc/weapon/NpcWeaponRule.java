package exiledsector.skills.npc.weapon;

import com.fs.starfarer.api.loading.WeaponSpecAPI;

import java.util.Collection;

public record NpcWeaponRule(NpcWeaponProperty property, boolean minimum, float share) {

    public static final String AT_LEAST = ">=";
    public static final String AT_MOST = "<=";
    private static final float TOLERANCE = 0.001f;

    public static NpcWeaponRule parse(String ruleText) {
        String trimmed = ruleText == null ? "" : ruleText.trim();
        boolean minimum = trimmed.contains(AT_LEAST);
        int operator = trimmed.indexOf(minimum ? AT_LEAST : AT_MOST);
        if (operator <= 0) {
            return null;
        }
        NpcWeaponProperty property = NpcWeaponProperty.parse(trimmed.substring(0, operator));
        float share;
        try {
            share = Float.parseFloat(trimmed.substring(operator + 2).trim());
        } catch (NumberFormatException notANumber) {
            return null;
        }
        return property == null || !(share >= 0f && share <= 1f) ? null : new NpcWeaponRule(property, minimum, share);
    }

    public static float ordnanceOf(WeaponSpecAPI weapon) {
        return Math.max(0f, weapon.getOrdnancePointCost(null));
    }

    public static float shareOf(NpcWeaponProperty property, Collection<WeaponSpecAPI> fitted) {
        float matchingOp = 0f;
        float totalOp = 0f;
        for (WeaponSpecAPI weapon : fitted) {
            float weaponOp = ordnanceOf(weapon);
            matchingOp += weaponOp * property.match(weapon);
            totalOp += weaponOp;
        }
        return totalOp <= 0f ? 0f : matchingOp / totalOp;
    }

    public float shareIn(Collection<WeaponSpecAPI> fitted) {
        return shareOf(property, fitted);
    }

    public float shortfall(Collection<WeaponSpecAPI> fitted) {
        float fittedShare = shareIn(fitted);
        return minimum ? Math.max(0f, share - fittedShare) : Math.max(0f, fittedShare - share);
    }

    public boolean metBy(Collection<WeaponSpecAPI> fitted) {
        return fitted.isEmpty() || shortfall(fitted) <= TOLERANCE;
    }

    public boolean favours(WeaponSpecAPI weapon) {
        float match = property.match(weapon);
        return minimum ? match > 0f : match <= 0f;
    }

    public float fitOf(WeaponSpecAPI weapon) {
        float match = property.match(weapon);
        return minimum ? match : 1f - match;
    }

    public String text() {
        return property.id() + (minimum ? AT_LEAST : AT_MOST) + share;
    }
}
