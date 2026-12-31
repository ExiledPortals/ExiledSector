package exiledsector.skills.npc.elite;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import exiledsector.data.WeightedPick;
import exiledsector.skills.SkillTreeDomain;
import exiledsector.skills.npc.elitefleet.NpcElitePlan;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.npc.fleet.NpcFleetSeeds;
import exiledsector.skills.npc.grant.NpcGrantAuras;
import exiledsector.skills.npc.grant.NpcGrantOrigin;
import exiledsector.skills.npc.grant.NpcGrantSet;
import exiledsector.skills.npc.grant.NpcGrantWriter;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.npc.grant.NpcShipGrants;
import exiledsector.skills.npc.level.NpcTreeConfig;
import exiledsector.skills.npc.plan.NpcAuraRule;
import exiledsector.skills.npc.plan.NpcBuildaround;
import exiledsector.skills.npc.plan.NpcFleetPlan;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

public final class NpcEliteShips {

    public static final NpcGrantOrigin ORIGIN = new NpcGrantOrigin(SkillTreeDomain.ID, "eliteShips", "npcElite.source", false,
            NpcTreeConfig.NPC_TREES_ON);
    static final String PICKED_MEMORY_KEY = "$" + ExiledSector.key("npcEliteShipsPicked");
    static final String SEED_PURPOSE = "eliteShips";

    static final float GRANTED_RESERVATION_CAP_PERCENT = 35f;
    static final GrantedReservation AURA_ITEM_RESERVATION = (auraHullItemIds, hullSize) ->
            NpcAuraReservation.reservedPercent(auraHullItemIds, List.of(), hullSize);

    record AuraCandidate(String memberId, HullSize hullSize, NpcBuildaround buildaround) {
    }

    @FunctionalInterface
    interface GrantedReservation {
        float percentOf(List<String> auraHullItemIds, HullSize hullSize);
    }

    private NpcEliteShips() {
    }

    public static void pickBeforeFitting(CampaignFleetAPI fleet) {
        MemoryAPI fleetMemory = undecidedMemoryOf(fleet);
        if (fleetMemory != null && NpcElitePlanRecord.planOf(fleet) != null) {
            pick(fleet, fleetMemory);
        }
    }

    public static void pickAtLevelling(CampaignFleetAPI fleet) {
        MemoryAPI fleetMemory = undecidedMemoryOf(fleet);
        if (fleetMemory != null) {
            pick(fleet, fleetMemory);
        }
    }

    private static MemoryAPI undecidedMemoryOf(CampaignFleetAPI fleet) {
        MemoryAPI fleetMemory = fleet == null || fleet.isPlayerFleet() ? null : fleet.getMemoryWithoutUpdate();
        return fleetMemory == null || fleet.getFleetData() == null || fleetMemory.contains(PICKED_MEMORY_KEY) ? null : fleetMemory;
    }

