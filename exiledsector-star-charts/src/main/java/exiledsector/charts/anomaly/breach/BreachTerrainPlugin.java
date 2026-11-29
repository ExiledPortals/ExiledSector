package exiledsector.charts.anomaly.breach;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignEngineLayers;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CustomCampaignEntityAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.api.campaign.StarSystemAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.i18n.Translation;
import exiledsector.charts.generation.ChartGenContext;
import exiledsector.charts.ChartIds;
import exiledsector.charts.anomaly.CircularAnomalyTerrain;
import exiledsector.charts.anomaly.SectorAnomalyHost;
import exiledsector.charts.run.ChartRun;
import exiledsector.charts.run.ChartRunEffects;
import exiledsector.charts.run.ChartRuns;
import exiledsector.charts.content.ChartSites;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.VanillaText;
import exiledsector.ui.belt.RadialBand;
import org.apache.log4j.Logger;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;

public class BreachTerrainPlugin extends CircularAnomalyTerrain {

    static final float TICK_DAYS = 0.1f;
    public static final String MOD_ID = SpatialBreach.TERRAIN_ID + "_stat_mod";
    static final String SUPPLY_BUFF_ID = MOD_ID + "_supplies";
    static final float MOD_DAYS = TICK_DAYS * 2.5f;
    static final float RENDER_MARGIN = 500f;
    static final float ANIMATION_WRAP_SECONDS = 3600f;
    static final float BODY_ALPHA = 0.45f;
    static final float MAP_ALPHA = 0.5f;
    static final Color BODY_COLOUR = new Color(120, 60, 200);
    private static final EnumSet<CampaignEngineLayers> LAYERS = EnumSet.of(CampaignEngineLayers.TERRAIN_1);
    private static final Logger LOG = Logger.getLogger(BreachTerrainPlugin.class);
    private static final SpriteCache SPRITES = new SpriteCache(BreachTerrainPlugin.class);

    public record Params(String runId, int tier, BreachRules.Growth growth, List<BreachRules.CacheSite> caches, float cacheItemMult, long seed,
                         BreachTuning tuning) {

        public Params(String runId, int tier, BreachRules.Growth growth, List<BreachRules.CacheSite> caches, float cacheItemMult, long seed) {
            this(runId, tier, growth, caches, cacheItemMult, seed, BreachTuning.NONE);
        }
    }

    private String runId;
    private int tier;
    private float maxRadius;
    private float openSeconds;
    private float collapseSeconds;
    private boolean opened;
    private float secondsOpen;
    private float radius;
    private float cacheItemBonus;
    private long seed;
    private float[] cacheX;
    private float[] cacheY;
    private boolean[] cacheFormed;
    private boolean closed;
    private float holdSeconds;
    private float heldDrainPercent;
    private boolean drifts;
    private boolean wakesAnomalousFleets;
    private float incursionX;
    private float incursionY;
    private int incursionStage;
    private transient boolean coreChecked;
    private transient RadialBand rimBand;
    private transient BreachCorePlugin corePlugin;
    private transient SectorEntityToken driftCore;
    private transient SectorEntityToken driftStation;
    private transient float daysSinceTick;
    private transient float elapsedSeconds;
    private transient SpriteAPI bodySprite;

    @Override
    public void init(String terrainId, SectorEntityToken entity, Object param) {
        super.init(terrainId, entity, param);
        if (param instanceof Params params) {
            runId = params.runId();
            tier = params.tier();
            maxRadius = params.growth().maxRadius();
            openSeconds = params.growth().openSeconds();
            collapseSeconds = params.growth().collapseSeconds();
            cacheItemBonus = params.cacheItemMult() - 1f;
            seed = params.seed();
            holdSeconds = params.growth().holdSeconds();
            BreachTuning tuning = params.tuning() == null ? BreachTuning.NONE : params.tuning();
            heldDrainPercent = tuning.heldDrainPercent();
            drifts = tuning.drifts();
            wakesAnomalousFleets = tuning.wakesAnomalousFleets();
            if (tuning.incursionAt() != null) {
                incursionX = tuning.incursionAt().x;
                incursionY = tuning.incursionAt().y;
                incursionStage = BreachIncursion.WAITING;
            }
            int count = params.caches() == null ? 0 : params.caches().size();
            cacheX = new float[count];
            cacheY = new float[count];
            cacheFormed = new boolean[count];
            for (int i = 0; i < count; i++) {
                BreachRules.CacheSite site = params.caches().get(i);
                cacheX[i] = site.x();
                cacheY[i] = site.y();
            }
        }
    }

    BreachRules.Growth growth() {
        return new BreachRules.Growth(maxRadius, openSeconds, collapseSeconds, holdSeconds);
    }

