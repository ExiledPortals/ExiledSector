package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.fleet.FleetFactions;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.splash.NpcSplashPool;
import exiledsector.skills.npc.splash.NpcSplashRates;
import exiledsector.skills.npc.splash.NpcSplashes;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.npc.fleet.NpcFleetSeeds;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Function;

final class NpcShipSplashes {

    static final String SPLASH_SEED = "splash";

    private final CampaignFleetAPI fleet;
    private final NpcBuildQuality buildQuality;
    private final NpcOrdnance ordnance;
    private final Function<FleetMemberAPI, NpcArmamentRules> armamentRules;

    private record Target(ShipVariantAPI variant, ShipVariantAPI template, NpcSlotPairs pairs, WeaponSlotAPI slot, WeaponSpecAPI desired,
                          WeaponSpecAPI fitted) {
    }

    NpcShipSplashes(CampaignFleetAPI fleet, NpcBuildQuality buildQuality, NpcOrdnance ordnance) {
        this(fleet, buildQuality, ordnance, member -> NpcArmamentRules.NONE);
    }

    NpcShipSplashes(CampaignFleetAPI fleet, NpcBuildQuality buildQuality, NpcOrdnance ordnance, Function<FleetMemberAPI, NpcArmamentRules> armamentRules) {
        this.fleet = fleet;
        this.buildQuality = buildQuality;
        this.ordnance = ordnance;
        this.armamentRules = armamentRules;
    }

    void place(Collection<NpcWeaponStep.ShipFit> shipFits, FactionAPI paletteFaction, float fleetQuality, DefaultFleetInflaterParams params) {
        if (shipFits.isEmpty() || paletteFaction == null) {
            return;
        }
        NpcSplashRates.Rate rate = NpcSplashRates.of(fleetToSplash(fleet, buildQuality, fleetQuality, params));
        if (rate.shipChance() <= 0f) {
            return;
        }
        float shipChance = NpcSplashRates.scaledByLoadedWeapons(rate.shipChance(), NpcSplashPool.eligibleCount());
        List<NpcSplashPool.Candidate> candidates = NpcSplashPool.forFaction(paletteFaction, params == null ? null : params.timestamp).candidates();
        if (candidates.isEmpty()) {
            return;
        }
        for (NpcWeaponStep.ShipFit shipFit : shipFits) {
            if (hasRoom(shipFit, candidates, rate.maxTier())) {
                Random random = NpcFleetSeeds.shipRandom(fleet, shipFit.member(), SPLASH_SEED);
                if (random.nextFloat() < shipChance) {
                    splashShip(shipFit, candidates, rate.maxTier(), random);
                }
            }
        }
    }

