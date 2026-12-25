package exiledsector.charts.anomaly.stormfront;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.ids.ShipRoles;
import exiledsector.PlayerFleet;
import exiledsector.Seeds;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyRun;
import exiledsector.charts.anomaly.debris.DormantFleets;
import exiledsector.charts.loot.ChartFleetLedger;
import exiledsector.fleet.FleetFactions;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

final class RedactedFront {

    static final String FACTION_ID = Factions.REMNANTS;
    static final String JOINED_MEMORY_KEY = "$exiledSector_stormRedactedFrigatesJoined";
    static final String JOINED_TAG = ChartIds.PREFIX + "storm_redacted_frigates_joined";
    static final String SEED_PREFIX = "exiledSector_stormRedactedFrigates_";

    private RedactedFront() {
    }

    static boolean reinforce(AnomalyRun run, CampaignFleetAPI fleet, LocationAPI fightLocation) {
        StormTuning tuning = StormTuning.of(run.run());
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        if (tuning.redactedFrigatesMost() <= 0 || fleet == null || playerFleet == null || fleet == playerFleet || fleet.getFleetData() == null
                || !fleet.isHostileTo(playerFleet) || fightLocation != run.system()) {
            return false;
        }
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        if (fleet.hasTag(JOINED_TAG) || (memory != null && memory.getBoolean(JOINED_MEMORY_KEY))) {
            return false;
        }
        List<String> frigates = frigateVariants(Global.getSector().getFaction(FACTION_ID), Global.getSettings());
        if (frigates.isEmpty()) {
            return false;
        }
        fleet.addTag(JOINED_TAG);
        fleet.inflateIfNeeded();
        Random random = Seeds.random(SEED_PREFIX + run.runId() + "_" + fleet.getId());
        int joining = joiningCount(tuning.redactedFrigatesFewest(), tuning.redactedFrigatesMost(), random);
        Map<FleetMemberAPI, String> factionIdsByMember = recordedFactions(fleet);
        boolean ledgered = memory != null && ChartFleetLedger.recordedOwnStart(memory);
        for (int index = 0; index < joining; index++) {
            FleetMemberAPI frigate = fleet.getFleetData().addFleetMember(frigates.get(random.nextInt(frigates.size())));
            if (frigate != null) {
                DormantFleets.crewWithCore(frigate, run.tier(), 0, FACTION_ID, random);
                factionIdsByMember.put(frigate, FACTION_ID);
                if (ledgered) {
                    ChartFleetLedger.raiseStart(memory, frigate.getFleetPointCost(), frigate.getDeploymentPointsCost());
                }
            }
        }
        FleetFactions.recordMemberFactions(fleet, factionIdsByMember);
        fleet.getFleetData().sort();
        fleet.getFleetData().setSyncNeeded();
        fleet.getFleetData().syncIfNeeded();
        return joining > 0;
    }

    static int joiningCount(int fewest, int most, Random random) {
        int low = Math.max(0, Math.min(fewest, most));
        int high = Math.max(low, most);
        return low + random.nextInt(high - low + 1);
    }

    static List<String> frigateVariants(FactionAPI faction, SettingsAPI settings) {
        Set<String> roleVariants = faction == null ? null : faction.getVariantsForRole(ShipRoles.COMBAT_SMALL);
        List<String> frigates = new ArrayList<>();
        for (String variantId : roleVariants == null ? Set.<String>of() : roleVariants) {
            ShipVariantAPI variant = settings.doesVariantExist(variantId) ? settings.getVariant(variantId) : null;
            if (variant != null && variant.getHullSpec() != null && variant.getHullSpec().getHullSize() == HullSize.FRIGATE) {
                frigates.add(variantId);
            }
        }
        return frigates;
    }

    private static Map<FleetMemberAPI, String> recordedFactions(CampaignFleetAPI fleet) {
        Map<FleetMemberAPI, String> factionIdsByMember = new LinkedHashMap<>();
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            String factionId = FleetFactions.memberFactionIdOf(member, fleet);
            if (factionId != null) {
                factionIdsByMember.put(member, factionId);
            }
        }
        return factionIdsByMember;
    }
}
