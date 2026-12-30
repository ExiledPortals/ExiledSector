package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableFighter;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;
import exiledsector.GameSpecs;
import exiledsector.compat.VariantsLibCompat;
import exiledsector.effectsource.NpcFleetLeveller;
import exiledsector.fleet.FleetFactions;
import exiledsector.skills.npc.audit.NpcFleetAudits;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.flux.NpcFluxBalance;
import exiledsector.skills.npc.flux.NpcFluxFit;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcConvertedHangar;
import exiledsector.skills.npc.identity.NpcSafetyOverrides;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.plan.NpcFleetPlan;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.npc.role.NpcFleetDoctrine;
import exiledsector.skills.npc.scoring.NpcFocus;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.splash.NpcSplashRates;
import exiledsector.skills.npc.elitefleet.NpcElitePlanRecord;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.npc.fleet.NpcFleetSeeds;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

final class NpcWeaponStep {

    static final String FIT_ROLE_SEED = "fit role";
    static final String SYMMETRY_SEED = "symmetry";
    static final String CONVERTED_HANGAR_SEED = "converted hangar";
    static final String CONVERTED_HANGAR_WING_SEED = "converted hangar wing";
    static final String D_MODS_SEED = "d-mods";
    static final int AVAILABLE_COUNT = 1000;

    private final CampaignFleetAPI fleet;
    private final NpcFleetDoctrine doctrine;
    private final boolean fleetAllowsAsymmetry;
    private final NpcBuildQuality buildQuality;
    private final float strikecraftLean;
    private final Map<FleetMemberAPI, ShipFit> fitsByMember = new LinkedHashMap<>();
    private final Map<FleetMemberAPI, List<AvailableWeapon>> palettesByMember = new HashMap<>();
    private final Map<FleetMemberAPI, NpcArmamentRules> armamentRulesByMember = new HashMap<>();
    private NpcFleetPlan fleetPlan;

    record ShipFit(FleetMemberAPI member, ShipVariantAPI template, NpcTemplateHullMods offeredHullMods, List<NpcPaletteBias> paletteBiases,
                   NpcBurstLean burstLean, boolean asymmetric, boolean convertedHangar, String planId, NpcSlotBuild slot,
                   boolean slotSafetyOverrides) {

        ShipFit {
            burstLean = burstLean == null ? NpcBurstLean.NONE : burstLean;
        }

        ShipFit(FleetMemberAPI member, ShipVariantAPI template, NpcTemplateHullMods offeredHullMods, List<NpcPaletteBias> paletteBiases,
                NpcBurstLean burstLean, boolean asymmetric, boolean convertedHangar) {
            this(member, template, offeredHullMods, paletteBiases, burstLean, asymmetric, convertedHangar, null, null, false);
        }
    }

    private NpcWeaponStep(CampaignFleetAPI fleet, NpcFleetDoctrine doctrine, boolean fleetAllowsAsymmetry, NpcBuildQuality buildQuality,
                          float strikecraftLean) {
        this.fleet = fleet;
        this.doctrine = doctrine;
        this.fleetAllowsAsymmetry = fleetAllowsAsymmetry;
        this.buildQuality = buildQuality;
        this.strikecraftLean = strikecraftLean;
    }

    static boolean appliesTo(CampaignFleetAPI fleet, String inflaterFactionId) {
        return fleet != null && fleet.getFleetData() != null && !isPlayerFaction(fleet.getFaction()) && !isPlayerFaction(factionOf(inflaterFactionId))
                && !commandedByThePlayer(fleet) && !VariantsLibCompat.fitsWithoutAutofit(fleet) && NpcFleetLeveller.buildsTreesFor(fleet);
    }

    static NpcWeaponStep startFitting(CampaignFleetAPI fleet) {
        NpcWeaponStep weaponStep = start(fleet);
        NpcEliteShips.pickBeforeFitting(fleet);
        return weaponStep;
    }

