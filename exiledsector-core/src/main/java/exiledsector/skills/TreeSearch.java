package exiledsector.skills;

import exiledsector.skills.layout.TreeNode;
import exiledsector.skills.layout.TreeTopology;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

public final class TreeSearch {

    private final Map<String, Integer> distances = new LinkedHashMap<>();
    private final Map<String, Double> costs = new HashMap<>();
    private final Map<String, String> parents = new HashMap<>();
    private final Set<String> seeds = new HashSet<>();
    private final Set<String> jumps = new HashSet<>();

    private TreeSearch() {
    }

    private record Frontier(String nodeId, double cost, long order) {
        static final Comparator<Frontier> CHEAPEST_FIRST = Comparator.comparingDouble(Frontier::cost).thenComparingLong(Frontier::order);
    }

    public static <N extends TreeNode> TreeSearch from(TreeTopology<N> topology, Collection<String> seeds, Predicate<? super N> enterable) {
        return from(topology, seeds, enterable, node -> null);
    }

    public static <N extends TreeNode> TreeSearch from(TreeTopology<N> topology, Collection<String> seeds, Predicate<? super N> enterable,
                                                       Function<? super N, String> jumpTarget) {
        TreeSearch search = new TreeSearch();
        Deque<String> queue = new ArrayDeque<>();
        for (String seed : seeds) {
            if (search.distances.putIfAbsent(seed, 0) == null) {
                search.costs.put(seed, 0d);
                search.seeds.add(seed);
                queue.add(seed);
            }
        }
        while (!queue.isEmpty()) {
            String current = queue.poll();
            int next = search.distances.get(current) + 1;
            for (N candidate : topology.dependents(current)) {
                String id = candidate.getId();
                if (search.distances.containsKey(id) || !enterable.test(candidate)) {
                    continue;
                }
                search.reach(id, current, next, next);
                queue.add(id);
                String jump = jumpTarget.apply(candidate);
                if (jump != null && !search.distances.containsKey(jump)) {
                    search.reach(jump, id, next, next);
                    search.jumps.add(jump);
                    queue.add(jump);
                }
            }
        }
        return search;
    }

    public static <N extends TreeNode> TreeSearch weighted(TreeTopology<N> topology, Collection<String> seeds, Predicate<? super N> enterable,
                                                           Function<? super N, String> jumpTarget, ToDoubleFunction<? super N> stepCost) {
        return weighted(topology, seeds, enterable, jumpTarget, stepCost, Integer.MAX_VALUE);
    }

    public static <N extends TreeNode> TreeSearch weighted(TreeTopology<N> topology, Collection<String> seeds, Predicate<? super N> enterable,
                                                           Function<? super N, String> jumpTarget, ToDoubleFunction<? super N> stepCost,
                                                           int maxDistance) {
        TreeSearch search = new TreeSearch();
        PriorityQueue<Frontier> frontier = new PriorityQueue<>(Frontier.CHEAPEST_FIRST);
        Map<String, Boolean> enterableById = new HashMap<>();
        Set<String> settled = new HashSet<>();
        long order = 0;
        for (String seed : seeds) {
            if (search.distances.putIfAbsent(seed, 0) == null) {
                search.costs.put(seed, 0d);
                search.seeds.add(seed);
                frontier.add(new Frontier(seed, 0d, order++));
            }
        }
        while (!frontier.isEmpty()) {
            Frontier current = frontier.poll();
            String currentId = current.nodeId();
            if (!settled.add(currentId)) {
                continue;
            }
            N currentNode = topology.node(currentId);
            String jump = currentNode == null || search.seeds.contains(currentId) || search.jumps.contains(currentId) ? null : jumpTarget.apply(currentNode);
            if (jump != null && !settled.contains(jump) && current.cost() < search.costs.getOrDefault(jump, Double.MAX_VALUE)) {
                search.reach(jump, currentId, search.distances.get(currentId), current.cost());
                search.jumps.add(jump);
                frontier.add(new Frontier(jump, current.cost(), order++));
            }
            int nextDistance = search.distances.get(currentId) + 1;
            if (nextDistance > maxDistance) {
                continue;
            }
            for (N candidate : topology.dependents(currentId)) {
                String id = candidate.getId();
                if (settled.contains(id) || !enterableById.computeIfAbsent(id, key -> enterable.test(candidate))) {
                    continue;
                }
                double candidateCost = current.cost() + stepCost.applyAsDouble(candidate);
                if (candidateCost < search.costs.getOrDefault(id, Double.MAX_VALUE)) {
                    search.jumps.remove(id);
                    search.reach(id, currentId, nextDistance, candidateCost);
                    frontier.add(new Frontier(id, candidateCost, order++));
                }
            }
        }
        return search;
    }

    private void reach(String nodeId, String parentId, int distance, double cost) {
        distances.put(nodeId, distance);
        costs.put(nodeId, cost);
        parents.put(nodeId, parentId);
    }

    public boolean reaches(String nodeId) {
        return distances.containsKey(nodeId);
    }

    public int distance(String nodeId) {
        return distances.getOrDefault(nodeId, Integer.MAX_VALUE);
    }

    public double cost(String nodeId) {
        return costs.getOrDefault(nodeId, Double.MAX_VALUE);
    }

    public String parent(String nodeId) {
        return parents.get(nodeId);
    }

    public boolean isSeed(String nodeId) {
        return seeds.contains(nodeId);
    }

    public boolean isJump(String nodeId) {
        return jumps.contains(nodeId);
    }

    public Set<String> reached() {
        return Collections.unmodifiableSet(distances.keySet());
    }
}
