package exiledsector.charts.officer.turn;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.BattleAPI;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.ExiledSector;
import exiledsector.FleetMembers;
import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.atlas.AtlasGenerator;
import exiledsector.charts.atlas.AtlasReach;
import exiledsector.charts.atlas.AtlasRuntime;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.atlas.CommissionHandover;
import exiledsector.charts.atlas.CommissionHandover.Handover;
import exiledsector.charts.atlas.OfficerFlagshipRepair;
import exiledsector.charts.atlas.OfficerPortraits;
import exiledsector.charts.atlas.OfficerRewardRepair;
import exiledsector.charts.atlas.OfficerSeatRepair;
import exiledsector.charts.atlas.TerritoryContext;
import exiledsector.charts.officer.AtlasOfficer;
import exiledsector.charts.officer.OfficerFleets;
import exiledsector.charts.officer.OfficerRanks;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRuns;
import org.apache.log4j.Logger;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CopyOnWriteArrayList;

public final class OfficerTurns {

    static final String VICTORY_STATE_KEY = "officer_victory";
    private static final Logger LOG = Logger.getLogger(OfficerTurns.class);
    private static final List<OfficerTurnListener> LISTENERS = new CopyOnWriteArrayList<>();

    private OfficerTurns() {
    }

    public static TurnResult bossKilled(AtlasGenerator generator, AtlasState state, Integer beatenOfficerId) {
        return bossKilled(generator, state, beatenOfficerId, TerritoryContext.current());
    }

    public static TurnResult officerBeatenInOpenRun(AtlasGenerator generator, AtlasState state, int beatenOfficerId) {
        return state.officer(beatenOfficerId) == null ? null
                : take(generator, state, TurnCause.officerDefeated(beatenOfficerId), TerritoryContext.current());
    }

    static TurnResult bossKilled(AtlasGenerator generator, AtlasState state, Integer officerRecordId, TerritoryContext context) {
        if (officerRecordId != null && state.officer(officerRecordId) != null) {
            return take(generator, state, TurnCause.officerDefeated(officerRecordId), context);
        }
        if (state.addOtherBossKill() < OfficerTurnTables.rules().otherBossKillsPerTurn()) {
            return null;
        }
        return take(generator, state, TurnCause.bossKills(), context);
    }

    public static void battleOccurred(BattleAPI battle, CampaignFleetAPI primaryWinner) {
        if (battle == null || primaryWinner == null || !battle.isPlayerInvolved() || battle.onPlayerSide(primaryWinner)) {
            return;
        }
        ChartRun run = ChartRuns.live();
        if (run == null || run.anomalyState(VICTORY_STATE_KEY) != null) {
            return;
        }
        Integer officerRecordId = victoriousOfficerIn(battle.getNonPlayerSideSnapshot(), run);
        if (officerRecordId == null) {
            return;
        }
        SectorAPI sector = Global.getSector();
        AtlasState state = AtlasState.getIfCreated(sector);
        if (state == null || state.officer(officerRecordId) == null) {
            return;
        }
        run.recordAnomalyState(VICTORY_STATE_KEY, Integer.toString(officerRecordId));
        try {
            take(AtlasRuntime.generator(sector), state, TurnCause.officerVictorious(officerRecordId), TerritoryContext.current());
        } catch (RuntimeException e) {
            LOG.error(ExiledSector.LOG_PREFIX + "Taking the Atlas officer turn after a lost battle failed", e);
        }
    }

    static Integer victoriousOfficerIn(List<CampaignFleetAPI> fleets, ChartRun run) {
        if (fleets == null) {
            return null;
        }
        for (CampaignFleetAPI fleet : fleets) {
            MemoryAPI fleetMemory = fleet.getMemoryWithoutUpdate();
            if (fleetMemory.get(OfficerFleets.RECORD_MEMORY_KEY) instanceof Number number && flagshipStillFlies(fleet, fleetMemory)
                    && !beatenInRun(run, number.intValue())) {
                return number.intValue();
            }
        }
        return null;
    }

