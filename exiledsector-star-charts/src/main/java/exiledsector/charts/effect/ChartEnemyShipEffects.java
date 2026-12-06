package exiledsector.charts.effect;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.charts.ChartIds;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.data.EnumKeys;
import exiledsector.data.LastDecoded;
import exiledsector.i18n.Translation;
import exiledsector.effects.GrantedNodeOrigin;
import exiledsector.effects.GrantedNodes;
import exiledsector.effects.ResolvedTree;
import exiledsector.effects.ShipEffectContext;
import exiledsector.effects.ShipEffectSource;
import exiledsector.effects.SkillTreeHullMod;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.EffectTotals;
import exiledsector.skills.ShipSkillData;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import exiledsector.skills.skilleffect.aura.Aura;
import exiledsector.skills.skilleffect.stationmodule.ModuleShare;
import org.apache.log4j.Logger;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

public final class ChartEnemyShipEffects implements ShipEffectSource {

    public static final ChartEnemyShipEffects INSTANCE = new ChartEnemyShipEffects();
    static final String MOD_ID_PREFIX = ChartIds.PREFIX + "enemy_";
    static final String NODE_MOD_ID_PREFIX = MOD_ID_PREFIX + "node_";
    static final String EFFECT_MOD_ID_PREFIX = MOD_ID_PREFIX + "effect_";
    static final String AURA_MOD_ID_PREFIX = MOD_ID_PREFIX + "aura_";
    static final String EFFECTS_SOURCE_KEY = "chart.modifier.enemySource";
    private static final String ENTRY_SEPARATOR = ";";
    private static final String VALUE_SEPARATOR = "=";
    private static final String STAT_PREFIX = "stat:";
    private static final String NODE_PREFIX = "node:";
    private static final String EFFECT_PREFIX = "effect:";
    private static final String AURA_PREFIX = "aura:";
    private static final String ELITE_PREFIX = "elite:";
    private static final long ELITE_SEED_SALT = 0x656c697465L;
    private static final Logger LOG = Logger.getLogger(ChartEnemyShipEffects.class);

    record Granted(Map<ChartFleetStat, Float> statMults, ChartEnemyDamageListener damageListener, List<String> nodeIds,
                   Map<SkillEffect, Float> effects, Map<String, String> auraHullItemIdByMemberId, Set<String> eliteMemberIds) {

        static final Granted NONE = new Granted(Map.of(), null, List.of(), Map.of(), Map.of(), Set.of());

        String auraHullItemIdOf(FleetMemberAPI member) {
            return member == null || member.getId() == null ? null : auraHullItemIdByMemberId.get(member.getId());
        }

        boolean isElite(FleetMemberAPI member) {
            return member != null && member.getId() != null && eliteMemberIds.contains(member.getId());
        }
    }

    record EffectsOrigin() {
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
        String encoded = encode(context, auras, elites);
        if (encoded.isEmpty()) {
            return;
        }
        fleet.getMemoryWithoutUpdate().set(ChartIds.ENEMY_EFFECTS_MEMORY_KEY, encoded);
        reinstall(fleet);
    }

    static void reinstall(CampaignFleetAPI fleet) {
        if (fleet != null && fleet.getMemoryWithoutUpdate().getString(ChartIds.ENEMY_EFFECTS_MEMORY_KEY) != null) {
            ChartFleetMembers.installSkillTreeHullMod(fleet);
        }
    }

    static String encode(ChartGenContext context) {
        return encode(context, Map.of(), Set.of());
    }

    static String encode(ChartGenContext context, Map<String, String> auraHullItemIdByMemberId, Set<String> eliteMemberIds) {
        List<String> entries = new ArrayList<>();
        context.fleetStatMults().forEach((stat, mult) -> {
            if (stat.appliesToEnemyShips()) {
                entries.add(STAT_PREFIX + stat.name() + VALUE_SEPARATOR + mult);
            }
        });
        context.enemyGrantedNodeIds().forEach(nodeId -> entries.add(NODE_PREFIX + nodeId));
        context.enemyEffects().forEach((effect, value) -> entries.add(EFFECT_PREFIX + effect.name() + VALUE_SEPARATOR + value));
        auraHullItemIdByMemberId.forEach((memberId, hullItemId) -> entries.add(AURA_PREFIX + memberId + VALUE_SEPARATOR + hullItemId));
        eliteMemberIds.forEach(memberId -> entries.add(ELITE_PREFIX + memberId));
        return String.join(ENTRY_SEPARATOR, entries);
    }

