package exiledsector.skills.npc.grant;

import exiledsector.ExiledSector;
import exiledsector.skills.skilleffect.SkillEffect;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import java.util.WeakHashMap;
import java.util.regex.Pattern;

final class NpcGrantCodec {

    private static final String SET_SEPARATOR = "|";
    private static final String ENTRY_SEPARATOR = ";";
    private static final String VALUE_SEPARATOR = "=";
    private static final String MEMBER_MARKER = "@";
    private static final String ORIGIN_SEPARATOR = ",";
    private static final String MAGNITUDE_SEPARATOR = ":";
    private static final String ORIGIN = "origin";
    private static final String NODE = "node";
    private static final String EFFECT = "effect";
    private static final String AURA = "aura";
    private static final String ELITE = "elite";
    private static final String ELITE_VALUE = "1";
    private static final Logger LOG = Logger.getLogger(NpcGrantCodec.class);
    private static final Map<String, NpcGrantRecord> DECODED = new WeakHashMap<>();

    private NpcGrantCodec() {
    }

    static String encode(NpcGrantRecord record) {
        StringJoiner encodedSets = new StringJoiner(SET_SEPARATOR);
        for (NpcGrantSet set : record.sets()) {
            List<String> entries = new ArrayList<>();
            entries.add(ORIGIN + VALUE_SEPARATOR + set.origin().domainId() + ORIGIN_SEPARATOR + set.origin().id());
            addEntries(entries, "", set.fleetWide());
            set.byMemberId().forEach((memberId, grants) -> addEntries(entries, MEMBER_MARKER + memberId, grants));
            encodedSets.add(String.join(ENTRY_SEPARATOR, entries));
        }
        return encodedSets.toString();
    }

    private static void addEntries(List<String> entries, String scope, NpcShipGrants grants) {
        grants.nodeIds().forEach(nodeId -> entries.add(NODE + scope + VALUE_SEPARATOR + nodeId));
        grants.effects().forEach((effect, magnitude) -> entries.add(EFFECT + scope + VALUE_SEPARATOR + effect.name() + MAGNITUDE_SEPARATOR + magnitude));
        grants.auraHullItemIds().forEach(hullItemId -> entries.add(AURA + scope + VALUE_SEPARATOR + hullItemId));
        if (grants.elite()) {
            entries.add(ELITE + scope + VALUE_SEPARATOR + ELITE_VALUE);
        }
    }

    static NpcGrantRecord decode(String encoded) {
        if (encoded == null || encoded.isEmpty()) {
            return NpcGrantRecord.NONE;
        }
        synchronized (DECODED) {
            return DECODED.computeIfAbsent(encoded, NpcGrantCodec::parse);
        }
    }

    private static NpcGrantRecord parse(String encoded) {
        List<NpcGrantSet> sets = new ArrayList<>();
        for (String encodedSet : encoded.split(Pattern.quote(SET_SEPARATOR))) {
            NpcGrantSet set = parseSet(encodedSet);
            if (set != null && !set.isEmpty()) {
                sets.add(set);
            }
        }
        return sets.isEmpty() ? NpcGrantRecord.NONE : new NpcGrantRecord(sets);
    }

    private static NpcGrantSet parseSet(String encodedSet) {
        NpcGrantOrigin origin = null;
        NpcShipGrants.Builder fleetWide = new NpcShipGrants.Builder();
        Map<String, NpcShipGrants.Builder> byMemberId = new LinkedHashMap<>();
        for (String entry : encodedSet.split(ENTRY_SEPARATOR)) {
            int valueAt = entry.indexOf(VALUE_SEPARATOR);
            if (valueAt <= 0) {
                skip(entry);
                continue;
            }
            String key = entry.substring(0, valueAt);
            String value = entry.substring(valueAt + VALUE_SEPARATOR.length());
            if (key.equals(ORIGIN)) {
                origin = parseOrigin(value);
                continue;
            }
            int memberAt = key.indexOf(MEMBER_MARKER);
            String kind = memberAt < 0 ? key : key.substring(0, memberAt);
            NpcShipGrants.Builder scope = memberAt < 0 ? fleetWide
                    : byMemberId.computeIfAbsent(key.substring(memberAt + MEMBER_MARKER.length()), memberId -> new NpcShipGrants.Builder());
            if (!add(scope, kind, value)) {
                skip(entry);
            }
        }
        if (origin == null) {
            LOG.warn(ExiledSector.LOG_PREFIX + "Skipping NPC grants without an origin: " + encodedSet);
            return null;
        }
        Map<String, NpcShipGrants> builtByMemberId = new LinkedHashMap<>();
        byMemberId.forEach((memberId, grants) -> builtByMemberId.put(memberId, grants.build()));
        return new NpcGrantSet(origin, fleetWide.build(), builtByMemberId);
    }

    private static NpcGrantOrigin parseOrigin(String value) {
        int separatorAt = value.indexOf(ORIGIN_SEPARATOR);
        return separatorAt <= 0 ? null : NpcGrantOrigins.resolve(value.substring(0, separatorAt), value.substring(separatorAt + ORIGIN_SEPARATOR.length()));
    }

    private static boolean add(NpcShipGrants.Builder scope, String kind, String value) {
        if (value.isEmpty()) {
            return false;
        }
        switch (kind) {
            case NODE -> scope.node(value);
            case AURA -> scope.aura(value);
            case ELITE -> scope.elite();
            case EFFECT -> {
                return addEffect(scope, value);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static boolean addEffect(NpcShipGrants.Builder scope, String value) {
        int magnitudeAt = value.lastIndexOf(MAGNITUDE_SEPARATOR);
        if (magnitudeAt <= 0) {
            return false;
        }
        try {
            scope.effect(SkillEffect.byName(value.substring(0, magnitudeAt)), Float.parseFloat(value.substring(magnitudeAt + MAGNITUDE_SEPARATOR.length())));
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static void skip(String entry) {
        if (!entry.isEmpty()) {
            LOG.warn(ExiledSector.LOG_PREFIX + "Skipping the unreadable NPC grant " + entry);
        }
    }
}
