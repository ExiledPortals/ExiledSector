package exiledsector.charts.effect;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.ExiledSector;
import exiledsector.charts.ChartIds;
import exiledsector.charts.StarChartsDomain;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.data.EnumKeys;
import exiledsector.data.LastDecoded;
import exiledsector.effectsource.ResolvedTree;
import exiledsector.effectsource.ShipEffectContext;
import exiledsector.effectsource.ShipEffectSource;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.npc.grant.NpcGrantOrigin;
import exiledsector.skills.npc.grant.NpcGrantSet;
import exiledsector.skills.npc.grant.NpcGrantWriter;
import exiledsector.skills.npc.grant.NpcGrants;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

public final class ChartEnemyShipEffects implements ShipEffectSource {

    public static final ChartEnemyShipEffects INSTANCE = new ChartEnemyShipEffects();
    public static final NpcGrantOrigin GRANT_ORIGIN = new NpcGrantOrigin(StarChartsDomain.ID, "chartEnemy", "chart.modifier.enemySource");
    static final String MOD_ID_PREFIX = ChartIds.PREFIX + "enemy_";
    private static final String ENTRY_SEPARATOR = ChartLegacyGrants.ENTRY_SEPARATOR;
    private static final String VALUE_SEPARATOR = ChartLegacyGrants.VALUE_SEPARATOR;
    private static final String STAT_PREFIX = ChartLegacyGrants.STAT_PREFIX;
    private static final long ELITE_SEED_SALT = 0x656c697465L;
    private static final Logger LOG = Logger.getLogger(ChartEnemyShipEffects.class);

    record Granted(Map<ChartFleetStat, Float> statMults, ChartEnemyDamageListener damageListener) {

        static final Granted NONE = new Granted(Map.of(), null);
    }

    private static final LastDecoded<String, Granted> DECODED = new LastDecoded<>(ChartEnemyShipEffects::parse);

    private ChartEnemyShipEffects() {
    }

    public static void grant(CampaignFleetAPI fleet, ChartGenContext context) {
        if (fleet == null || context == null) {
            return;
        }
        ChartNpcFocus.grant(fleet, context);
        Map<String, String> auras = context.enemyAuraShips().isEmpty() || fleet.getFleetData() == null ? Map.of()
                : ChartEnemyAuras.assign(fleet.getFleetData().getMembersListCopy(), context.enemyAuraShips(), new Random(Objects.hashCode(fleet.getId())));
        Set<String> elites = context.eliteShips() <= 0 || fleet.getFleetData() == null ? Set.of()
                : ChartEliteShips.assign(fleet.getFleetData().getMembersListCopy(), context.eliteShips(), new Random(Objects.hashCode(fleet.getId()) ^ ELITE_SEED_SALT));
        String encodedStats = encodeStats(context);
        NpcGrantWriter grants = NpcGrants.writer(GRANT_ORIGIN).fleetNodes(context.enemyGrantedNodeIds()).fleetEffects(context.enemyEffects());
        auras.forEach(grants::memberAura);
        elites.forEach(grants::memberElite);
        if (encodedStats.isEmpty() && grants.isEmpty()) {
            return;
        }
        MemoryAPI memory = fleet.getMemoryWithoutUpdate();
        if (encodedStats.isEmpty()) {
            memory.unset(ChartIds.ENEMY_EFFECTS_MEMORY_KEY);
        } else {
            memory.set(ChartIds.ENEMY_EFFECTS_MEMORY_KEY, encodedStats);
        }
        grants.writeTo(fleet);
        ChartFleetMembers.installSkillTreeHullMod(fleet);
    }

    static void reinstall(CampaignFleetAPI fleet) {
        MemoryAPI memory = fleet == null ? null : fleet.getMemoryWithoutUpdate();
        if (memory != null && (memory.getString(ChartIds.ENEMY_EFFECTS_MEMORY_KEY) != null || NpcGrants.recorded(fleet).set(GRANT_ORIGIN) != null)) {
            ChartFleetMembers.installSkillTreeHullMod(fleet);
        }
    }

    static String encodeStats(ChartGenContext context) {
        List<String> entries = new ArrayList<>();
        context.fleetStatMults().forEach((stat, mult) -> {
            if (stat.appliesToEnemyShips()) {
                entries.add(STAT_PREFIX + stat.name() + VALUE_SEPARATOR + mult);
            }
        });
        return String.join(ENTRY_SEPARATOR, entries);
    }

    static Granted decode(String encoded) {
        return encoded == null || encoded.isEmpty() ? Granted.NONE : DECODED.decoded(encoded);
    }

