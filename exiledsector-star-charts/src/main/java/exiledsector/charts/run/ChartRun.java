package exiledsector.charts.run;

import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import exiledsector.Seeds;
import exiledsector.charts.atlas.AtlasEffects;
import exiledsector.charts.atlas.AtlasRunNode;
import exiledsector.charts.ChartIds;
import exiledsector.charts.content.ChartBossType;
import exiledsector.charts.content.ChartContent;
import exiledsector.charts.generation.AppliedEffectCodec;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.generation.ChartTiers;
import exiledsector.charts.layout.ChartLayout;
import exiledsector.data.TextCodec;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.regex.Pattern;

public final class ChartRun {

    static final String ID_SEPARATOR = "|";
    static final String STATE_SEPARATOR = ";";
    static final String STATE_VALUE_SEPARATOR = "=";

    private final String runId;
    private final String systemId;
    private final String outerWormholeId;
    private final String innerWormholeId;
    private final String originLocationId;
    private final float originX;
    private final float originY;
    private final int entriesAllowed;
    private int entriesUsed;
    private boolean outerCollapsed;
    private boolean returnRequested;
    private ChartRunState runState = ChartRunState.OPEN;
    private long layoutSeed;
    private String layoutType;
    private boolean layoutGenerated;
    private int tier;
    private String contentFaction;
    private String bossFleetId;
    private String bossFlagshipId;
    private String bossType;
    private int contentFleets;
    private int contentPois;
    private boolean objectiveComplete;
    private String chartData;
    private String anomalies;
    private String atlasNode;
    private String atlasTreeLines;
    private String atlasMapEffects;
    private String originEntityId;
    private String anomalyStates;
    private transient Map<String, String> parsedAnomalyStates;
    private transient int closeStepsDone;
    private transient Set<String> failedCloseSteps;
    private transient int closeRetries;

    public ChartRun(String runId, String originLocationId, float originX, float originY, int entriesAllowed) {
        this.runId = runId;
        this.systemId = ChartIds.systemId(runId);
        this.outerWormholeId = ChartIds.outerWormholeId(runId);
        this.innerWormholeId = ChartIds.innerWormholeId(runId);
        this.originLocationId = originLocationId;
        this.originX = originX;
        this.originY = originY;
        this.entriesAllowed = Math.max(1, entriesAllowed);
    }

    public static ChartRun adoptedWhileInside(String runId, String originLocationId, float originX, float originY) {
        ChartRun adopted = new ChartRun(runId, originLocationId, originX, originY, 1);
        adopted.entriesUsed = adopted.entriesAllowed;
        adopted.outerCollapsed = true;
        adopted.runState = ChartRunState.INSIDE;
        return adopted;
    }

    public String runId() {
        return runId;
    }

    public Random random(String purpose) {
        return Seeds.random(purpose + runId);
    }

    public Random random(String purpose, Object key) {
        return Seeds.random(purpose + runId + "|" + key);
    }

    public String systemId() {
        return systemId;
    }

    public StarSystemAPI system(SectorAPI sector) {
        return sector.getStarSystem(systemId);
    }

    public String outerWormholeId() {
        return outerWormholeId;
    }

    public String innerWormholeId() {
        return innerWormholeId;
    }

    public String originLocationId() {
        return originLocationId;
    }

    public float originX() {
        return originX;
    }

    public float originY() {
        return originY;
    }

    public void recordOriginEntity(String entityId) {
        originEntityId = entityId == null || entityId.isEmpty() ? null : entityId;
    }

    public String originEntityId() {
        return originEntityId;
    }

    public int entriesAllowed() {
        return entriesAllowed;
    }

    public int entriesUsed() {
        return entriesUsed;
    }

    public int entriesLeft() {
        return Math.max(0, entriesAllowed - entriesUsed);
    }

    public boolean isOuterCollapsed() {
        return outerCollapsed;
    }

    public void recordLayout(ChartLayout layout) {
        layoutSeed = layout.seed();
        layoutType = layout.systemType() == null ? null : layout.systemType().name();
        layoutGenerated = layout.generated();
    }

    public boolean hasLayout() {
        return layoutType != null;
    }

    public long layoutSeed() {
        return layoutSeed;
    }

    public String layoutType() {
        return layoutType;
    }

    public boolean isLayoutGenerated() {
        return layoutGenerated;
    }

    public void recordContent(ChartContent content) {
        tier = ChartTiers.clamp(content.tier());
        contentFaction = content.factionId();
        bossFleetId = content.bossFleetId();
        bossFlagshipId = content.bossFleetId() == null ? null : content.bossFlagshipId();
        bossType = content.bossFleetId() == null ? null : content.bossType().name();
        contentFleets = content.fleets();
        contentPois = content.pois();
        anomalies = join(content.anomalies());
        objectiveComplete = false;
    }

    public int tier() {
        return ChartTiers.clamp(tier);
    }

    public void recordChart(String encodedChart) {
        chartData = encodedChart == null || encodedChart.isEmpty() ? null : encodedChart;
    }

    public void recordAtlasNode(AtlasRunNode node) {
        atlasNode = node == null ? null : node.encode();
    }

    public AtlasRunNode atlasNode() {
        return AtlasRunNode.decode(atlasNode);
    }

    String atlasNodeData() {
        return atlasNode;
    }

    public void recordAtlasTreeLines(List<ChartGenContext.AppliedEffect> lines) {
        atlasTreeLines = lines == null || lines.isEmpty() ? null : AppliedEffectCodec.encode(lines);
    }

    public List<ChartGenContext.AppliedEffect> atlasTreeLines() {
        return AppliedEffectCodec.decode(atlasTreeLines);
    }

    String atlasTreeLinesData() {
        return atlasTreeLines;
    }

