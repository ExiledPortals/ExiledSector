package exiledsector.skills.npc.audit;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.skills.npc.inflate.NpcFitRoles;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.inflate.NpcTemplateHullMods;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.record.NpcTreeTag;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.npc.fleet.NpcFleetIdentity;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public record NpcAuditedFleet(List<NpcAuditShip> ships, List<String> neededRoleIds) {

    public NpcAuditedFleet {
        ships = List.copyOf(ships);
        neededRoleIds = List.copyOf(neededRoleIds);
    }

    static NpcAuditedFleet of(CampaignFleetAPI fleet, Predicate<FleetMemberAPI> refittable) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        Map<String, String> recordsByMemberId = NpcTreeRecords.peek(fleetMemory);
        List<NpcAuditShip> ships = new ArrayList<>();
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            if (NpcShipJobs.stored(fleetMemory, member) != null && isCombatShip(member)) {
                ships.add(shipOf(fleetMemory, member, recordsByMemberId.get(member.getId()), refittable.test(member)));
            }
        }
        NpcElitePlan elitePlan = NpcElitePlanRecord.planOf(fleetMemory);
        return new NpcAuditedFleet(ships, neededRoleIds(elitePlan == null ? Map.of() : elitePlan.roleWeights(), ships));
    }

    static List<String> neededRoleIds(Map<String, Float> planRoleWeights, List<NpcAuditShip> ships) {
        List<Map.Entry<String, Float>> neededRoles = new ArrayList<>();
        for (Map.Entry<String, Float> roleWeight : planRoleWeights.entrySet()) {
            String roleId = roleWeight.getKey();
            if (roleWeight.getValue() >= NpcElitePlanRoleCheck.NEEDED_ROLE_WEIGHT && ships.stream().anyMatch(ship -> ship.fitFor(roleId) > 0f)) {
                neededRoles.add(roleWeight);
            }
        }
        neededRoles.sort(Map.Entry.<String, Float>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()));
        return neededRoles.stream().map(Map.Entry::getKey).toList();
    }

    NpcAuditedFleet withShip(NpcAuditShip changed) {
        List<NpcAuditShip> changedShips = new ArrayList<>(ships.size());
        for (NpcAuditShip ship : ships) {
            changedShips.add(ship.memberId().equals(changed.memberId()) ? changed : ship);
        }
        return new NpcAuditedFleet(changedShips, neededRoleIds);
    }

    NpcAuditShip ship(String memberId) {
        return ships.stream().filter(ship -> ship.memberId().equals(memberId)).findFirst().orElse(null);
    }

    List<NpcAuditShip> armedShips() {
        return ships.stream().filter(NpcAuditShip::isArmed).toList();
    }

    private static boolean isCombatShip(FleetMemberAPI member) {
        return member.getHullSpec() != null && member.getVariant() != null && !member.isCivilian() && !member.isFighterWing() && !member.isStation()
                && !NpcFleetIdentity.isPlayerShip(member);
    }

    static NpcAuditShip shipOf(MemoryAPI fleetMemory, FleetMemberAPI member, String treeRecord, boolean refittable) {
        ShipProfile profile = ShipProfile.of(member);
        ShipVariantAPI template = NpcTemplateHullMods.templateOf(member);
        NpcWeaponShare templateWeapons = NpcWeaponShare.of(template);
        Map<String, Float> fitByRoleId = new LinkedHashMap<>();
        for (NpcRole role : NpcRoles.all()) {
            fitByRoleId.put(role.id(), role.fitFor(profile, templateWeapons));
        }
        String treeRoleId = NpcTreeRecords.isLevelled(treeRecord) ? NpcTreeTag.roleId(treeRecord) : null;
        String roleId = treeRoleId != null ? treeRoleId : NpcFitRoles.stored(fleetMemory, member);
        boolean safetyOverrides = template != null && template.hasHullMod(HullMods.SAFETYOVERRIDES);
        return new NpcAuditShip(member.getId(), member.getHullSpec().getHullSize(), member.isFlagship(), NpcShipJobs.stored(fleetMemory, member), roleId,
                NpcShipJobs.frameOf(member), NpcAuditArmament.of(member.getVariant()), safetyOverrides, refittable && !member.isFlagship(),
                NpcShipSlot.of(member) != null, fitByRoleId);
    }
}
