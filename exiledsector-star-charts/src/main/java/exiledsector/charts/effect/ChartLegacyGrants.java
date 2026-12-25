package exiledsector.charts.effect;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import exiledsector.ExiledSector;
import exiledsector.charts.ChartIds;
import exiledsector.skills.npc.grant.NpcGrantMigration;
import exiledsector.skills.npc.grant.NpcGrantSet;
import exiledsector.skills.npc.grant.NpcGrantWriter;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.skilleffect.SkillEffect;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class ChartLegacyGrants implements NpcGrantMigration {

    public static final ChartLegacyGrants INSTANCE = new ChartLegacyGrants();
    static final String ENTRY_SEPARATOR = ";";
    static final String VALUE_SEPARATOR = "=";
    static final String STAT_PREFIX = "stat:";
    private static final String NODE_PREFIX = "node:";
    private static final String EFFECT_PREFIX = "effect:";
    private static final String AURA_PREFIX = "aura:";
    private static final String ELITE_PREFIX = "elite:";
    private static final Logger LOG = Logger.getLogger(ChartLegacyGrants.class);

    private record Split(String statsOnly, NpcGrantSet grants) {

        static final Split NOTHING_TO_MOVE = new Split(null, null);
    }

    private static final Map<String, Split> SPLITS = new WeakHashMap<>();

    private ChartLegacyGrants() {
    }

    @Override
    public NpcGrantSet legacyGrants(MemoryAPI fleetMemory) {
        Split split = splitOf(fleetMemory);
        return split == Split.NOTHING_TO_MOVE ? null : split.grants();
    }

    @Override
    public void forgetLegacyGrants(MemoryAPI fleetMemory) {
        Split split = splitOf(fleetMemory);
        if (split == Split.NOTHING_TO_MOVE) {
            return;
        }
        if (split.statsOnly().isEmpty()) {
            fleetMemory.unset(ChartIds.ENEMY_EFFECTS_MEMORY_KEY);
        } else {
            fleetMemory.set(ChartIds.ENEMY_EFFECTS_MEMORY_KEY, split.statsOnly());
        }
    }

    private static Split splitOf(MemoryAPI fleetMemory) {
        String encoded = fleetMemory == null ? null : fleetMemory.getString(ChartIds.ENEMY_EFFECTS_MEMORY_KEY);
        if (encoded == null || encoded.isEmpty()) {
            return Split.NOTHING_TO_MOVE;
        }
        synchronized (SPLITS) {
            return SPLITS.computeIfAbsent(encoded, ChartLegacyGrants::split);
        }
    }

    private static Split split(String encoded) {
        List<String> statEntries = new ArrayList<>();
        List<String> legacyEntries = new ArrayList<>();
        for (String entry : encoded.split(ENTRY_SEPARATOR)) {
            if (entry.startsWith(STAT_PREFIX)) {
                statEntries.add(entry);
            } else if (!entry.isEmpty()) {
                legacyEntries.add(entry);
            }
        }
        if (legacyEntries.isEmpty()) {
            return Split.NOTHING_TO_MOVE;
        }
        NpcGrantWriter grants = NpcGrants.writer(ChartEnemyShipEffects.GRANT_ORIGIN);
        legacyEntries.forEach(entry -> addLegacyGrant(grants, entry));
        return new Split(String.join(ENTRY_SEPARATOR, statEntries), grants.built());
    }

    private static void addLegacyGrant(NpcGrantWriter grants, String entry) {
        try {
            if (entry.startsWith(NODE_PREFIX)) {
                grants.fleetNodes(List.of(entry.substring(NODE_PREFIX.length())));
            } else if (entry.startsWith(ELITE_PREFIX)) {
                grants.memberElite(entry.substring(ELITE_PREFIX.length()));
            } else if (entry.startsWith(AURA_PREFIX)) {
                String[] fields = entry.substring(AURA_PREFIX.length()).split(VALUE_SEPARATOR);
                grants.memberAura(fields[0], fields[1]);
            } else if (entry.startsWith(EFFECT_PREFIX)) {
                String[] fields = entry.substring(EFFECT_PREFIX.length()).split(VALUE_SEPARATOR);
                grants.fleetEffects(Map.of(SkillEffect.byName(fields[0]), Float.parseFloat(fields[1])));
            } else {
                LOG.warn(ExiledSector.LOG_PREFIX + "Dropping the unknown chart enemy effect " + entry);
            }
        } catch (RuntimeException e) {
            LOG.warn(ExiledSector.LOG_PREFIX + "Dropping the unreadable chart enemy effect " + entry, e);
        }
    }
}
