package exiledsector.effects;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.FleetTypes;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.impl.campaign.ids.Personalities;
import exiledsector.Seeds;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.AllocatedNode;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillDataResolver;
import exiledsector.skills.npc.NpcBuildRequest;
import exiledsector.skills.npc.NpcFactionVolumes;
import exiledsector.skills.npc.NpcFleetDoctrine;
import exiledsector.skills.npc.NpcFocus;
import exiledsector.skills.npc.NpcFreedOp;
import exiledsector.skills.npc.NpcIntegratedNodes;
import exiledsector.skills.npc.NpcHullMods;
import exiledsector.skills.npc.NpcLevelCaps;
import exiledsector.skills.npc.NpcLevelLimit;
import exiledsector.skills.npc.NpcShipSelector;
import exiledsector.skills.npc.NpcStationSubsystem;
import exiledsector.skills.npc.NpcSkillTreeBuilder;
import exiledsector.skills.npc.NpcTreeSize;
import exiledsector.skills.npc.NpcTreeBuild;
import exiledsector.skills.npc.NpcTreeConfig;
import exiledsector.skills.npc.NpcTreeRecords;
import exiledsector.skills.npc.NpcTreeTag;
import exiledsector.skills.npc.NpcWeaponShare;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import exiledsector.items.drop.NpcItems;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.loot.FleetDifficulties;
import exiledsector.loot.FleetFactions;
import exiledsector.loot.FleetLevelRange;
import exiledsector.skills.npc.NpcNodeRange;
import exiledsector.skills.npc.NpcPersonalities;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;

public final class NpcFleetLeveller {

    private static final String CHART_SEED_PREFIX = "chart|";
    private static final String DOCTRINE_SEED_SUFFIX = "doctrine";

    private NpcFleetLeveller() {
    }

    public static void ensure(CampaignFleetAPI npcFleet) {
        if (appliesTo(npcFleet)) {
            new FleetLevelling(npcFleet).levelMembers(() -> true);
        }
    }

    static final class FleetLevelling {

        private final CampaignFleetAPI npcFleet;
        private NpcLevelLimit levelLimit;
        private FleetLevelContext fleetContext;

        FleetLevelling(CampaignFleetAPI npcFleet) {
            this.npcFleet = npcFleet;
        }

        boolean levelMembers(BooleanSupplier mayGenerate) {
            Map<String, String> recordsByMemberId = NpcTreeRecords.of(npcFleet.getMemoryWithoutUpdate());
            boolean complete = true;
            List<FleetMemberAPI> members = npcFleet.getFleetData().getMembersListCopy();
            for (int memberIndex = 0; memberIndex < members.size(); memberIndex++) {
                FleetMemberAPI member = members.get(memberIndex);
                if (isPlayerShip(member)) {
                    recordsByMemberId.remove(member.getId());
                    ShipTreeSync.dropNpcTree(member);
                    continue;
                }
                String memberRecord = recordsByMemberId.get(member.getId());
                if (memberRecord == null) {
                    if (!mayGenerate.getAsBoolean()) {
                        complete = false;
                        continue;
                    }
                    FleetLevelContext context = fleetContext();
                    memberRecord = decide(member, context.chartLevelsFor(member), context, context.randomFor(member, memberIndex));
                    recordsByMemberId.put(member.getId(), memberRecord);
                }
                if (NpcTreeRecords.isLevelled(memberRecord)) {
                    apply(member, memberRecord);
                    if (!NpcLevelCaps.hasTag(member.getVariant())) {
                        NpcLevelCaps.tag(member.getVariant(), levelLimit().capFor(member.isFlagship()));
                        NpcLevelCaps.tagRecovery(member.getVariant(), NpcLevelCaps.keepTreeSetting(npcFleet));
                    }
                }
            }
            return complete;
        }

        private NpcLevelLimit levelLimit() {
            if (levelLimit == null) {
                levelLimit = NpcLevelCaps.limitFor(npcFleet);
            }
            return levelLimit;
        }

        private FleetLevelContext fleetContext() {
            if (fleetContext == null) {
                fleetContext = FleetLevelContext.of(npcFleet, levelLimit());
            }
            return fleetContext;
        }
    }

    static boolean appliesTo(CampaignFleetAPI fleet) {
        return isLevellable(fleet) && NpcTreeConfig.isEnabled();
    }

    static boolean isLevellable(CampaignFleetAPI fleet) {
        return fleet != null && !fleet.isPlayerFleet() && (!isStation(fleet) || NpcTreeConfig.levelsStations())
                && fleet.getContainingLocation() != null && fleet.getFleetData() != null;
    }

    static boolean isStation(CampaignFleetAPI fleet) {
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        return fleet.isStationMode() || memory != null && FleetTypes.BATTLESTATION.equals(memory.getString(MemFlags.MEMORY_KEY_FLEET_TYPE));
    }