    float drainMult() {
        return BreachRules.drainMult(heldDrainPercent, growth().heldSeconds(secondsOpen));
    }

    public String runId() {
        return runId;
    }

    public int tier() {
        return tier;
    }

    @Override
    public float radius() {
        return radius;
    }

    public boolean isClosed() {
        return closed;
    }

    public boolean isOpened() {
        return opened;
    }

    public boolean holds(CampaignFleetAPI fleet) {
        return fleet != null && fleet.getLocation() != null && containsPoint(fleet.getLocation(), fleet.getRadius());
    }

    float cacheItemMult() {
        return 1f + cacheItemBonus;
    }

    int cachesFormed() {
        int formed = 0;
        for (boolean cache : cacheFormed == null ? new boolean[0] : cacheFormed) {
            formed += cache ? 1 : 0;
        }
        return formed;
    }

    @Override
    protected String nameKey() {
        return "chart.anomaly.spatial_breach.name";
    }

    @Override
    protected boolean isGone() {
        return closed;
    }

    @Override
    protected void advanceLive(float amount) {
        if (!coreChecked) {
            coreChecked = true;
            makeCoreUnclickable();
        }
        elapsedSeconds = (elapsedSeconds + amount) % ANIMATION_WRAP_SECONDS;
        if (!opened && !playerFleetOver()) {
            return;
        }
        daysSinceTick += Global.getSector().getClock().convertToDays(amount);
        elapse(amount);
        if (drifts && !closed) {
            driftTowardPlayer(amount);
        }
        if (closed || daysSinceTick < TICK_DAYS) {
            return;
        }
        float days = daysSinceTick;
        daysSinceTick = 0f;
        tick(days);
    }

    private void makeCoreUnclickable() {
        SectorEntityToken core = entity.getContainingLocation().getEntityById(SpatialBreach.coreId(runId));
        if (core != null && !core.hasTag(Tags.NON_CLICKABLE)) {
            core.addTag(Tags.NON_CLICKABLE);
        }
    }

    private boolean playerFleetOver() {
        CampaignFleetAPI player = PlayerFleet.orNull();
        return PlayerFleet.isIn(entity.getContainingLocation()) && player.getLocation() != null
                && BreachRules.triggers(Misc.getDistance(entity.getLocation(), player.getLocation()), player.getRadius());
    }

    private void driftTowardPlayer(float seconds) {
        CampaignFleetAPI player = PlayerFleet.orNull();
        if (player != null && player.getLocation() != null && PlayerFleet.isIn(entity.getContainingLocation())) {
            drift(player.getLocation(), seconds);
        }
    }

    void drift(Vector2f target, float seconds) {
        Vector2f from = entity.getLocation();
        Vector2f to = BreachRules.drifted(from, target, seconds);
        float shiftX = to.x - from.x;
        float shiftY = to.y - from.y;
        if (shiftX == 0f && shiftY == 0f) {
            return;
        }
        entity.setFixedLocation(to.x, to.y);
        SectorEntityToken core = driftedCore();
        if (core != null) {
            core.setFixedLocation(to.x, to.y);
        }
        driftIncursion(shiftX, shiftY);
        for (int i = 0; cacheFormed != null && i < cacheFormed.length; i++) {
            if (!cacheFormed[i]) {
                cacheX[i] += shiftX;
                cacheY[i] += shiftY;
            }
        }
    }

    Vector2f incursionPoint() {
        return new Vector2f(incursionX, incursionY);
    }

    private SectorEntityToken driftedCore() {
        if (driftCore == null || !driftCore.isAlive()) {
            driftCore = entity.getContainingLocation().getEntityById(SpatialBreach.coreId(runId));
        }
        return driftCore;
    }

    private void driftIncursion(float shiftX, float shiftY) {
        if (incursionStage != BreachIncursion.WAITING && incursionStage != BreachIncursion.GUARDED) {
            return;
        }
        incursionX += shiftX;
        incursionY += shiftY;
        if (incursionStage == BreachIncursion.GUARDED) {
            if (driftStation == null || !driftStation.isAlive()) {
                driftStation = BreachIncursion.stationIn(entity.getContainingLocation());
            }
            if (driftStation != null) {
                driftStation.setFixedLocation(incursionX, incursionY);
            }
        }
    }

    void elapse(float seconds) {
        opened = true;
        secondsOpen += Math.max(0f, seconds);
        BreachRules.Growth growth = growth();
        radius = growth.radiusAt(secondsOpen);
        if (growth.isCollapsed(secondsOpen)) {
            collapse();
        } else if (growth.isCollapsing(secondsOpen)) {
            shrinkCore();
        }
    }

