package exiledsector.items.doctrine;

import exiledsector.Seeds;
import exiledsector.items.modifier.ModifierPool;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.Modifier;
import exiledsector.items.modifier.ModifierLine;
import exiledsector.skills.tags.TagWeights;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

public final class DoctrineRewriter {

    static final int LOWEST_REVISION = 1000;
    static final int REVISION_SPAN = 9000;
    private static final long REVISION_SALT = 0x5EED_0D0C_7215_EL;
    private static final long CANDIDATE_SALT = 0x0C0D_E5C4_A11B_0A7EL;
    private static final long AUGMENT_SALT = 0x0A06_3E47_1E55_0BADL;
    private static final long NODE_SPREAD = 0x9E3779B97F4A7C15L;
    private static final long CANDIDATE_SPREAD = 0xC2B2AE3D27D4EB4FL;

    public record AugmentLine(ModifierLine line, float rolledMagnitude) {
    }

    private record RankedCandidate(String typeId, long rank) {
    }

    private DoctrineRewriter() {
    }

    public static int revision(long seed) {
        return LOWEST_REVISION + (int) Math.floorMod(Seeds.scramble(seed ^ REVISION_SALT), (long) REVISION_SPAN);
    }

    public static long seedWithNewRevision(long seed, Random random) {
        int revisionBefore = revision(seed);
        long newSeed;
        do {
            newSeed = random.nextLong();
        } while (revision(newSeed) == revisionBefore);
        return newSeed;
    }

    public static List<String> candidateOrder(long seed, String nodeId, List<String> pool) {
        long nodeKey = nodeKey(seed, nodeId, CANDIDATE_SALT);
        List<RankedCandidate> ranked = new ArrayList<>(pool.size());
        for (String typeId : pool) {
            if (ranked.stream().noneMatch(candidate -> candidate.typeId().equals(typeId))) {
                ranked.add(new RankedCandidate(typeId, Seeds.scramble(nodeKey ^ typeId.hashCode() * CANDIDATE_SPREAD)));
            }
        }
        ranked.sort(Comparator.comparingLong(RankedCandidate::rank).thenComparing(RankedCandidate::typeId));
        return ranked.stream().map(RankedCandidate::typeId).toList();
    }

    public static List<String> candidateOrder(long seed, String nodeId, List<String> frozenPool, List<String> currentPool) {
        Set<String> current = new HashSet<>(currentPool);
        Set<String> frozen = new HashSet<>(frozenPool);
        List<String> stillPooled = frozenPool.stream().filter(current::contains).toList();
        List<String> addedSince = currentPool.stream().filter(entryId -> !frozen.contains(entryId)).toList();
        List<String> order = new ArrayList<>(candidateOrder(seed, nodeId, stillPooled));
        order.addAll(candidateOrder(seed, nodeId, addedSince));
        return order;
    }

    public static List<RolledModifier> augmentModifiers(DoctrineArchiveDefinition archive, long seed, String nodeId) {
        List<PoolEntry> pool = archive.modifierPool();
        if (pool.isEmpty()) {
            return List.of();
        }
        Random random = new Random(nodeKey(seed, nodeId, AUGMENT_SALT));
        int lineCount = archive.minLines() + random.nextInt(archive.maxLines() - archive.minLines() + 1);
        List<RolledModifier> modifiers = new ArrayList<>();
        ModifierPool.draw(pool, lineCount, List.of(), TagWeights.NONE, random, entry -> {
            Modifier modifier = entry.modifier();
            List<RolledLine> rolledLines = new ArrayList<>(modifier.lines().size());
            for (ModifierLine line : modifier.lines()) {
                rolledLines.add(new RolledLine(line.effectName(), line.roll(random)));
            }
            modifiers.add(new RolledModifier(modifier.id(), modifier.slot(), rolledLines));
        });
        return List.copyOf(modifiers);
    }

    public static List<AugmentLine> augmentLines(DoctrineArchiveDefinition archive, List<RolledModifier> modifiers) {
        List<AugmentLine> lines = new ArrayList<>();
        for (RolledModifier rolled : modifiers) {
            Modifier modifier = pooledModifier(archive, rolled.modifierId());
            if (modifier == null || modifier.lines().size() != rolled.lines().size()) {
                return null;
            }
            for (RolledLine rolledLine : rolled.lines()) {
                ModifierLine line = modifier.line(rolledLine.effectName());
                if (line == null) {
                    return null;
                }
                lines.add(new AugmentLine(line, rolledLine.magnitude()));
            }
        }
        return List.copyOf(lines);
    }

    private static Modifier pooledModifier(DoctrineArchiveDefinition archive, String modifierId) {
        for (PoolEntry entry : archive.modifierPool()) {
            if (entry.modifier().id().equals(modifierId)) {
                return entry.modifier();
            }
        }
        return null;
    }

    private static long nodeKey(long seed, String nodeId, long salt) {
        return Seeds.scramble(Seeds.scramble(seed ^ salt) ^ nodeId.hashCode() * NODE_SPREAD);
    }
}
