package exiledsector.charts.officer.turn;

import exiledsector.charts.atlas.AtlasCell;
import exiledsector.charts.atlas.AtlasState;
import exiledsector.charts.atlas.AtlasTerritoryPlacer;
import exiledsector.charts.officer.AtlasOfficer;
import exiledsector.charts.officer.FlagshipCatalogue;
import exiledsector.charts.officer.OfficerRank;
import exiledsector.charts.officer.OfficerRanks;
import exiledsector.charts.officer.OfficerRolls;
import exiledsector.charts.officer.OfficerSeats;
import exiledsector.charts.officer.ScavengeRoll;
import exiledsector.charts.officer.StartingItemRoll;
import exiledsector.charts.officer.TrophyRefit;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;

final class TurnBoard {

    static final long SEED = 0x51e7L;
    static final int GRID_RADIUS = 6;
    static final TurnRules ATTACKER_WINS = new TurnRules(4, 6f, 100f, 0f, 0f, 1, 3, 2, 0, 50, 6, 2, 3, Map.of());
    static final TurnRules DEFENDER_WINS = new TurnRules(4, 6f, 0f, 0f, 0f, 1, 3, 2, 0, 50, 6, 2, 3, Map.of());

    private TurnBoard() {
    }

    record GridTerrain(AtlasState state) implements TurnTerrain {

        @Override
        public Collection<AtlasCell> lanes(AtlasCell cell) {
            List<AtlasCell> lanes = new ArrayList<>();
            for (AtlasCell lane : List.of(new AtlasCell(cell.gridX() + 1, cell.gridY()), new AtlasCell(cell.gridX() - 1, cell.gridY()),
                    new AtlasCell(cell.gridX(), cell.gridY() + 1), new AtlasCell(cell.gridX(), cell.gridY() - 1))) {
                if (onGrid(lane)) {
                    lanes.add(lane);
                }
            }
            return lanes;
        }

        @Override
        public boolean canClaim(AtlasCell cell) {
            return onGrid(cell) && !state.isClaimed(cell);
        }

        private static boolean onGrid(AtlasCell cell) {
            return Math.abs(cell.gridX()) <= GRID_RADIUS && Math.abs(cell.gridY()) <= GRID_RADIUS;
        }
    }

    static AtlasOfficer place(AtlasState state, int recordId, String factionId, String rankId, AtlasCell centre, AtlasCell... claims) {
        AtlasOfficer officer = AtlasOfficer.waiting(recordId, factionId, rankId, "steady",
                        new AtlasOfficer.OfficerSeeds(recordId, recordId + 1L, recordId + 2L, recordId + 3L), null)
                .seatedAt(rankId, freeSeat(state, rankId))
                .takingCommand(centre, AtlasTerritoryPlacer.history(AtlasTerritoryPlacer.ARRIVED_HISTORY, centre));
        state.putOfficer(officer);
        state.claim(centre, centre);
        for (AtlasCell claim : claims) {
            state.claim(claim, centre);
        }
        return officer;
    }

    static AtlasState crowdedBoard(long seed) {
        AtlasState state = new AtlasState(seed);
        List<String> factionIds = List.of("hegemony", "pirates", "tritachyon");
        List<String> rankIds = OfficerRanks.all().stream().map(OfficerRank::id).toList();
        int recordId = 1;
        for (int gridX = -6; gridX <= 6; gridX += 3) {
            for (int gridY = -6; gridY <= 6; gridY += 3) {
                place(state, recordId, factionIds.get(recordId % factionIds.size()), rankIds.get(recordId % rankIds.size()),
                        new AtlasCell(gridX, gridY));
                recordId++;
            }
        }
        return state;
    }

    static int freeSeat(AtlasState state, String rankId) {
        int seat = 0;
        while (OfficerSeats.seated(state.officers(), rankId, seat) != null) {
            seat++;
        }
        return seat;
    }

    static TurnSetup setup(TurnRules rules) {
        return setup(rules, IntentResolvers.ABSTRACT, null, Intent.NO_OFFICER);
    }

    static TurnSetup setup(TurnRules rules, IntentResolvers resolvers, AtlasCell openRunCell, int openRunOfficerId) {
        return setup(rules, resolvers, openRunCell, openRunOfficerId == Intent.NO_OFFICER ? Set.of() : Set.of(openRunOfficerId));
    }

    static TurnSetup setup(TurnRules rules, IntentResolvers resolvers, AtlasCell openRunCell, Set<Integer> openRunOfficerIds) {
        return new TurnSetup(rules, OfficerRanks.all(), resolvers, openRunCell, openRunOfficerIds, OfficerRolls.NONE);
    }

    static TurnSetup setup(TurnRules rules, StartingItemRoll startingItems) {
        return new TurnSetup(rules, OfficerRanks.all(), IntentResolvers.ABSTRACT, null, Set.of(),
                new OfficerRolls(FlagshipCatalogue.NONE, startingItems, ScavengeRoll.NONE, OfficerBoons.NONE, TrophyRefit.NONE));
    }

    static TurnSetup scavengingSetup(TurnRules rules, AtlasCell openRunCell, Set<Integer> openRunOfficerIds, ScavengeRoll scavenges) {
        return new TurnSetup(rules, OfficerRanks.all(), IntentResolvers.ABSTRACT, openRunCell, openRunOfficerIds,
                new OfficerRolls(FlagshipCatalogue.NONE, StartingItemRoll.NONE, scavenges, OfficerBoons.NONE, TrophyRefit.NONE));
    }

    static TurnResult take(AtlasState state, TurnCause cause, TurnSetup setup) {
        return OfficerTurn.take(new GridTerrain(state), state, cause, setup);
    }

    static void declare(AtlasState state, Intent... intents) {
        state.setDeclaredIntents(Stream.of(intents).map(Intent::encode).toList());
    }

    static void update(AtlasState state, int recordId, UnaryOperator<AtlasOfficer> change) {
        state.putOfficer(change.apply(state.officer(recordId)));
    }
}
