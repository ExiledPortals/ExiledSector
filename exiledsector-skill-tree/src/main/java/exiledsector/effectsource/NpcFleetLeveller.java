package exiledsector.effectsource;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.OwnedVariants;
import exiledsector.compat.VariantsLibCompat;
import exiledsector.skills.allocation.AllocatedNode;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.shiptree.SkillDataResolver;
import exiledsector.skills.npc.audit.NpcFleetAudit;
import exiledsector.skills.npc.build.NpcBuildaroundNeeds;
import exiledsector.skills.npc.build.NpcBuildRequest;
import exiledsector.skills.npc.build.NpcTreeRoots;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.faction.NpcVolumeGrants;
import exiledsector.skills.npc.flux.NpcFluxBalance;
import exiledsector.skills.npc.flux.NpcFluxSettling;
import exiledsector.skills.npc.inflate.NpcFitRoles;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.inflate.NpcInflaterAdoption;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.officer.NpcOfficers;
import exiledsector.skills.npc.plan.NpcBuildaroundFit;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.npc.role.NpcFleetDoctrine;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.npc.elitefleet.NpcEliteFleets;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.record.NpcFixedHullModConflicts;
import exiledsector.skills.npc.record.NpcIntegratedNodes;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcHullMods;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.level.NpcElite;
import exiledsector.skills.npc.level.NpcLevelCaps;
import exiledsector.skills.npc.level.NpcLevelLimit;
import exiledsector.skills.npc.level.NpcShipSelector;
import exiledsector.skills.npc.record.NpcAiSubsystem;
import exiledsector.skills.npc.build.NpcSkillTreeBuilder;
import exiledsector.skills.npc.level.NpcTreeSize;
import exiledsector.skills.npc.build.NpcTreeBuild;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.skills.npc.ship.NpcRoleFact;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcFitFactSurvey;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.progression.ShipLevelConfig;
import exiledsector.skills.progression.SkillNodeOpCost;
import exiledsector.skills.shiptree.ShipTrees;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.unlock.SkillTypeUnlockStatus;
import exiledsector.items.schematic.MasterSchematic;
import exiledsector.fleet.FleetDifficulties;
import exiledsector.fleet.FleetFactions;
import exiledsector.skills.npc.level.NpcNodeRange;
import exiledsector.skills.npc.faction.NpcPersonalities;
import exiledsector.skills.npc.fleet.NpcFleetChecks;
import exiledsector.skills.npc.fleet.NpcFleetSeeds;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

public final class NpcFleetLeveller {

    private static final String DOCTRINE_SEED_SUFFIX = "doctrine";
    static final String VOLUME_GRANT_PURPOSE = "volumeGrants";
    static final int MAX_REJECTED_VOLUME_NOTABLES = 3;
    static final String DOCTRINE_MEMORY_KEY = "$exiledSector_npcDoctrine";
    private static final String NO_DOCTRINE = "";

    private NpcFleetLeveller() {
    }

    public static void ensure(CampaignFleetAPI npcFleet) {
        if (appliesTo(npcFleet)) {
            NpcInflaterAdoption.adopt(npcFleet);
            fitWeaponsIfAwaited(npcFleet);
            new FleetLevelling(npcFleet).levelFittedMembers(() -> true, true);
        }
    }

    public static void levelAsTheSweepWould(CampaignFleetAPI npcFleet) {
        if (appliesTo(npcFleet)) {
            NpcInflaterAdoption.adopt(npcFleet);
            FleetLevelling levelling = new FleetLevelling(npcFleet);
            boolean levelled = false;
            while (!levelled) {
                levelled = levelling.levelMembers(() -> true);
            }
        }
    }

    public static void applyGrownTrees(CampaignFleetAPI npcFleet) {
        if (appliesTo(npcFleet)) {
            new FleetLevelling(npcFleet).levelFittedMembers(() -> false, false);
        }
    }