    boolean hasRoom(NpcWeaponStep.ShipFit shipFit, List<NpcSplashPool.Candidate> candidates, int maxTier) {
        for (Target target : targetsOf(shipFit)) {
            if (!affordableSplashes(target, slotsToSwap(target, shipFit.asymmetric()), candidates, maxTier, rulesFor(shipFit, target)).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    boolean splashShip(NpcWeaponStep.ShipFit shipFit, List<NpcSplashPool.Candidate> candidates, int maxTier, Random random) {
        List<Target> targets = targetsOf(shipFit);
        Collections.shuffle(targets, random);
        for (Target target : targets) {
            List<WeaponSlotAPI> slots = slotsToSwap(target, shipFit.asymmetric());
            NpcSplashPool.Candidate pick = NpcSplashes.pick(affordableSplashes(target, slots, candidates, maxTier, rulesFor(shipFit, target)), random);
            if (pick != null) {
                NpcSlotSwap.swap(ordnance, target.variant(), pick.spec(), slots);
                return true;
            }
        }
        return false;
    }

    private static List<Target> targetsOf(NpcWeaponStep.ShipFit shipFit) {
        ShipVariantAPI fitted = shipFit.member().getVariant();
        ShipVariantAPI template = shipFit.template();
        List<Target> targets = new ArrayList<>();
        if (fitted == null || template == null) {
            return targets;
        }
        addTargets(targets, fitted, template);
        List<String> moduleSlotIds = template.getModuleSlots();
        for (String moduleSlotId : moduleSlotIds == null ? List.<String>of() : moduleSlotIds.stream().sorted().toList()) {
            addTargets(targets, fitted.getModuleVariant(moduleSlotId), template.getModuleVariant(moduleSlotId));
        }
        return targets;
    }

    private NpcArmamentRules rulesFor(NpcWeaponStep.ShipFit shipFit, Target target) {
        return target.variant() == shipFit.member().getVariant() ? armamentRules.apply(shipFit.member()) : NpcArmamentRules.NONE;
    }

    private static boolean keepsRules(NpcArmamentRules rules, Target target, WeaponSpecAPI splash, List<WeaponSlotAPI> slots) {
        if (rules == NpcArmamentRules.NONE) {
            return true;
        }
        List<WeaponSpecAPI> before = NpcArmamentRules.fittedWeapons(target.variant());
        List<WeaponSpecAPI> after = new ArrayList<>(before);
        for (WeaponSlotAPI slot : slots) {
            after.remove(target.variant().getWeaponSpec(slot.getId()));
            after.add(splash);
        }
        return rules.keeps(before, after);
    }

    private List<NpcSplashes.Weighted> affordableSplashes(Target target, List<WeaponSlotAPI> slots, List<NpcSplashPool.Candidate> candidates,
                                                          int maxTier, NpcArmamentRules rules) {
        List<NpcSplashes.Weighted> affordable = new ArrayList<>();
        for (NpcSplashes.Weighted weighted : NpcSplashes.candidatesFor(new NpcSplashes.SlotToSplash(target.slot(), target.desired(),
                target.fitted()), candidates, maxTier)) {
            if (fitsEverySlot(weighted.candidate().spec(), slots) && NpcSlotSwap.affordable(ordnance, target.variant(), weighted.candidate().spec(),
                    slots) && keepsRules(rules, target, weighted.candidate().spec(), slots)) {
                affordable.add(weighted);
            }
        }
        return affordable;
    }

    private static void addTargets(List<Target> targets, ShipVariantAPI fitted, ShipVariantAPI template) {
        ShipHullSpecAPI hullSpec = fitted == null || template == null ? null : fitted.getHullSpec();
        Collection<String> slotIds = hullSpec == null ? null : fitted.getFittedWeaponSlots();
        if (slotIds == null) {
            return;
        }
        NpcSlotPairs pairs = NpcSlotPairs.of(hullSpec);
        for (String slotId : slotIds.stream().sorted().toList()) {
            WeaponSlotAPI slot = hullSpec.getWeaponSlotAPI(slotId);
            WeaponSpecAPI desired = template.getWeaponSpec(slotId);
            WeaponSpecAPI fittedWeapon = fitted.getWeaponSpec(slotId);
            if (slot != null && desired != null && fittedWeapon != null && isSplashable(slot)) {
                targets.add(new Target(fitted, template, pairs, slot, desired, fittedWeapon));
            }
        }
    }

    private static boolean isSplashable(WeaponSlotAPI slot) {
        return !slot.isBuiltIn() && !slot.isDecorative() && !slot.isSystemSlot() && !slot.isStationModule()
                && slot.getWeaponType() != WeaponType.LAUNCH_BAY;
    }

    private static List<WeaponSlotAPI> slotsToSwap(Target target, boolean asymmetric) {
        List<WeaponSlotAPI> slots = new ArrayList<>(List.of(target.slot()));
        String partnerSlotId = asymmetric ? null : target.pairs().partnerOf(target.slot().getId());
        WeaponSlotAPI partner = partnerSlotId == null ? null : target.variant().getHullSpec().getWeaponSlotAPI(partnerSlotId);
        if (partner != null && target.desired().getWeaponId().equals(target.template().getWeaponId(partnerSlotId))
                && target.variant().getWeaponSpec(partnerSlotId) != null) {
            slots.add(partner);
        }
        return slots;
    }

    private static boolean fitsEverySlot(WeaponSpecAPI splash, List<WeaponSlotAPI> slots) {
        for (WeaponSlotAPI slot : slots) {
            if (!slot.weaponFits(splash)) {
                return false;
            }
        }
        return true;
    }

    static NpcSplashRates.FleetToSplash fleetToSplash(CampaignFleetAPI fleet, NpcBuildQuality buildQuality, float fleetQuality,
                                                      DefaultFleetInflaterParams params) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        String fleetType = fleetMemory == null ? null : fleetMemory.getString(MemFlags.MEMORY_KEY_FLEET_TYPE);
        return new NpcSplashRates.FleetToSplash(FleetFactions.realFactionIdOf(fleet), fleetType, NpcElitePlanRecord.planIdOf(fleetMemory),
                NpcFleetInflater.everyShipAutomated(fleet), buildQuality, fleetQuality, NpcInflaterMaxTier.of(params));
    }
}
