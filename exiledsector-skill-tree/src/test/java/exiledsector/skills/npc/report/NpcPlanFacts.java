package exiledsector.skills.npc.report;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.testkit.paper.PaperShip;
import exiledsector.testkit.paper.PaperWeapon;
import exiledsector.testkit.paper.PaperWing;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.StartingRoots;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.testkit.paper.PaperStatSheet;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.officer.NpcOfficerFit;
import exiledsector.skills.npc.officer.NpcOfficerFits;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.npc.scoring.NpcMomentum;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

record NpcPlanFacts(String jobId, String roleId, float deploymentPoints, NpcShipPlan plan, float statAmplification, float statSpill,
                    int takenNodes, int weaponNodes, int servingNodes, float rangeCoherence, Map<String, Float> officerSkills, float officerFit,
                    Set<NpcWeaponFamily> auraFamilies, Set<NpcWeaponFamily> doctrineFamilies, List<PaperWeapon> weapons, List<String> wingIds,
                    List<NodeLine> nodes, NpcSlotBuild slot, int officerLevel, String personalityId) {

    static final NpcPlanFacts NONE = new NpcPlanFacts(null, null, 0f, NpcShipPlan.NONE, Float.NaN, Float.NaN, 0, 0, 0, Float.NaN, Map.of(),
            Float.NaN, Set.of(), Set.of(), List.of(), List.of(), List.of(), null, 0, null);
    static final Map<NpcShipPlan.BonusChannel, String> REFERENCE_WEAPON_IDS = Map.of(NpcShipPlan.BonusChannel.BALLISTIC, "heavymauler",
            NpcShipPlan.BonusChannel.ENERGY, "heavyblaster", NpcShipPlan.BonusChannel.BEAM, "gravitonbeam",
            NpcShipPlan.BonusChannel.MISSILE, "harpoon");
    static final String REFERENCE_WING_ID = "broadsword_wing";
    private static final String AURA_TAG = "aura";
    private static final String DOCTRINE_PREFIX = "doctrine_";
    private static final String AFFINITY_SUFFIX = "_affinity";
    private static final Set<String> GENERAL_WEAPON_KEYS = Set.of("damage", "rate_of_fire");
    private static final Set<NpcWeaponFamily> ALL_WEAPON_FAMILIES = EnumSet.of(NpcWeaponFamily.BALLISTIC, NpcWeaponFamily.NON_BEAM_ENERGY,
            NpcWeaponFamily.BEAM, NpcWeaponFamily.MISSILE);

    record NodeLine(String typeId, SkillTier tier, boolean charged, boolean integrated, Set<NpcWeaponFamily> families) {

        boolean affinity() {
            return typeId.endsWith(AFFINITY_SUFFIX);
        }
    }

    float tagAmplification() {
        return takenNodes == 0 ? Float.NaN : servingNodes / (float) takenNodes;
    }

    float tagSpill() {
        return weaponNodes == 0 ? Float.NaN : (weaponNodes - servingNodes) / (float) weaponNodes;
    }

    static NpcPlanFacts of(FleetMemberAPI member, MemoryAPI fleetMemory, ShipSkillData treeData, PaperStatSheet sheet, PaperShip fullShip,
                           PaperStatSheet.Options fullOptions) {
        PaperStatSheet.Options bareOptions = new PaperStatSheet.Options(false, Map.of());
        PaperShip bareShip = sheet.snapshot(member, fullShip.name(), bareOptions);
        List<NpcShipPlan.Item> planItems = new ArrayList<>();
        List<NpcShipPlan.Item> gainItems = new ArrayList<>();
        for (int index = 0; index < fullShip.weapons().size(); index++) {
            PaperWeapon full = fullShip.weapons().get(index);
            if (!NpcOffence.counts(full)) {
                continue;
            }
            planItems.add(new NpcShipPlan.Item(NpcOffence.familyOf(full), NpcOffence.weight(full), 0f));
            if (index < bareShip.weapons().size()) {
                PaperWeapon bare = bareShip.weapons().get(index);
                gainItems.add(new NpcShipPlan.Item(NpcOffence.familyOf(bare), NpcOffence.weight(bare), NpcOffence.gain(bare, full)));
            }
        }
        List<String> wingIds = new ArrayList<>();
        for (int index = 0; index < fullShip.wings().size(); index++) {
            PaperWing full = fullShip.wings().get(index);
            wingIds.add(full.id());
            planItems.add(new NpcShipPlan.Item(NpcWeaponFamily.STRIKECRAFT, NpcOffence.weight(full), 0f));
            if (index < bareShip.wings().size()) {
                PaperWing bare = bareShip.wings().get(index);
                gainItems.add(new NpcShipPlan.Item(NpcWeaponFamily.STRIKECRAFT, NpcOffence.weight(bare), NpcOffence.gain(bare, full)));
            }
        }
        NpcShipPlan plan = NpcShipPlan.of(planItems);
        float spill = plan.spill(channelGains(sheet, sheet.stats(member, bareOptions), sheet.stats(member, fullOptions)));
        List<NodeLine> nodes = nodeLines(treeData);
        int takenNodes = 0;
        int weaponNodes = 0;
        int servingNodes = 0;
        Set<NpcWeaponFamily> auraFamilies = EnumSet.noneOf(NpcWeaponFamily.class);
        Set<NpcWeaponFamily> doctrineFamilies = EnumSet.noneOf(NpcWeaponFamily.class);
        for (NodeLine node : nodes) {
            if (node.affinity()) {
                continue;
            }
            takenNodes++;
            if (!node.families().isEmpty()) {
                weaponNodes++;
                servingNodes += plan.serves(node.families()) ? 1 : 0;
            }
        }
        if (treeData != null) {
            for (AllocatedNode node : AllocatedNode.of(treeData)) {
                SkillType type = node.effectiveType();
                if (type != null && type.getTags().contains(AURA_TAG)) {
                    auraFamilies.addAll(boostedFamilies(type));
                }
                if (type != null && type.getId().startsWith(DOCTRINE_PREFIX)) {
                    doctrineFamilies.addAll(boostedFamilies(type));
                }
            }
        }
        Map<String, Float> officerSkills = officerSkills(member, fullOptions);
        NpcOfficerFit officerFit = NpcOfficerFits.stored(fleetMemory, member);
        return new NpcPlanFacts(NpcShipJobs.stored(fleetMemory, member), officerFit == null ? null : officerFit.roleId(), fullShip.deploymentPoints(),
                plan, NpcShipPlan.amplification(gainItems), spill, takenNodes, weaponNodes, servingNodes,
                NpcRefitSense.of(fullShip, Map.of()).bandShare(), officerSkills, plan.officerFit(officerSkills.keySet()), auraFamilies,
                doctrineFamilies, fullShip.weapons(), wingIds, nodes, NpcShipSlot.of(member), officerLevel(member), personalityId(member));
    }

    private static Map<NpcShipPlan.BonusChannel, Float> channelGains(PaperStatSheet sheet, MutableShipStatsAPI bareStats, MutableShipStatsAPI fullStats) {
        Map<NpcShipPlan.BonusChannel, Float> gains = new EnumMap<>(NpcShipPlan.BonusChannel.class);
        REFERENCE_WEAPON_IDS.forEach((channel, weaponId) -> {
            PaperWeapon bare = sheet.probeWeapon(weaponId, bareStats);
            PaperWeapon full = sheet.probeWeapon(weaponId, fullStats);
            if (bare != null && full != null) {
                gains.put(channel, NpcOffence.gain(bare, full));
            }
        });
        if (gains.containsKey(NpcShipPlan.BonusChannel.BEAM)) {
            float energyGain = gains.getOrDefault(NpcShipPlan.BonusChannel.ENERGY, 0f);
            gains.put(NpcShipPlan.BonusChannel.BEAM, (1f + gains.get(NpcShipPlan.BonusChannel.BEAM)) / (1f + energyGain) - 1f);
        }
        PaperWing bareWing = sheet.probeWing(REFERENCE_WING_ID, bareStats);
        PaperWing fullWing = sheet.probeWing(REFERENCE_WING_ID, fullStats);
        if (bareWing != null && fullWing != null) {
            gains.put(NpcShipPlan.BonusChannel.STRIKECRAFT, NpcOffence.gain(bareWing, fullWing));
        }
        return gains;
    }

    private static List<NodeLine> nodeLines(ShipSkillData treeData) {
        List<NodeLine> nodes = new ArrayList<>();
        if (treeData == null) {
            return nodes;
        }
        String startingRoot = StartingRoots.resolveId(treeData);
        for (AllocatedNode node : AllocatedNode.of(treeData)) {
            SkillType type = node.effectiveType();
            if (type == null || node.nodeId().equals(startingRoot)) {
                continue;
            }
            nodes.add(new NodeLine(type.getId(), type.getTier(), !treeData.isFreeNode(node.nodeId()), treeData.isIntegrated(node.nodeId()),
                    NpcWeaponFamily.servedBy(NpcMomentum.linkKeys(type))));
        }
        return nodes;
    }

    static Set<NpcWeaponFamily> boostedFamilies(SkillType type) {
        Set<String> keys = NpcMomentum.linkKeys(type);
        Set<NpcWeaponFamily> families = NpcWeaponFamily.servedBy(keys);
        if (families.isEmpty() && keys.stream().anyMatch(GENERAL_WEAPON_KEYS::contains)) {
            families.addAll(ALL_WEAPON_FAMILIES);
        }
        return families;
    }

    private static int officerLevel(FleetMemberAPI member) {
        PersonAPI captain = member.getCaptain();
        return captain == null || captain.isDefault() || captain.getStats() == null ? 0 : captain.getStats().getLevel();
    }

    private static String personalityId(FleetMemberAPI member) {
        PersonAPI captain = member.getCaptain();
        if (captain == null || captain.isDefault()) {
            return member.getPersonalityOverride();
        }
        return captain.getPersonalityAPI() == null ? null : captain.getPersonalityAPI().getId();
    }

    private static Map<String, Float> officerSkills(FleetMemberAPI member, PaperStatSheet.Options fullOptions) {
        PersonAPI captain = member.getCaptain();
        if (captain == null || captain.isDefault()) {
            return Map.of();
        }
        return new LinkedHashMap<>(fullOptions.captainSkills() != null ? fullOptions.captainSkills() : PaperStatSheet.captainSkills(member));
    }
}
