package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.effects.NpcFleetLeveller;
import exiledsector.skills.npc.inflate.NpcFleetInflater;
import exiledsector.skills.npc.record.NpcTreeRecords;
import exiledsector.skills.npc.record.NpcTreeTag;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;

public final class NpcFluxBalance {

    private static final Map<FleetMemberAPI, NpcFluxFit> FITS_AWAITING_TREES = new WeakHashMap<>();
    // TODO step 17: aura ships whose granted auras still reserve flux capacity fill capacitors before vents
    private static final Predicate<FleetMemberAPI> RESERVES_CAPACITY = member -> false;

    private NpcFluxBalance() {
    }

    public static void afterFit(CampaignFleetAPI fleet, FleetMemberAPI member, NpcFluxFit fit) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        NpcFluxImprint imprint = fleetMemory == null ? null : NpcFluxImprint.stored(fleetMemory, NpcFleetLeveller.shipKey(fleet, member));
        if (imprint == null || !NpcTreeRecords.peek(fleetMemory).containsKey(member.getId())) {
            FITS_AWAITING_TREES.put(member, fit);
            return;
        }
        FITS_AWAITING_TREES.remove(member);
        NpcFluxBaseline baseline = NpcFluxBaseline.of(fleetMemory, member, fit.ordnance());
        if (baseline != null) {
            balance(member, baseline, imprint, fit, imprint.reservedOp());
        }
    }

    public static void forgetPendingFits() {
        FITS_AWAITING_TREES.clear();
    }

    public static void forgetBalance(CampaignFleetAPI fleet, FleetMemberAPI member) {
        FITS_AWAITING_TREES.remove(member);
        NpcFluxImprint.forget(fleet.getMemoryWithoutUpdate(), NpcFleetLeveller.shipKey(fleet, member));
    }

    public static boolean hasSettled(CampaignFleetAPI fleet, FleetMemberAPI member) {
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        return fleetMemory != null && NpcFluxImprint.stored(fleetMemory, NpcFleetLeveller.shipKey(fleet, member)) != null;
    }

    public static NpcFluxSettling settlingFor(CampaignFleetAPI fleet, FleetMemberAPI member) {
        NpcFluxFit fit = FITS_AWAITING_TREES.get(member);
        MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
        if (fit == null && fleetMemory != null && !hasSettled(fleet, member) && NpcTreeTag.find(member.getVariant()) == null) {
            fit = NpcFleetInflater.rebuiltFluxFit(fleet, member);
        }
        if (fit == null || fleetMemory == null || !fit.fitted(member.getVariant()) || NpcTreeTag.find(member.getVariant()) != null) {
            return null;
        }
        NpcFluxBaseline baseline = NpcFluxBaseline.of(fleetMemory, member, fit.ordnance());
        return baseline == null ? null : new NpcFluxSettling(fleet, member, fit, baseline);
    }

    static void settle(NpcFluxSettling settling, boolean treeApplied, int treeOp) {
        FleetMemberAPI member = settling.member();
        FITS_AWAITING_TREES.remove(member);
        NpcFluxBaseline baseline = settling.baseline();
        NpcFluxImprint imprint = NpcFluxImprint.NEUTRAL;
        if (treeApplied) {
            member.updateStats();
            int freedOp = Math.round(settling.fit().ordnance().spareOrdnance(member.getVariant()) - baseline.spareOrdnance());
            imprint = member.getStats() == null ? NpcFluxImprint.NEUTRAL : NpcFluxImprint.between(baseline, member.getStats(), treeOp - freedOp);
        }
        imprint.store(settling.fleet().getMemoryWithoutUpdate(), NpcFleetLeveller.shipKey(settling.fleet(), member));
        balance(member, baseline, imprint, settling.fit(), treeApplied ? treeOp : 0);
    }

    static int balance(FleetMemberAPI member, NpcFluxBaseline baseline, NpcFluxImprint imprint, NpcFluxFit fit, int reservedOp) {
        ShipVariantAPI fitted = member.getVariant();
        if (!baseline.band().balances() || fitted == null) {
            return 0;
        }
        NpcFluxMeter meter = NpcFluxMeter.of(baseline, imprint, Global.getSettings().getFloat(NpcFluxMeter.DISSIPATION_PER_VENT_SETTING));
        if (meter.dissipationWith(0) <= 0f) {
            return 0;
        }
        NpcFluxJudge judge = NpcFluxJudge.of(baseline.jobId(), baseline.fittedWeaponIds(), baseline.focusFamilies(), fit.quality());
        boolean capacitorsFirst = baseline.phase() || RESERVES_CAPACITY.test(member);
        NpcFluxLoop.Setup setup = new NpcFluxLoop.Setup(judge, meter, baseline.band(), fit.ordnance(), fit.palette(), capacitorsFirst, reservedOp,
                fit.protectedSlotIds());
        int unspentOp = new NpcFluxLoop(fitted, NpcFluxUnit.of(fitted, fit.asymmetric()), NpcFluxUnit.builtInWeapons(fitted), setup).run();
        member.setStatUpdateNeeded(true);
        return unspentOp;
    }
}
