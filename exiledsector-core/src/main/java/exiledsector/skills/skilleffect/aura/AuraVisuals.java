package exiledsector.skills.skilleffect.aura;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseCombatLayeredRenderingPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEngineLayers;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.LiveCombat;
import exiledsector.ModSettings;
import exiledsector.persistence.CombatData;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.TickTimer;
import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.belt.RadiusBand;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AuraVisuals extends BaseCombatLayeredRenderingPlugin {

    public static final String RINGS_FIELD_ID = "exiledSector_auraRadiusRings";
    public static final boolean DEFAULT_RINGS_SHOWN = true;
    static final String CUSTOM_DATA_KEY = "exiledSector_auraVisuals";
    static final float REFRESH_SECONDS = 0.5f;
    static final float FADE_SECONDS = 0.6f;
    static final String GLOW_PATH = "graphics/fx/owner_glow.png";
    static final String HALO_PATH = "graphics/fx/shields256ringc.png";
    private static final float RENDER_RADIUS = 1_000_000f;
    private static final float PULSE_SECONDS = 2.4f;
    private static final float GLOW_SIZE_PER_COLLISION_RADIUS = 2.6f;
    private static final float GLOW_ALPHA = 0.2f;
    private static final float GLOW_PULSE_ALPHA = 0.14f;
    private static final float HALO_SIZE_PER_COLLISION_RADIUS = 2.1f;
    private static final float HALO_STEP_SHARE = 0.12f;
    private static final float HALO_ALPHA = 0.22f;
    private static final float HALO_PULSE_ALPHA = 0.14f;
    private static final float HALO_PULSE_GROWTH = 0.05f;
    private static final float HALO_SPIN_DEGREES_PER_SECOND = 10f;
    private static final float RING_THICKNESS_SHARE = 0.05f;
    private static final float MAX_RING_THICKNESS = 60f;
    private static final float RING_ALPHA = 0.3f;
    private static final float SAME_RADIUS_TOLERANCE = 1f;
    private static final float STACKED_RING_STEP_SHARE = 0.7f;

    private static final Comparator<ShownAura> WIDEST_FIRST = Comparator.comparingDouble((ShownAura shownAura) -> shownAura.radius).reversed();

    private static volatile boolean ringsShown = DEFAULT_RINGS_SHOWN;

    private final EnumSet<CombatEngineLayers> activeLayers = EnumSet.of(CombatEngineLayers.BELOW_SHIPS_LAYER);
    private final Map<ShipAPI, ShipAuras> ships = new LinkedHashMap<>();
    private final TickTimer refreshTimer = TickTimer.dueOnFirstAdvance(REFRESH_SECONDS);
    private final RadiusBand band = new RadiusBand();
    private final SpriteCache spriteCache = new SpriteCache(AuraVisuals.class);
    private final List<ShownAura> ringOrder = new ArrayList<>();
    private float pulseSeconds;

    static final class ShownAura {
        final Aura aura;
        float radius;
        boolean projected;
        float presence;

        ShownAura(Aura aura) {
            this.aura = aura;
        }
    }

    static final class ShipAuras {
        final ShipAPI ship;
        final List<AuraSourceListener> listeners = new ArrayList<>();
        final Map<Aura, ShownAura> shown = new EnumMap<>(Aura.class);
        boolean seenInPlay;
        boolean inPlay;

        ShipAuras(ShipAPI ship) {
            this.ship = ship;
        }

        void refresh(boolean shipInPlay) {
            inPlay = shipInPlay;
            seenInPlay |= shipInPlay;
            shown.values().forEach(shownAura -> shownAura.projected = false);
            if (!shipInPlay) {
                return;
            }
            for (AuraSourceListener listener : listeners) {
                for (Aura aura : ListenerAuras.of(listener)) {
                    if (listener.projects(aura)) {
                        ShownAura shownAura = shown.computeIfAbsent(aura, ShownAura::new);
                        shownAura.projected = true;
                        shownAura.radius = listener.range();
                    }
                }
            }
        }

        void fade(float amount) {
            Iterator<ShownAura> shownAuras = shown.values().iterator();
            while (shownAuras.hasNext()) {
                ShownAura shownAura = shownAuras.next();
                shownAura.presence = Fade.step(shownAura.presence, shownAura.projected, amount / FADE_SECONDS);
                if (!shownAura.projected && shownAura.presence <= 0f) {
                    shownAuras.remove();
                }
            }
        }
    }

    private static final class ListenerAuras {
        private static final Map<Class<?>, List<Aura>> BY_LISTENER_TYPE = byListenerType();

        private static List<Aura> of(AuraSourceListener listener) {
            return BY_LISTENER_TYPE.getOrDefault(listener.getClass(), List.of());
        }

        private static Map<Class<?>, List<Aura>> byListenerType() {
            Map<Class<?>, List<Aura>> auras = new HashMap<>();
            for (Aura aura : Aura.values()) {
                Class<?> listenerType = aura.listenerType();
                if (listenerType != null) {
                    auras.computeIfAbsent(listenerType, ignored -> new ArrayList<>()).add(aura);
                }
            }
            auras.replaceAll((listenerType, list) -> List.copyOf(list));
            return Map.copyOf(auras);
        }
    }

    AuraVisuals() {
        super(CombatEngineLayers.BELOW_SHIPS_LAYER);
    }

    static void register(AuraSourceListener listener) {
        CombatEngineAPI engine = LiveCombat.engineOrNull();
        if (engine == null) {
            return;
        }
        CombatData.getOrCreate(engine, CUSTOM_DATA_KEY, AuraVisuals.class, () -> {
            AuraVisuals visuals = new AuraVisuals();
            engine.addLayeredRenderingPlugin(visuals);
            return visuals;
        }).add(listener);
    }

    public static void reloadSettings() {
        ringsShown = ModSettings.booleanOr(RINGS_FIELD_ID, DEFAULT_RINGS_SHOWN);
    }

    static void setRingsShownForTests(boolean shown) {
        ringsShown = shown;
    }

    void add(AuraSourceListener listener) {
        ships.computeIfAbsent(listener.source(), ShipAuras::new).listeners.add(listener);
    }

    Collection<ShipAuras> ships() {
        return ships.values();
    }

    @Override
    public EnumSet<CombatEngineLayers> getActiveLayers() {
        return activeLayers;
    }

    @Override
    public float getRenderRadius() {
        return RENDER_RADIUS;
    }

    @Override
    public void advance(float amount) {
        if (amount <= 0f) {
            return;
        }
        pulseSeconds += amount;
        band.advance(amount);
        if (refreshTimer.advance(amount)) {
            refresh();
        }
        for (ShipAuras shipAuras : ships.values()) {
            shipAuras.fade(amount);
        }
        ships.values().removeIf(shipAuras -> shipAuras.shown.isEmpty() && shipAuras.seenInPlay && !shipAuras.inPlay);
    }

    void refresh() {
        for (ShipAuras shipAuras : ships.values()) {
            shipAuras.refresh(inPlay(shipAuras.ship));
        }
    }

    private static boolean inPlay(ShipAPI ship) {
        CombatEngineAPI engine = Global.getCombatEngine();
        return engine != null && engine.isEntityInPlay(ship) && CombatQueries.isAliveNotHulk(ship);
    }

    @Override
    public void render(CombatEngineLayers layer, ViewportAPI viewport) {
        for (ShipAuras shipAuras : ships.values()) {
            if (shipAuras.shown.isEmpty()) {
                continue;
            }
            float alpha = viewport.getAlphaMult() * shipAuras.ship.getCombinedAlphaMult();
            renderGlow(shipAuras, viewport, alpha);
            if (ringsShown) {
                renderRings(shipAuras, viewport, alpha);
            }
        }
    }

    private void renderGlow(ShipAuras shipAuras, ViewportAPI viewport, float alpha) {
        ShipAPI ship = shipAuras.ship;
        Vector2f centre = ship.getLocation();
        float collisionRadius = ship.getCollisionRadius();
        if (collisionRadius <= 0f || !viewport.isNearViewport(centre, collisionRadius * GLOW_SIZE_PER_COLLISION_RADIUS)) {
            return;
        }
        int count = shipAuras.shown.size();
        float glowShare = (float) (1.0 / Math.sqrt(count));
        int index = 0;
        for (ShownAura shownAura : shipAuras.shown.values()) {
            float presence = Fade.smooth(shownAura.presence) * alpha;
            float pulse = Fade.pulse((float) (Math.PI * 2 * (pulseSeconds / PULSE_SECONDS + (double) index / count)));
            float glowSize = collisionRadius * GLOW_SIZE_PER_COLLISION_RADIUS;
            draw(GLOW_PATH, centre, glowSize, shownAura.aura.colour(), presence * glowShare * (GLOW_ALPHA + GLOW_PULSE_ALPHA * pulse), 0f);
            float haloSize = collisionRadius * HALO_SIZE_PER_COLLISION_RADIUS * (1f + index * HALO_STEP_SHARE) * (1f + HALO_PULSE_GROWTH * pulse);
            float spin = (index % 2 == 0 ? 1f : -1f) * HALO_SPIN_DEGREES_PER_SECOND * pulseSeconds % 360f;
            draw(HALO_PATH, centre, haloSize, shownAura.aura.colour(), presence * (HALO_ALPHA + HALO_PULSE_ALPHA * pulse), spin);
            index++;
        }
    }

    private void draw(String path, Vector2f centre, float size, Color colour, float alpha, float angle) {
        SpriteAPI sprite = spriteCache.sprite(path);
        if (sprite == null || alpha <= 0f) {
            return;
        }
        sprite.setAdditiveBlend();
        sprite.setColor(colour);
        sprite.setAlphaMult(alpha);
        sprite.setAngle(angle);
        sprite.setSize(size, size);
        sprite.renderAtCenter(centre.x, centre.y);
    }

    private void renderRings(ShipAuras shipAuras, ViewportAPI viewport, float alpha) {
        Vector2f centre = shipAuras.ship.getLocation();
        ringOrder.clear();
        for (ShownAura shownAura : shipAuras.shown.values()) {
            if (Float.isFinite(shownAura.radius) && shownAura.radius > 0f) {
                ringOrder.add(shownAura);
            }
        }
        ringOrder.sort(WIDEST_FIRST);
        float previousRadius = -1f;
        int stacked = 0;
        for (ShownAura shownAura : ringOrder) {
            float radius = shownAura.radius;
            stacked = Math.abs(radius - previousRadius) < SAME_RADIUS_TOLERANCE ? stacked + 1 : 0;
            previousRadius = radius;
            float thickness = ringThickness(radius);
            float outerRadius = radius - stacked * thickness * STACKED_RING_STEP_SHARE;
            if (outerRadius > thickness && viewport.isNearViewport(centre, outerRadius)) {
                band.draw(centre.x, centre.y, 1f, outerRadius, thickness, shownAura.aura.colour(), RING_ALPHA * Fade.smooth(shownAura.presence) * alpha);
            }
        }
    }

    static float ringThickness(float radius) {
        return Math.min(MAX_RING_THICKNESS, radius * RING_THICKNESS_SHARE);
    }
}
