package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effects.NpcFleetLeveller;
import exiledsector.loot.FleetFactions;
import exiledsector.skills.npc.faction.NpcVolumeGrants;
import exiledsector.skills.npc.flux.NpcFluxBalance;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.inflate.NpcFitRoles;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.inflate.NpcTemplateHullMods;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.level.NpcLevelCaps;
import exiledsector.skills.npc.officer.NpcOfficers;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class NpcFleetAudit {

    static final String AUDIT_SEED = "audit";
    static final int MAX_REPAIRS = 2;
    static final int MAX_ATTEMPTS = 3;
    static final int MAX_PLANNED_SHIPS = 3;
    static final int MIN_AUDITED_SHIPS = 2;

    public record Step(boolean finished, int attempts, int kept) {
    }

    private NpcFleetAudit() {
    }

    public static boolean isDue(CampaignFleetAPI fleet) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        return fleetMemory != null && !NpcFleetAudits.isAudited(fleetMemory) && fleet.isInflated() && !NpcFleetLeveller.isStation(fleet)
                && fleet.getInflater() instanceof NpcFleetInflater inflater && inflater.fitsThroughWeaponStep(fleet);
    }

    public static Step step(CampaignFleetAPI fleet, boolean mayStartRepairs) {
        return step(fleet, NpcFleetLeveller.buildQualityOf(fleet), mayStartRepairs);
    }

    static Step step(CampaignFleetAPI fleet, NpcBuildQuality quality, boolean mayStartRepairs) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        NpcFleetInflater inflater = (NpcFleetInflater) fleet.getInflater();
        NpcAuditProgress progress = NpcFleetAudits.progressOf(fleetMemory);
        if (progress == null) {
            if (!mayStartRepairs || !isAuditable(fleet, inflater, quality)) {
                return finish(fleetMemory, NpcAuditProgress.START);
            }
            progress = NpcAuditProgress.START;
        }
        if (progress.trial() != null) {
            NpcAuditProgress.Trial trial = progress.trial();
            FleetMemberAPI trialMember = memberWithId(fleet, trial.memberId());
            boolean kept = NpcFleetAuditor.keeps(snapshot(fleet, inflater), trial, trialMember == null ? null : trialMember.getVariant());
            progress = progress.settled(kept);
            if (!kept) {
                NpcFleetAudits.storeProgress(fleetMemory, progress);
                if (undo(fleet, inflater, trial)) {
                    return new Step(false, progress.attempts(), progress.kept());
                }
            }
        }
        if (!mayStartRepairs || progress.kept() >= maxRepairsFor(quality) || progress.attempts() >= MAX_ATTEMPTS) {
            return finish(fleetMemory, progress);
        }
        NpcAuditedFleet audited = snapshot(fleet, inflater);
        Random random = NpcFleetLeveller.fleetRandom(fleet, AUDIT_SEED + progress.attempts());
        NpcAuditRepair repair = nextRepair(fleet, inflater, audited, progress, random);
        if (repair == null) {
            return finish(fleetMemory, progress);
        }
        FleetMemberAPI member = memberWithId(fleet, repair.memberId());
        NpcAuditCheck check = NpcFleetAuditor.check(checkIdOf(repair));
        List<String> swappedSlotIds = repair.weaponIdsBySlot().keySet().stream().sorted().toList();
        List<String> otherFilledSlotIds = NpcAuditWeapons.filledSlotIdsOutside(member.getVariant(), swappedSlotIds);
        progress = progress.started(new NpcAuditProgress.Trial(repair.memberId(), check.id(), check.shortfall(audited),
                NpcFleetAuditor.passingCheckIds(audited), NpcShipJobs.stored(fleetMemory, member), NpcFitRoles.stored(fleetMemory, member),
                swappedSlotIds, otherFilledSlotIds.size(), repair.kind() == NpcAuditRepair.Kind.WEAPONS ? otherFilledSlotIds : List.of()));
        NpcFleetAudits.storeProgress(fleetMemory, progress);
        NpcFleetAudits.storeRepair(fleetMemory, repair);
        if (repair.kind() == NpcAuditRepair.Kind.JOB) {
            NpcShipJobs.store(fleetMemory, member, repair.value());
        } else if (repair.kind() == NpcAuditRepair.Kind.ROLE) {
            swapRole(fleetMemory, member, repair.value());
        }
        rebuild(fleet, inflater, member);
        return new Step(false, progress.attempts(), progress.kept());
    }

    static int maxRepairsFor(NpcBuildQuality quality) {
        return quality == NpcBuildQuality.LOW ? 0 : MAX_REPAIRS;
    }

    static NpcAuditedFleet snapshot(CampaignFleetAPI fleet, NpcFleetInflater inflater) {
        return NpcAuditedFleet.of(fleet, member -> inflater.canRefitAlone(fleet, member));
    }

    private static Step finish(MemoryAPI fleetMemory, NpcAuditProgress progress) {
        NpcFleetAudits.finish(fleetMemory);
        return new Step(true, progress.attempts(), progress.kept());
    }

    private static boolean isAuditable(CampaignFleetAPI fleet, NpcFleetInflater inflater, NpcBuildQuality quality) {
        if (maxRepairsFor(quality) <= 0 || NpcLevelCaps.isChartFleet(fleet) || NpcFleetInflater.everyShipAutomated(fleet)) {
            return false;
        }
        return snapshot(fleet, inflater).ships().size() >= MIN_AUDITED_SHIPS;
    }

    private static NpcAuditRepair nextRepair(CampaignFleetAPI fleet, NpcFleetInflater inflater, NpcAuditedFleet audited, NpcAuditProgress progress,
                                             Random random) {
        List<NpcAuditRepair> candidates = NpcFleetAuditor.candidates(audited, new HashSet<>(progress.triedMemberIds()),
                new HashSet<>(progress.repairedCheckIds()), random);
        int plannedShips = 0;
        for (NpcAuditRepair candidate : candidates) {
            FleetMemberAPI member = memberWithId(fleet, candidate.memberId());
            if (member == null) {
                continue;
            }
            if (candidate.kind() != NpcAuditRepair.Kind.WEAPONS) {
                return candidate;
            }
            if (plannedShips >= MAX_PLANNED_SHIPS) {
                continue;
            }
            plannedShips++;
            Map<String, String> swaps = plan(fleet, inflater, audited, member, NpcFleetAuditor.check(candidate.value()));
            if (!swaps.isEmpty()) {
                return candidate.withSwaps(swaps);
            }
        }
        return null;
    }

    private static Map<String, String> plan(CampaignFleetAPI fleet, NpcFleetInflater inflater, NpcAuditedFleet audited, FleetMemberAPI member,
                                            NpcAuditCheck goal) {
        List<NpcAuditCheck> keptPassing = NpcFleetAuditor.CHECKS.stream().filter(check -> check != goal && !check.fails(audited)).toList();
        NpcBuildIdentity focus = NpcBuildIdentity.focusOf(NpcWeaponShare.of(member.getVariant()), NpcHullFrame.of(member, ShipProfile.of(member)));
        NpcAuditSwapPlanner.ShipToPlan ship = new NpcAuditSwapPlanner.ShipToPlan(member.getVariant(), NpcTemplateHullMods.templateOf(member),
                NpcFleetInflater.fitsAsymmetric(fleet, member), focus.focusFamilies(), NpcFleetInflater.ordnanceOf(fleet), inflater.knownWeapons(fleet),
                treeOpOf(fleet.getMemoryWithoutUpdate(), member),
                NpcFluxBalance.armamentRulesOf(member, focus.focusFamilies(), NpcShipJobs.stored(fleet.getMemoryWithoutUpdate(), member)));
        return NpcAuditSwapPlanner.plan(audited, member.getId(), goal, keptPassing, ship);
    }

    private static int treeOpOf(MemoryAPI fleetMemory, FleetMemberAPI member) {
        String treeRecord = NpcTreeRecords.peek(fleetMemory).get(member.getId());
        return NpcTreeRecords.isLevelled(treeRecord) ? NpcFleetLeveller.treeOpOf(member, treeRecord) : 0;
    }

    private static String checkIdOf(NpcAuditRepair repair) {
        return switch (repair.kind()) {
            case WEAPONS -> repair.value();
            case JOB -> NpcPointDefenseCheck.ID;
            case ROLE -> NpcThemeRoleCheck.ID;
        };
    }

    private static boolean undo(CampaignFleetAPI fleet, NpcFleetInflater inflater, NpcAuditProgress.Trial trial) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        NpcFleetAudits.forgetRepair(fleetMemory, trial.memberId());
        FleetMemberAPI member = memberWithId(fleet, trial.memberId());
        if (member == null) {
            return false;
        }
        if (trial.previousJobId() != null) {
            NpcShipJobs.store(fleetMemory, member, trial.previousJobId());
        }
        if (trial.previousRoleId() != null) {
            NpcFitRoles.store(fleetMemory, member, trial.previousRoleId());
        }
        rebuild(fleet, inflater, member);
        return true;
    }

    private static void rebuild(CampaignFleetAPI fleet, NpcFleetInflater inflater, FleetMemberAPI member) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        NpcTreeRecords.of(fleetMemory).remove(member.getId());
        NpcFluxBalance.forgetBalance(fleet, member);
        NpcOfficers.forgetFit(fleet, member);
        NpcVolumeGrants.record(fleet, member.getId(), NpcVolumeGrants.volumeOf(FleetFactions.realFactionIdOf(fleet)), List.of());
        inflater.refit(fleet, member);
    }

    private static void swapRole(MemoryAPI fleetMemory, FleetMemberAPI member, String fitRoleId) {
        NpcFitRoles.store(fleetMemory, member, fitRoleId);
        NpcRole role = NpcRoles.byId(fitRoleId);
        String roleJobId = role == null ? null : role.jobId();
        String currentJobId = NpcShipJobs.stored(fleetMemory, member);
        if (roleJobId != null && currentJobId != null && !NpcShipJobs.FLEET_PLACE_JOBS.contains(currentJobId)
                && !NpcShipJobs.FLEET_PLACE_JOBS.contains(roleJobId)) {
            NpcShipJobs.store(fleetMemory, member, roleJobId);
        }
    }

    private static FleetMemberAPI memberWithId(CampaignFleetAPI fleet, String memberId) {
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            if (member.getId().equals(memberId)) {
                return member;
            }
        }
        return null;
    }
}