    static boolean isPlayerShip(FleetMemberAPI member) {
        return member.getVariant().getPermaMods().contains(SkillTreeHullMod.ID) || ShipSkillDataManager.hasProgress(member.getId());
    }

    static String decide(FleetMemberAPI member, NpcNodeRange memberChartLevels, FleetLevelContext fleetContext, Random random) {
        if (!NpcShipSelector.isCandidate(member) || !NpcShipSelector.isChosen(member, random)) {
            return NpcTreeRecords.NOT_LEVELLED;
        }
        float chartTreeShare = fleetContext.chartTreeShare();
        if (memberChartLevels != null && chartTreeShare < 1f && random.nextFloat() >= chartTreeShare) {
            return NpcTreeRecords.NOT_LEVELLED;
        }
        NpcLevelLimit levelLimit = fleetContext.levelLimit();
        int nodeCount = memberChartLevels != null ? memberChartLevels.roll(random)
                : levelLimit.nodeCount(levelLimit.isFixed() ? levelLimit.rollFixed(random) : NpcTreeSize.roll(fleetContext.playerShipPowers(), random),
                        ShipLevelConfig.maxAllocatedNodesBesidesRoot(), member.isFlagship());
        if (nodeCount <= 0 && memberChartLevels == null && MasterSchematic.required()) {
            return NpcTreeRecords.NOT_LEVELLED;
        }
        ShipProfile shipProfile = ShipProfile.of(member);
        NpcHullMods hullMods = NpcHullMods.of(member.getVariant());
        String designType = designType(member.getHullSpec());
        String factionVolume = fleetContext.factionVolume();
        List<Map<String, Float>> focusSources = new ArrayList<>(NpcFocus.of(fleetContext.fleetFactionId(),
                member.getHullSpec().getShipSystemId(), member.getHullSpec().getShipDefenseId()));
        if (!fleetContext.chartFocus().isEmpty()) {
            focusSources.add(fleetContext.chartFocus());
        }
        NpcBuildRequest request = new NpcBuildRequest(shipProfile, designType, factionVolume, hullMods, NpcFreedOp.of(member, hullMods), nodeCount,
                NpcItems.anchorFor(factionVolume), SkillTypeUnlockStatus.lockedFor(null), member.getHullSpec().getHullId(), focusSources,
                fleetContext.grantedNodeIds())
                .withFleetBuild(NpcWeaponShare.of(member.getVariant()), fleetContext.doctrine().roleBiasFor(member.isFlagship(), random))
                .withPersonality(expectedPersonality(member, shipProfile.automated(), fleetContext.factionAggression(), random));
        NpcTreeBuild treeBuild = NpcSkillTreeBuilder.generate(request, random);
        NpcIntegratedNodes.mark(treeBuild.shipData(), NpcIntegratedNodes.count(member, fleetContext.averageSModsBeforeInflation(), random),
                treeBuild.integrationPriority(), random);
        NpcStationSubsystem.grant(treeBuild.shipData(), member, fleetContext.fleetMemory(), random);
        return NpcTreeTag.encode(treeBuild.shipData(), treeBuild.roleId());
    }