    private static Granted parse(String encoded) {
        Map<ChartFleetStat, Float> statMults = new EnumMap<>(ChartFleetStat.class);
        for (String entry : encoded.split(ENTRY_SEPARATOR)) {
            if (!entry.startsWith(STAT_PREFIX)) {
                continue;
            }
            String[] fields = entry.split(VALUE_SEPARATOR);
            try {
                ChartFleetStat stat = EnumKeys.parse(ChartFleetStat.class, fields[0].substring(STAT_PREFIX.length()));
                if (stat != null && stat.appliesToEnemyShips()) {
                    statMults.put(stat, Float.parseFloat(fields[1]));
                }
            } catch (RuntimeException e) {
                LOG.warn(ExiledSector.LOG_PREFIX + "Skipping the unreadable chart enemy effect " + entry, e);
            }
        }
        return statMults.isEmpty() ? Granted.NONE : new Granted(Map.copyOf(statMults), ChartEnemyDamageListener.of(statMults));
    }

    public static int moveLegacyGrants(SectorAPI sector) {
        List<LocationAPI> locations = new ArrayList<>(sector.getStarSystems());
        if (sector.getHyperspace() != null) {
            locations.add(sector.getHyperspace());
        }
        int movedCount = 0;
        for (LocationAPI location : locations) {
            for (CampaignFleetAPI fleet : location.getFleets()) {
                if (NpcGrants.migrate(fleet)) {
                    movedCount++;
                }
            }
        }
        return movedCount;
    }

    public static List<String> grantedNodeIds(MemoryAPI fleetMemory) {
        NpcGrantSet chartGrants = NpcGrants.active(fleetMemory).set(GRANT_ORIGIN);
        return chartGrants == null ? List.of() : chartGrants.fleetWide().nodeIds();
    }

    public static boolean isElite(CampaignFleetAPI sourceFleet, FleetMemberAPI member) {
        NpcGrantSet chartGrants = sourceFleet == null ? null : NpcGrants.recorded(sourceFleet).active().set(GRANT_ORIGIN);
        return chartGrants != null && member != null && member.getId() != null
                && (chartGrants.fleetWide().elite() || chartGrants.memberGrants(member.getId()).elite());
    }

    static Granted grantedTo(FleetMemberAPI member) {
        MemoryAPI fleetMemory = ChartFleetMembers.sourceFleetMemoryOf(member);
        return fleetMemory == null ? Granted.NONE : decode(fleetMemory.getString(ChartIds.ENEMY_EFFECTS_MEMORY_KEY));
    }

    @Override
    public void applyToShip(MutableShipStatsAPI stats) {
        if (stats == null) {
            return;
        }
        grantedTo(stats.getFleetMember()).statMults().forEach((stat, mult) -> stat.applyToShip(stats, MOD_ID_PREFIX, mult));
    }

    @Override
    public void afterShipCreation(ShipAPI ship, ResolvedTree resolvedTree) {
        Granted granted = grantedTo(SkillTreeHullMod.memberOf(ship));
        if (granted == Granted.NONE) {
            return;
        }
        addDamageListener(ship, granted);
    }

    @Override
    public void applyToModule(ShipEffectContext parentContext, MutableShipStatsAPI moduleStats) {
        grantedTo(parentContext.member()).statMults().forEach((stat, mult) -> stat.applyToShip(moduleStats, MOD_ID_PREFIX, mult));
    }

    @Override
    public void afterModuleCreation(ShipEffectContext parentContext, ShipAPI module) {
        addDamageListener(module, grantedTo(parentContext.member()));
    }

    @Override
    public void applyToModuleFighter(ShipEffectContext parentContext, ShipAPI fighter, ShipAPI module) {
        if (fighter != null) {
            applyToFighter(fighter, grantedTo(parentContext.member()));
        }
    }

    @Override
    public void applyToFighter(ShipAPI fighter, ShipAPI ship) {
        if (fighter != null && ship != null) {
            applyToFighter(fighter, grantedTo(ship.getFleetMember()));
        }
    }

    private static void applyToFighter(ShipAPI fighter, Granted granted) {
        MutableShipStatsAPI fighterStats = fighter.getMutableStats();
        if (fighterStats != null) {
            granted.statMults().forEach((stat, mult) -> stat.applyToShip(fighterStats, MOD_ID_PREFIX, mult));
        }
        addDamageListener(fighter, granted);
    }

    private static void addDamageListener(ShipAPI ship, Granted granted) {
        if (granted.damageListener() != null) {
            SkillEffectSupport.ensureListener(ship, ChartEnemyDamageListener.class, granted.damageListener()::forShip);
        }
    }
}
