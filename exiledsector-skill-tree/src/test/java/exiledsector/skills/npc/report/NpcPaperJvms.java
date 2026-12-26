package exiledsector.skills.npc.report;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

final class NpcPaperJvms {

    static final String JVM_COUNT_PROPERTY = "exiledsector.paperJvms";
    static final String JVM_HEAP_PROPERTY = "exiledsector.paperJvmHeap";
    static final int ATTEMPTS = 3;

    record Job(String name, Class<?> mainClass, Map<String, String> properties) {
    }

    private NpcPaperJvms() {
    }

    static <T> Map<String, T> run(List<Job> jobs) throws Exception {
        return run(jobs, null);
    }

    static <T> Map<String, T> run(List<Job> jobs, Map<String, String> failuresByJob) throws Exception {
        int jvmCount = Math.max(1, Integer.getInteger(JVM_COUNT_PROPERTY, 1));
        ExecutorService pool = Executors.newFixedThreadPool(jvmCount);
        try {
            Map<String, Future<T>> running = new LinkedHashMap<>();
            for (Job job : jobs) {
                running.put(job.name(), pool.submit(() -> NpcPaperJvms.<T>runWithRetries(job)));
            }
            Map<String, T> results = new LinkedHashMap<>();
            for (Map.Entry<String, Future<T>> entry : running.entrySet()) {
                try {
                    results.put(entry.getKey(), entry.getValue().get());
                } catch (ExecutionException e) {
                    if (failuresByJob == null) {
                        throw new IllegalStateException("Job " + entry.getKey() + " failed", e.getCause());
                    }
                    failuresByJob.put(entry.getKey(), String.valueOf(e.getCause().getMessage()));
                }
            }
            return results;
        } finally {
            pool.shutdownNow();
        }
    }

    private static <T> T runWithRetries(Job job) throws Exception {
        List<Exception> failures = new ArrayList<>();
        for (int attempt = 1; attempt <= ATTEMPTS; attempt++) {
            try {
                return NpcPaperCombatReport.runInOwnJvm(job.mainClass(), job.name(), Path.of("target"), job.properties());
            } catch (IllegalStateException e) {
                failures.add(e);
            }
        }
        throw failures.get(failures.size() - 1);
    }
}
