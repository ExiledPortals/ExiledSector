package exiledsector.effects;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.ShipTrees;
import exiledsector.skills.SkillType;
import exiledsector.skills.npc.flux.NpcFluxBalance;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.scoring.NpcNodeTags;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.npc.weapon.NpcWeaponAxis;
import exiledsector.skills.npc.weapon.NpcWeaponProfile;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.tags.ShipProfile;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

record NpcCohesionFacts(String jobId, List<Set<String>> chargedNodeTags, List<String> wasteReasons, Set<String> loadout, boolean pointDefense,
                        float anchorRange, List<Set<String>> auraNeeds, List<WeaponTags> weapons) {

    static final String BEAM = "beam";
    static final String MISSILE = "missile";
    static final String BALLISTIC = "ballistic";
    static final String ENERGY = "energy";
    static final String STRIKECRAFT = "strikecraft";
    static final String SHIELD = "shield";
    static final String PHASE = "phase";
    static final String AURA = "aura";
    static final NpcCohesionFacts NONE = new NpcCohesionFacts(null, List.of(), List.of(), Set.of(), false, 0f, List.of(), List.of());
    private static final String SHIELD_SHUNT = "shield_shunt";
    private static final String MAKESHIFT_SHIELD = "frontshield";
    private static final String REQUIRED_PREFIX = "req_";
    private static final float STRONG_AXIS = 0.5f;
    private static final Map<String, String> WEAPON_NEEDS = Map.of(BEAM, BEAM, "non_beam_energy", ENERGY, ENERGY, ENERGY, BALLISTIC, BALLISTIC,
            MISSILE, MISSILE);
    private static final Map<String, NpcWeaponAxis> AXIS_TAGS = Map.of("burst", NpcWeaponAxis.BURST, "sustain", NpcWeaponAxis.SUSTAIN,
            "shield_pressure", NpcWeaponAxis.SHIELD_PRESSURE, "armour_cracking", NpcWeaponAxis.ARMOUR_CRACKING, "disable", NpcWeaponAxis.DISABLE);

    record WeaponTags(float mountWeight, boolean antiShip, Set<String> tags) {
    }

    static NpcCohesionFacts of(FleetMemberAPI member, MemoryAPI fleetMemory, ShipSkillData treeData) {
        ShipVariantAPI variant = member.getVariant();
        List<WeaponSpecAPI> fitted = NpcArmamentRules.fittedWeapons(variant);
        Set<String> loadout = loadoutOf(variant, fitted);
        String jobId = NpcShipJobs.stored(fleetMemory, member);
        NpcBuildIdentity focus = NpcBuildIdentity.focusOf(NpcWeaponShare.of(variant), NpcHullFrame.of(member, ShipProfile.of(member)));
        NpcArmamentRules rules = NpcFluxBalance.armamentRulesOf(member, focus.focusFamilies(), jobId);
        List<Set<String>> chargedNodeTags = new ArrayList<>();
        List<String> wasteReasons = new ArrayList<>();
        List<Set<String>> auraNeeds = new ArrayList<>();
        if (treeData != null) {
            String startingRoot = ShipTrees.resolveStartingRootId(treeData);
            for (AllocatedNode node : AllocatedNode.of(treeData)) {
                SkillType type = node.effectiveType();
                if (type == null) {
                    continue;
                }
                Set<String> tags = tagsOf(type);
                if (tags.contains(AURA)) {
                    auraNeeds.add(needsOf(tags).keySet());
                }
                if (treeData.isFreeNode(node.nodeId()) || node.nodeId().equals(startingRoot)) {
                    continue;
                }
                chargedNodeTags.add(tags);
                String waste = wasteOf(needsOf(tags), loadout);
                if (waste != null) {
                    wasteReasons.add(waste);
                }
            }
        }
        List<WeaponTags> weapons = new ArrayList<>();
        fitted.forEach(weapon -> weapons.add(weaponTagsOf(weapon)));
        return new NpcCohesionFacts(jobId, chargedNodeTags, wasteReasons, loadout, fitted.stream().anyMatch(NpcArmamentRules::isPointDefense),
                rules.anchor(fitted), auraNeeds, weapons);
    }

    private static Set<String> tagsOf(SkillType type) {
        Set<String> tags = new TreeSet<>(type.getTags());
        tags.addAll(NpcNodeTags.of(type).keySet());
        tags.add(type.getId());
        return tags;
    }

    static Map<String, Set<String>> needsOf(Set<String> tags) {
        Map<String, Set<String>> needs = new LinkedHashMap<>();
        Set<String> weaponKinds = new TreeSet<>();
        for (String tag : tags) {
            String plain = tag.startsWith(REQUIRED_PREFIX) ? tag.substring(REQUIRED_PREFIX.length()) : tag;
            if (WEAPON_NEEDS.containsKey(plain)) {
                weaponKinds.add(WEAPON_NEEDS.get(plain));
            } else if (plain.equals(STRIKECRAFT) || plain.equals("strikecraft_bays")) {
                needs.put(STRIKECRAFT, Set.of(STRIKECRAFT));
            } else if (plain.equals(SHIELD) || plain.equals("shields")) {
                needs.put(SHIELD, Set.of(SHIELD));
            } else if (plain.equals(PHASE) && !tags.contains("req_non_phase_hull")) {
                needs.put(PHASE, Set.of(PHASE));
            }
        }
        if (tags.contains("shieldless") || tags.contains("req_no_shields")) {
            needs.remove(SHIELD);
        }
        if (!weaponKinds.isEmpty()) {
            needs.put(String.join("/", weaponKinds), weaponKinds);
        }
        return needs;
    }

    static boolean meets(Set<String> loadout, Map<String, Set<String>> needs) {
        return wasteOf(needs, loadout) == null;
    }

    private static String wasteOf(Map<String, Set<String>> needs, Set<String> loadout) {
        for (Map.Entry<String, Set<String>> need : needs.entrySet()) {
            if (need.getValue().stream().noneMatch(loadout::contains)) {
                return need.getKey();
            }
        }
        return null;
    }

    private static Set<String> loadoutOf(ShipVariantAPI variant, List<WeaponSpecAPI> fitted) {
        Set<String> loadout = new TreeSet<>();
        for (WeaponSpecAPI weapon : fitted) {
            if (weapon.getType() == WeaponType.BALLISTIC) {
                loadout.add(BALLISTIC);
            } else if (weapon.getType() == WeaponType.ENERGY) {
                loadout.add(ENERGY);
            } else if (weapon.getType() == WeaponType.MISSILE) {
                loadout.add(MISSILE);
            }
            if (weapon.isBeam()) {
                loadout.add(BEAM);
            }
        }
        if (variant.getHullSpec().getFighterBays() > 0 || !variant.getFittedWings().isEmpty()) {
            loadout.add(STRIKECRAFT);
        }
        ShieldType shieldType = variant.getHullSpec().getShieldType();
        if ((shieldType == ShieldType.FRONT || shieldType == ShieldType.OMNI) && !variant.hasHullMod(SHIELD_SHUNT)
                || variant.hasHullMod(MAKESHIFT_SHIELD)) {
            loadout.add(SHIELD);
        }
        if (shieldType == ShieldType.PHASE) {
            loadout.add(PHASE);
        }
        return loadout;
    }

    private static WeaponTags weaponTagsOf(WeaponSpecAPI weapon) {
        Set<String> tags = new TreeSet<>();
        if (weapon.getType() == WeaponType.BALLISTIC) {
            tags.add(BALLISTIC);
        } else if (weapon.getType() == WeaponType.ENERGY) {
            tags.add(ENERGY);
        } else if (weapon.getType() == WeaponType.MISSILE) {
            tags.add(MISSILE);
        }
        if (weapon.isBeam()) {
            tags.add(BEAM);
        }
        boolean pointDefense = NpcArmamentRules.isPointDefense(weapon);
        if (pointDefense) {
            tags.add("point_defense");
        }
        if (weapon.getAIHints().contains(AIHints.STRIKE)) {
            tags.add("strike");
        }
        if (weapon.getAIHints().contains(AIHints.ANTI_FTR)) {
            tags.add("anti_fighter");
        }
        NpcWeaponProfile profile = NpcWeaponProfiles.of(weapon.getWeaponId());
        if (profile != null) {
            AXIS_TAGS.forEach((tag, axis) -> {
                if (profile.score(axis) >= STRONG_AXIS) {
                    tags.add(tag);
                }
            });
            tags.add(profile.score(NpcWeaponAxis.RANGE) >= STRONG_AXIS ? "long_range" : "short_range");
        }
        return new WeaponTags(NpcWeaponShare.mountWeight(weapon.getSize()), NpcArmamentRules.isAntiShip(weapon), tags);
    }
}