    static Granted decode(String encoded) {
        return encoded == null || encoded.isEmpty() ? Granted.NONE : DECODED.decoded(encoded);
    }

    private static Granted parse(String encoded) {
        Map<ChartFleetStat, Float> statMults = new EnumMap<>(ChartFleetStat.class);
        List<String> nodeIds = new ArrayList<>();
        Map<SkillEffect, Float> effects = new LinkedHashMap<>();
        Map<String, String> auras = new HashMap<>();
        Set<String> elites = new HashSet<>();
        for (String entry : encoded.split(ENTRY_SEPARATOR)) {
            if (entry.startsWith(NODE_PREFIX)) {
                nodeIds.add(entry.substring(NODE_PREFIX.length()));
                continue;
            }
            if (entry.startsWith(ELITE_PREFIX)) {
                elites.add(entry.substring(ELITE_PREFIX.length()));
                continue;
            }
            String[] fields = entry.split(VALUE_SEPARATOR);
            try {
                if (entry.startsWith(AURA_PREFIX)) {
                    auras.put(fields[0].substring(AURA_PREFIX.length()), fields[1]);
                    continue;
                }
                float value = Float.parseFloat(fields[1]);
                if (entry.startsWith(EFFECT_PREFIX)) {
                    effects.merge(SkillEffect.byName(fields[0].substring(EFFECT_PREFIX.length())), value, Float::sum);
                    continue;
                }
                ChartFleetStat stat = fields[0].startsWith(STAT_PREFIX)
                        ? EnumKeys.parse(ChartFleetStat.class, fields[0].substring(STAT_PREFIX.length())) : null;
                if (stat != null && stat.appliesToEnemyShips()) {
                    statMults.put(stat, value);
                }
            } catch (RuntimeException e) {
                LOG.warn("[ExiledSector] Skipping the unreadable chart enemy effect " + entry, e);
            }
        }
        return new Granted(Map.copyOf(statMults), ChartEnemyDamageListener.of(statMults), List.copyOf(nodeIds), Map.copyOf(effects), Map.copyOf(auras),
                Set.copyOf(elites));
    }

    public static List<String> grantedNodeIds(MemoryAPI fleetMemory) {
        return fleetMemory == null ? List.of() : decode(fleetMemory.getString(ChartIds.ENEMY_EFFECTS_MEMORY_KEY)).nodeIds();
    }

    static Granted grantedTo(FleetMemberAPI member) {
        CampaignFleetAPI fleet = ChartFleetMembers.sourceFleetOf(member);
        return fleet == null ? Granted.NONE : decode(fleet.getMemoryWithoutUpdate().getString(ChartIds.ENEMY_EFFECTS_MEMORY_KEY));
    }

    public static boolean isElite(CampaignFleetAPI sourceFleet, FleetMemberAPI member) {
        MemoryAPI fleetMemory = sourceFleet == null ? null : sourceFleet.getMemoryWithoutUpdate();
        return fleetMemory != null && decode(fleetMemory.getString(ChartIds.ENEMY_EFFECTS_MEMORY_KEY)).isElite(member);
    }

    @Override
    public Object cacheKey(ShipEffectContext context) {
        Granted granted = grantedTo(context.member());
        String auraHullItemId = granted.auraHullItemIdOf(context.member());
        boolean elite = granted.isElite(context.member());
        Object nodesKey = nodesCacheKey(granted, context);
        if (granted.effects().isEmpty() && auraHullItemId == null && !elite) {
            return nodesKey;
        }
        return List.of(nodesKey, granted.effects(), auraHullItemId == null ? "" : auraHullItemId, String.valueOf(context.hullSize()), elite);
    }