    static NpcWeaponStep start(CampaignFleetAPI fleet) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        String fleetType = fleetMemory == null ? null : fleetMemory.getString(MemFlags.MEMORY_KEY_FLEET_TYPE);
        NpcFleetDoctrine doctrine = NpcFleetLeveller.doctrineOf(fleet);
        NpcBuildQuality buildQuality = NpcFleetLeveller.buildQualityOf(fleet);
        String factionId = FleetFactions.realFactionIdOf(fleet);
        float strikecraftLean = NpcConvertedHangar.strikecraftLean(NpcFocus.ofFaction(factionId), NpcElitePlanRecord.treeFocusOf(fleetMemory));
        return new NpcWeaponStep(fleet, doctrine, NpcSymmetry.fleetAllowsAsymmetry(factionId, fleetType), buildQuality, strikecraftLean);
    }

    ShipFit fitFor(FleetMemberAPI member) {
        return fitsByMember.computeIfAbsent(member, this::planFit);
    }

    void splash(Collection<FleetMemberAPI> fittedMembers, FactionAPI paletteFaction, float fleetQuality, DefaultFleetInflaterParams params) {
        List<ShipFit> fittedShips = fitsByMember.values().stream().filter(shipFit -> fittedMembers.contains(shipFit.member())).toList();
        NpcOrdnance ordnance = new NpcCommanderOrdnance(fleet.getCommander());
        new NpcShipSplashes(fleet, buildQuality, ordnance, this::armamentRulesFor).place(fittedShips, paletteFaction, fleetQuality, params);
        new NpcShipWingSplashes(fleet, buildQuality, ordnance).place(fittedShips.stream().map(ShipFit::member).toList(), paletteFaction, fleetQuality,
                params);
    }

    void varyBetweenShips(Collection<FleetMemberAPI> fittedMembers) {
        List<ShipFit> fittedShips = fitsByMember.values().stream().filter(shipFit -> fittedMembers.contains(shipFit.member())).toList();
        new NpcShipVariety(fleet, new NpcCommanderOrdnance(fleet.getCommander()), this::armamentRulesFor).vary(fittedShips, palettesByMember);
    }

    NpcKindredPalette kindredPalette(FactionAPI paletteFaction, float fleetQuality, DefaultFleetInflaterParams params) {
        return NpcKindredPalette.of(fleet, paletteFaction, params, splashesForbidden(fleetQuality, params));
    }

    NpcPlanWeapons planWeapons(FactionAPI paletteFaction, float fleetQuality, DefaultFleetInflaterParams params) {
        return NpcPlanWeapons.of(NpcElitePlanRecord.planOf(fleet), paletteFaction, params, splashesForbidden(fleetQuality, params));
    }

    private boolean splashesForbidden(float fleetQuality, DefaultFleetInflaterParams params) {
        return NpcSplashRates.forbids(NpcShipSplashes.fleetToSplash(fleet, buildQuality, fleetQuality, params));
    }

    void fitConvertedHangar(FleetMemberAPI member, ShipVariantAPI variant, List<AvailableFighter> fleetFighters, FactionAPI paletteFaction) {
        if (!fitFor(member).convertedHangar()) {
            return;
        }
        List<FighterWingSpecAPI> fleetWings = fleetFighters == null ? List.of()
                : fleetFighters.stream().map(AvailableFighter::getWingSpec).filter(Objects::nonNull).toList();
        NpcConvertedHangarFit.install(variant, fleetWings, knownWings(paletteFaction),
                NpcFleetSeeds.shipRandom(fleet, member, CONVERTED_HANGAR_WING_SEED));
    }

    private static List<FighterWingSpecAPI> knownWings(FactionAPI paletteFaction) {
        Set<String> knownWingIds = paletteFaction == null ? null : paletteFaction.getKnownFighters();
        if (knownWingIds == null) {
            return List.of();
        }
        return new TreeSet<>(knownWingIds).stream().map(GameSpecs::wingOrNull).filter(Objects::nonNull).toList();
    }

    void offerPalette(FleetMemberAPI member, List<AvailableWeapon> palette) {
        palettesByMember.put(member, palette);
    }

    void finishFits(Collection<FleetMemberAPI> fittedMembers, FactionAPI paletteFaction) {
        NpcOrdnance ordnance = new NpcCommanderOrdnance(fleet.getCommander());
        List<FighterWingSpecAPI> knownWings = knownWings(paletteFaction);
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        for (ShipFit shipFit : fitsByMember.values()) {
            if (!fittedMembers.contains(shipFit.member())) {
                continue;
            }
            ShipVariantAPI fitted = shipFit.member().getVariant();
            if (shipFit.slot() != null && shipFit.convertedHangar()) {
                NpcConvertedHangarFit.settleRequired(fitted, knownWings, NpcFleetSeeds.shipRandom(fleet, shipFit.member(), CONVERTED_HANGAR_WING_SEED));
            } else {
                NpcConvertedHangarFit.settle(fitted);
            }
            NpcTemplateHullMods.restorePermanent(fitted, shipFit.template());
            if (shipFit.slot() != null) {
                NpcRequiredDMods.install(shipFit.member(), shipFit.slot().dModCount(), NpcFleetSeeds.shipRandom(fleet, shipFit.member(), D_MODS_SEED));
            }
            NpcSymmetry.mirrorShip(fitted, shipFit.template(), shipFit.asymmetric(), ordnance);
            Set<String> swappedSlotIds = NpcSlotSwap.applyAll(ordnance, fitted, NpcFleetAudits.swapsOf(fleetMemory, shipFit.member()));
            NpcRequiredWings.install(ordnance, fitted, shipFit.slot() == null ? List.of() : shipFit.slot().requiredWingIds());
            NpcRequiredWings.fillBays(ordnance, fitted, shipFit.slot() == null ? null : shipFit.slot().everyBayWingId(),
                    shipFit.slot() == null ? List.of() : shipFit.slot().requiredWingIds());
            NpcRequiredWings.installRole(ordnance, fitted, shipFit.slot() == null ? null : shipFit.slot().wingRole(), knownWings);
            NpcFluxFit fluxFit = NpcFluxFit.of(fitted, palettesByMember.remove(shipFit.member()), shipFit.asymmetric(), ordnance, buildQuality, swappedSlotIds);
            NpcFluxBalance.enforceArmamentRules(shipFit.member(), fluxFit, jobOf(shipFit.member()), focusFamiliesOf(shipFit));
            NpcFluxBalance.afterFit(shipFit.member(), fluxFit);
        }
    }

    private ShipFit planFit(FleetMemberAPI member) {
        ShipVariantAPI template = NpcTemplateHullMods.templateOf(member);
        NpcSlotBuild slot = fleetPlan().slotFor(member);
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        if (slot != null) {
            takeSlotRoleAndJob(fleetMemory, member, slot);
        }
        NpcFitRoles.roleFor(fleetMemory, member, ShipProfile.of(member), NpcWeaponShare.of(template), doctrine,
                NpcFleetSeeds.shipRandom(fleet, member, FIT_ROLE_SEED));
        String jobId = NpcShipJobs.jobFor(fleet, member, doctrine);
        boolean asymmetric = NpcSymmetry.shipIsAsymmetric(fleetAllowsAsymmetry, NpcFleetSeeds.shipRandom(fleet, member, SYMMETRY_SEED));
        boolean slotSafetyOverrides = slot != null && slot.requires(NpcSafetyOverrides.TYPE_ID, member.getHullSpec())
                && NpcSafetyOverrides.possibleOn(fleetMemory, member);
        Random convertedHangarRandom = NpcFleetSeeds.shipRandom(fleet, member, CONVERTED_HANGAR_SEED);
        boolean convertedHangar = slot == null ? NpcConvertedHangar.rolls(member, template, strikecraftLean, convertedHangarRandom)
                : slot.requires(NpcConvertedHangar.TYPE_ID, member.getHullSpec());
        NpcPaletteBiases.ShipToFit shipToFit = new NpcPaletteBiases.ShipToFit(member, template, jobId, buildQuality, NpcElitePlanRecord.planOf(fleet),
                slot, slotSafetyOverrides);
        return new ShipFit(member, template, NpcTemplateHullMods.of(template), NpcPaletteBiases.forShip(shipToFit),
                NpcBurstLean.forShip(member, jobId, slot == null ? null : slot.spikeGroups()), asymmetric, convertedHangar,
                slot == null ? null : fleetPlan().planIdFor(member), slot, slotSafetyOverrides);
    }

    private static void takeSlotRoleAndJob(MemoryAPI fleetMemory, FleetMemberAPI member, NpcSlotBuild slot) {
        if (slot.roleId() != null && NpcFitRoles.stored(fleetMemory, member) == null) {
            NpcFitRoles.store(fleetMemory, member, slot.roleId());
        }
        if (slot.jobId() != null && NpcShipJobs.stored(fleetMemory, member) == null) {
            NpcShipJobs.store(fleetMemory, member, slot.jobId());
        }
    }

    private NpcFleetPlan fleetPlan() {
        if (fleetPlan == null) {
            fleetPlan = NpcFleetPlan.of(fleet);
        }
        return fleetPlan;
    }

    void fitSafetyOverrides(FleetMemberAPI member, ShipVariantAPI variant) {
        if (fitFor(member).slotSafetyOverrides() && !variant.hasHullMod(HullMods.SAFETYOVERRIDES)) {
            variant.addMod(HullMods.SAFETYOVERRIDES);
        }
    }

    void recordSlots(Collection<FleetMemberAPI> fittedMembers) {
        for (ShipFit shipFit : fitsByMember.values()) {
            ShipVariantAPI fitted = shipFit.member().getVariant();
            if (fittedMembers.contains(shipFit.member()) && shipFit.slot() != null && fitted != null) {
                NpcShipSlot.store(fitted, shipFit.planId(), shipFit.slot());
            }
        }
    }

    NpcArmamentRules armamentRulesFor(FleetMemberAPI member) {
        return armamentRulesByMember.computeIfAbsent(member, fitted -> NpcFluxBalance.armamentRulesOf(fitted, focusFamiliesOf(fitFor(fitted)),
                jobOf(fitted)));
    }

    private String jobOf(FleetMemberAPI member) {
        return NpcShipJobs.jobFor(fleet, member, doctrine);
    }

    private static Set<NpcWeaponFamily> focusFamiliesOf(ShipFit shipFit) {
        FleetMemberAPI member = shipFit.member();
        ShipVariantAPI stock = shipFit.template() != null ? shipFit.template() : member.getVariant();
        NpcBuildIdentity stockFocus = NpcBuildIdentity.focusOf(NpcWeaponShare.of(stock), NpcHullFrame.of(member, ShipProfile.of(member)));
        return shipFit.slot() == null ? stockFocus.focusFamilies() : shipFit.slot().focusFamilies(stockFocus);
    }

    NpcFluxFit rebuiltFluxFit(FleetMemberAPI member, List<WeaponSpecAPI> knownWeapons) {
        ShipFit shipFit = fitFor(member);
        List<AvailableWeapon> palette = new ArrayList<>();
        knownWeapons.forEach(weapon -> palette.add(new DefaultFleetInflater.AvailableWeaponImpl(weapon, AVAILABLE_COUNT)));
        Map<String, String> swaps = NpcFleetAudits.swapsOf(fleet.getMemoryWithoutUpdate(), member);
        Set<String> swappedSlotIds = new HashSet<>();
        swaps.forEach((slotId, weaponId) -> {
            if (weaponId.equals(member.getVariant().getWeaponId(slotId))) {
                swappedSlotIds.add(slotId);
            }
        });
        return NpcFluxFit.of(member.getVariant(), NpcWeaponPalette.ordered(palette, shipFit.paletteBiases()), shipFit.asymmetric(),
                new NpcCommanderOrdnance(fleet.getCommander()), buildQuality, swappedSlotIds);
    }

    private static boolean commandedByThePlayer(CampaignFleetAPI fleet) {
        return fleet.getCommander() != null && fleet.getCommander().isPlayer();
    }

    private static boolean isPlayerFaction(FactionAPI faction) {
        return faction != null && faction.isPlayerFaction();
    }

    private static FactionAPI factionOf(String factionId) {
        return factionId == null || Global.getSector() == null ? null : Global.getSector().getFaction(factionId);
    }
}
