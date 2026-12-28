package exiledsector.skills.npc.elite;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import exiledsector.data.WeightedPick;
import exiledsector.effectsource.NpcFleetLeveller;
import exiledsector.skills.npc.grant.NpcGrantAuras;
import exiledsector.skills.npc.grant.NpcGrantOrigin;
import exiledsector.skills.npc.grant.NpcGrantSet;
import exiledsector.skills.npc.grant.NpcGrantWriter;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.npc.grant.NpcShipGrants;
import exiledsector.skills.SkillTreeDomain;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.level.NpcFleetRules;
import exiledsector.skills.npc.level.NpcShipSelector;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.role.NpcFleetDoctrine;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.npc.fleet.NpcFleetSeeds;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

public final class NpcEliteShips {

    public static final NpcGrantOrigin ORIGIN = new NpcGrantOrigin(SkillTreeDomain.ID, "eliteShips", "npcElite.source", false,
            NpcTreeConfig.NPC_TREES_ON);
    public static final float CRITICAL_STRIKE_CHANCE = 15f;
    static final String PICKED_MEMORY_KEY = "$" + ExiledSector.key("npcEliteShipsPicked");
    static final String SEED_PURPOSE = "eliteShips";
    static final String SUPPORT_JOB = "support";
    static final Set<String> AURA_JOBS = Set.of(NpcShipJobs.ANCHOR, NpcShipJobs.LINE, SUPPORT_JOB);
    static final HullSize SMALLEST_AURA_HULL = HullSize.DESTROYER;
    static final int AURA_SHIPS = 1;
    static final int CAPITAL_LED_AURA_SHIPS = 2;
    static final int MIN_AURAS_PER_SHIP = 1;
    static final int MAX_AURAS_PER_SHIP = 3;
    static final int MIN_CRITICAL_STRIKE_SHIPS = 1;
    static final int MAX_CRITICAL_STRIKE_SHIPS = 3;

    static final float GRANTED_RESERVATION_CAP_PERCENT = 35f;
    static final GrantedReservation AURA_ITEM_RESERVATION = (auraHullItemIds, hullSize) ->
            NpcAuraReservation.reservedPercent(auraHullItemIds, List.of(), hullSize);

    record Candidate(String memberId, HullSize hullSize, String jobId, boolean safetyOverrides, boolean pureCarrier) {
    }

    record Picks(Map<String, List<String>> aurasByMemberId, List<String> criticalStrikeMemberIds) {
    }

    @FunctionalInterface
    interface GrantedReservation {
        float percentOf(List<String> auraHullItemIds, HullSize hullSize);
    }

    private NpcEliteShips() {
    }

    public static void pickAtSpawn(CampaignFleetAPI fleet) {
        MemoryAPI fleetMemory = undecidedMemoryOf(fleet);
        if (fleetMemory != null && !settledWithoutPicks(fleet, fleetMemory) && NpcFleetLeveller.buildQualityOf(fleet) == NpcBuildQuality.UNCAPPED) {
            pick(fleet, fleetMemory);
        }
    }

    public static void pickAtLevelling(CampaignFleetAPI fleet, NpcBuildQuality buildQuality) {
        MemoryAPI fleetMemory = undecidedMemoryOf(fleet);
        if (fleetMemory == null || settledWithoutPicks(fleet, fleetMemory)) {
            return;
        }
        if (buildQuality == NpcBuildQuality.UNCAPPED) {
            pick(fleet, fleetMemory);
        } else {
            fleetMemory.set(PICKED_MEMORY_KEY, true);
        }
    }

    private static MemoryAPI undecidedMemoryOf(CampaignFleetAPI fleet) {
        MemoryAPI fleetMemory = fleet == null || fleet.isPlayerFleet() ? null : fleet.getMemoryWithoutUpdate();
        return fleetMemory == null || fleet.getFleetData() == null || fleetMemory.contains(PICKED_MEMORY_KEY) ? null : fleetMemory;
    }

    private static boolean settledWithoutPicks(CampaignFleetAPI fleet, MemoryAPI fleetMemory) {
        if (NpcFleetRules.isChartFleet(fleet) || !NpcTreeRecords.peek(fleetMemory).isEmpty()) {
            fleetMemory.set(PICKED_MEMORY_KEY, true);
            return true;
        }
        return false;
    }

    private static void pick(CampaignFleetAPI fleet, MemoryAPI fleetMemory) {
        fleetMemory.set(PICKED_MEMORY_KEY, true);
        NpcFleetDoctrine doctrine = NpcFleetLeveller.doctrineOf(fleet);
        List<FleetMemberAPI> members = fleet.getFleetData().getMembersListCopy();
        List<Candidate> candidates = new ArrayList<>();
        for (FleetMemberAPI member : members) {
            if (NpcShipSelector.isCandidate(member) && member.getHullSpec() != null) {
                candidates.add(candidateOf(fleet, member, doctrine));
            }
        }
        Map<String, Float> auraWeights = availableAuras(NpcEliteAuraTable.weightsFor(doctrine.doctrineRoleId(),
                NpcElitePlanRecord.planIdOf(fleetMemory)));
        FleetMemberAPI flagship = fleet.getFlagship();
        boolean capitalLed = flagship != null && flagship.getHullSpec() != null && flagship.getHullSpec().getHullSize() == HullSize.CAPITAL_SHIP;
        Picks picks = pick(candidates, capitalLed ? CAPITAL_LED_AURA_SHIPS : AURA_SHIPS, auraWeights, AURA_ITEM_RESERVATION,
                NpcFleetSeeds.fleetRandom(fleet, SEED_PURPOSE));
        write(fleet, picks);
    }

