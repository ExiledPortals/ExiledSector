package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.GameSpecs;
import exiledsector.skills.npc.identity.NpcConvertedHangar;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.splash.NpcSplashRates;
import exiledsector.skills.npc.splash.NpcWingSplashPool;
import exiledsector.skills.npc.splash.NpcWingSplashes;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.npc.fleet.NpcFleetSeeds;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;

final class NpcShipWingSplashes {

    static final String WING_SPLASH_SEED = "wingSplash";

    private final CampaignFleetAPI fleet;
    private final NpcBuildQuality buildQuality;
    private final NpcOrdnance ordnance;

    private record Bay(ShipVariantAPI variant, int bayIndex, FighterWingSpecAPI fitted, boolean automatedShip) {
    }

    NpcShipWingSplashes(CampaignFleetAPI fleet, NpcBuildQuality buildQuality, NpcOrdnance ordnance) {
        this.fleet = fleet;
        this.buildQuality = buildQuality;
        this.ordnance = ordnance;
    }

    void place(Collection<FleetMemberAPI> fittedMembers, FactionAPI paletteFaction, float fleetQuality, DefaultFleetInflaterParams params) {
        if (fittedMembers.isEmpty() || paletteFaction == null) {
            return;
        }
        NpcSplashRates.Rate rate = NpcSplashRates.of(NpcShipSplashes.fleetToSplash(fleet, buildQuality, fleetQuality, params));
        if (rate.shipChance() <= 0f) {
            return;
        }
        List<FighterWingSpecAPI> candidates = NpcWingSplashPool.forFaction(paletteFaction, params == null ? null : params.timestamp);
        if (candidates.isEmpty()) {
            return;
        }
        for (FleetMemberAPI member : fittedMembers) {
            if (hasRoom(member, candidates, rate.maxTier())) {
                Random random = NpcFleetSeeds.shipRandom(fleet, member, WING_SPLASH_SEED);
                if (random.nextFloat() < rate.shipChance()) {
                    splashShip(member, candidates, rate.maxTier(), random);
                }
            }
        }
    }

    boolean hasRoom(FleetMemberAPI member, List<FighterWingSpecAPI> candidates, int maxTier) {
        for (Bay bay : baysOf(member)) {
            if (!affordableSplashes(bay, candidates, maxTier).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    boolean splashShip(FleetMemberAPI member, List<FighterWingSpecAPI> candidates, int maxTier, Random random) {
        List<Bay> bays = baysOf(member);
        Collections.shuffle(bays, random);
        for (Bay bay : bays) {
            FighterWingSpecAPI pick = NpcWingSplashes.pick(affordableSplashes(bay, candidates, maxTier), random);
            if (pick != null) {
                NpcSlotSwap.swapWing(ordnance, bay.variant(), bay.bayIndex(), pick);
                return true;
            }
        }
        return false;
    }

    private List<NpcWingSplashes.Weighted> affordableSplashes(Bay bay, List<FighterWingSpecAPI> candidates, int maxTier) {
        ShipVariantAPI variant = bay.variant();
        boolean convertedBay = NpcConvertedHangar.isConvertedBay(variant, bay.bayIndex());
        List<NpcWingSplashes.Weighted> affordable = new ArrayList<>();
        NpcWingSplashes.WingToSplash target = new NpcWingSplashes.WingToSplash(bay.fitted(), ordnance.wingCost(bay.fitted(), variant),
                bay.automatedShip());
        for (NpcWingSplashes.Weighted weighted : NpcWingSplashes.candidatesFor(target, candidates, maxTier, wing -> ordnance.wingCost(wing, variant))) {
            boolean withinHangarCap = !convertedBay || NpcConvertedHangar.withinWingCap(weighted.wing(), variant.getHullSpec().getHullSize());
            if (withinHangarCap && NpcSlotSwap.wingAffordable(ordnance, variant, bay.bayIndex(), weighted.wing())) {
                affordable.add(weighted);
            }
        }
        return affordable;
    }

    private static List<Bay> baysOf(FleetMemberAPI member) {
        ShipVariantAPI fitted = member.getVariant();
        List<Bay> bays = new ArrayList<>();
        if (fitted == null) {
            return bays;
        }
        boolean automatedShip = ShipProfile.automated(fitted);
        addBays(bays, fitted, automatedShip);
        List<String> moduleSlotIds = fitted.getModuleSlots();
        for (String moduleSlotId : moduleSlotIds == null ? List.<String>of() : moduleSlotIds.stream().sorted().toList()) {
            addBays(bays, fitted.getModuleVariant(moduleSlotId), automatedShip);
        }
        return bays;
    }

    private static void addBays(List<Bay> bays, ShipVariantAPI variant, boolean automatedShip) {
        List<String> wingIds = variant == null || variant.getHullSpec() == null ? null : variant.getWings();
        for (int bayIndex = 0; wingIds != null && bayIndex < wingIds.size(); bayIndex++) {
            FighterWingSpecAPI fittedWing = variant.getHullSpec().isBuiltInWing(bayIndex) ? null : GameSpecs.wingOrNull(variant.getWingId(bayIndex));
            if (fittedWing != null) {
                bays.add(new Bay(variant, bayIndex, fittedWing, automatedShip));
            }
        }
    }
}
