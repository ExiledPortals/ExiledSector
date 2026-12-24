package exiledsector.items.modifier;

import exiledsector.items.HullItemType;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

public final class ModifierSources {

    public record Source(String ownerId, Set<HullItemType> parts, String headerKey) {
    }

    private static final AtomicReference<Map<String, Source>> SOURCES_BY_MODIFIER = new AtomicReference<>(Map.of());

    private ModifierSources() {
    }

    public static void reserve(String modifierId, String ownerId, Collection<HullItemType> parts) {
        reserve(modifierId, ownerId, parts, null);
    }

    public static void reserve(String modifierId, String ownerId, Collection<HullItemType> parts, String headerKey) {
        if (modifierId == null || ownerId == null || parts == null) {
            throw new IllegalArgumentException("a reserved modifier needs a modifier id, an owner and its parts");
        }
        SOURCES_BY_MODIFIER.updateAndGet(current -> {
            Source earlier = current.get(modifierId);
            if (earlier != null && !earlier.ownerId().equals(ownerId)) {
                throw new IllegalArgumentException(modifierId + " is already reserved by " + earlier.ownerId());
            }
            Set<HullItemType> joinedParts = EnumSet.noneOf(HullItemType.class);
            if (earlier != null) {
                joinedParts.addAll(earlier.parts());
            }
            joinedParts.addAll(parts);
            Map<String, Source> reserved = new LinkedHashMap<>(current);
            String joinedHeaderKey = headerKey != null || earlier == null ? headerKey : earlier.headerKey();
            reserved.put(modifierId, new Source(ownerId, Collections.unmodifiableSet(joinedParts), joinedHeaderKey));
            return Collections.unmodifiableMap(reserved);
        });
    }

    public static void release(String ownerId) {
        SOURCES_BY_MODIFIER.updateAndGet(current -> {
            Map<String, Source> remaining = new LinkedHashMap<>(current);
            remaining.values().removeIf(source -> source.ownerId().equals(ownerId));
            return remaining.size() == current.size() ? current : Collections.unmodifiableMap(remaining);
        });
    }

    public static boolean isReserved(String modifierId) {
        return modifierId != null && SOURCES_BY_MODIFIER.get().containsKey(modifierId);
    }

    public static String owner(String modifierId) {
        Source source = modifierId == null ? null : SOURCES_BY_MODIFIER.get().get(modifierId);
        return source == null ? null : source.ownerId();
    }

    public static String headerKey(String modifierId) {
        Source source = modifierId == null ? null : SOURCES_BY_MODIFIER.get().get(modifierId);
        return source == null ? null : source.headerKey();
    }

    public static Map<String, Source> all() {
        return SOURCES_BY_MODIFIER.get();
    }
}
