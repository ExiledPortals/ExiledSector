package exiledsector.harness;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import exiledsector.effectsource.ShipTreeSync;
import exiledsector.skills.npc.grant.NpcGrantRecord;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.npc.record.NpcTreeTag;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class PlayerFleetTransfer {

    static final int PLAYER_OWNER = 0;

    record MovedShip(FleetMemberAPI member, ShipFitSnapshot builtFit, int builtLevel, Set<String> expectedNodeIds, PlayerTreeAdoption adoption,
                     List<String> unshownGrants, String builtPersonality) {
    }

    record Verdict(JSONObject details, List<String> failures, List<String> notes) {
    }

    private final List<MovedShip> movedShips;
    private final List<String> joinedOfficers;
    private final String flagshipName;
    private final int removedShips;

    private PlayerFleetTransfer(List<MovedShip> movedShips, List<String> joinedOfficers, String flagshipName, int removedShips) {
        this.movedShips = List.copyOf(movedShips);
        this.joinedOfficers = List.copyOf(joinedOfficers);
        this.flagshipName = flagshipName;
        this.removedShips = removedShips;
    }

    static PlayerFleetTransfer move(CampaignFleetAPI npcFleet, CampaignFleetAPI playerFleet) {
        FleetDataAPI playerFleetData = playerFleet.getFleetData();
        List<FleetMemberAPI> previousMembers = playerFleetData.getMembersListCopy();
        FleetMemberAPI npcFlagship = npcFleet.getFlagship();
        PersonAPI npcCommander = npcFleet.getCommander();
        NpcGrantRecord grants = NpcGrants.active(npcFleet.getMemoryWithoutUpdate());
        List<MovedShip> movedShips = new ArrayList<>();
        List<String> joinedOfficers = new ArrayList<>();
        for (FleetMemberAPI member : npcFleet.getFleetData().getMembersListCopy()) {
            movedShips.add(moveShip(npcFleet, member, playerFleetData, grants));
            PersonAPI captain = member.getCaptain();
            if (isOfficer(captain) && captain != npcCommander && !captain.isAICore()) {
                joinOfficer(playerFleetData, captain);
                joinedOfficers.add(captain.getNameString() + " on " + member.getShipName());
            }
        }
        if (npcFlagship != null) {
            AddShipStep.makeFlagship(playerFleet, npcFlagship);
        }
        if (isOfficer(npcCommander) && !npcCommander.isPlayer() && !npcCommander.isAICore()) {
            joinOfficer(playerFleetData, npcCommander);
            joinedOfficers.add(npcCommander.getNameString() + ", the fleet's commander, without a ship");
        }
        for (FleetMemberAPI previous : previousMembers) {
            playerFleetData.removeFleetMember(previous);
        }
        ShipTreeSync.fleetChanged(playerFleet);
        playerFleetData.setSyncNeeded();
        playerFleetData.syncIfNeeded();
        return new PlayerFleetTransfer(movedShips, joinedOfficers, npcFlagship == null ? null : npcFlagship.getShipName(), previousMembers.size());
    }

    private static MovedShip moveShip(CampaignFleetAPI npcFleet, FleetMemberAPI member, FleetDataAPI playerFleetData, NpcGrantRecord grants) {
        ShipFitSnapshot builtFit = ShipFitSnapshot.of(member.getVariant());
        String npcTreeTag = NpcTreeTag.find(member.getVariant());
        List<String> nodeGrantIds = PipelineFleetReport.treeNodeGrantIds(grants, member.getId());
        PlayerTreeAdoption adoption = npcTreeTag == null ? null : PlayerTreeAdoption.of(npcTreeTag, nodeGrantIds);
        List<String> unshownGrants = new ArrayList<>(PipelineFleetReport.unshownGrants(grants, member.getId()));
        if (adoption == null) {
            nodeGrantIds.forEach(nodeId -> unshownGrants.add("node " + nodeId + " on a ship without a tree"));
        } else {
            adoption.skippedGrantIds().forEach(nodeId -> unshownGrants.add("node " + nodeId + " that a player tree can't hold as a grant"));
        }
        PersonAPI captain = member.getCaptain();
        String builtPersonality = isOfficer(captain) ? null : member.getPersonalityOverride();
        npcFleet.getFleetData().removeFleetMember(member);
        playerFleetData.addFleetMember(member);
        member.setOwner(PLAYER_OWNER);
        member.setCaptain(isOfficer(captain) ? captain : null);
        ShipSkillData playerTree = adoption == null ? null : adoption.playerTree();
        if (playerTree != null) {
            ShipSkillDataManager.put(member.getId(), playerTree);
        }
        Set<String> expectedNodeIds = playerTree == null ? Set.of() : new LinkedHashSet<>(playerTree.getAllocatedNodeIds());
        return new MovedShip(member, builtFit, playerTree == null ? 0 : playerTree.getLevel(), expectedNodeIds, adoption, unshownGrants,
                builtPersonality);
    }

    private static void joinOfficer(FleetDataAPI playerFleetData, PersonAPI officer) {
        officer.setFaction(Factions.PLAYER);
        if (playerFleetData.getOfficerData(officer) == null) {
            playerFleetData.addOfficer(officer);
        }
    }

    private static boolean isOfficer(PersonAPI captain) {
        return captain != null && !captain.isDefault();
    }

    Verdict verify() throws JSONException {
        List<String> failures = new ArrayList<>();
        List<String> notes = new ArrayList<>();
        JSONArray shipData = new JSONArray();
        for (MovedShip moved : movedShips) {
            shipData.put(verifyShip(moved, failures, notes));
        }
        JSONObject details = new JSONObject().put("flagship", flagshipName == null ? PipelineFleetReport.NONE : flagshipName)
                .put("officers", new JSONArray(joinedOfficers)).put("removedShips", removedShips).put("ships", shipData);
        return new Verdict(details, failures, notes);
    }

    private static JSONObject verifyShip(MovedShip moved, List<String> failures, List<String> notes) throws JSONException {
        FleetMemberAPI member = moved.member();
        String shipName = member.getShipName();
        List<String> changedFit = ShipFitSnapshot.of(member.getVariant()).differencesFrom(moved.builtFit());
        List<String> unrestored = List.of();
        if (!changedFit.isEmpty()) {
            moved.builtFit().restoreOnto(member.getVariant());
            member.setStatUpdateNeeded(true);
            unrestored = ShipFitSnapshot.of(member.getVariant()).differencesFrom(moved.builtFit());
            if (unrestored.isEmpty()) {
                notes.add(shipName + " had its fit put back after the player fleet sync changed it (" + String.join(", ", changedFit) + ")");
            } else {
                failures.add(shipName + " lost its built fit: " + String.join(", ", unrestored));
            }
        }
        ShipSkillData playerTree = ShipSkillDataManager.find(member.getId());
        List<String> lostNodeIds = new ArrayList<>();
        for (String nodeId : moved.expectedNodeIds()) {
            if (playerTree == null || !playerTree.isAllocated(nodeId)) {
                lostNodeIds.add(nodeId);
            }
        }
        if (!lostNodeIds.isEmpty()) {
            failures.add(shipName + " lost the tree nodes " + lostNodeIds + " in the player fleet sync");
        }
        int level = playerTree == null ? 0 : playerTree.getLevel();
        if (moved.adoption() != null && level != moved.builtLevel()) {
            notes.add(shipName + " is level " + level + " instead of its built level " + moved.builtLevel());
        }
        if (!moved.unshownGrants().isEmpty()) {
            notes.add(shipName + " can't show its NPC grants " + moved.unshownGrants());
        }
        if (moved.builtPersonality() != null && member.getPersonalityOverride() == null) {
            notes.add(shipName + " had no officer and lost its " + moved.builtPersonality() + " personality");
        }
        member.updateStats();
        member.getRepairTracker().setCR(member.getRepairTracker().getMaxCR());
        int unusedOp = member.getVariant().getUnusedOP(Global.getSector().getPlayerStats());
        if (unusedOp < 0) {
            notes.add(shipName + " is " + -unusedOp + " OP over its budget on a player ship");
        }
        PlayerTreeAdoption adoption = moved.adoption();
        return new JSONObject().put("name", shipName).put("level", level).put("treeNodes", moved.expectedNodeIds().size()).put("unusedOp", unusedOp)
                .put("grantsAsTreeNodes", new JSONArray(adoption == null ? List.of() : adoption.grantedNodeIds()))
                .put("grantsNotShown", new JSONArray(moved.unshownGrants()))
                .put("droppedAnchors", new JSONArray(adoption == null ? List.of() : adoption.droppedAnchorIds()))
                .put("fitChangedBySync", new JSONArray(changedFit)).put("fitNotRestored", new JSONArray(unrestored))
                .put("lostTreeNodes", new JSONArray(lostNodeIds)).put("cr", member.getRepairTracker().getCR());
    }
}