    private static Object nodesCacheKey(Granted granted, ShipEffectContext context) {
        if (granted.nodeIds().isEmpty() || context.variant() == null || context.variant().getHullSpec() == null) {
            return granted.nodeIds();
        }
        return List.of(granted.nodeIds(), context.variant().getHullSpec().getHullId(),
                Set.copyOf(context.variant().getHullMods()));
    }

    @Override
    public List<EffectContribution> contributions(ShipEffectContext context) {
        Granted granted = grantedTo(context.member());
        List<EffectContribution> nodes = GrantedNodes.withoutTree(granted.nodeIds(), context, NODE_MOD_ID_PREFIX);
        String auraHullItemId = granted.auraHullItemIdOf(context.member());
        boolean elite = granted.isElite(context.member());
        if (granted.effects().isEmpty() && auraHullItemId == null && !elite) {
            return nodes;
        }
        List<EffectContribution> contributions = new ArrayList<>(nodes);
        if (!granted.effects().isEmpty()) {
            contributions.add(new EffectContribution(new EffectsOrigin(), EFFECT_MOD_ID_PREFIX, effectList(granted.effects()), null, null, false, false));
        }
        List<SkillTypeEffect> auraEffects = ChartEnemyAuras.effects(auraHullItemId, context.hullSize());
        if (!auraEffects.isEmpty()) {
            contributions.add(new EffectContribution(new ChartEnemyAuras.Origin(auraHullItemId), AURA_MOD_ID_PREFIX, auraEffects, null, null, false, false));
        }
        if (elite) {
            contributions.add(ChartEliteShips.contribution());
        }
        return contributions;
    }

    private static List<SkillTypeEffect> effectList(Map<SkillEffect, Float> effects) {
        List<SkillTypeEffect> list = new ArrayList<>(effects.size());
        effects.forEach((effect, magnitude) -> list.add(new SkillTypeEffect(effect, magnitude)));
        return list;
    }

    @Override
    public String originName(Object origin, ShipSkillData shipData) {
        if (origin instanceof ChartEnemyAuras.Origin aura) {
            return ChartEnemyAuras.displayName(aura.hullItemId());
        }
        return origin instanceof EffectsOrigin || origin instanceof ChartEliteShips.Origin ? Translation.text(EFFECTS_SOURCE_KEY) : null;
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
    public Map<SkillEffect, Float> moduleContributions(ShipEffectContext parentContext, ResolvedTree parentTree, ShipVariantAPI moduleVariant) {
        List<String> nodeIds = nodeIdsGrantedWithoutTree(parentTree);
        Map<SkillEffect, Float> effects = parentContext == null ? Map.of() : grantedTo(parentContext.member()).effects();
        if (nodeIds.isEmpty() && effects.isEmpty()) {
            return Map.of();
        }
        Map<SkillEffect, Float> sums = new LinkedHashMap<>(effects);
        if (!nodeIds.isEmpty()) {
            ShipEffectContext moduleContext = new ShipEffectContext(new ShipSkillData(), null, moduleVariant, moduleVariant.getHullSize());
            for (EffectContribution contribution : GrantedNodes.withoutTree(nodeIds, moduleContext, NODE_MOD_ID_PREFIX)) {
                if (contribution.permanent()) {
                    contribution.effects().forEach(effect -> sums.merge(effect.effect(), effect.magnitude(), Float::sum));
                }
            }
        }
        sums.keySet().removeIf(effect -> effect.moduleShare() == ModuleShare.EXCLUDE || Aura.isAuraEffect(effect));
        return EffectTotals.permanentTotals(sums);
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

    static List<String> nodeIdsGrantedWithoutTree(ResolvedTree resolvedTree) {
        if (resolvedTree == null) {
            return List.of();
        }
        List<String> nodeIds = new ArrayList<>();
        for (EffectContribution contribution : resolvedTree.contributions()) {
            if (contribution.origin() instanceof GrantedNodeOrigin origin) {
                nodeIds.add(origin.nodeId());
            }
        }
        return nodeIds;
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
