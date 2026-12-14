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
import exiledsector.effects.NpcFleetLeveller;
import exiledsector.loot.FleetFactions;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.splash.NpcSplashPool;
import exiledsector.skills.npc.splash.NpcSplashRates;
import exiledsector.skills.npc.splash.NpcSplashes;
import exiledsector.skills.npc.theme.NpcFleetThemeRecord;
import exiledsector.skills.tags.ShipProfile;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Random;

final class NpcShipSplashes {

    static final String SPLASH_SEED = "splash";

    private final CampaignFleetAPI fleet;
    private final NpcBuildQuality buildQuality;
    private final NpcOrdnance ordnance;

    private record Target(ShipVariantAPI variant, ShipVariantAPI template, NpcSlotPairs pairs, WeaponSlotAPI slot, WeaponSpecAPI desired,
                          WeaponSpecAPI fitted) {
    }

    NpcShipSplashes(CampaignFleetAPI fleet, NpcBuildQuality buildQuality, NpcOrdnance ordnance) {
        this.fleet = fleet;
        this.buildQuality = buildQuality;
        this.ordnance = ordnance;
    }

    void place(Collection<NpcWeaponStep.ShipFit> shipFits, FactionAPI paletteFaction, float fleetQuality, DefaultFleetInflaterParams params) {
        if (shipFits.isEmpty() || paletteFaction == null) {
            return;
        }
        NpcSplashRates.Rate rate = rateOf(fleetQuality, params);
        if (rate.shipChance() <= 0f) {
            return;
        }
        List<NpcSplashPool.Candidate> candidates = NpcSplashPool.forFaction(paletteFaction, params == null ? null : params.timestamp).candidates();
        for (NpcWeaponStep.ShipFit shipFit : shipFits) {
            Random random = NpcFleetLeveller.shipRandom(fleet, shipFit.member(), SPLASH_SEED);
            if (!candidates.isEmpty() && random.nextFloat() < rate.shipChance()) {
                splashShip(shipFit, candidates, rate.maxTier(), random);
            }
        }
    }

    boolean splashShip(NpcWeaponStep.ShipFit shipFit, List<NpcSplashPool.Candidate> candidates, int maxTier, Random random) {
        ShipVariantAPI fitted = shipFit.member().getVariant();
        ShipVariantAPI template = shipFit.template();
        if (fitted == null || template == null) {
            return false;
        }
        List<Target> targets = new ArrayList<>();
        addTargets(targets, fitted, template);
        List<String> moduleSlotIds = template.getModuleSlots();
        for (String moduleSlotId : moduleSlotIds == null ? List.<String>of() : moduleSlotIds.stream().sorted().toList()) {
            addTargets(targets, fitted.getModuleVariant(moduleSlotId), template.getModuleVariant(moduleSlotId));
        }
        Collections.shuffle(targets, random);
        for (Target target : targets) {
            List<WeaponSlotAPI> slots = slotsToSwap(target, shipFit.asymmetric());
            List<NpcSplashes.Weighted> affordable = new ArrayList<>();
            for (NpcSplashes.Weighted weighted : NpcSplashes.candidatesFor(new NpcSplashes.SlotToSplash(target.slot(), target.desired(),
                    target.fitted()), candidates, maxTier)) {
                if (fitsEverySlot(weighted.candidate().spec(), slots) && affordable(target.variant(), weighted.candidate().spec(), slots)) {
                    affordable.add(weighted);
                }
            }
            NpcSplashPool.Candidate pick = NpcSplashes.pick(affordable, random);
            if (pick != null) {
                swap(target.variant(), pick.spec(), slots);
                return true;
            }
        }
        return false;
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

    private boolean affordable(ShipVariantAPI variant, WeaponSpecAPI splash, List<WeaponSlotAPI> slots) {
        return extraCost(variant, splash, slots) <= ordnance.spareOrdnance(variant) + variant.getNumFluxVents() + variant.getNumFluxCapacitors();
    }

    private float extraCost(ShipVariantAPI variant, WeaponSpecAPI splash, List<WeaponSlotAPI> slots) {
        float extraCost = 0f;
        for (WeaponSlotAPI slot : slots) {
            extraCost += ordnance.weaponCost(splash, variant) - ordnance.weaponCost(variant.getWeaponSpec(slot.getId()), variant);
        }
        return extraCost;
    }

    private void swap(ShipVariantAPI variant, WeaponSpecAPI splash, List<WeaponSlotAPI> slots) {
        for (WeaponSlotAPI slot : slots) {
            variant.clearSlot(slot.getId());
            variant.addWeapon(slot.getId(), splash.getWeaponId());
        }
        float spare = ordnance.spareOrdnance(variant);
        while (spare < 0f && variant.getNumFluxVents() + variant.getNumFluxCapacitors() > 0) {
            if (variant.getNumFluxCapacitors() >= variant.getNumFluxVents()) {
                variant.setNumFluxCapacitors(variant.getNumFluxCapacitors() - 1);
            } else {
                variant.setNumFluxVents(variant.getNumFluxVents() - 1);
            }
            spare += 1f;
        }
        if (spare >= 1f) {
            ordnance.spendSpareOnFlux(variant);
        }
    }

    private NpcSplashRates.Rate rateOf(float fleetQuality, DefaultFleetInflaterParams params) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        String fleetType = fleetMemory == null ? null : fleetMemory.getString(MemFlags.MEMORY_KEY_FLEET_TYPE);
        return NpcSplashRates.of(new NpcSplashRates.FleetToSplash(FleetFactions.realFactionIdOf(fleet), fleetType,
                NpcFleetThemeRecord.themeIdOf(fleetMemory), everyShipAutomated(), buildQuality, fleetQuality, NpcInflaterMaxTier.of(params)));
    }

    private boolean everyShipAutomated() {
        List<FleetMemberAPI> members = fleet.getFleetData() == null ? List.of() : fleet.getFleetData().getMembersListCopy();
        for (FleetMemberAPI member : members) {
            if (member.getVariant() == null || !ShipProfile.automated(member.getVariant())) {
                return false;
            }
        }
        return !members.isEmpty();
    }
}