    public static boolean buildsTreesFor(CampaignFleetAPI fleet) {
        return fleet != null && !fleet.isPlayerFleet() && (!NpcFleetChecks.isStation(fleet) || NpcTreeConfig.levelsStations()) && NpcTreeConfig.isEnabled();
    }

    static boolean waitsForOurFit(CampaignFleetAPI fleet) {
        return fleet.getInflater() instanceof NpcFleetInflater && awaitsWeapons(fleet);
    }

    static boolean awaitsWeapons(CampaignFleetAPI fleet) {
        FactionAPI faction = fleet.getFaction();
        return fleet.getInflater() != null && !fleet.isInflated() && (faction == null || !faction.isNeutralFaction())
                && !VariantsLibCompat.fitsWithoutAutofit(fleet);
    }

    private static void fitWeaponsIfAwaited(CampaignFleetAPI npcFleet) {
        if (awaitsWeapons(npcFleet)) {
            npcFleet.inflateIfNeeded();
        }
    }

    public static NpcFleetDoctrine doctrineOf(CampaignFleetAPI npcFleet) {
        NpcEliteFleets.decide(npcFleet);
        MemoryAPI fleetMemory = npcFleet.getMemoryWithoutUpdate();
        String fleetFactionId = FleetFactions.realFactionIdOf(npcFleet);
        return storedDoctrine(npcFleet, fleetMemory, NpcFleetSeeds.of(npcFleet), fleetFactionId, FleetDifficulties.npcFocus(fleetMemory),
                NpcPersonalities.aggressionOf(npcFleet, fleetFactionId));
    }

    public static NpcBuildQuality buildQualityOf(CampaignFleetAPI npcFleet) {
        NpcEliteFleets.decide(npcFleet);
        return NpcBuildQuality.of(npcFleet);
    }

    // TODO: call NpcFleetSeeds.fleetRandom from skills/npc/plan and remove this once that package is free to edit
    public static Random fleetRandom(CampaignFleetAPI npcFleet, String purpose) {
        return NpcFleetSeeds.fleetRandom(npcFleet, purpose);
    }

    static final class FleetLevelling {

        private final CampaignFleetAPI npcFleet;
        private NpcLevelLimit levelLimit;
        private FleetLevelContext fleetContext;
        private MemberTree growingTree;
        private boolean inflationBlocked;

        FleetLevelling(CampaignFleetAPI npcFleet) {
            this.npcFleet = npcFleet;
        }

        boolean levelMembers(BooleanSupplier mayGenerate) {
            if (!inflationBlocked && waitsForOurFit(npcFleet)) {
                if (!fitMembersWithinBudget((NpcFleetInflater) npcFleet.getInflater(), mayGenerate)) {
                    return false;
                }
                inflationBlocked = !npcFleet.isInflated();
                if (!inflationBlocked) {
                    return false;
                }
            }
            return levelFittedMembers(mayGenerate, false);
        }

        private boolean fitMembersWithinBudget(NpcFleetInflater inflater, BooleanSupplier mayGenerate) {
            while (mayGenerate.getAsBoolean()) {
                if (inflater.fitNextMember(npcFleet)) {
                    return true;
                }
            }
            return false;
        }

        boolean levelFittedMembers(BooleanSupplier mayGenerate, boolean synchronous) {
            while (true) {
                boolean complete = levelEachMember(mayGenerate);
                if (!complete || !NpcFleetAudit.isDue(npcFleet)) {
                    return complete;
                }
                if (!mayGenerate.getAsBoolean()) {
                    return false;
                }
                if (NpcFleetAudit.step(npcFleet, !synchronous).finished()) {
                    return true;
                }
                if (!synchronous) {
                    return false;
                }
            }
        }