    private static boolean flagshipStillFlies(CampaignFleetAPI fleet, MemoryAPI fleetMemory) {
        String flagshipId = fleetMemory.getString(OfficerFleets.FLAGSHIP_MEMORY_KEY);
        return flagshipId == null || FleetMembers.withId(fleet, flagshipId) != null;
    }

    private static boolean beatenInRun(ChartRun run, int officerRecordId) {
        return run.isObjectiveComplete() && Objects.equals(OfficerFleets.recordIdOf(run.atlasNode()), officerRecordId);
    }

    public static TurnResult take(AtlasGenerator generator, AtlasState state, TurnCause cause, TerritoryContext context) {
        state.clearOtherBossKills();
        OfficerSeatRepair.repair(generator, state, OfficerRanks.all(), context);
        OfficerFlagshipRepair.repair(state, OfficerRanks.all(), context);
        OfficerRewardRepair.repair(state, context);
        List<Handover> handovers = CommissionHandover.isNeeded(state, context.excludedFactionId())
                ? CommissionHandover.handOver(generator, state, AtlasReach.visible(generator, state), context)
                : List.of();
        AtlasCell openRunCell = context.openRunCell();
        TurnSetup setup = new TurnSetup(context.rolls().boons().applyTo(OfficerTurnTables.rules()), OfficerRanks.all(), IntentResolvers.ABSTRACT, openRunCell,
                openRunOfficerIds(state, cause, openRunCell, context.openRunOfficerIds()), context.rolls());
        TurnResult result = OfficerTurn.take(TurnTerrain.of(generator, state, openRunCell), state, cause, setup);
        OfficerPortraits.assign(state, context);
        if (!handovers.isEmpty()) {
            result = result.withHandovers(handovers);
            state.setLastTurnResult(result.encode());
        }
        for (OfficerTurnListener listener : LISTENERS) {
            try {
                listener.turnTaken(generator, state, result, openRunCell);
            } catch (RuntimeException e) {
                LOG.error(ExiledSector.LOG_PREFIX + "An Atlas officer turn listener failed", e);
            }
        }
        return result;
    }

    public static void handOverCommission(AtlasGenerator generator, AtlasState state, Set<AtlasCell> visible, TerritoryContext context) {
        List<Handover> handovers = CommissionHandover.handOver(generator, state, visible, context);
        OfficerPortraits.assign(state, context);
        if (handovers.isEmpty()) {
            return;
        }
        state.setLastTurnResult(lastTurn(state).withHandovers(handovers).encode());
        state.markOfficerTurnUnseen();
    }

    static Set<Integer> openRunOfficerIds(AtlasState state, TurnCause cause, AtlasCell openRunCell, Set<Integer> fightingOfficerIds) {
        Set<Integer> recordIds = new TreeSet<>(fightingOfficerIds);
        if (cause.kind() == TurnCause.Kind.OFFICER_DEFEATED || cause.kind() == TurnCause.Kind.OFFICER_VICTORIOUS) {
            recordIds.add(cause.officerRecordId());
        }
        AtlasOfficer holder = openRunCell == null ? null : state.officerAt(openRunCell);
        if (holder != null) {
            recordIds.add(holder.recordId());
        }
        return recordIds;
    }

    public static List<Intent> declaredIntents(AtlasState state) {
        return OfficerTurn.decodeIntents(state.declaredIntents());
    }

    public static TurnResult lastTurn(AtlasState state) {
        return TurnResult.decode(state.lastTurnResult());
    }

    public static boolean hasUnseenTurn(AtlasState state) {
        return state.officerTurn() > state.seenOfficerTurn();
    }

    public static AtlasOfficer fallenOfficer(AtlasState state, int recordId) {
        return lastTurn(state).fallen().get(recordId);
    }

    public static void addListener(OfficerTurnListener listener) {
        LISTENERS.add(listener);
    }

    public static void removeListener(OfficerTurnListener listener) {
        LISTENERS.remove(listener);
    }
}
