package exiledsector.skills.npc;

import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import exiledsector.skills.HullSizeTable;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.TagWeights;
import exiledsector.skills.tags.ThemeTags;
import exiledsector.skills.tags.WeaponKind;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class NpcRelevance {

    static final float UNTHEMED = 0.5f;
    static final float FOCUS = 3f;
    static final float PERMANENT_HULLMOD_BONUS = 1.5f;
    static final float SECONDARY_TAG_SHARE = 0.25f;
    static final float ROLE_MULTIPLIER_PER_WEIGHT = 1f;
    static final float PRIMARY_WEAPON_SHARE = 0.33f;
    static final float SECONDARY_MISSILE_SHARE = 0.17f;
    static final float PENALISED_FLOOR = 0.1f;
    static final float MIN_ROLE_MULTIPLIER = 0.1f;
    static final float RANGE_FLOOR = 0.5f;
    static final float DAMAGE_TYPE_LEAN = 2f;
    static final float STATION_MOBILITY = 0.1f;
    static final float SHIELDLESS_TANK = 1f;
    static final float HEAVY_ARMOUR_TANK = 1f;
    private static final Map<String, Float> BASE = Map.ofEntries(
            Map.entry("flux", 1f), Map.entry("hull", 0.8f), Map.entry("armour", 0.8f),
            Map.entry("weapon", 1f),
            Map.entry("repair", 0.6f), Map.entry("ammo", 0.6f), Map.entry("point_defense", 0.6f),
            Map.entry("kinetic", 0.5f), Map.entry("high_explosive", 0.5f),
            Map.entry("fragmentation", 0.5f), Map.entry("energy_damage", 0.5f),
            Map.entry("ballistic", 0.1f), Map.entry("energy", 0.1f), Map.entry("non_beam_energy", 0.1f), Map.entry("beam", 0.1f),
            Map.entry("missile", 0.1f), Map.entry("strikecraft", 0.1f), Map.entry("phase", 0.1f), Map.entry("shield", 0.1f),
            Map.entry("front_shield", 0.1f), Map.entry("omni_shield", 0.1f), Map.entry("shieldless", 0.1f),
            Map.entry("logistics", 0.15f), Map.entry("fleet_support", 0.2f), Map.entry("d_mods", 0.2f));
    static final float LIGHT_ARMOUR_WEIGHT = 0.3f;
    private static final HullSizeTable HEAVY_ARMOUR = new HullSizeTable(Float.MAX_VALUE, 250f, 600f, 1000f, 1400f, Float.MAX_VALUE);
    private static final HullSizeTable LIGHT_ARMOUR = new HullSizeTable(0f, 150f, 450f, 800f, 1100f, 0f);
    private static final HullSizeTable RANGE_PRIORITY = new HullSizeTable(0f, 1.2f, 1.8f, 2.5f, 3f, 1f);
    private static final HullSizeTable MOBILITY_WEIGHT = new HullSizeTable(0f, 1.6f, 1.2f, 0.8f, 0.5f, 0.8f);
    private static final HullSizeTable PEAK_TIME_WEIGHT = new HullSizeTable(0f, 1.2f, 1f, 0.8f, 0.6f, 0.8f);

    private final Map<String, Float> weightsByTag;
    private final TagWeights focusWeights;

    private NpcRelevance(Map<String, Float> weightsByTag, TagWeights focusWeights) {
        this.weightsByTag = weightsByTag;
        this.focusWeights = focusWeights;
    }

    static NpcRelevance of(ShipProfile profile, Collection<String> permanentHullMods) {
        return of(profile, permanentHullMods, List.of());
    }

    static NpcRelevance of(ShipProfile profile, Collection<String> permanentHullMods, List<Map<String, Float>> focusSources) {
        return of(profile, NpcWeaponShare.presenceOf(profile.weaponKinds()), permanentHullMods, focusSources);
    }

    static NpcRelevance of(ShipProfile profile, NpcWeaponShare weaponShare, Collection<String> permanentHullMods,
                           List<Map<String, Float>> focusSources) {
        Map<String, Float> weightsByTag = new HashMap<>(BASE);
        weaponFocus(weightsByTag, "ballistic", weaponShare.of(WeaponKind.BALLISTIC), PRIMARY_WEAPON_SHARE);
        weaponFocus(weightsByTag, "energy", weaponShare.of(WeaponKind.ENERGY), PRIMARY_WEAPON_SHARE);
        weaponFocus(weightsByTag, "non_beam_energy", weaponShare.of(WeaponKind.NON_BEAM_ENERGY), PRIMARY_WEAPON_SHARE);
        weaponFocus(weightsByTag, "beam", weaponShare.of(WeaponKind.BEAM), PRIMARY_WEAPON_SHARE);
        weaponFocus(weightsByTag, "missile", weaponShare.of(WeaponKind.MISSILE), SECONDARY_MISSILE_SHARE);
        focus(weightsByTag, "strikecraft", profile.fighterBays() > 0);
        focus(weightsByTag, "phase", profile.allowsPhaseNodes() || profile.shieldType() == ShieldType.PHASE);
        boolean shielded = profile.shieldType() == ShieldType.FRONT || profile.shieldType() == ShieldType.OMNI;
        focus(weightsByTag, "shield", shielded);
        focus(weightsByTag, "front_shield", profile.shieldType() == ShieldType.FRONT);
        focus(weightsByTag, "omni_shield", profile.shieldType() == ShieldType.OMNI);
        focus(weightsByTag, "shieldless", !shielded);
        if (shielded) {
            weightsByTag.merge("flux", 1f, Float::sum);
        }
        float rangeWeight = rangeWeight(profile, weaponShare);
        weightsByTag.put("range", rangeWeight);
        weightsByTag.put("long_range", rangeWeight);
        weightsByTag.put("mobility", profile.station() ? STATION_MOBILITY : MOBILITY_WEIGHT.of(profile.hullSize()));
        weightsByTag.put("combat_readiness", PEAK_TIME_WEIGHT.of(profile.hullSize()));
        weightsByTag.merge("flux_pressure", DAMAGE_TYPE_LEAN * weaponShare.of(DamageType.KINETIC), Float::sum);
        weightsByTag.merge("burst", DAMAGE_TYPE_LEAN * weaponShare.of(DamageType.HIGH_EXPLOSIVE), Float::sum);
        boolean phase = profile.allowsPhaseNodes() || profile.shieldType() == ShieldType.PHASE;
        if (!shielded && !phase) {
            focus(weightsByTag, "armour", true);
            weightsByTag.merge("hull", 0.7f, Float::sum);
            weightsByTag.merge("tank", SHIELDLESS_TANK, Float::sum);
        }
        if (heavilyArmoured(profile)) {
            focus(weightsByTag, "armour", true);
            weightsByTag.merge("hull", 0.7f, Float::sum);
            weightsByTag.merge("tank", HEAVY_ARMOUR_TANK, Float::sum);
        } else if (shielded && profile.baseArmor() > 0f && profile.baseArmor() <= LIGHT_ARMOUR.of(profile.hullSize())) {
            weightsByTag.put("armour", LIGHT_ARMOUR_WEIGHT);
        }
        for (SkillType skillType : SkillTree.getAllTypes().values()) {
            if (ownsAny(skillType, permanentHullMods)) {
                for (String tag : skillType.getTags()) {
                    if (ThemeTags.isThemeTag(tag)) {
                        weightsByTag.merge(tag, PERMANENT_HULLMOD_BONUS, Float::sum);
                    }
                }
            }
        }
        return new NpcRelevance(Map.copyOf(weightsByTag), TagWeights.of(focusSources));
    }

    static float rangeWeight(ShipProfile profile, NpcWeaponShare weaponShare) {
        float bayShare = Math.min(1f, profile.fighterBays() / (float) NpcRoleFact.FULL_FIGHTER_BAYS);
        return Math.max(RANGE_FLOOR, RANGE_PRIORITY.of(profile.hullSize()) * weaponShare.gunShare() * (1f - bayShare));
    }

    static boolean heavilyArmoured(ShipProfile profile) {
        return profile.baseArmor() >= HEAVY_ARMOUR.of(profile.hullSize());
    }

    NpcRelevance withRoleFocus(Map<String, Float> roleFocus, float roleShare) {
        Map<String, Float> weightsWithRole = new HashMap<>(weightsByTag);
        Map<String, Float> roleMultipliers = new HashMap<>();
        roleFocus.forEach((tag, weight) -> {
            if (weight > 0f) {
                weightsWithRole.merge(tag, weight * roleShare, Float::sum);
            }
            roleMultipliers.put(tag, Math.max(MIN_ROLE_MULTIPLIER, 1f + ROLE_MULTIPLIER_PER_WEIGHT * weight * roleShare));
        });
        return new NpcRelevance(Map.copyOf(weightsWithRole), focusWeights.with(roleMultipliers));
    }

    TagWeights focusWeights() {
        return focusWeights;
    }

    private static void weaponFocus(Map<String, Float> weightsByTag, String tag, float share, float fullFocusShare) {
        if (share > 0f) {
            weightsByTag.merge(tag, FOCUS * Math.min(1f, share / fullFocusShare), Math::max);
        }
    }

    private static void focus(Map<String, Float> weightsByTag, String tag, boolean focused) {
        if (focused) {
            weightsByTag.put(tag, FOCUS);
        }
    }

    private static boolean ownsAny(SkillType skillType, Collection<String> hullModIds) {
        for (String hullModId : skillType.getOwnHullModIds()) {
            if (hullModIds.contains(hullModId)) {
                return true;
            }
        }
        return false;
    }

    float of(Collection<String> tags) {
        return of(tags, Map.of());
    }

    float of(Collection<String> themeTags, Map<String, Float> npcTags) {
        float shipWeight = shipWeight(themeTags, npcTags);
        if (!focusWeights.hasSources()) {
            return shipWeight;
        }
        Set<String> expandedTags = new HashSet<>(ThemeTags.allWithAncestors(themeTags));
        float penaltyMultiplier = 1f;
        for (Map.Entry<String, Float> npcTag : npcTags.entrySet()) {
            if (npcTag.getValue() > 0f) {
                expandedTags.add(npcTag.getKey());
                continue;
            }
            float wanted = focusWeights.multiplier(Set.of(npcTag.getKey()));
            penaltyMultiplier /= (float) Math.pow(Math.max(1f, wanted), -npcTag.getValue());
        }
        return shipWeight * focusWeights.multiplier(expandedTags) * penaltyMultiplier;
    }

    private float shipWeight(Collection<String> themeTags, Map<String, Float> npcTags) {
        List<Float> tagWeights = new ArrayList<>();
        float penalty = 0f;
        for (String tag : themeTags) {
            Float weight = nearestWeight(tag);
            if (weight != null) {
                tagWeights.add(weight);
            }
        }
        for (Map.Entry<String, Float> npcTag : npcTags.entrySet()) {
            float weight = weightsByTag.getOrDefault(npcTag.getKey(), 0f);
            if (npcTag.getValue() > 0f) {
                tagWeights.add(weight * npcTag.getValue());
            } else {
                penalty -= weight * npcTag.getValue();
            }
        }
        if (tagWeights.isEmpty()) {
            return Math.max(PENALISED_FLOOR, UNTHEMED - penalty);
        }
        float strongest = 0f;
        float total = 0f;
        for (float weight : tagWeights) {
            strongest = Math.max(strongest, weight);
            total += weight;
        }
        return Math.max(PENALISED_FLOOR, strongest + SECONDARY_TAG_SHARE * (total - strongest) - penalty);
    }

    private Float nearestWeight(String tag) {
        for (String tagOrAncestor : ThemeTags.withAncestors(tag)) {
            Float weight = weightsByTag.get(tagOrAncestor);
            if (weight != null) {
                return weight;
            }
        }
        return null;
    }
}
