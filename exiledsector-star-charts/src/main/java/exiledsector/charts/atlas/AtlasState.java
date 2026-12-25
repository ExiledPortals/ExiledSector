package exiledsector.charts.atlas;

import com.fs.starfarer.api.campaign.SectorAPI;
import exiledsector.charts.officer.AtlasOfficer;
import exiledsector.charts.officer.reward.CarriedItem;
import exiledsector.persistence.SaveData;
import exiledsector.charts.atlas.territory.TerritoryFactions;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class AtlasState implements AtlasMemory {

    public static final String PERSISTENT_KEY = "exiledSector_atlasState";
    public static final int COMPLETED = 1;
    public static final int FAILED = 2;
    public static final int ANOMALIES_SPENT = 4;
    public static final int INFESTATION_CLEARED = 8;
    public static final int ATTEMPTED = 16;
    public static final int LANES_REVEALED = 32;
    public static final int MAX_ATLAS_SKILL_POINTS = 100;
    public static final int FLAGSHIP_ROLL = 1;
    public static final int ATLAS_LOADOUTS = 3;
    static final String FLAG_SEPARATOR = ",";
    private static final Random SEEDS = new Random();
    private static final Set<String> REMOVED_ANOMALY_IDS = Set.of("powerful_boss", "asteroid_storm");

    private final long seed;
    private final int generatorVersion;
    private Map<Long, Integer> cellFlags = new HashMap<>();
    private Map<Long, String> siteRegions = new HashMap<>();
    private Map<Long, String> chunkUnlocks = new HashMap<>();
    private Set<Integer> clearedTiers = new HashSet<>();
    private Map<Integer, String> anomalyRecords = new TreeMap<>();
    private int nextAnomalyRecord;
    private Map<Long, Long> territoryClaims = new HashMap<>();
    private Set<Long> decidedChunks = new HashSet<>();
    private Map<Integer, String> officerRecords = new TreeMap<>();
    private int lastOfficerRecordId;
    private int officerTurn;
    private int seenOfficerTurn;
    private int otherBossKills;
    private List<String> declaredIntents = new ArrayList<>();
    private List<String> lastTurnResult = new ArrayList<>();
    private List<String> leftBehindItems = new ArrayList<>();
    private Map<String, Boolean> decidedContests = new HashMap<>();
    private Set<String> contestsWithLoserBeatenByPlayer = new HashSet<>();
    private Set<String> contestsWithWinnerBeatenByPlayer = new HashSet<>();
    private int atlasPoints;
    private Integer pointsSpentBeforeCaps;
    private Set<String> atlasTreeNodeIds;
    private List<TreeSet<String>> atlasTreeLoadouts = emptyLoadouts();
    private int activeAtlasLoadout;
    private List<String> treeEffectSnapshots = new ArrayList<>();
    private Map<Long, Integer> revealSnapshots = new HashMap<>();
    private Map<Long, Integer> completionSnapshots = new HashMap<>();
    private int keyFragments;
    private int flagshipRoll;
    private Set<String> activeCatalystIds = new LinkedHashSet<>();
    private transient Map<Integer, AtlasOfficer> decodedOfficers;
    private transient Map<Long, AtlasOfficer> activeOfficersByCentre;
    private transient long fillFingerprint;
    private transient List<AtlasEffects> decodedSnapshots;
    private transient boolean removedAnomaliesPurged;

    public AtlasState(long seed) {
        this.seed = seed;
        this.generatorVersion = AtlasGenerator.VERSION;
        this.flagshipRoll = FLAGSHIP_ROLL;
        this.pointsSpentBeforeCaps = 0;
    }

    public static AtlasState get(SectorAPI sector) {
        AtlasState existing = SaveData.findOrNull(PERSISTENT_KEY, AtlasState.class);
        if (existing != null) {
            return existing.repaired();
        }
        AtlasState created = new AtlasState(SEEDS.nextLong());
        SaveData.put(PERSISTENT_KEY, created);
        return created;
    }

    public static AtlasState getIfCreated(SectorAPI sector) {
        AtlasState existing = sector == null ? null : SaveData.findOrNull(PERSISTENT_KEY, AtlasState.class);
        return existing == null ? null : existing.repaired();
    }

    AtlasState repaired() {
        if (cellFlags == null) {
            cellFlags = new HashMap<>();
        }
        if (siteRegions == null) {
            siteRegions = new HashMap<>();
        }
        if (chunkUnlocks == null) {
            chunkUnlocks = new HashMap<>();
        }
        if (clearedTiers == null) {
            clearedTiers = new HashSet<>();
        }
        if (anomalyRecords == null) {
            anomalyRecords = new TreeMap<>();
        }
        if (!removedAnomaliesPurged) {
            anomalyRecords.entrySet().removeIf(entry -> isRemovedAnomaly(AtlasAnomalyRecord.decode(entry.getKey(), entry.getValue())));
            removedAnomaliesPurged = true;
        }
        if (territoryClaims == null) {
            territoryClaims = new HashMap<>();
        }
        if (decidedChunks == null) {
            decidedChunks = new HashSet<>();
        }
        if (officerRecords == null) {
            officerRecords = new TreeMap<>();
        }
        if (declaredIntents == null) {
            declaredIntents = new ArrayList<>();
        }
        if (lastTurnResult == null) {
            lastTurnResult = new ArrayList<>();
        }
        if (leftBehindItems == null) {
            leftBehindItems = new ArrayList<>();
        }
        if (decidedContests == null) {
            decidedContests = new HashMap<>();
        }
        if (contestsWithLoserBeatenByPlayer == null) {
            contestsWithLoserBeatenByPlayer = new HashSet<>();
        }
        if (contestsWithWinnerBeatenByPlayer == null) {
            contestsWithWinnerBeatenByPlayer = new HashSet<>();
        }
        repairLoadouts();
        if (treeEffectSnapshots == null) {
            treeEffectSnapshots = new ArrayList<>();
        }
        if (revealSnapshots == null) {
            revealSnapshots = new HashMap<>();
        }
        if (completionSnapshots == null) {
            completionSnapshots = new HashMap<>();
        }
        if (activeCatalystIds == null) {
            activeCatalystIds = new LinkedHashSet<>();
        }
        atlasPoints = Math.min(MAX_ATLAS_SKILL_POINTS, atlasPoints);
        if (pointsSpentBeforeCaps == null) {
            pointsSpentBeforeCaps = Math.min(atlasPoints, mostNodesInALoadout());
        }
        return this;
    }

    private int mostNodesInALoadout() {
        return atlasTreeLoadouts.stream().mapToInt(Set::size).max().orElse(0);
    }

    private static List<TreeSet<String>> emptyLoadouts() {
        List<TreeSet<String>> loadouts = new ArrayList<>();
        for (int loadout = 0; loadout < ATLAS_LOADOUTS; loadout++) {
            loadouts.add(new TreeSet<>());
        }
        return loadouts;
    }

    private void repairLoadouts() {
        if (atlasTreeLoadouts == null) {
            atlasTreeLoadouts = emptyLoadouts();
        }
        atlasTreeLoadouts.replaceAll(loadout -> loadout == null ? new TreeSet<>() : loadout);
        while (atlasTreeLoadouts.size() < ATLAS_LOADOUTS) {
            atlasTreeLoadouts.add(new TreeSet<>());
        }
        if (atlasTreeNodeIds != null) {
            atlasTreeLoadouts.get(0).addAll(atlasTreeNodeIds);
            atlasTreeNodeIds = null;
        }
        if (activeAtlasLoadout < 0 || activeAtlasLoadout >= ATLAS_LOADOUTS) {
            activeAtlasLoadout = 0;
        }
    }

    private static boolean isRemovedAnomaly(AtlasAnomalyRecord record) {
        return record != null && REMOVED_ANOMALY_IDS.contains(record.anomalyId());
    }

    public long seed() {
        return seed;
    }

    public int generatorVersion() {
        return generatorVersion;
    }

    public boolean has(AtlasCell cell, int flag) {
        if (flag == COMPLETED && cell.equals(AtlasCell.ORIGIN)) {
            return true;
        }
        return (cellFlags.getOrDefault(cell.pack(), 0) & flag) != 0;
    }

    public void add(AtlasCell cell, int flag) {
        cellFlags.merge(cell.pack(), flag, (current, added) -> current | added);
    }

    public boolean isCompleted(AtlasCell cell) {
        return has(cell, COMPLETED);
    }

    public Set<AtlasCell> cellsWith(int flag) {
        Set<AtlasCell> cells = new LinkedHashSet<>();
        cellFlags.forEach((packed, flags) -> {
            if ((flags & flag) != 0) {
                cells.add(AtlasCell.unpack(packed));
            }
        });
        return cells;
    }

    public Set<AtlasCell> completedCells() {
        Set<AtlasCell> completed = new LinkedHashSet<>(List.of(AtlasCell.ORIGIN));
        cellFlags.forEach((packed, flags) -> {
            if ((flags & COMPLETED) != 0) {
                completed.add(AtlasCell.unpack(packed));
            }
        });
        return completed;
    }

    @Override
    public String recordedRegion(long siteKey) {
        return siteRegions.get(siteKey);
    }

    @Override
    public Boolean unlockedAtReveal(long chunkKey, String unlock) {
        String recorded = chunkUnlocks.get(chunkKey);
        if (recorded == null) {
            return null;
        }
        return List.of(recorded.split(FLAG_SEPARATOR)).contains(unlock);
    }

    @Override
    public String claimedFaction(AtlasCell cell) {
        AtlasOfficer holder = holderOf(cell);
        return holder == null ? null : holder.factionId();
    }

    @Override
    public String territoryAt(AtlasCell cell) {
        AtlasOfficer holder = holderOf(cell);
        return holder == null ? null : TerritoryFactions.territoryId(holder.factionId(), holder.commandCentre());
    }

    private AtlasOfficer holderOf(AtlasCell cell) {
        Long centre = territoryClaims.get(cell.pack());
        return centre == null ? null : activeOfficersByCentre().get(centre);
    }

    public void recordReveal(AtlasGenerator generator, Collection<AtlasCell> revealed) {
        recordSnapshots(revealSnapshots, revealed, generator.effects());
        recordSnapshots(completionSnapshots, completedCells(), generator.effects());
        String flags = String.join(FLAG_SEPARATOR, new TreeSet<>(generator.unlockFlags()));
        for (AtlasCell cell : revealed) {
            for (AtlasBiome biome : generator.biomeContenders(cell)) {
                siteRegions.putIfAbsent(biome.siteKey(), biome.regionId());
            }
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (chunkUnlocks.putIfAbsent(AtlasGenerator.chunkKey(cell.chunkX() + dx, cell.chunkY() + dy), flags) == null) {
                        recordChunkSites(generator, cell.chunkX() + dx, cell.chunkY() + dy);
                    }
                }
            }
        }
    }

    private void recordChunkSites(AtlasGenerator generator, int chunkX, int chunkY) {
        for (AtlasCell cell : AtlasSpecialPlacer.cellsOf(chunkX, chunkY)) {
            for (AtlasBiome biome : generator.biomeContenders(cell)) {
                siteRegions.putIfAbsent(biome.siteKey(), biome.regionId());
            }
        }
    }

    public int recordedSites() {
        return siteRegions.size();
    }

    public boolean clearTier(int tier) {
        return clearedTiers.add(tier);
    }

    public Set<Integer> clearedTiers() {
        return new TreeSet<>(clearedTiers);
    }

    public void addAtlasPoints(int points) {
        atlasPoints = Math.min(MAX_ATLAS_SKILL_POINTS, atlasPoints + Math.max(0, points));
    }

    public int earnedAtlasPoints() {
        return atlasPoints;
    }

    int pointsSpentBeforeCaps() {
        return pointsSpentBeforeCaps == null ? 0 : pointsSpentBeforeCaps;
    }

    public Set<String> atlasTreeNodeIds() {
        return atlasTreeNodeIds(activeAtlasLoadout);
    }

    public Set<String> atlasTreeNodeIds(int loadout) {
        return Collections.unmodifiableSet(atlasTreeLoadouts.get(loadout));
    }

    public void setAtlasTreeNodeIds(Collection<String> nodeIds) {
        atlasTreeLoadouts.set(activeAtlasLoadout, new TreeSet<>(nodeIds));
    }

    public int activeAtlasLoadout() {
        return activeAtlasLoadout;
    }

    public boolean selectAtlasLoadout(int loadout) {
        if (loadout < 0 || loadout >= ATLAS_LOADOUTS || loadout == activeAtlasLoadout) {
            return false;
        }
        activeAtlasLoadout = loadout;
        return true;
    }

    @Override
    public AtlasEffects revealedWith(AtlasCell cell) {
        return snapshot(revealSnapshots.get(cell.pack()));
    }

    public AtlasEffects completedWith(AtlasCell cell) {
        return snapshot(completionSnapshots.get(cell.pack()));
    }

    public void recordSighting(AtlasGenerator generator, Collection<AtlasCell> sighted) {
        recordSnapshots(revealSnapshots, sighted, generator.effects());
    }

    public void recordCompletion(AtlasCell cell, AtlasEffects treeEffects) {
        recordSnapshots(completionSnapshots, List.of(cell), treeEffects);
    }

    private void recordSnapshots(Map<Long, Integer> snapshots, Collection<AtlasCell> cells, AtlasEffects treeEffects) {
        Integer snapshotIndex = null;
        for (AtlasCell cell : cells) {
            if (!snapshots.containsKey(cell.pack())) {
                if (snapshotIndex == null) {
                    snapshotIndex = snapshotIndex(treeEffects);
                }
                snapshots.put(cell.pack(), snapshotIndex);
            }
        }
    }

    private int snapshotIndex(AtlasEffects treeEffects) {
        String encoded = treeEffects.encode();
        int existing = treeEffectSnapshots.indexOf(encoded);
        if (existing >= 0) {
            return existing;
        }
        treeEffectSnapshots.add(encoded);
        decodedSnapshots = null;
        return treeEffectSnapshots.size() - 1;
    }

    private AtlasEffects snapshot(Integer snapshotIndex) {
        if (snapshotIndex == null || snapshotIndex < 0 || snapshotIndex >= treeEffectSnapshots.size()) {
            return null;
        }
        if (decodedSnapshots == null) {
            decodedSnapshots = treeEffectSnapshots.stream().map(AtlasEffects::decode).toList();
        }
        return decodedSnapshots.get(snapshotIndex);
    }

    public List<String> activeCatalystIds() {
        return List.copyOf(activeCatalystIds);
    }

    public boolean isCatalystOn(String itemId) {
        return activeCatalystIds.contains(itemId);
    }

    public boolean setCatalystOn(String itemId, boolean on) {
        return on ? activeCatalystIds.add(itemId) : activeCatalystIds.remove(itemId);
    }

    public void addKeyFragment() {
        keyFragments++;
    }

    public int keyFragments() {
        return keyFragments;
    }

    public List<AtlasAnomalyRecord> anomalyRecords() {
        List<AtlasAnomalyRecord> records = new ArrayList<>();
        anomalyRecords.forEach((recordId, text) -> {
            AtlasAnomalyRecord record = AtlasAnomalyRecord.decode(recordId, text);
            if (record != null) {
                records.add(record);
            }
        });
        return records;
    }

    public List<AtlasAnomalyRecord> anomalyRecords(AtlasCell cell) {
        return anomalyRecords().stream().filter(record -> record.cell().equals(cell)).toList();
    }

    public AtlasAnomalyRecord anomalyRecord(int recordId) {
        return AtlasAnomalyRecord.decode(recordId, anomalyRecords.get(recordId));
    }

    int insertAnomaly(AtlasCell cell, String anomalyId, AtlasAnomalyRecord.Source source, AtlasAnomalyRecord.Chain chain) {
        int recordId = ++nextAnomalyRecord;
        anomalyRecords.put(recordId, new AtlasAnomalyRecord(recordId, cell, anomalyId, source, chain).encode());
        return recordId;
    }

    boolean moveAnomaly(int recordId, AtlasCell target, AtlasAnomalyRecord.Chain chain) {
        AtlasAnomalyRecord record = anomalyRecord(recordId);
        if (record == null) {
            return false;
        }
        anomalyRecords.put(recordId, record.movedTo(target, chain).encode());
        return true;
    }

    public boolean removeAnomaly(int recordId) {
        return anomalyRecords.remove(recordId) != null;
    }

    void spendInsertedAnomalies(AtlasCell cell) {
        anomalyRecords(cell).forEach(record -> anomalyRecords.remove(record.recordId()));
    }

    void spendUnchainedAnomalies(AtlasCell cell) {
        anomalyRecords(cell).stream().filter(record -> record.chain() == null).forEach(record -> anomalyRecords.remove(record.recordId()));
    }

    public List<AtlasOfficer> officers() {
        return List.copyOf(decodedOfficers().values());
    }

    public AtlasOfficer officer(int recordId) {
        return decodedOfficers().get(recordId);
    }

    public AtlasOfficer officerAt(AtlasCell commandCentre) {
        return activeOfficersByCentre().get(commandCentre.pack());
    }

    public void putOfficer(AtlasOfficer officer) {
        officerRecords.put(officer.recordId(), officer.encode());
        lastOfficerRecordId = Math.max(lastOfficerRecordId, officer.recordId());
        forgetDecodedOfficers();
    }

    public boolean removeOfficer(int recordId) {
        boolean removed = officerRecords.remove(recordId) != null;
        forgetDecodedOfficers();
        return removed;
    }

    public int newOfficerRecordId() {
        int highestHeld = officerRecords.keySet().stream().mapToInt(Integer::intValue).max().orElse(0);
        lastOfficerRecordId = Math.max(lastOfficerRecordId, highestHeld) + 1;
        return lastOfficerRecordId;
    }

    public int flagshipRoll() {
        return flagshipRoll;
    }

    public void setFlagshipRoll(int roll) {
        flagshipRoll = roll;
    }

    public int officerTurn() {
        return officerTurn;
    }

    public int advanceOfficerTurn() {
        return ++officerTurn;
    }

    public int seenOfficerTurn() {
        return seenOfficerTurn;
    }

    public void markOfficerTurnSeen() {
        seenOfficerTurn = officerTurn;
    }

    public void markOfficerTurnUnseen() {
        seenOfficerTurn = Math.min(seenOfficerTurn, officerTurn - 1);
    }

    public void leaveBehind(List<CarriedItem> items) {
        List<CarriedItem> joined = CarriedItem.joined(leftBehind(), items);
        leftBehindItems = new ArrayList<>(joined.stream().map(CarriedItem::toToken).toList());
    }

    public List<CarriedItem> leftBehind() {
        return leftBehindItems.stream().map(CarriedItem::fromToken).filter(Objects::nonNull).toList();
    }

    public AtlasOfficer withLeftBehindItems(AtlasOfficer newcomer) {
        if (leftBehindItems.isEmpty()) {
            return newcomer;
        }
        AtlasOfficer carrying = newcomer.withCarried(CarriedItem.joined(newcomer.carried(), leftBehind()));
        leftBehindItems = new ArrayList<>();
        return carrying;
    }

    public int otherBossKills() {
        return otherBossKills;
    }

    public int addOtherBossKill() {
        return ++otherBossKills;
    }

    public void clearOtherBossKills() {
        otherBossKills = 0;
    }

    public List<String> declaredIntents() {
        return List.copyOf(declaredIntents);
    }

    public void setDeclaredIntents(List<String> intentLines) {
        declaredIntents = new ArrayList<>(intentLines);
    }

    public Boolean decidedContest(String intentLine) {
        return decidedContests.get(intentLine);
    }

    public void decideContest(String intentLine, boolean attackerWins, boolean loserBeatenByPlayer, boolean winnerBeatenByPlayer) {
        decidedContests.put(intentLine, attackerWins);
        markContest(contestsWithLoserBeatenByPlayer, intentLine, loserBeatenByPlayer);
        markContest(contestsWithWinnerBeatenByPlayer, intentLine, winnerBeatenByPlayer);
    }

    private static void markContest(Set<String> contests, String intentLine, boolean marked) {
        if (marked) {
            contests.add(intentLine);
        } else {
            contests.remove(intentLine);
        }
    }

    public boolean contestLoserBeatenByPlayer(String intentLine) {
        return contestsWithLoserBeatenByPlayer.contains(intentLine);
    }

    public boolean contestWinnerBeatenByPlayer(String intentLine) {
        return contestsWithWinnerBeatenByPlayer.contains(intentLine);
    }

    public void clearDecidedContests() {
        decidedContests.clear();
        contestsWithLoserBeatenByPlayer.clear();
        contestsWithWinnerBeatenByPlayer.clear();
    }

    public List<String> lastTurnResult() {
        return List.copyOf(lastTurnResult);
    }

    public void setLastTurnResult(List<String> resultLines) {
        lastTurnResult = new ArrayList<>(resultLines);
    }

    private Map<Integer, AtlasOfficer> decodedOfficers() {
        if (decodedOfficers == null) {
            Map<Integer, AtlasOfficer> decoded = new LinkedHashMap<>();
            officerRecords.forEach((recordId, text) -> {
                AtlasOfficer officer = AtlasOfficer.decode(recordId, text);
                if (officer != null) {
                    decoded.put(recordId, officer);
                }
            });
            decodedOfficers = decoded;
        }
        return decodedOfficers;
    }

    private Map<Long, AtlasOfficer> activeOfficersByCentre() {
        if (activeOfficersByCentre == null) {
            Map<Long, AtlasOfficer> byCentre = new HashMap<>();
            for (AtlasOfficer officer : decodedOfficers().values()) {
                if (officer.isActive()) {
                    byCentre.putIfAbsent(officer.commandCentre().pack(), officer);
                }
            }
            activeOfficersByCentre = byCentre;
        }
        return activeOfficersByCentre;
    }

    private void forgetDecodedOfficers() {
        decodedOfficers = null;
        activeOfficersByCentre = null;
    }

    public AtlasCell commandCentreOf(AtlasCell cell) {
        AtlasOfficer holder = holderOf(cell);
        return holder == null ? null : holder.commandCentre();
    }

    public boolean isClaimed(AtlasCell cell) {
        return holderOf(cell) != null;
    }

    public void claim(AtlasCell cell, AtlasCell commandCentre) {
        territoryClaims.put(cell.pack(), commandCentre.pack());
    }

    public boolean release(AtlasCell cell) {
        return territoryClaims.remove(cell.pack()) != null;
    }

    public Set<AtlasCell> claimsOf(AtlasCell commandCentre) {
        Set<AtlasCell> claims = new LinkedHashSet<>();
        new TreeMap<>(territoryClaims).forEach((packed, centre) -> {
            if (centre == commandCentre.pack()) {
                claims.add(AtlasCell.unpack(packed));
            }
        });
        return claims;
    }

    public Map<AtlasCell, AtlasCell> claims() {
        Map<AtlasCell, AtlasCell> claims = new LinkedHashMap<>();
        new TreeMap<>(territoryClaims).forEach((packed, centre) -> claims.put(AtlasCell.unpack(packed), AtlasCell.unpack(centre)));
        return claims;
    }

    public void breakUp(AtlasCell commandCentre) {
        territoryClaims.values().removeIf(centre -> centre == commandCentre.pack());
    }

    public boolean decideChunk(long chunkKey) {
        return decidedChunks.add(chunkKey);
    }

    public boolean fillFingerprintChanged(long fingerprint) {
        if (fingerprint == fillFingerprint) {
            return false;
        }
        fillFingerprint = fingerprint;
        return true;
    }
}