    private void shrinkCore() {
        if (corePlugin == null && entity != null && entity.getContainingLocation() != null
                && entity.getContainingLocation().getEntityById(SpatialBreach.coreId(runId)) instanceof CustomCampaignEntityAPI core
                && core.getCustomPlugin() instanceof BreachCorePlugin plugin) {
            corePlugin = plugin;
        }
        if (corePlugin != null) {
            corePlugin.shrinkTo(BreachRules.coreScale(radius, true));
        }
    }

    void tick(float days) {
        LocationAPI location = entity.getContainingLocation();
        formCaches(location);
        if (growth().isCollapsing(secondsOpen)) {
            dissolveCaches(location);
        }
        BreachCharge.rally(location, entity, wakesAnomalousFleets, inSector());
        if (incursionStage != BreachIncursion.NONE && location instanceof StarSystemAPI system) {
            BreachIncursion.Spawn spawn = new BreachIncursion.Spawn(runId, tier, runContext(), seed, new Vector2f(incursionX, incursionY));
            incursionStage = BreachIncursion.update(incursionStage, system, spawn, entity.getLocation(), radius, growth().isCollapsing(secondsOpen));
        }
        float drainMult = drainMult();
        for (CampaignFleetAPI fleet : new ArrayList<>(location.getFleets())) {
            applyTo(fleet, days, drainMult);
        }
    }

    private void formCaches(LocationAPI location) {
        if (cacheFormed == null || !(location instanceof StarSystemAPI system)) {
            return;
        }
        Vector2f centre = entity.getLocation();
        ChartGenContext context = null;
        for (int i = 0; i < cacheFormed.length; i++) {
            if (cacheFormed[i] || !BreachRules.reached(Misc.getDistance(centre, new Vector2f(cacheX[i], cacheY[i])), radius)) {
                continue;
            }
            cacheFormed[i] = true;
            if (context == null) {
                context = runContext();
            }
            formCache(system, i, context);
        }
    }

    private void formCache(StarSystemAPI system, int index, ChartGenContext context) {
        try {
            Random random = new Random(seed ^ (index * 0x9E3779B97F4A7C15L));
            SectorEntityToken cache = ChartSites.addCache(system, runId, tier, context, new Vector2f(cacheX[index], cacheY[index]), random);
            if (cache != null) {
                markCache(cache);
            }
        } catch (RuntimeException | LinkageError e) {
            LOG.error("[ExiledSector] A Spatial Breach cache could not form in Star Chart run " + runId, e);
        }
    }

    boolean inSector() {
        return ChartIds.isSectorHostId(runId);
    }

    void markCache(SectorEntityToken cache) {
        cache.addTag(SpatialBreach.CACHE_TAG);
        if (inSector()) {
            SectorAnomalyHost.tagEntity(cache, SpatialBreach.ANOMALY_ID);
        }
        MemoryAPI memory = cache.getMemoryWithoutUpdate();
        if (cacheItemBonus != 0f) {
            memory.set(SpatialBreach.ITEM_MULT_KEY, cacheItemMult());
        }
    }

    private void dissolveCaches(LocationAPI location) {
        Vector2f centre = entity.getLocation();
        for (SectorEntityToken cache : new ArrayList<>(location.getEntitiesWithTag(SpatialBreach.CACHE_TAG))) {
            if (cache.getLocation() != null && !BreachRules.reached(Misc.getDistance(centre, cache.getLocation()), radius)) {
                location.removeEntity(cache);
            }
        }
    }

    private void applyTo(CampaignFleetAPI fleet, float days, float drainMult) {
        if (fleet == null || !fleet.isPlayerFleet() || fleet.getLocation() == null) {
            return;
        }
        if (!BreachRules.inside(Misc.getDistance(entity.getLocation(), fleet.getLocation()) - fleet.getRadius(), radius)) {
            return;
        }
        raiseSupplyUse(fleet, getTerrainName(), BreachRules.SUPPLY_USE_PERCENT * drainMult);
        drainFuel(fleet, days * drainMult);
    }