    record FleetLevelContext(MemoryAPI fleetMemory, String chartSeed, String seedPrefix, List<Integer> playerShipPowers,
                             NpcNodeRange chartLevels, float chartTreeShare, NpcLevelLimit levelLimit, String fleetFactionId,
                             String factionVolume, List<String> grantedNodeIds, int averageSModsBeforeInflation, Map<String, Float> chartFocus,
                             NpcFleetDoctrine doctrine, int factionAggression) {

        static FleetLevelContext of(CampaignFleetAPI npcFleet, NpcLevelLimit levelLimit) {
            MemoryAPI fleetMemory = npcFleet.getMemoryWithoutUpdate();
            String fleetFactionId = FleetFactions.realFactionIdOf(npcFleet);
            FleetLevelRange chartRange = FleetDifficulties.levelRange(fleetMemory);
            NpcNodeRange chartLevels = NpcNodeRange.of(chartRange, ShipLevelConfig.maxLevel(), ShipLevelConfig.maxAllocatedNodesBesidesRoot());
            String chartSeed = FleetDifficulties.levelSeed(fleetMemory);
            String seedPrefix = chartSeed != null ? CHART_SEED_PREFIX + chartSeed + "|"
                    : Global.getSector().getSeedString() + "|" + npcFleet.getId() + "|";
            Map<String, Float> chartFocus = FleetDifficulties.npcFocus(fleetMemory);
            int factionAggression = aggressionOf(fleetFactionId);
            return new FleetLevelContext(fleetMemory, chartSeed, seedPrefix, chartLevels != null ? List.of() : PlayerTreePower.current(),
                    chartLevels, chartRange == null || !MasterSchematic.required() ? 1f : chartRange.treeShare(), levelLimit, fleetFactionId,
                    fleetFactionId == null ? null : NpcFactionVolumes.volumeFor(fleetFactionId), FleetDifficulties.grantedNodeIds(fleetMemory),
                    NpcIntegratedNodes.averageSModsBeforeInflation(npcFleet), chartFocus,
                    doctrineOf(npcFleet, fleetFactionId, chartFocus, FleetDifficulties.commanderIntent(fleetMemory), factionAggression,
                            Seeds.random(seedPrefix + DOCTRINE_SEED_SUFFIX)), factionAggression);
        }

        private static int aggressionOf(String fleetFactionId) {
            FactionAPI faction = fleetFactionId == null ? null : Global.getSector().getFaction(fleetFactionId);
            return faction == null || faction.getDoctrine() == null ? NpcPersonalities.STEADY_AGGRESSION : faction.getDoctrine().getAggression();
        }

        private static NpcFleetDoctrine doctrineOf(CampaignFleetAPI npcFleet, String fleetFactionId, Map<String, Float> chartFocus,
                                                   String commanderIntent, int factionAggression, Random random) {
            FleetMemberAPI flagship = npcFleet.getFlagship();
            List<Map<String, Float>> fleetFocus = new ArrayList<>(NpcFocus.of(fleetFactionId));
            if (!chartFocus.isEmpty()) {
                fleetFocus.add(chartFocus);
            }
            ShipProfile flagshipProfile = flagship == null || flagship.getHullSpec() == null ? null : ShipProfile.of(flagship);
            if (flagshipProfile != null) {
                Map<String, Float> personalityFocus = NpcFocus.ofPersonality(expectedPersonality(flagship, flagshipProfile.automated(), factionAggression, random));
                if (!personalityFocus.isEmpty()) {
                    fleetFocus.add(personalityFocus);
                }
            }
            NpcWeaponShare flagshipWeapons = flagship == null ? NpcWeaponShare.NONE : NpcWeaponShare.of(flagship.getVariant());
            return NpcFleetDoctrine.roll(flagshipProfile, flagshipWeapons, fleetFocus, commanderIntent, random);
        }

        NpcNodeRange chartLevelsFor(FleetMemberAPI member) {
            return chartLevels == null ? null
                    : chartLevels.raisedBy(FleetDifficulties.memberExtraLevels(fleetMemory, member), ShipLevelConfig.maxAllocatedNodesBesidesRoot());
        }

        Random randomFor(FleetMemberAPI member, int memberIndex) {
            String fixedMemberSeed = FleetDifficulties.memberLevelSeed(fleetMemory, member);
            String memberSeedKey = chartSeed != null ? String.valueOf(memberIndex) : member.getId();
            return Seeds.random(fixedMemberSeed != null ? CHART_SEED_PREFIX + fixedMemberSeed : seedPrefix + memberSeedKey);
        }
    }

    static String expectedPersonality(FleetMemberAPI member, boolean automated, int factionAggression, Random random) {
        PersonAPI captain = member.getCaptain();
        if (captain != null && !captain.isDefault() && captain.getPersonalityAPI() != null) {
            return NpcPersonalities.raisedFromTimid(captain.getPersonalityAPI().getId());
        }
        return automated ? Personalities.RECKLESS : NpcPersonalities.forAggression(factionAggression, random);
    }

    static String designType(ShipHullSpecAPI hullSpec) {
        if (hullSpec == null) {
            return null;
        }
        String designType = hullSpec.getManufacturer();
        ShipHullSpecAPI baseHull = hullSpec.getBaseHull();
        if (!NpcSkillTreeBuilder.hasRootFor(designType) && baseHull != null && baseHull != hullSpec) {
            return baseHull.getManufacturer();
        }
        return designType;
    }

    static void apply(FleetMemberAPI member, String treeTag) {
        ShipVariantAPI currentVariant = member.getVariant();
        if (currentVariant.hasHullMod(SkillTreeHullMod.ID) && treeTag.equals(NpcTreeTag.find(currentVariant))) {
            return;
        }
        ShipVariantAPI ownedVariant = ShipTreeSync.ownedVariant(member);
        NpcTreeTag.removeAll(ownedVariant);
        ownedVariant.addTag(treeTag);
        stripConflictingHullMods(ownedVariant, SkillDataResolver.resolve(member, ownedVariant));
        if (!ownedVariant.hasHullMod(SkillTreeHullMod.ID)) {
            ownedVariant.addMod(SkillTreeHullMod.ID);
        }
        ShipTreeSync.syncVariant(member, ownedVariant);
        member.setStatUpdateNeeded(true);
    }

    private static void stripConflictingHullMods(ShipVariantAPI variant, ShipSkillData shipData) {
        Set<String> removableHullModIds = NpcHullMods.of(variant).removable();
        for (AllocatedNode allocated : AllocatedNode.of(shipData)) {
            for (String hullModId : allocated.exclusiveHullModIds()) {
                if (removableHullModIds.contains(hullModId)) {
                    variant.removeMod(hullModId);
                }
            }
        }
    }
}