    private static void pick(CampaignFleetAPI fleet, MemoryAPI fleetMemory) {
        fleetMemory.set(PICKED_MEMORY_KEY, true);
        NpcElitePlan elitePlan = NpcElitePlanRecord.planOf(fleet);
        if (elitePlan == null || !NpcTreeRecords.peek(fleetMemory).isEmpty()) {
            return;
        }
        NpcFleetPlan fleetPlan = NpcFleetPlan.of(fleet);
        List<FleetMemberAPI> members = fleet.getFleetData().getMembersListCopy();
        Map<String, List<String>> otherAurasByMemberId = aurasByMemberId(fleetMemory);
        otherAurasByMemberId.keySet().retainAll(members.stream().map(FleetMemberAPI::getId).toList());
        NpcGrantWriter writer = NpcGrants.writer(ORIGIN);
        List<AuraCandidate> auraCandidates = new ArrayList<>();
        for (FleetMemberAPI member : members) {
            NpcSlotBuild slotBuild = fleetPlan.slotFor(member);
            if (slotBuild == null) {
                continue;
            }
            NpcShipSlot.remember(fleetMemory, member, fleetPlan.planIdFor(member), slotBuild);
            NpcBuildaround buildaround = slotBuild.buildaround();
            if (buildaround.criticalStrikeChance() > 0f) {
                writer.memberEffects(member.getId(), Map.of(WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_FLAT, buildaround.criticalStrikeChance()));
            }
            if (buildaround.auraRule().grantsAuras() && !otherAurasByMemberId.containsKey(member.getId())) {
                auraCandidates.add(new AuraCandidate(member.getId(), member.getHullSpec().getHullSize(), buildaround));
            }
        }
        Set<String> fleetAuras = new LinkedHashSet<>();
        otherAurasByMemberId.values().forEach(fleetAuras::addAll);
        pickAuras(auraCandidates, elitePlan.auraWeights(), fleetAuras, NpcGrantAuras::available, AURA_ITEM_RESERVATION,
                NpcFleetSeeds.fleetRandom(fleet, SEED_PURPOSE))
                .forEach((memberId, auras) -> auras.forEach(hullItemId -> writer.memberAura(memberId, hullItemId)));
        if (!writer.isEmpty()) {
            writer.writeTo(fleet);
        }
    }

    private static Map<String, List<String>> aurasByMemberId(MemoryAPI fleetMemory) {
        Map<String, List<String>> aurasByMemberId = new LinkedHashMap<>();
        for (NpcGrantSet grants : NpcGrants.active(fleetMemory).sets()) {
            grants.byMemberId().forEach((memberId, shipGrants) -> {
                if (!shipGrants.auraHullItemIds().isEmpty()) {
                    aurasByMemberId.computeIfAbsent(memberId, id -> new ArrayList<>()).addAll(shipGrants.auraHullItemIds());
                }
            });
        }
        return aurasByMemberId;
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

    static Map<String, List<String>> pickAuras(Collection<AuraCandidate> candidates, Map<String, Float> elitePlanAuraWeights,
                                               Set<String> aurasAlreadyInFleet, Predicate<String> auraAvailable, GrantedReservation reservation,
                                               Random random) {
        Map<String, List<AuraCandidate>> candidatesByBuildaround = new TreeMap<>();
        for (AuraCandidate candidate : candidates) {
            candidatesByBuildaround.computeIfAbsent(candidate.buildaround().id(), id -> new ArrayList<>()).add(candidate);
        }
        Set<String> fleetAuras = new LinkedHashSet<>(aurasAlreadyInFleet);
        Map<String, List<String>> aurasByMemberId = new LinkedHashMap<>();
        for (List<AuraCandidate> buildaroundShips : candidatesByBuildaround.values()) {
            NpcAuraRule auraRule = buildaroundShips.get(0).buildaround().auraRule();
            Map<String, Float> auraWeights = new LinkedHashMap<>(auraRule.weightsOr(elitePlanAuraWeights));
            auraWeights.keySet().removeIf(hullItemId -> auraWeights.get(hullItemId) <= 0f || !auraAvailable.test(hullItemId));
            Collections.shuffle(buildaroundShips, random);
            buildaroundShips.sort(Comparator.comparingInt((AuraCandidate candidate) -> candidate.hullSize().ordinal()).reversed());
            for (AuraCandidate auraShip : buildaroundShips.subList(0, Math.min(auraRule.shipCount(), buildaroundShips.size()))) {
                List<String> auras = rollAuras(auraRule.auraCount(), auraWeights, fleetAuras, reservation, auraShip.hullSize(), random);
                if (!auras.isEmpty()) {
                    fleetAuras.addAll(auras);
                    aurasByMemberId.put(auraShip.memberId(), auras);
                }
            }
        }
        return aurasByMemberId;
    }

    private static List<String> rollAuras(int auraCount, Map<String, Float> auraWeights, Set<String> fleetAuras, GrantedReservation reservation,
                                          HullSize hullSize, Random random) {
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
}
