package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;
import exiledsector.compat.VariantsLibCompat;
import exiledsector.effects.NpcFleetLeveller;
import exiledsector.loot.FleetFactions;
import exiledsector.skills.npc.audit.NpcFleetAudits;
import exiledsector.skills.npc.flux.NpcFluxBalance;
import exiledsector.skills.npc.flux.NpcFluxFit;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.role.NpcFleetDoctrine;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.splash.NpcSplashRates;
import exiledsector.skills.npc.theme.NpcFleetThemeRecord;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.tags.ShipProfile;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class NpcWeaponStep {

    static final String FIT_ROLE_SEED = "fit role";
    static final String SYMMETRY_SEED = "symmetry";
    static final int AVAILABLE_COUNT = 1000;

    private final CampaignFleetAPI fleet;
    private final NpcFleetDoctrine doctrine;
    private final boolean fleetAllowsAsymmetry;
    private final NpcBuildQuality buildQuality;
    private final Map<FleetMemberAPI, ShipFit> fitsByMember = new LinkedHashMap<>();
    private final Map<FleetMemberAPI, List<AvailableWeapon>> palettesByMember = new HashMap<>();
    private final Map<FleetMemberAPI, NpcArmamentRules> armamentRulesByMember = new HashMap<>();

    record ShipFit(FleetMemberAPI member, ShipVariantAPI template, NpcTemplateHullMods offeredHullMods, List<NpcPaletteBias> paletteBiases,
                   boolean asymmetric) {
    }

    private NpcWeaponStep(CampaignFleetAPI fleet, NpcFleetDoctrine doctrine, boolean fleetAllowsAsymmetry, NpcBuildQuality buildQuality) {
        this.fleet = fleet;
        this.doctrine = doctrine;
        this.fleetAllowsAsymmetry = fleetAllowsAsymmetry;
        this.buildQuality = buildQuality;
    }

    static boolean appliesTo(CampaignFleetAPI fleet, String inflaterFactionId) {
        return fleet != null && fleet.getFleetData() != null && !isPlayerFaction(fleet.getFaction()) && !isPlayerFaction(factionOf(inflaterFactionId))
                && !commandedByThePlayer(fleet) && !VariantsLibCompat.fitsWithoutAutofit(fleet) && NpcFleetLeveller.buildsTreesFor(fleet);
    }

    static NpcWeaponStep start(CampaignFleetAPI fleet) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        String fleetType = fleetMemory == null ? null : fleetMemory.getString(MemFlags.MEMORY_KEY_FLEET_TYPE);
        NpcFleetDoctrine doctrine = NpcFleetLeveller.doctrineOf(fleet);
        NpcBuildQuality buildQuality = NpcFleetLeveller.buildQualityOf(fleet);
        return new NpcWeaponStep(fleet, doctrine, NpcSymmetry.fleetAllowsAsymmetry(FleetFactions.realFactionIdOf(fleet), fleetType), buildQuality);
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
        boolean splashesForbidden = NpcSplashRates.forbids(NpcShipSplashes.fleetToSplash(fleet, buildQuality, fleetQuality, params));
        return NpcKindredPalette.of(fleet, paletteFaction, params, splashesForbidden);
    }

    void offerPalette(FleetMemberAPI member, List<AvailableWeapon> palette) {
        palettesByMember.put(member, palette);
    }

    void finishFits(Collection<FleetMemberAPI> fittedMembers) {
        NpcOrdnance ordnance = new NpcCommanderOrdnance(fleet.getCommander());
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        for (ShipFit shipFit : fitsByMember.values()) {
            if (!fittedMembers.contains(shipFit.member())) {
                continue;
            }
            ShipVariantAPI fitted = shipFit.member().getVariant();
            NpcTemplateHullMods.restorePermanent(fitted, shipFit.template());
            NpcSymmetry.mirrorShip(fitted, shipFit.template(), shipFit.asymmetric(), ordnance);
            Set<String> swappedSlotIds = NpcSlotSwap.applyAll(ordnance, fitted, NpcFleetAudits.swapsOf(fleetMemory, shipFit.member()));
            NpcFluxFit fluxFit = NpcFluxFit.of(fitted, palettesByMember.remove(shipFit.member()), shipFit.asymmetric(), ordnance, buildQuality, swappedSlotIds);
            NpcFluxBalance.enforceArmamentRules(shipFit.member(), fluxFit, jobOf(shipFit.member()), focusFamiliesOf(shipFit));
            NpcFluxBalance.afterFit(shipFit.member(), fluxFit);
        }
    }

    private ShipFit planFit(FleetMemberAPI member) {
        ShipVariantAPI template = NpcTemplateHullMods.templateOf(member);
        String fitRoleId = NpcFitRoles.roleFor(fleet.getMemoryWithoutUpdate(), member, ShipProfile.of(member), NpcWeaponShare.of(template), doctrine,
                NpcFleetLeveller.shipRandom(fleet, member, FIT_ROLE_SEED));
        String jobId = NpcShipJobs.jobFor(fleet, member, doctrine);
        boolean asymmetric = NpcSymmetry.shipIsAsymmetric(fleetAllowsAsymmetry, NpcFleetLeveller.shipRandom(fleet, member, SYMMETRY_SEED));
        return new ShipFit(member, template, NpcTemplateHullMods.of(template),
                NpcPaletteBiases.forShip(new NpcPaletteBiases.ShipToFit(member, template, jobId, buildQuality, NpcFleetThemeRecord.themeOf(fleet))),
                asymmetric);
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
        return NpcBuildIdentity.focusOf(NpcWeaponShare.of(stock), NpcHullFrame.of(member, ShipProfile.of(member))).focusFamilies();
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
