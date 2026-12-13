package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.data.WeightedPick;
import exiledsector.skills.npc.role.NpcFleetDoctrine;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

public final class NpcFitRoles {

    public static final String MEMORY_KEY = "$exiledSector_npcFitRoles";
    static final float TREE_LEAN = 3f;
    private static final float UNBIASED = 1f;

    private NpcFitRoles() {
    }

    public static String choose(ShipProfile templateProfile, NpcWeaponShare templateWeapons, Map<String, Float> doctrineRoleBias, Random random) {
        Map<NpcRole, Float> weightByRole = new LinkedHashMap<>();
        for (NpcRole role : NpcRoles.all()) {
            weightByRole.put(role, role.fitFor(templateProfile, templateWeapons) * doctrineRoleBias.getOrDefault(role.id(), UNBIASED));
        }
        NpcRole fitRole = WeightedPick.pick(weightByRole, random);
        return fitRole == null ? null : fitRole.id();
    }

    public static String roleFor(MemoryAPI fleetMemory, FleetMemberAPI member, ShipProfile templateProfile, NpcWeaponShare templateWeapons,
                                 NpcFleetDoctrine doctrine, Random random) {
        String storedRoleId = stored(fleetMemory, member);
        if (storedRoleId != null) {
            return storedRoleId;
        }
        String fitRoleId = choose(templateProfile, templateWeapons, doctrine.roleBiasFor(member.isFlagship(), random), random);
        if (fitRoleId != null) {
            of(fleetMemory).put(member.getId(), fitRoleId);
        }
        return fitRoleId;
    }

    public static String stored(MemoryAPI fleetMemory, FleetMemberAPI member) {
        Object storedRoles = fleetMemory == null ? null : fleetMemory.get(MEMORY_KEY);
        return storedRoles instanceof Map<?, ?> rolesByMemberId && rolesByMemberId.get(member.getId()) instanceof String roleId ? roleId : null;
    }

    public static Map<String, Float> leanedToward(Map<String, Float> roleBias, String fitRoleId) {
        if (fitRoleId == null) {
            return roleBias;
        }
        Map<String, Float> leaned = new LinkedHashMap<>(roleBias);
        leaned.merge(fitRoleId, TREE_LEAN, (doctrineBias, fitLean) -> doctrineBias * fitLean);
        return leaned;
    }

    // fleet memory is a raw Object store; this key is only ever written as a HashMap<String, String>
    @SuppressWarnings("unchecked")
    private static Map<String, String> of(MemoryAPI fleetMemory) {
        Object storedRoles = fleetMemory.get(MEMORY_KEY);
        if (storedRoles instanceof Map<?, ?>) {
            return (Map<String, String>) storedRoles;
        }
        Map<String, String> rolesByMemberId = new HashMap<>();
        fleetMemory.set(MEMORY_KEY, rolesByMemberId);
        return rolesByMemberId;
    }
}
