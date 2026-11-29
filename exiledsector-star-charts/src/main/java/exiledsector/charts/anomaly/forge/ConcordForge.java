package exiledsector.charts.anomaly.forge;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.ghosts.BaseSensorGhost;
import com.fs.starfarer.api.impl.campaign.ghosts.GBDartAround;
import com.fs.starfarer.api.impl.campaign.ids.Factions;
import com.fs.starfarer.api.impl.campaign.rulecmd.AddRemoveCommodity;
import com.fs.starfarer.api.util.Misc;
import exiledsector.ExiledSector;
import exiledsector.PlayerFleet;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.AnomalyContentSite;
import exiledsector.charts.content.ChartSites;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemVolumes;
import exiledsector.loot.LootTaken;

import java.util.ArrayList;
import java.util.Random;
import java.util.function.BooleanSupplier;

public final class ConcordForge {

    public static final String EMITTER_ITEM_ID = "unique_concord_shift_emitter";
    public static final String FOUND_FLAG = "$exiledSector_concordEmitterFound";
    static final String ENTITY_TYPE = ChartIds.PREFIX + "concord_forge_station";
    static final String FORGE_TAG = ChartIds.PREFIX + "concord_forge";
    static final String GHOST_TAG = ChartIds.PREFIX + "concord_forge_ghost";
    static final String ID_PREFIX = ChartIds.PREFIX + "concord_forge_";
    static final String NAME_KEY = DerelictForge.STATION.nameKey();
    static final float CHANCE = 0.05f;
    static final String FORCED_DATA = "concord";
    static final long ROLL_SALT = 0x434f4e434f5244L;
    static final int GHOST_COUNT = 12;
    static final float GHOST_DANCE_SECONDS = 1_000_000f;
    static final int GHOST_MIN_BURN = 8;
    static final int GHOST_BURN_SPREAD = 4;
    static final float GHOST_MIN_RANGE = 200f;
    static final float GHOST_MAX_RANGE = 1800f;
    static final float GHOST_START_RADIUS = 800f;
    static final float GHOST_NEVER_DESPAWNS = -1f;
    static final float GHOST_FADE_SECONDS = 10f;

    private ConcordForge() {
    }

    static boolean replaces(AnomalyContentSite site) {
        boolean forced = site.context() != null && FORCED_DATA.equals(site.context().anomalyData(DerelictForge.ANOMALY_ID));
        return replaces(site.random(ROLL_SALT), forced, ConcordForge::available);
    }

    static boolean replaces(Random roll, boolean forced, BooleanSupplier available) {
        return (forced || roll.nextFloat() < CHANCE) && available.getAsBoolean();
    }

    static boolean available() {
        return !found() && emitter() != null && SecretsOfTheFrontierCompat.playerHasSierra();
    }

    public static boolean found() {
        MemoryAPI memory = sectorMemory();
        return memory != null && memory.getBoolean(FOUND_FLAG);
    }

    static ItemDefinition emitter() {
        ItemDefinition emitter = ItemDefinitions.get(EMITTER_ITEM_ID);
        return emitter != null && ExiledSector.domainEnabledFor(emitter.type()) && ItemVolumes.dropsNow(emitter) ? emitter : null;
    }

    static SectorEntityToken place(AnomalyContentSite site, ChartSites.Orbit orbit) {
        SectorEntityToken forge = site.addEntity(ID_PREFIX + site.runId(), Translation.gameText(NAME_KEY), ENTITY_TYPE, Factions.NEUTRAL,
                orbit);
        forge.addTag(FORGE_TAG);
        for (int i = 0; i < GHOST_COUNT; i++) {
            addGhost(site, forge);
        }
        return forge;
    }

    private static void addGhost(AnomalyContentSite site, SectorEntityToken forge) {
        BaseSensorGhost ghost = new BaseSensorGhost(null, 0);
        ghost.initEntity(ghost.genMediumSensorProfile(), ghost.genSmallRadius(), 0, site.system());
        ghost.addBehavior(new GBDartAround(forge, GHOST_DANCE_SECONDS, GHOST_MIN_BURN + Misc.random.nextInt(GHOST_BURN_SPREAD), GHOST_MIN_RANGE,
                GHOST_MAX_RANGE));
        ghost.setDespawnRange(GHOST_NEVER_DESPAWNS);
        ghost.setDespawnOutsideSector(false);
        ghost.setDespawnInAbyss(false);
        if (forge.getLocation() != null) {
            ghost.setLoc(Misc.getPointAtRadius(forge.getLocation(), GHOST_START_RADIUS));
        }
        SectorEntityToken entity = site.track(ghost.getEntity());
        entity.addTag(GHOST_TAG);
        ChartIds.tagForRun(entity, site.runId());
        site.addScript(ghost);
    }

    public static boolean holds(SectorEntityToken entity) {
        return entity != null && entity.hasTag(FORGE_TAG);
    }

    static boolean grant(TextPanelAPI text, SectorEntityToken forge) {
        ItemDefinition emitter = emitter();
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        MemoryAPI memory = sectorMemory();
        if (emitter == null || playerFleet == null || memory == null || found()) {
            return false;
        }
        SpecialItemData given = ItemData.rolled(emitter, new Random().nextLong()).toSpecialItem();
        playerFleet.getCargo().addSpecial(given, 1f);
        AddRemoveCommodity.addItemGainText(given, 1, text);
        memory.set(FOUND_FLAG, true);
        LootTaken.report();
        silence(forge);
        return true;
    }

    static void silence(SectorEntityToken forge) {
        if (forge == null) {
            return;
        }
        if (forge.getCustomPlugin() instanceof ConcordForgePlugin glow) {
            glow.silence();
        }
        dismissGhosts(forge.getContainingLocation());
    }

    static void dismissGhosts(LocationAPI location) {
        if (location == null) {
            return;
        }
        for (EveryFrameScript script : new ArrayList<>(location.getScripts())) {
            if (script instanceof BaseSensorGhost ghost && ghost.getEntity() != null && ghost.getEntity().hasTag(GHOST_TAG)) {
                Misc.fadeAndExpire(ghost.getEntity(), GHOST_FADE_SECONDS);
                location.removeScript(ghost);
            }
        }
    }

    private static MemoryAPI sectorMemory() {
        SectorAPI sector = Global.getSector();
        return sector == null ? null : sector.getMemoryWithoutUpdate();
    }
}