    public static NpcEliteModifiers of(MemoryAPI fleetMemory, String memberId) {
        NpcGrantSet grants = NpcGrants.active(fleetMemory).set(ORIGIN);
        if (grants == null) {
            return NpcEliteModifiers.NONE;
        }
        NpcShipGrants memberGrants = grants.memberGrants(memberId);
        boolean criticalStrikes = memberGrants.effects().getOrDefault(WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_FLAT, 0f) > 0f;
        return memberGrants.auraHullItemIds().isEmpty() && !criticalStrikes ? NpcEliteModifiers.NONE
                : new NpcEliteModifiers(memberGrants.auraHullItemIds(), criticalStrikes);
    }

    private static Candidate candidateOf(CampaignFleetAPI fleet, FleetMemberAPI member, NpcFleetDoctrine doctrine) {
        ShipProfile profile = ShipProfile.of(member);
        NpcHullFrame hullFrame = NpcHullFrame.of(member, profile);
        boolean safetyOverrides = hullFrame.stockSafetyOverrides()
                || member.getVariant().getHullMods().stream().anyMatch(NpcSafetyOverrides::isSafetyOverridesHullMod);
        boolean pureCarrier = NpcBuildIdentity.focusOf(NpcWeaponShare.of(member.getVariant()), hullFrame).frame() == NpcBuildIdentity.Frame.PURE_CARRIER;
        return new Candidate(member.getId(), member.getHullSpec().getHullSize(), NpcShipJobs.jobFor(fleet, member, doctrine), safetyOverrides,
                pureCarrier);
    }

    private static Map<String, Float> availableAuras(Map<String, Float> auraWeights) {
        Map<String, Float> available = new LinkedHashMap<>();
        auraWeights.forEach((hullItemId, weight) -> {
            if (weight > 0f && NpcGrantAuras.available(hullItemId)) {
                available.put(hullItemId, weight);
            }
        });
        return available;
    }

    static Picks pick(List<Candidate> candidates, int auraShipCount, Map<String, Float> auraWeights, GrantedReservation reservation,
                      Random random) {
        List<Candidate> auraCandidates = new ArrayList<>();
        for (Candidate candidate : candidates) {
            if (mayCarryAuras(candidate)) {
                auraCandidates.add(candidate);
            }
        }
        Collections.shuffle(auraCandidates, random);
        auraCandidates.sort(Comparator.comparingInt((Candidate candidate) -> candidate.hullSize().ordinal()).reversed());
        Map<String, List<String>> aurasByMemberId = new LinkedHashMap<>();
        Set<String> fleetAuras = new LinkedHashSet<>();
        for (Candidate auraShip : auraCandidates) {
            if (aurasByMemberId.size() >= auraShipCount || auraWeights.isEmpty()) {
                break;
            }
            List<String> auras = pickAuras(auraWeights, fleetAuras, reservation, auraShip.hullSize(), random);
            if (!auras.isEmpty()) {
                fleetAuras.addAll(auras);
                aurasByMemberId.put(auraShip.memberId(), auras);
            }
        }
        List<String> criticalStrikeCandidates = new ArrayList<>();
        for (Candidate candidate : candidates) {
            if (!candidate.pureCarrier() && !aurasByMemberId.containsKey(candidate.memberId())) {
                criticalStrikeCandidates.add(candidate.memberId());
            }
        }
        Collections.shuffle(criticalStrikeCandidates, random);
        int criticalStrikeShips = between(MIN_CRITICAL_STRIKE_SHIPS, MAX_CRITICAL_STRIKE_SHIPS, random);
        List<String> criticalStrikeMemberIds = List.copyOf(criticalStrikeCandidates.subList(0, Math.min(criticalStrikeShips,
                criticalStrikeCandidates.size())));
        return new Picks(aurasByMemberId, criticalStrikeMemberIds);
    }

    private static boolean mayCarryAuras(Candidate candidate) {
        return candidate.hullSize().ordinal() >= SMALLEST_AURA_HULL.ordinal() && AURA_JOBS.contains(candidate.jobId())
                && !candidate.safetyOverrides();
    }

    private static List<String> pickAuras(Map<String, Float> auraWeights, Set<String> fleetAuras, GrantedReservation reservation,
                                          HullSize hullSize, Random random) {
        int auraCount = between(MIN_AURAS_PER_SHIP, MAX_AURAS_PER_SHIP, random);
        List<String> auras = new ArrayList<>();
        Map<String, Float> unrolled = new LinkedHashMap<>(auraWeights);
        while (auras.size() < auraCount && !unrolled.isEmpty()) {
            Map<String, Float> newToFleet = new LinkedHashMap<>(unrolled);
            newToFleet.keySet().removeAll(fleetAuras);
            String rolled = WeightedPick.pick(newToFleet.isEmpty() ? unrolled : newToFleet, random);
            if (rolled == null) {
                break;
            }
            unrolled.remove(rolled);
            List<String> withRolled = new ArrayList<>(auras);
            withRolled.add(rolled);
            if (reservation.percentOf(withRolled, hullSize) <= GRANTED_RESERVATION_CAP_PERCENT) {
                auras.add(rolled);
            }
        }
        return List.copyOf(auras);
    }

    private static int between(int min, int max, Random random) {
        return min + random.nextInt(max - min + 1);
    }

    private static void write(CampaignFleetAPI fleet, Picks picks) {
        NpcGrantWriter writer = NpcGrants.writer(ORIGIN);
        picks.aurasByMemberId().forEach((memberId, auras) -> auras.forEach(hullItemId -> writer.memberAura(memberId, hullItemId)));
        for (String memberId : picks.criticalStrikeMemberIds()) {
            writer.memberEffects(memberId, Map.of(WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_FLAT, CRITICAL_STRIKE_CHANCE));
        }
        if (!writer.isEmpty()) {
            writer.writeTo(fleet);
        }
    }
}
