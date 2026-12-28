package exiledsector.skills.npc.elitefleet;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI.ShipTypeHints;
import exiledsector.GameSpecs;
import exiledsector.SectorMemory;
import exiledsector.Seeds;
import exiledsector.data.WeightedPick;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.skills.npc.faction.NpcFactionTech;
import exiledsector.skills.npc.faction.NpcFactionVolumes;
import exiledsector.skills.npc.level.NpcFleetRules;
import exiledsector.skills.npc.plan.NpcBuildPlan;
import exiledsector.skills.npc.plan.NpcBuildPlans;
import exiledsector.skills.npc.plan.NpcBuildaroundFit;
import exiledsector.skills.npc.plan.NpcPlanHull;
import exiledsector.skills.npc.plan.NpcPlanSlot;
import exiledsector.skills.npc.plan.NpcPlanSlotAssignment;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class NpcEliteFleets {

    public static final String DECIDED_SECTOR_MEMORY_KEY = "$exiledSector_npcFleetThemesFromStart";
    public static final String NAME_KEY_PREFIX = "npcElitePlan.name.";
    private static final String FLEET_SEED_SALT = "|npcFleet";
    private static final String ROUTE_SEED_PREFIX = "route|";

    private NpcEliteFleets() {
    }

    public static void decide(CampaignFleetAPI fleet) {
        if (!mayDecide(fleet)) {
            return;
        }
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        boolean elite = NpcFleetRules.isElite(fleet);
        boolean ordinary = NpcFleetIdentity.hasVanillaName(fleet, memory) && !NpcFleetIdentity.hasOwnIdentity(fleet, memory);
        if (!elite && !ordinary) {
            return;
        }
        String factionId = NpcFleetIdentity.planFactionIdOf(fleet);
        long seed = seedFor(fleet);
        NpcElitePlan plan = elite ? pick(factionId, planningFaction(fleet, factionId), Seeds.random(seed)) : null;
        NpcElitePlanRecord.write(memory, seed, plan);
        if (plan == null) {
            return;
        }
        String planName = ordinary ? nameFor(factionId, plan.id()) : null;
        if (planName != null) {
            fleet.setName(planName);
        }
    }

    public static void markDecidedFromStart(SectorAPI sector) {
        SectorMemory.raise(sector, DECIDED_SECTOR_MEMORY_KEY);
    }

    public static void markOlderFleetsDecided(SectorAPI sector) {
        MemoryAPI sectorMemory = sector.getMemoryWithoutUpdate();
        if (sectorMemory.contains(DECIDED_SECTOR_MEMORY_KEY)) {
            return;
        }
        for (LocationAPI location : sector.getAllLocations()) {
            for (CampaignFleetAPI fleet : location.getFleets()) {
                if (mayDecide(fleet)) {
                    NpcElitePlanRecord.write(fleet.getMemoryWithoutUpdate(), seedFor(fleet), null);
                }
            }
        }
        markDecidedFromStart(sector);
    }

    static FactionAPI planningFaction(CampaignFleetAPI fleet, String factionId) {
        FactionAPI sectorFaction = factionId == null ? null : Global.getSector().getFaction(factionId);
        return sectorFaction != null ? sectorFaction : fleet.getFaction();
    }

    public static NpcElitePlan pick(String factionId, FactionAPI faction, Random random) {
        if (factionId == null || faction == null) {
            return null;
        }
        String factionVolume = NpcFactionVolumes.volumeFor(factionId);
        boolean marketFaction = NpcFactionTech.isMarketFaction(factionId);
        List<ShipHullSpecAPI> knownHulls = knownCombatHulls(faction);
        Float factionTechPosition = NpcFactionTech.positionOf(factionId, knownHulls);
        NpcBuildaroundFit.HullCheck hullCheck = NpcBuildaroundFit.forFaction(faction);
        Map<NpcElitePlan, Float> weightByPlan = new LinkedHashMap<>();
        for (NpcElitePlan plan : NpcElitePlans.all()) {
            float weight = plan.weightFor(factionId, factionVolume, marketFaction, factionTechPosition);
            if (weight > 0f && knowsHullsFor(plan, knownHulls, hullCheck)) {
                weightByPlan.put(plan, weight);
            }
        }
        return WeightedPick.pick(weightByPlan, random);
    }

    public static boolean knowsHullsFor(NpcElitePlan plan, List<ShipHullSpecAPI> knownHulls, NpcBuildaroundFit.HullCheck hullCheck) {
        NpcBuildPlan buildPlan = NpcBuildPlans.byId(plan.id());
        if (buildPlan == null) {
            return true;
        }
        Map<String, Float> targetBySlot = NpcPlanSlotAssignment.targetsOf(buildPlan);
        for (NpcPlanSlot slot : buildPlan.slots()) {
            if (!slot.share().optional() && targetBySlot.get(slot.id()) > 0f && knownHulls.stream()
                    .noneMatch(hullSpec -> slotTakes(slot, hullSpec, hullCheck))) {
                return false;
            }
        }
        return true;
    }

    public static boolean slotTakes(NpcPlanSlot slot, ShipHullSpecAPI hullSpec, NpcBuildaroundFit.HullCheck hullCheck) {
        return slot.admits(NpcPlanHull.of(hullSpec)) && slot.takes(buildaround -> hullCheck.meets(buildaround, hullSpec));
    }

    static List<ShipHullSpecAPI> knownCombatHulls(FactionAPI faction) {
        List<ShipHullSpecAPI> knownHulls = new ArrayList<>();
        for (String hullId : faction.getKnownShips()) {
            ShipHullSpecAPI hullSpec = GameSpecs.hullOrNull(hullId);
            if (hullSpec != null && !hullSpec.isCivilianNonCarrier() && !hullSpec.getHints().contains(ShipTypeHints.STATION)) {
                knownHulls.add(hullSpec);
            }
        }
        return knownHulls;
    }

    static boolean mayDecide(CampaignFleetAPI fleet) {
        if (fleet == null || fleet.isPlayerFleet() || fleet.isStationMode() || fleet.getFaction() == null) {
            return false;
        }
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        return memory != null && !NpcElitePlanRecord.isRolled(memory);
    }

    static long seedFor(CampaignFleetAPI fleet) {
        Long routeSeed = NpcFleetRoutes.seedOf(fleet);
        String fleetKey = routeSeed != null ? ROUTE_SEED_PREFIX + routeSeed : fleet.getId();
        return Seeds.random(Global.getSector().getSeedString() + "|" + fleetKey + FLEET_SEED_SALT).nextLong();
    }

    public static String planNameOf(CampaignFleetAPI fleet) {
        String planId = fleet == null ? null : NpcElitePlanRecord.planIdOf(fleet.getMemoryWithoutUpdate());
        return planId == null ? null : nameFor(NpcFleetIdentity.planFactionIdOf(fleet), planId);
    }

    public static String nameFor(String factionId, String planId) {
        return I18n.forGameText(() -> {
            String factionKey = NAME_KEY_PREFIX + planId + "." + factionId;
            if (Translation.has(factionKey)) {
                return Translation.text(factionKey);
            }
            String planKey = NAME_KEY_PREFIX + planId;
            boolean mayUsePlanName = !NpcFleetIdentity.FACTIONS_NAMED_IN_FULL.contains(factionId);
            return mayUsePlanName && Translation.has(planKey) ? Translation.text(planKey) : null;
        });
    }
}