        private boolean levelEachMember(BooleanSupplier mayGenerate) {
            Map<String, String> recordsByMemberId = NpcTreeRecords.of(npcFleet.getMemoryWithoutUpdate());
            boolean complete = true;
            List<FleetMemberAPI> members = npcFleet.getFleetData().getMembersListCopy();
            dropStaleGrowingTree(members, recordsByMemberId);
            for (int memberIndex = 0; memberIndex < members.size(); memberIndex++) {
                FleetMemberAPI member = members.get(memberIndex);
                if (NpcFleetChecks.isPlayerShip(member)) {
                    recordsByMemberId.remove(member.getId());
                    ShipTreeSync.dropNpcTree(member);
                    continue;
                }
                String memberRecord = recordsByMemberId.get(member.getId());
                if (memberRecord == null) {
                    memberRecord = growTree(members, memberIndex, mayGenerate);
                    if (memberRecord == null) {
                        complete = false;
                        continue;
                    }
                    recordsByMemberId.put(member.getId(), memberRecord);
                }
                recordsByMemberId.put(member.getId(), applyTreeAndSettleFlux(member, memberRecord));
            }
            return complete;
        }

        private String applyTreeAndSettleFlux(FleetMemberAPI member, String memberRecord) {
            NpcFluxSettling fluxSettling = NpcFluxBalance.settlingFor(npcFleet, member);
            boolean levelled = NpcTreeRecords.isLevelled(memberRecord);
            String appliedRecord = levelled ? apply(npcFleet.getMemoryWithoutUpdate(), member, memberRecord) : memberRecord;
            if (levelled) {
                NpcOfficers.refresh(npcFleet, member);
                if (!NpcLevelCaps.hasTag(member.getVariant())) {
                    NpcLevelCaps.tag(member.getVariant(), levelLimit().capFor(member.isFlagship()));
                    NpcLevelCaps.tagRecovery(member.getVariant(), NpcLevelCaps.keepTreeSetting(npcFleet));
                    NpcLevelCaps.tagElite(member.getVariant(), NpcLevelCaps.eliteShare(npcFleet));
                }
            }
            if (fluxSettling != null) {
                fluxSettling.afterTree(levelled, levelled ? treeOpOf(member, appliedRecord) : 0);
            } else if (levelled) {
                NpcFluxBalance.fitVentsAndCapacitorsAroundTree(npcFleet, member, treeOpOf(member, appliedRecord));
            }
            return appliedRecord;
        }

        private void dropStaleGrowingTree(List<FleetMemberAPI> members, Map<String, String> recordsByMemberId) {
            if (growingTree == null) {
                return;
            }
            FleetMemberAPI growingMember = growingTree.member();
            if (!members.contains(growingMember) || NpcFleetChecks.isPlayerShip(growingMember) || recordsByMemberId.containsKey(growingMember.getId())) {
                growingTree = null;
            }
        }

