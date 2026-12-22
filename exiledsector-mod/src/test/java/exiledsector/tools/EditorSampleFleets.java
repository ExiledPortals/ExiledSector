package exiledsector.tools;

import exiledsector.effects.NpcSampleFleets;
import exiledsector.skills.npc.level.NpcBuildQuality;
import exiledsector.skills.npc.modpool.EnabledModList;
import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.skills.npc.modpool.ModPool;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class EditorSampleFleets implements AutoCloseable {

    static final String FLEET_REQUEST_KEY = "sampleFleet";
    static final String SLOT_EXAMPLES_REQUEST_KEY = "slotExamples";
    static final String CONTENT_REQUEST_KEY = "sampleContent";
    static final int DEFAULT_FLEET_POINTS = 150;
    static final int DEFAULT_EXAMPLE_COUNT = 3;
    private static final long DEFAULT_SEED = 1L;
    private static final long NANOS_PER_MILLI = 1_000_000L;
    private static final String WORKER_NAME = "editor-sample-fleets";

    private final ExecutorService worker = Executors.newSingleThreadExecutor(task -> {
        Thread workerThread = new Thread(task, WORKER_NAME);
        workerThread.setDaemon(true);
        return workerThread;
    });
    private final SampleContent servedContent;
    private final Path modsFolder;
    private EnabledModList enabledMods;
    private NpcSampleFleets sampleFleets;

    EditorSampleFleets() {
        this(SampleContent.VANILLA, null);
    }

    private EditorSampleFleets(SampleContent servedContent, Path modsFolder) {
        this.servedContent = servedContent;
        this.modsFolder = modsFolder;
    }

    static EditorSampleFleets modded(Path modsFolder) {
        return new EditorSampleFleets(SampleContent.MODDED, modsFolder);
    }

    SampleContent servedContent() {
        return servedContent;
    }

    JSONObject fleet(JSONObject request) throws JSONException {
        NpcSampleFleets.Request sampleRequest = sampleRequestOf(request);
        return onWorker(request, () -> sampleFleets().fleet(sampleRequest));
    }

    JSONObject slotExamples(JSONObject request) throws JSONException {
        NpcSampleFleets.Request sampleRequest = sampleRequestOf(request);
        String slotId = request.getString("slot");
        int count = request.optInt("count", DEFAULT_EXAMPLE_COUNT);
        return onWorker(request, () -> sampleFleets().slotExamples(sampleRequest, slotId, count));
    }

    JSONObject content(JSONObject request) throws JSONException {
        return onWorker(request, this::contentJson);
    }

    static NpcSampleFleets.Request sampleRequestOf(JSONObject request) throws JSONException {
        String fleetType = request.optString("fleetType", "");
        return new NpcSampleFleets.Request(request.getString("plan"), request.getString("faction"), fleetType.isEmpty() ? null : fleetType,
                request.optInt("fleetPoints", DEFAULT_FLEET_POINTS), NpcBuildQuality.valueOf(request.optString("quality", NpcBuildQuality.FACTION.name())),
                request.has("level") && !request.isNull("level") ? Integer.valueOf(request.getInt("level")) : null,
                request.optLong("seed", DEFAULT_SEED));
    }

    private JSONObject onWorker(JSONObject request, Callable<JSONObject> work) throws JSONException {
        SampleContent requestedContent = SampleContent.of(request);
        if (requestedContent != servedContent) {
            return new JSONObject().put("error", "This helper builds " + servedContent.id() + " samples, not " + requestedContent.id());
        }
        if (!NpcSampleFleets.available()) {
            return new JSONObject().put("error", "Sample fleets need the vanilla game data");
        }
        long startedAt = System.nanoTime();
        try {
            return worker.submit(work).get().put("millis", (System.nanoTime() - startedAt) / NANOS_PER_MILLI);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new JSONObject().put("error", "Building the sample fleet was interrupted");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            return new JSONObject().put("error", cause.getMessage() == null ? cause.toString() : cause.getMessage());
        }
    }

    private JSONObject contentJson() throws Exception {
        JSONArray factions = sampleFleets().moddedFactions();
        JSONArray mods = new JSONArray();
        JSONArray skipped = new JSONArray();
        List<String> addedDependencyIds = List.of();
        List<String> missingIds = List.of();
        if (enabledMods != null) {
            for (ModPool.PoolMod mod : enabledMods.mods()) {
                mods.put(new JSONObject().put("id", mod.id()).put("name", mod.name()).put("folder", mod.folder().toString()));
            }
            for (EnabledModList.Skip skip : enabledMods.skips()) {
                skipped.put(new JSONObject().put("id", skip.modId()).put("reason", skip.reason()));
            }
            addedDependencyIds = enabledMods.addedDependencyIds();
            missingIds = enabledMods.missingIds();
        }
        return new JSONObject().put("content", servedContent.id()).put("mods", mods).put("addedDependencies", new JSONArray(addedDependencyIds))
                .put("missing", new JSONArray(missingIds)).put("skipped", skipped).put("factions", factions);
    }

    private NpcSampleFleets sampleFleets() throws Exception {
        if (sampleFleets == null) {
            sampleFleets = servedContent == SampleContent.MODDED ? openModded() : NpcSampleFleets.open();
        }
        return sampleFleets;
    }

    private NpcSampleFleets openModded() throws Exception {
        enabledMods = EnabledModList.read(modsFolder);
        GameContent.use(enabledMods.content());
        Map<String, String> modNamesById = new HashMap<>();
        enabledMods.mods().forEach(mod -> modNamesById.put(mod.id(), mod.name()));
        return NpcSampleFleets.open(modNamesById);
    }

    @Override
    public void close() throws Exception {
        worker.submit(() -> {
            if (sampleFleets != null) {
                sampleFleets.close();
                sampleFleets = null;
            }
        }).get();
        worker.shutdown();
    }
}
