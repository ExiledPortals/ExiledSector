package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.role.NpcFleetDoctrine;
import exiledsector.skills.npc.role.NpcRole;
import exiledsector.skills.npc.role.NpcRoles;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.npc.fleet.NpcFleetSeeds;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class NpcShipJobs {

    public static final String MEMORY_KEY = "$exiledSector_npcShipJobs";
    public static final String ANCHOR = "anchor";
    public static final String LINE = "line";
    public static final String ESCORT = "escort";
    public static final String PURE_CARRIER = "pure_carrier";
    public static final String SUPPORT = "support";
    public static final Set<String> FLEET_PLACE_JOBS = Set.of(ANCHOR, ESCORT, PURE_CARRIER);
    static final String JOB_SEED = "job";
    static final float LINE_WEIGHT = 1f;
    static final float DOCTRINE_JOB_WEIGHT = 2f;
    static final HullSize ESCORTED_SIZE = HullSize.CRUISER;
    public static final HullSize LARGEST_ESCORT_SIZE = HullSize.DESTROYER;

    private NpcShipJobs() {
    }

    public static String jobFor(CampaignFleetAPI fleet, FleetMemberAPI member, NpcFleetDoctrine doctrine) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        String storedJobId = stored(fleetMemory, member);
        if (storedJobId != null) {
            return storedJobId;
        }
        List<FleetMemberAPI> fleetMembers = fleet.getFleetData() == null ? List.of(member) : fleet.getFleetData().getMembersListCopy();
        String jobId = assign(member, fleetMembers, frameOf(member), doctrine, NpcFleetSeeds.shipRandom(fleet, member, JOB_SEED));
        if (fleetMemory != null) {
            of(fleetMemory).put(member.getId(), jobId);
        }
        return jobId;
    }

    static String assign(FleetMemberAPI member, List<FleetMemberAPI> fleetMembers, NpcBuildIdentity.Frame frame, NpcFleetDoctrine doctrine,
                         Random random) {
        if (frame == NpcBuildIdentity.Frame.PURE_CARRIER) {
            return PURE_CARRIER;
        }
        HullSize largestSize = largestCombatHullSize(fleetMembers);
        HullSize memberSize = hullSizeOf(member);
        boolean escortedFleet = atLeast(largestSize, ESCORTED_SIZE);
        if (member.isFlagship() || escortedFleet && memberSize == largestSize) {
            return ANCHOR;
        }
        if (escortedFleet && memberSize != null && memberSize.ordinal() <= LARGEST_ESCORT_SIZE.ordinal()) {
            return ESCORT;
        }
        String doctrineJobId = doctrineJobOf(doctrine);
        if (doctrineJobId == null || LINE.equals(doctrineJobId)) {
            return LINE;
        }
        return random.nextFloat() * (LINE_WEIGHT + DOCTRINE_JOB_WEIGHT) < DOCTRINE_JOB_WEIGHT ? doctrineJobId : LINE;
    }

    public static void store(MemoryAPI fleetMemory, FleetMemberAPI member, String jobId) {
        of(fleetMemory).put(member.getId(), jobId);
    }

    public static String stored(MemoryAPI fleetMemory, FleetMemberAPI member) {
        Object storedJobs = fleetMemory == null ? null : fleetMemory.get(MEMORY_KEY);
        return storedJobs instanceof Map<?, ?> jobsByMemberId && jobsByMemberId.get(member.getId()) instanceof String jobId ? jobId : null;
    }

    public static NpcBuildIdentity.Frame frameOf(FleetMemberAPI member) {
        if (member.getHullSpec() == null) {
            return NpcBuildIdentity.Frame.GUNSHIP;
        }
        ShipProfile profile = ShipProfile.of(member);
        return NpcBuildIdentity.focusOf(NpcWeaponShare.of(member.getVariant()), NpcHullFrame.of(member, profile)).frame();
    }

    private static String doctrineJobOf(NpcFleetDoctrine doctrine) {
        NpcRole doctrineRole = doctrine == null || doctrine.doctrineRoleId() == null ? null : NpcRoles.byId(doctrine.doctrineRoleId());
        String jobId = doctrineRole == null ? null : doctrineRole.jobId();
        return PURE_CARRIER.equals(jobId) ? null : jobId;
    }

    private static HullSize largestCombatHullSize(List<FleetMemberAPI> fleetMembers) {
        HullSize largest = null;
        for (FleetMemberAPI fleetMember : fleetMembers) {
            HullSize size = fleetMember.isCivilian() || fleetMember.isFighterWing() ? null : hullSizeOf(fleetMember);
            if (size != null && (largest == null || size.ordinal() > largest.ordinal())) {
                largest = size;
            }
        }
        return largest;
    }

    private static HullSize hullSizeOf(FleetMemberAPI member) {
        return member.getHullSpec() == null ? null : member.getHullSpec().getHullSize();
    }

    private static boolean atLeast(HullSize size, HullSize threshold) {
        return size != null && size.ordinal() >= threshold.ordinal();
    }

    // fleet memory is a raw Object store; this key is only ever written as a HashMap<String, String>
    @SuppressWarnings("unchecked")
    private static Map<String, String> of(MemoryAPI fleetMemory) {
        Object storedJobs = fleetMemory.get(MEMORY_KEY);
        if (storedJobs instanceof Map<?, ?>) {
            return (Map<String, String>) storedJobs;
        }
        Map<String, String> jobsByMemberId = new HashMap<>();
        fleetMemory.set(MEMORY_KEY, jobsByMemberId);
        return jobsByMemberId;
    }
}