        private String growTree(List<FleetMemberAPI> members, int memberIndex, BooleanSupplier mayGenerate) {
            FleetMemberAPI member = members.get(memberIndex);
            if (growingTree != null && growingTree.member() != member) {
                return null;
            }
            while (mayGenerate.getAsBoolean()) {
                if (growingTree == null) {
                    FleetLevelContext context = fleetContext();
                    String jobId = NpcShipJobs.jobFor(npcFleet, member, context.doctrine());
                    growingTree = MemberTree.start(member, jobId, context.chartLevelsFor(member), context, context.randomFor(members, memberIndex),
                            NpcFleetSeeds.shipRandom(npcFleet, member, VOLUME_GRANT_PURPOSE));
                } else {
                    growingTree.step();
                }
                if (growingTree.isComplete()) {
                    String memberRecord = growingTree.record();
                    NpcVolumeGrants.record(npcFleet, member.getId(), fleetContext().factionVolume(), growingTree.volumeGrantIds());
                    NpcOfficers.fit(npcFleet, member, growingTree.treeBuild());
                    growingTree = null;
                    return memberRecord;
                }
            }
            return null;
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

    public static int unassessedCount(CampaignFleetAPI npcFleet) {
        if (!appliesTo(npcFleet)) {
            return 0;
        }
        Map<String, String> recordsByMemberId = NpcTreeRecords.peek(npcFleet.getMemoryWithoutUpdate());
        int unassessed = 0;
        for (FleetMemberAPI member : npcFleet.getFleetData().getMembersListCopy()) {
            if (!NpcFleetChecks.isPlayerShip(member) && !recordsByMemberId.containsKey(member.getId())) {
                unassessed++;
            }
        }
        return unassessed;
    }

    static boolean appliesTo(CampaignFleetAPI fleet) {
        return isLevellable(fleet) && NpcTreeConfig.isEnabled();
    }

    static boolean isLevellable(CampaignFleetAPI fleet) {
        return fleet != null && !fleet.isPlayerFleet() && (!NpcFleetChecks.isStation(fleet) || NpcTreeConfig.levelsStations())
                && fleet.getContainingLocation() != null && fleet.getFleetData() != null;
    }

    static final class MemberTree {

        private final FleetMemberAPI member;
        private final FleetLevelContext fleetContext;
        private final Random random;
        private final NpcBuildRequest request;
        private final float levelShare;
        private final Random volumeGrantRandom;
        private final Set<String> rejectedNotableIds = new HashSet<>();
        private NpcSkillTreeBuilder.Growth growth;
        private NpcVolumeGrants.Picks volumeGrantPicks;
        private List<String> volumeGrantIds = List.of();
        private String record;
        private NpcTreeBuild treeBuild;

        private MemberTree(FleetMemberAPI member, FleetLevelContext fleetContext, Random random, NpcBuildRequest request, float levelShare,
                           Random volumeGrantRandom) {
            this.member = member;
            this.fleetContext = fleetContext;
            this.random = random;
            this.request = request;
            this.levelShare = levelShare;
            this.volumeGrantRandom = volumeGrantRandom;
        }

        static MemberTree start(FleetMemberAPI member, String jobId, NpcNodeRange memberChartLevels, FleetLevelContext fleetContext, Random random,
                                Random volumeGrantRandom) {
            float levelShare = fleetContext.levelShareFor(member, memberChartLevels);
            NpcBuildRequest request = requestFor(member, jobId, memberChartLevels, fleetContext, random);
            MemberTree memberTree = new MemberTree(member, fleetContext, random, request, levelShare, volumeGrantRandom);
            if (request == null) {
                NpcBuildRequest grantRequest = grantOnlyRequestFor(member, jobId, fleetContext, random);
                memberTree.volumeGrantIds = memberTree.pickVolumeGrants(grantRequest).nodeIds();
                memberTree.record = NpcTreeRecords.NOT_LEVELLED;
            } else {
                memberTree.growWithVolumeGrants();
            }
            return memberTree;
        }

        private NpcVolumeGrants.Picks pickVolumeGrants(NpcBuildRequest grantRequest) {
            return NpcVolumeGrants.pick(fleetContext.factionVolume(), grantRequest, levelShare, rejectedNotableIds, volumeGrantRandom);
        }

        private void growWithVolumeGrants() {
            volumeGrantPicks = pickVolumeGrants(request);
            growth = NpcSkillTreeBuilder.start(request.withMoreGrants(volumeGrantPicks.nodeIds()), random);
        }

        void step() {
            if (record != null || !growth.step()) {
                return;
            }
            treeBuild = growth.finish();
            ShipSkillData shipData = treeBuild.shipData();
            Set<String> skippedNotableIds = volumeGrantPicks.notablesMissingFrom(shipData::isFleetGranted);
            if (!skippedNotableIds.isEmpty() && rejectedNotableIds.size() < MAX_REJECTED_VOLUME_NOTABLES) {
                rejectedNotableIds.addAll(skippedNotableIds);
                growWithVolumeGrants();
                return;
            }
            volumeGrantIds = volumeGrantPicks.keptIn(shipData::isFleetGranted);
            NpcVolumeGrants.detach(shipData, volumeGrantPicks.nodeIds());
            int integrations = NpcIntegratedNodes.count(member, fleetContext.rolledAverageSMods(), random);
            NpcSlotBuild slotBuild = NpcShipSlot.of(member);
            if (slotBuild != null) {
                List<String> integratedTypeIds = slotBuild.integratedTypeIds(member.getHullSpec());
                integrations = Math.max(integrations, NpcIntegratedNodes.ofTypes(shipData, integratedTypeIds));
            }
            NpcIntegratedNodes.mark(shipData, integrations, treeBuild.integrationPriority(), random);
            NpcAiSubsystem.grant(shipData, member, fleetContext.fleetMemory(), random,
                    slotBuild == null || slotBuild.buildaround() == null ? List.of() : slotBuild.buildaround().nodeTypeIds());
            record = NpcTreeTag.encode(shipData, treeBuild.roleId());
        }

        boolean isComplete() {
            return record != null;
        }

        String record() {
            return record;
        }

        NpcTreeBuild treeBuild() {
            return treeBuild;
        }

        List<String> volumeGrantIds() {
            return volumeGrantIds;
        }

        FleetMemberAPI member() {
            return member;
        }
    }

    private static NpcBuildRequest grantOnlyRequestFor(FleetMemberAPI member, String jobId, FleetLevelContext fleetContext, Random random) {
        if (!NpcShipSelector.isCandidate(member) || fleetContext.factionVolume() == null) {
            return null;
        }
        int maxNodes = NpcElite.nodeCap(ShipLevelConfig.maxAllocatedNodesBesidesRoot(), fleetContext.eliteShare());
        return buildRequest(member, jobId, 0, maxNodes, fleetContext, random);
    }

    private static NpcBuildRequest requestFor(FleetMemberAPI member, String jobId, NpcNodeRange memberChartLevels, FleetLevelContext fleetContext,
                                              Random random) {
        NpcSlotBuild slotBuild = NpcShipSlot.of(member);
        boolean buildaroundShip = slotBuild != null && slotBuild.buildaround() != null;
        if (!NpcShipSelector.isCandidate(member)
                || !NpcShipSelector.isChosen(member, random, NpcElite.otherShipChance(fleetContext.eliteShare())) && !buildaroundShip) {
            return null;
        }
        float chartTreeShare = fleetContext.chartTreeShare();
        if (memberChartLevels != null && chartTreeShare < 1f && random.nextFloat() >= chartTreeShare && !buildaroundShip) {
            return null;
        }
        NpcLevelLimit levelLimit = fleetContext.levelLimit();
        int maxNodes = NpcElite.nodeCap(ShipLevelConfig.maxAllocatedNodesBesidesRoot(), fleetContext.eliteShare());
        int nodeCount = memberChartLevels != null ? NpcElite.chartNodeCount(memberChartLevels.roll(random), fleetContext.eliteShare(), maxNodes, random)
                : levelLimit.nodeCount(levelLimit.isFixed() ? levelLimit.rollFixed(random)
                        : NpcTreeSize.roll(fleetContext.playerShipPowers(), NpcElite.treeSizeRange(fleetContext.eliteShare()), random),
                        maxNodes, member.isFlagship());
        if (buildaroundShip) {
            nodeCount = Math.max(nodeCount, Math.min(maxNodes, NpcBuildaroundFit.nodesNeeded(slotBuild.buildaround(), member.getHullSpec())));
        }
        if (nodeCount <= 0 && memberChartLevels == null && MasterSchematic.required()) {
            return null;
        }
        return buildRequest(member, jobId, nodeCount, maxNodes, fleetContext, random);
    }

    private static NpcBuildRequest buildRequest(FleetMemberAPI member, String jobId, int nodeCount, int maxNodes, FleetLevelContext fleetContext,
                                                Random random) {
        ShipProfile shipProfile = ShipProfile.of(member);
        NpcHullMods hullMods = NpcHullMods.of(member.getVariant());
        NpcSlotBuild slotBuild = NpcShipSlot.of(member);
        String designType = slotBuild == null ? designType(member.getHullSpec()) : slotBuild.rootDesignType(member.getHullSpec());
        List<Map<String, Float>> focusSources = new ArrayList<>(NpcFocus.of(fleetContext.fleetFactionId(),
                member.getHullSpec().getShipSystemId(), member.getHullSpec().getShipDefenseId()));
        if (!fleetContext.chartFocus().isEmpty()) {
            focusSources.add(fleetContext.chartFocus());
        }
        Map<String, Float> fleetFocus = slotBuild != null ? slotBuild.treeFocus() : NpcElitePlanRecord.treeFocusOf(fleetContext.fleetMemory());
        if (!fleetFocus.isEmpty()) {
            focusSources.add(fleetFocus);
        }
        NpcWeaponShare fittedWeaponShare = NpcFitFactSurvey.shareOf(member.getVariant());
        NpcBuildRequest request = new NpcBuildRequest(shipProfile, designType, hullMods, NpcFreedOp.of(member, hullMods, maxNodes), nodeCount,
                SkillTypeUnlockStatus.lockedFor(null), member.getHullSpec().getHullId(), focusSources, fleetContext.grantedNodeIds())
                .withFleetBuild(fittedWeaponShare, fleetContext.doctrine().roleBiasFor(member.isFlagship(), random))
                .withShipFit(NpcFitRoles.stored(fleetContext.fleetMemory(), member), jobId)
                .withPersonality(NpcPersonalities.expectedPersonality(member, shipProfile.automated(), fleetContext.factionAggression(), random))
                .withHullFrame(NpcHullFrame.of(member, shipProfile))
                .withFittedWeapons(NpcWeaponProfiles.fittedWeaponIds(member.getVariant()), fleetContext.buildQuality())
                .withEliteModifiers(NpcEliteShips.of(fleetContext.fleetMemory(), member.getId()));
        if (slotBuild == null) {
            return request;
        }
        Predicate<NpcRoleFact> shipHolds = fact -> fact.valueFor(shipProfile, fittedWeaponShare) > 0f;
        NpcBuildRequest slotRequest = request.withSlotDecidingSafetyOverrides()
                .withBuildaroundNeeds(new NpcBuildaroundNeeds(slotBuild.rolledTypeIds(member.getHullSpec(), shipHolds, random),
                        slotBuild.integratedTypeIds(member.getHullSpec()), slotBuild.affinityTag(), slotBuild.alternativeTypeIdsByTypeId(member.getHullSpec()),
                        slotBuild.rolledOptionalTypeIds(member.getHullSpec(), shipHolds, random)));
        return slotBuild.personalityId() == null ? slotRequest : slotRequest.withPersonality(slotBuild.personalityId());
    }

    static NpcFleetDoctrine storedDoctrine(CampaignFleetAPI npcFleet, MemoryAPI fleetMemory, NpcFleetSeeds seeds, String fleetFactionId,
                                           Map<String, Float> chartFocus, int factionAggression) {
        if (fleetMemory.contains(DOCTRINE_MEMORY_KEY)) {
            String doctrineRoleId = fleetMemory.getString(DOCTRINE_MEMORY_KEY);
            return doctrineRoleId == null || doctrineRoleId.isEmpty() ? NpcFleetDoctrine.NONE : new NpcFleetDoctrine(doctrineRoleId);
        }
        NpcFleetDoctrine doctrine = rollDoctrine(npcFleet, fleetFactionId, chartFocus, FleetDifficulties.commanderIntent(fleetMemory),
                factionAggression, seeds.random(DOCTRINE_SEED_SUFFIX));
        fleetMemory.set(DOCTRINE_MEMORY_KEY, doctrine.doctrineRoleId() == null ? NO_DOCTRINE : doctrine.doctrineRoleId());
        return doctrine;
    }

    private static NpcFleetDoctrine rollDoctrine(CampaignFleetAPI npcFleet, String fleetFactionId, Map<String, Float> chartFocus,
                                                 String commanderIntent, int factionAggression, Random random) {
        FleetMemberAPI flagship = npcFleet.getFlagship();
        List<Map<String, Float>> fleetFocus = new ArrayList<>(NpcFocus.of(fleetFactionId));
        if (!chartFocus.isEmpty()) {
            fleetFocus.add(chartFocus);
        }
        ShipProfile flagshipProfile = flagship == null || flagship.getHullSpec() == null ? null : ShipProfile.of(flagship);
        if (flagshipProfile != null) {
            String flagshipPersonality = NpcPersonalities.expectedPersonality(flagship, flagshipProfile.automated(), factionAggression, random);
            Map<String, Float> personalityFocus = NpcFocus.ofPersonality(flagshipPersonality);
            if (!personalityFocus.isEmpty()) {
                fleetFocus.add(personalityFocus);
            }
        }
        NpcWeaponShare flagshipWeapons = flagship == null ? NpcWeaponShare.NONE : NpcWeaponShare.of(flagship.getVariant());
        return NpcFleetDoctrine.roll(flagshipProfile, flagshipWeapons, fleetFocus, commanderIntent, NpcElitePlanRecord.roleWeightsOf(npcFleet), random);
    }

    public static String designType(ShipHullSpecAPI hullSpec) {
        if (hullSpec == null) {
            return null;
        }
        String designType = hullSpec.getManufacturer();
        ShipHullSpecAPI baseHull = hullSpec.getBaseHull();
        if (!NpcTreeRoots.hasRootFor(designType) && baseHull != null && baseHull != hullSpec) {
            return baseHull.getManufacturer();
        }
        return designType;
    }

    public static int treeOpOf(FleetMemberAPI member, String treeTag) {
        ShipSkillData tree = NpcTreeTag.decode(treeTag);
        return tree == null || member.getHullSpec() == null ? 0 : ShipTrees.getSpentOp(tree, SkillNodeOpCost.perNode(member.getHullSpec()));
    }

    static String apply(MemoryAPI fleetMemory, FleetMemberAPI member, String treeTag) {
        ShipVariantAPI currentVariant = member.getVariant();
        if (currentVariant.hasHullMod(SkillTreeHullMod.ID) && treeTag.equals(NpcTreeTag.find(currentVariant))) {
            return treeTag;
        }
        ShipVariantAPI ownedVariant = OwnedVariants.of(member);
        String appliedTag = NpcFixedHullModConflicts.release(treeTag, NpcHullMods.of(ownedVariant).permanent());
        NpcTreeTag.removeAll(ownedVariant);
        ownedVariant.addTag(appliedTag);
        stripConflictingHullMods(ownedVariant, SkillDataResolver.resolve(member, ownedVariant));
        stripImpossibleSafetyOverrides(fleetMemory, member, ownedVariant);
        if (!ownedVariant.hasHullMod(SkillTreeHullMod.ID)) {
            ownedVariant.addMod(SkillTreeHullMod.ID);
        }
        ShipTreeSync.syncVariant(member, ownedVariant);
        member.setStatUpdateNeeded(true);
        return appliedTag;
    }

    private static void stripImpossibleSafetyOverrides(MemoryAPI fleetMemory, FleetMemberAPI member, ShipVariantAPI variant) {
        if (!variant.hasHullMod(HullMods.SAFETYOVERRIDES) || !NpcHullMods.of(variant).removable().contains(HullMods.SAFETYOVERRIDES)) {
            return;
        }
        if (!NpcSafetyOverrides.possibleOn(fleetMemory, member)) {
            variant.removeMod(HullMods.SAFETYOVERRIDES);
        }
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