    public void recordAtlasMapEffects(AtlasEffects effects) {
        atlasMapEffects = effects == null ? null : effects.encode();
    }

    public AtlasEffects atlasMapEffects() {
        return atlasMapEffects == null ? null : AtlasEffects.decode(atlasMapEffects);
    }

    public String chartData() {
        return chartData;
    }

    public boolean hasChart() {
        return chartData != null;
    }

    public String contentFaction() {
        return contentFaction;
    }

    public boolean hasBoss() {
        return bossFleetId != null;
    }

    public String bossFleetId() {
        return bossFleetId;
    }

    public String bossFlagshipId() {
        return bossFlagshipId;
    }

    public void recordBossFlagship(String memberId) {
        if (bossFlagshipId == null && bossFleetId != null && memberId != null && !memberId.isEmpty()) {
            bossFlagshipId = memberId;
        }
    }

    public ChartBossType bossType() {
        return ChartBossType.parse(bossType);
    }

    public int contentFleets() {
        return contentFleets;
    }

    public int contentPois() {
        return contentPois;
    }

    public List<String> anomalyIds() {
        return split(anomalies);
    }

    String anomaliesData() {
        return anomalies;
    }

    public boolean isObjectiveComplete() {
        return objectiveComplete;
    }

    public boolean markObjectiveComplete() {
        if (objectiveComplete || !hasBoss()) {
            return false;
        }
        objectiveComplete = true;
        return true;
    }

    public String anomalyState(String key) {
        return anomalyStatesMap().get(key);
    }

    public void recordAnomalyState(String key, String value) {
        if (key == null || key.isEmpty() || key.contains(STATE_SEPARATOR) || key.contains(STATE_VALUE_SEPARATOR)) {
            return;
        }
        Map<String, String> states = anomalyStatesMap();
        if (value == null || value.isEmpty() || value.contains(STATE_SEPARATOR)) {
            states.remove(key);
        } else {
            states.put(key, value);
        }
        String encoded = TextCodec.encodeMap(states, STATE_SEPARATOR, STATE_VALUE_SEPARATOR);
        anomalyStates = encoded.isEmpty() ? null : encoded;
    }

    private Map<String, String> anomalyStatesMap() {
        if (parsedAnomalyStates == null) {
            parsedAnomalyStates = new LinkedHashMap<>();
            TextCodec.forEachEntry(anomalyStates, STATE_SEPARATOR, STATE_VALUE_SEPARATOR, TextCodec.KeyEnd.FIRST_SEPARATOR, parsedAnomalyStates::put);
        }
        return parsedAnomalyStates;
    }

    static String join(List<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return null;
        }
        List<String> kept = new ArrayList<>();
        for (String id : ids) {
            if (id != null && !id.isEmpty() && !id.contains(ID_SEPARATOR)) {
                kept.add(id);
            }
        }
        return kept.isEmpty() ? null : String.join(ID_SEPARATOR, kept);
    }

    static List<String> split(String joined) {
        if (joined == null || joined.isEmpty()) {
            return List.of();
        }
        return List.of(joined.split(Pattern.quote(ID_SEPARATOR)));
    }

    public boolean isReturnRequested() {
        return returnRequested;
    }

    public ChartRunState runState() {
        if (runState == null) {
            runState = ChartRunState.CLOSING;
        }
        return runState;
    }

    public boolean canEnter() {
        return runState() == ChartRunState.OPEN && !outerCollapsed && entriesLeft() > 0;
    }

    public boolean recordArrival() {
        if (runState() != ChartRunState.OPEN) {
            return false;
        }
        entriesUsed = Math.min(entriesAllowed, entriesUsed + 1);
        runState = ChartRunState.INSIDE;
        returnRequested = false;
        if (entriesLeft() == 0 && !outerCollapsed) {
            outerCollapsed = true;
            return true;
        }
        return false;
    }

    public void requestReturn() {
        if (runState() == ChartRunState.INSIDE || runState() == ChartRunState.CLOSING) {
            returnRequested = true;
        }
    }

    public void cancelReturn() {
        returnRequested = false;
    }

    public ChartRunState recordLeftSystem() {
        if (runState() == ChartRunState.INSIDE) {
            boolean outerStillOpen = returnRequested && !outerCollapsed && entriesLeft() > 0;
            runState = outerStillOpen ? ChartRunState.OPEN : ChartRunState.CLOSING;
        }
        returnRequested = false;
        return runState;
    }

    public boolean collapseOuter() {
        if (runState() != ChartRunState.OPEN) {
            return false;
        }
        outerCollapsed = true;
        runState = ChartRunState.CLOSING;
        return true;
    }

    public void beginClosing() {
        if (runState() != ChartRunState.CLOSED) {
            runState = ChartRunState.CLOSING;
        }
    }

    public void resumeInside() {
        if (runState() == ChartRunState.CLOSING) {
            runState = ChartRunState.INSIDE;
        }
    }

    public void markClosed() {
        runState = ChartRunState.CLOSED;
    }

    public int closeStepsDone() {
        return closeStepsDone;
    }

    public void markCloseStepDone() {
        closeStepsDone++;
    }

    public void retryClose() {
        closeStepsDone = 0;
        closeRetries++;
    }

    public int closeRetries() {
        return closeRetries;
    }

    public boolean recordCloseStepFailed(String stepName) {
        if (failedCloseSteps == null) {
            failedCloseSteps = new HashSet<>();
        }
        return failedCloseSteps.add(stepName);
    }

    public void recordCloseStepSucceeded(String stepName) {
        if (failedCloseSteps != null) {
            failedCloseSteps.remove(stepName);
        }
    }

    public Set<String> failedCloseSteps() {
        return failedCloseSteps == null ? Set.of() : Set.copyOf(failedCloseSteps);
    }
}
