package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflaterParams;
import com.fs.starfarer.api.impl.campaign.ids.MemFlags;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;
import exiledsector.compat.VariantsLibCompat;
import exiledsector.effects.NpcFleetLeveller;
import exiledsector.loot.FleetFactions;
import exiledsector.skills.npc.flux.NpcFluxBalance;
import exiledsector.skills.npc.flux.NpcFluxFit;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.role.NpcFleetDoctrine;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.tags.ShipProfile;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class NpcWeaponStep {

    static final String FIT_ROLE_SEED = "fit role";
    static final String SYMMETRY_SEED = "symmetry";

    private final CampaignFleetAPI fleet;
    private final NpcFleetDoctrine doctrine;
    private final boolean fleetAllowsAsymmetry;
    private final NpcBuildQuality buildQuality;
    private final Map<FleetMemberAPI, ShipFit> fitsByMember = new LinkedHashMap<>();
    private final Map<FleetMemberAPI, List<AvailableWeapon>> palettesByMember = new HashMap<>();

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
        NpcShipSplashes splashes = new NpcShipSplashes(fleet, buildQuality, new NpcCommanderOrdnance(fleet.getCommander()));
        splashes.place(fittedShips, paletteFaction, fleetQuality, params);
    }

    void offerPalette(FleetMemberAPI member, List<AvailableWeapon> palette) {
        palettesByMember.put(member, palette);
    }

    void finishFits(Collection<FleetMemberAPI> fittedMembers) {
        NpcOrdnance ordnance = new NpcCommanderOrdnance(fleet.getCommander());
        for (ShipFit shipFit : fitsByMember.values()) {
            if (!fittedMembers.contains(shipFit.member())) {
                continue;
            }
            ShipVariantAPI fitted = shipFit.member().getVariant();
            NpcTemplateHullMods.restorePermanent(fitted, shipFit.template());
            NpcSymmetry.mirrorShip(fitted, shipFit.template(), shipFit.asymmetric(), ordnance);
            NpcFluxBalance.afterFit(fleet, shipFit.member(),
                    NpcFluxFit.of(fitted, palettesByMember.remove(shipFit.member()), shipFit.asymmetric(), ordnance, buildQuality));
        }
    }

    private ShipFit planFit(FleetMemberAPI member) {
        ShipVariantAPI template = NpcTemplateHullMods.templateOf(member);
        String fitRoleId = NpcFitRoles.roleFor(fleet.getMemoryWithoutUpdate(), member, ShipProfile.of(member), NpcWeaponShare.of(template), doctrine,
                NpcFleetLeveller.shipRandom(fleet, member, FIT_ROLE_SEED));
        String jobId = NpcShipJobs.jobFor(fleet, member, doctrine);
        boolean asymmetric = NpcSymmetry.shipIsAsymmetric(fleetAllowsAsymmetry, NpcFleetLeveller.shipRandom(fleet, member, SYMMETRY_SEED));
        return new ShipFit(member, template, NpcTemplateHullMods.of(template),
                NpcPaletteBiases.forShip(new NpcPaletteBiases.ShipToFit(member, template, jobId, buildQuality)), asymmetric);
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
