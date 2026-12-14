package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.npc.grant.NpcGrants;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.ship.NpcOpCostStats;

import java.util.Map;
import java.util.WeakHashMap;

public final class NpcFluxBalance {

    public static final String SETTLED_TAG = "exiledSector_npcFluxSettled";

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

    static int balance(FleetMemberAPI member, NpcFluxBaseline baseline, NpcFluxImprint imprint, NpcFluxFit fit, int reservedOp) {
        ShipVariantAPI fitted = member.getVariant();
        if (!baseline.band().balances() || fitted == null) {
            return 0;
        }
        NpcOpCostStats.refresh(fitted);
        NpcFluxMeter meter = NpcFluxMeter.of(baseline, imprint, Global.getSettings().getFloat(NpcFluxMeter.DISSIPATION_PER_VENT_SETTING));
        if (meter.dissipationWith(0) <= 0f) {
            return 0;
        }
        NpcFluxJudge judge = NpcFluxJudge.of(baseline.jobId(), baseline.fittedWeaponIds(), baseline.focusFamilies(), fit.quality());
        boolean capacitorsFirst = baseline.phase() || baseline.reservesCapacity();
        NpcFluxLoop.Setup setup = new NpcFluxLoop.Setup(judge, meter, baseline.band(), fit.ordnance(), fit.palette(), capacitorsFirst, reservedOp,
                fit.protectedSlotIds());
        int unspentOp = new NpcFluxLoop(fitted, NpcFluxUnit.of(fitted, fit.asymmetric()), NpcFluxUnit.builtInWeapons(fitted), setup).run();
        member.setStatUpdateNeeded(true);
        return unspentOp;
    }
}
