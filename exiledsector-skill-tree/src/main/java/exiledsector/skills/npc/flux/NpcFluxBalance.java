package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.inflate.NpcOrdnance;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.npc.ship.NpcOpCostStats;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.npc.weapon.NpcWeaponRange;
import exiledsector.skills.skilleffect.flux.FluxFloor;

import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

public final class NpcFluxBalance {

    public static final String SETTLED_TAG = "exiledSector_npcFluxSettled";

    private static final float OP_ROUNDING = 0.001f;
    private static final Map<FleetMemberAPI, NpcFluxFit> FITS_AWAITING_TREES = new WeakHashMap<>();

    private NpcFluxBalance() {
    }

    public static void afterFit(FleetMemberAPI member, NpcFluxFit fit) {
        FITS_AWAITING_TREES.put(member, fit);
    }

    public static void forgetPendingFits() {
        FITS_AWAITING_TREES.clear();
    }

    public static void forgetBalance(CampaignFleetAPI fleet, FleetMemberAPI member) {
        FITS_AWAITING_TREES.remove(member);
        NpcFluxImprint.forget(fleet.getMemoryWithoutUpdate(), member.getId());
    }

    public static boolean hasSettled(CampaignFleetAPI fleet, FleetMemberAPI member) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        return fleetMemory != null && NpcFluxImprint.stored(fleetMemory, member.getId()) != null;
    }

    public static NpcFluxSettling settlingFor(CampaignFleetAPI fleet, FleetMemberAPI member) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        ShipVariantAPI variant = member.getVariant();
        if (fleetMemory == null || variant == null || variant.hasTag(SETTLED_TAG)) {
            return null;
        }
        NpcFluxFit fit = FITS_AWAITING_TREES.get(member);
        if (fit == null || !fit.fitted(variant)) {
            fit = NpcFleetInflater.rebuiltFluxFit(fleet, member);
        }
        if (fit == null || !fit.fitted(variant)) {
            return null;
        }
        NpcFluxBaseline baseline = NpcFluxBaseline.of(fleetMemory, member);
        return baseline == null ? null : new NpcFluxSettling(fleet, member, fit, baseline);
    }

    static void settle(NpcFluxSettling settling, boolean treeApplied, int treeOp) {
        FleetMemberAPI member = settling.member();
        FITS_AWAITING_TREES.remove(member);
        MemoryAPI fleetMemory = settling.fleet().getMemoryWithoutUpdate();
        if (NpcGrants.recorded(fleetMemory).grantsTo(member.getId())) {
            NpcGrants.installSkillTreeHullMod(member);
        }
        NpcFluxImprint imprint = NpcFluxImprint.stored(fleetMemory, member.getId());
        if (imprint == null) {
            member.updateStats();
            imprint = member.getStats() == null ? NpcFluxImprint.NEUTRAL : NpcFluxImprint.between(settling.baseline(), member.getStats());
            imprint.store(fleetMemory, member.getId());
        }
        balance(member, settling.baseline(), imprint, settling.fit(), treeApplied ? treeOp : 0);
        if (member.getVariant() != null) {
            member.getVariant().addTag(SETTLED_TAG);
        }
    }

    public static void fitVentsAndCapacitorsAroundTree(CampaignFleetAPI fleet, FleetMemberAPI member, int treeOp) {
        ShipVariantAPI fitted = member.getVariant();
        if (fitted == null || fitted.getHullSpec() == null || fitted.getHullSize() == null || hasSettled(fleet, member)) {
            return;
        }
        NpcOrdnance ordnance = NpcFleetInflater.ordnanceOf(fleet);
        boolean phase = fitted.getHullSpec().isPhase();
        if (phase) {
            NpcVentsAndCapacitors.moveVentsIntoCapacitors(fitted, ordnance);
        }
        int spareOp = (int) Math.floor(ordnance.spareOrdnance(fitted) - treeOp + OP_ROUNDING);
        if (spareOp < 0) {
            int removedVents = Math.min(-spareOp, fitted.getNumFluxVents());
            fitted.setNumFluxVents(fitted.getNumFluxVents() - removedVents);
            fitted.setNumFluxCapacitors(Math.max(0, fitted.getNumFluxCapacitors() + spareOp + removedVents));
        } else if (phase) {
            NpcVentsAndCapacitors.addVents(fitted, ordnance, spareOp - NpcVentsAndCapacitors.addCapacitors(fitted, ordnance, spareOp));
        } else {
            NpcVentsAndCapacitors.addCapacitors(fitted, ordnance, spareOp - NpcVentsAndCapacitors.addVents(fitted, ordnance, spareOp));
        }
        member.setStatUpdateNeeded(true);
    }

    public static Set<NpcArmamentRules.Rule> enforceArmamentRules(FleetMemberAPI member, NpcFluxFit fit, String jobId,
                                                             Set<NpcWeaponFamily> focusFamilies) {
        ShipVariantAPI fitted = member.getVariant();
        if (fitted == null || fitted.getHullSpec() == null || !fit.fitted(fitted)) {
            return Set.of();
        }
        NpcOpCostStats.refresh(fitted);
        NpcArmamentRules rules = armamentRulesOf(member, focusFamilies, jobId);
        boolean phase = fitted.getHullSpec().isPhase();
        NpcFluxJudge judge = NpcFluxJudge.of(jobId, NpcWeaponProfiles.fittedWeaponIds(fitted), focusFamilies, fit.quality(), phase);
        NpcArmamentRepair.Setup setup = new NpcArmamentRepair.Setup(judge, fit.ordnance(), fit.palette(), fit.protectedSlotIds(), rules, phase);
        Set<NpcArmamentRules.Rule> broken = new NpcArmamentRepair(fitted, NpcFluxUnit.of(fitted, fit.asymmetric()), setup).repair();
        member.setStatUpdateNeeded(true);
        return broken;
    }

    public static NpcArmamentRules armamentRulesOf(FleetMemberAPI member, Set<NpcWeaponFamily> focusFamilies, String jobId) {
        NpcArmamentRules.ShipFacts ship = NpcArmamentRules.ShipFacts.of(member);
        NpcWeaponRange range = NpcWeaponRange.UNMODIFIED;
        if (member.getStats() != null && member.getVariant() != null) {
            member.updateStats();
            range = NpcWeaponRange.fromHullModsOf(member.getStats(), member.getVariant());
        }
        NpcSlotBuild slotBuild = NpcShipSlot.of(member);
        return slotBuild == null ? NpcArmamentRules.of(focusFamilies, jobId, range, ship)
                : NpcArmamentRules.forSlot(focusFamilies, slotBuild.armament(), range, ship);
    }

    static NpcFluxBand heldAtFluxFloor(FleetMemberAPI member, NpcFluxBand band) {
        member.updateStats();
        MutableShipStatsAPI stats = member.getStats();
        if (stats == null) {
            return band;
        }
        float heldFluxLevel = FluxFloor.heldFluxLevel(stats);
        return band.heldAtFluxFloor(heldFluxLevel, FluxFloor.weaponFluxCostMultAt(stats, heldFluxLevel));
    }

    static int balance(FleetMemberAPI member, NpcFluxBaseline baseline, NpcFluxImprint imprint, NpcFluxFit fit, int reservedOp) {
        ShipVariantAPI fitted = member.getVariant();
        if (fitted == null) {
            return 0;
        }
        NpcOpCostStats.refresh(fitted);
        NpcFluxMeter meter = NpcFluxMeter.of(baseline, imprint, Global.getSettings().getFloat(NpcFluxMeter.DISSIPATION_PER_VENT_SETTING),
                Global.getSettings().getFloat(NpcFluxMeter.FLUX_PER_CAPACITOR_SETTING));
        NpcFluxBand band = heldAtFluxFloor(member, baseline.band().balances() && meter.dissipationWith(0) > 0f ? baseline.band() : NpcFluxBand.NONE);
        NpcFluxJudge judge = NpcFluxJudge.of(baseline.jobId(), baseline.fittedWeaponIds(), baseline.focusFamilies(), fit.quality(), baseline.phase());
        boolean capacitorsFirst = baseline.phase() || baseline.reservesCapacity();
        if (baseline.phase()) {
            NpcVentsAndCapacitors.moveVentsIntoCapacitors(fitted, fit.ordnance());
        }
        NpcFluxLoop.Setup setup = new NpcFluxLoop.Setup(judge, meter, band, fit.ordnance(), fit.palette(), capacitorsFirst, reservedOp,
                fit.protectedSlotIds(), armamentRulesOf(member, baseline.focusFamilies(), baseline.jobId()));
        int unspentOp = new NpcFluxLoop(fitted, NpcFluxUnit.withEmptyMounts(fitted, fit.asymmetric()), NpcFluxUnit.builtInWeapons(fitted), setup).run();
        member.setStatUpdateNeeded(true);
        return unspentOp;
    }
}
