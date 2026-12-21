package exiledsector.tools;

import exiledsector.effects.NpcSampleFleets;
import exiledsector.skills.npc.level.NpcBuildQuality;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class EditorSampleFleets implements AutoCloseable {

    static final String FLEET_REQUEST_KEY = "sampleFleet";
    static final String SLOT_EXAMPLES_REQUEST_KEY = "slotExamples";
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
    private NpcSampleFleets sampleFleets;

    JSONObject fleet(JSONObject request) throws JSONException {
        NpcSampleFleets.Request sampleRequest = sampleRequestOf(request);
        return onWorker(() -> sampleFleets().fleet(sampleRequest));
    }

    JSONObject slotExamples(JSONObject request) throws JSONException {
        NpcSampleFleets.Request sampleRequest = sampleRequestOf(request);
        String slotId = request.getString("slot");
        int count = request.optInt("count", DEFAULT_EXAMPLE_COUNT);
        return onWorker(() -> sampleFleets().slotExamples(sampleRequest, slotId, count));
    }

    static NpcSampleFleets.Request sampleRequestOf(JSONObject request) throws JSONException {
        String fleetType = request.optString("fleetType", "");
        return new NpcSampleFleets.Request(request.getString("plan"), request.getString("faction"), fleetType.isEmpty() ? null : fleetType,
                request.optInt("fleetPoints", DEFAULT_FLEET_POINTS), NpcBuildQuality.valueOf(request.optString("quality", NpcBuildQuality.FACTION.name())),
                request.has("level") && !request.isNull("level") ? Integer.valueOf(request.getInt("level")) : null,
                request.optLong("seed", DEFAULT_SEED));
    }

    private JSONObject onWorker(Callable<JSONObject> work) throws JSONException {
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

    private NpcSampleFleets sampleFleets() throws Exception {
        if (sampleFleets == null) {
            sampleFleets = NpcSampleFleets.open();
        }
        return sampleFleets;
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
