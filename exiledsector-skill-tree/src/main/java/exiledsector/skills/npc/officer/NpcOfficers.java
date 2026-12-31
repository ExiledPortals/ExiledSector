package exiledsector.skills.npc.officer;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.FactionDoctrineAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.characters.ImportantPeopleAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.util.Misc;
import exiledsector.fleet.FleetDifficulties;
import exiledsector.fleet.FleetFactions;
import exiledsector.skills.npc.build.NpcTreeBuild;
import exiledsector.skills.npc.faction.NpcPersonalities;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.elitefleet.NpcFleetIdentity;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.npc.fleet.NpcFleetSeeds;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class NpcOfficers {

    static final String OFFICER_SEED = "officer";
    static final String COMMANDER_SEED = "commander";
    static final String PERSONALITY_SEED = "personality";
    static final List<String> OWN_RULE_FLAGS = List.of(Misc.CAPTAIN_UNREMOVABLE, MemFlags.OFFICER_MAX_LEVEL, MemFlags.OFFICER_MAX_ELITE_SKILLS,
            MemFlags.EXCEPTIONAL_SLEEPER_POD_OFFICER);

    private NpcOfficers() {
    }

    public static void fit(CampaignFleetAPI fleet, FleetMemberAPI member, NpcTreeBuild treeBuild) {
        if (treeBuild == null || treeBuild.identity() == null || member.getHullSpec() == null || ShipProfile.of(member).automated()) {
            return;
        }
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        NpcBuildIdentity identity = treeBuild.identity();
        boolean needsBoldness = NpcCaptainPersonality.needsBoldness(treeBuild);
        String slotPersonality = slotPersonality(member);
        String personality = slotPersonality != null ? slotPersonality : NpcCaptainPersonality.forBuild(basePersonality(fleet, member),
                roleOf(treeBuild.roleId()), NpcShipJobs.stored(fleetMemory, member), identity.band(), needsBoldness);
        NpcOfficerFit fit = NpcOfficerFit.of(identity, treeBuild.roleId(), personality, needsBoldness);
        NpcOfficerFits.store(fleetMemory, member, fit);
        apply(fleet, member, fit);
    }

    private static String slotPersonality(FleetMemberAPI member) {
        NpcSlotBuild slotBuild = NpcShipSlot.of(member);
        return slotBuild == null ? null : slotBuild.buildaround().personalityId();
    }

    static String basePersonality(CampaignFleetAPI fleet, FleetMemberAPI member) {
        int aggression = NpcPersonalities.aggressionOf(fleet, FleetFactions.realFactionIdOf(fleet));
        return NpcPersonalities.forAggression(aggression, NpcFleetSeeds.shipRandom(fleet, member, PERSONALITY_SEED));
    }

    public static void refresh(CampaignFleetAPI fleet, FleetMemberAPI member) {
        NpcOfficerFit fit = NpcOfficerFits.stored(fleet.getMemoryWithoutUpdate(), member);
        if (fit != null) {
            apply(fleet, member, fit);
        }
    }

    public static void forgetPersonality(FleetMemberAPI member) {
        forgetFit(member.getFleetData() == null ? null : member.getFleetData().getFleet(), member);
    }

    public static void forgetFit(CampaignFleetAPI fleet, FleetMemberAPI member) {
        if (member.getPersonalityOverride() != null) {
            member.setPersonalityOverride(null);
        }
        if (fleet != null) {
            NpcOfficerFits.forget(fleet.getMemoryWithoutUpdate(), member);
        }
    }

    private static void apply(CampaignFleetAPI fleet, FleetMemberAPI member, NpcOfficerFit fit) {
        PersonAPI captain = member.getCaptain();
        if (captain == null || captain.isDefault()) {
            if (!Objects.equals(fit.personalityId(), member.getPersonalityOverride())) {
                member.setPersonalityOverride(fit.personalityId());
            }
            return;
        }
        if (fit.fittedFor(captain.getId())) {
            return;
        }
        NpcOfficerFits.store(fleet.getMemoryWithoutUpdate(), member, fit.forOfficer(captain.getId()));
        if (!keepsOwnRules(fleet, member, captain)) {
            fitOfficer(fleet, member, captain, fit);
        }
    }

    private static void fitOfficer(CampaignFleetAPI fleet, FleetMemberAPI member, PersonAPI captain, NpcOfficerFit fit) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        String ownPersonality = captain.getPersonalityAPI() == null ? null : captain.getPersonalityAPI().getId();
        String slotPersonality = slotPersonality(member);
        String personality = slotPersonality != null ? slotPersonality : NpcCaptainPersonality.officerPersonality(ownPersonality, fit.needsBoldness());
        if (!Objects.equals(personality, ownPersonality)) {
            captain.setPersonality(personality);
        }
        NpcElitePlan elitePlan = NpcElitePlanRecord.planOf(fleetMemory);
        FactionDoctrineAPI doctrine = doctrineOf(fleet, member);
        NpcSlotBuild slotBuild = NpcShipSlot.of(member);
        Map<String, Float> fleetSkillWeights = slotBuild != null ? slotBuild.officerSkills() : elitePlan == null ? Map.of() : elitePlan.officerSkills();
        NpcOfficerBuild officerBuild = NpcOfficerBuild.of(fit, roleOf(fit.roleId()), NpcShipJobs.stored(fleetMemory, member), ShipProfile.of(member),
                fleetSkillWeights, skillIds(doctrine == null ? null : doctrine.getOfficerSkills()), slotBuild == null ? List.of() : slotBuild.buildaround().officerSkillIds());
        NpcOfficerSkills.repick(captain.getStats(), officerBuild, NpcFleetSeeds.shipRandom(fleet, member, OFFICER_SEED));
        if (captain == fleet.getCommander()) {
            NpcCommanderSkills.lean(captain.getStats(), elitePlan, skillIds(doctrine == null ? null : doctrine.getCommanderSkills()),
                    NpcFleetSeeds.shipRandom(fleet, member, COMMANDER_SEED));
        }
    }

    static boolean keepsOwnRules(CampaignFleetAPI fleet, FleetMemberAPI member, PersonAPI captain) {
        if (captain.isPlayer() || captain.isAICore() || captain.getStats() == null || isImportant(captain) || hasOwnRuleFlag(captain)
                || FleetDifficulties.keepsOwnOfficer(captain)) {
            return true;
        }
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        boolean commander = captain == fleet.getCommander() || member.isFlagship();
        if (commander && fleetMemory != null && NpcFleetIdentity.keepsItsCommander(fleet, fleetMemory)) {
            return true;
        }
        return NpcOfficerSkills.holdsOtherCombatSkills(captain.getStats());
    }

    private static NpcRole roleOf(String roleId) {
        return roleId == null ? null : NpcRoles.byId(roleId);
    }

    private static boolean isImportant(PersonAPI captain) {
        ImportantPeopleAPI importantPeople = Global.getSector() == null ? null : Global.getSector().getImportantPeople();
        return importantPeople != null && importantPeople.containsPerson(captain);
    }

    private static boolean hasOwnRuleFlag(PersonAPI captain) {
        MemoryAPI captainMemory = captain.getMemoryWithoutUpdate();
        return captainMemory != null && OWN_RULE_FLAGS.stream().anyMatch(captainMemory::contains);
    }

    private static FactionDoctrineAPI doctrineOf(CampaignFleetAPI fleet, FleetMemberAPI member) {
        String factionId = FleetFactions.factionIdOf(member, fleet);
        FactionAPI faction = factionId == null || Global.getSector() == null ? null : Global.getSector().getFaction(factionId);
        return faction == null ? null : faction.getDoctrine();
    }

    private static List<String> skillIds(List<String> doctrineSkillIds) {
        return doctrineSkillIds == null ? List.of() : doctrineSkillIds;
    }
}