    private static void raiseSupplyUse(CampaignFleetAPI fleet, String source, float percent) {
        if (fleet.getFleetData() == null) {
            return;
        }
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            if (member.getBuffManager() != null) {
                member.getBuffManager().addBuffOnlyUpdateStat(new BreachSupplyBuff(SUPPLY_BUFF_ID, percent, source, MOD_DAYS));
            }
        }
    }

    private static void drainFuel(CampaignFleetAPI fleet, float days) {
        if (fleet.getLogistics() == null || fleet.getCargo() == null) {
            return;
        }
        float fuel = fleet.getLogistics().getFuelCostPerLightYear() * BreachRules.FUEL_LIGHT_YEARS_PER_DAY * days;
        float held = fleet.getCargo().getFuel();
        if (fuel > 0f && held > 0f) {
            fleet.getCargo().removeFuel(Math.min(fuel, held));
        }
    }

    private ChartGenContext runContext() {
        ChartRun run = ChartRuns.live(runId);
        return ChartRunEffects.contextOf(run);
    }

    void collapse() {
        if (closed) {
            return;
        }
        closed = true;
        LocationAPI location = entity == null ? null : entity.getContainingLocation();
        if (location == null) {
            return;
        }
        BreachCharge.release(location, entity);
        incursionStage = BreachIncursion.collapse(incursionStage, location);
        for (CampaignFleetAPI fleet : location.getFleets()) {
            liftFrom(fleet);
        }
        for (SectorEntityToken cache : new ArrayList<>(location.getEntitiesWithTag(SpatialBreach.CACHE_TAG))) {
            location.removeEntity(cache);
        }
        SectorEntityToken core = location.getEntityById(SpatialBreach.coreId(runId));
        if (core != null) {
            location.removeEntity(core);
        }
        location.removeEntity(entity);
        if (inSector() && location instanceof StarSystemAPI system) {
            SpatialBreachSectorBreaches.INSTANCE.collapsed(Global.getSector(), system);
        }
    }

    public static void liftFrom(CampaignFleetAPI fleet) {
        if (fleet == null || fleet.getFleetData() == null) {
            return;
        }
        for (FleetMemberAPI member : fleet.getFleetData().getMembersListCopy()) {
            if (member.getBuffManager() != null && member.getBuffManager().getBuff(SUPPLY_BUFF_ID) != null) {
                member.getBuffManager().removeBuff(SUPPLY_BUFF_ID);
            }
        }
    }

    @Override
    protected boolean hasArea() {
        return !closed && radius > 0f;
    }

    @Override
    protected float renderMargin() {
        return RENDER_MARGIN;
    }

    @Override
    public EnumSet<CampaignEngineLayers> getActiveLayers() {
        return LAYERS;
    }

    @Override
    public void render(CampaignEngineLayers layer, ViewportAPI viewport) {
        if (closed || entity == null || radius <= 0f) {
            return;
        }
        rimBand = BreachFieldRenderer.rimBand(entity.getLocation(), radius, rimBand);
        BreachFieldRenderer.render(rimBand, radius, viewport.getAlphaMult(), elapsedSeconds, viewport.getViewMult());
    }

    @Override
    public void renderOnMap(float factor, float alphaMult) {
        if (closed || entity == null || radius <= 0f || !loadSprites()) {
            return;
        }
        Vector2f centre = entity.getLocation();
        drawBody(centre.x * factor, centre.y * factor, radius * 2f * factor, alphaMult * MAP_ALPHA);
    }

    private void drawBody(float x, float y, float size, float alpha) {
        bodySprite.setSize(size, size);
        bodySprite.setColor(BODY_COLOUR);
        bodySprite.setAlphaMult(alpha * BODY_ALPHA);
        bodySprite.setAdditiveBlend();
        bodySprite.renderAtCenter(x, y);
    }

    private boolean loadSprites() {
        if (bodySprite != null) {
            return true;
        }
        bodySprite = SPRITES.sprite("misc", "fx_radial");
        return bodySprite != null;
    }

    @Override
    protected void tooltipLines(TooltipMakerAPI tooltip) {
        Color text = Misc.getTextColor();
        descriptionPara(tooltip, "chart.anomaly.spatial_breach.description");
        int supplyIncrease = Math.round(BreachRules.SUPPLY_USE_PERCENT * drainMult());
        VanillaText.addPara(tooltip, Translation.msg("chart.anomaly.spatial_breach.effect.supplies").arg("value", supplyIncrease).styled(), TOOLTIP_PAD, text);
        VanillaText.addPara(tooltip, Translation.msg("chart.anomaly.spatial_breach.effect.fuel").styled(), TOOLTIP_PAD, text);
        VanillaText.plainPara(tooltip, Translation.gameText(inSector() ? "chart.anomaly.spatial_breach.effect.chargeHostile" : "chart.anomaly.spatial_breach.effect.charge"), TOOLTIP_PAD, text);
        int warpedChance = Math.round(BreachRules.warpedChance(runContext().anomalyPercent(BreachLines.WARPED_KEY)) * ChartGenContext.PERCENT);
        VanillaText.addPara(tooltip, Translation.msg("chart.anomaly.spatial_breach.effect.warped").arg("value", warpedChance).styled(), TOOLTIP_PAD, text);
        VanillaText.plainPara(tooltip, Translation.gameText("chart.anomaly.spatial_breach.effect.caches"), TOOLTIP_PAD, Misc.getGrayColor());
    }

    @Override
    public float getMaxEffectRadius(Vector2f locFrom) {
        return radius;
    }

    @Override
    public float getOptimalEffectRadius(Vector2f locFrom) {
        return radius * 0.5f;
    }
}
