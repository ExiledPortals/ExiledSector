package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.BaseCombatLayeredRenderingPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEngineLayers;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.persistence.CombatData;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.node.BeamStroke;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

final class HelixBeamRenderer extends BaseCombatLayeredRenderingPlugin {

    static final String CUSTOM_DATA_KEY = "exiledSector_helixBeamRenderer";
    static final String HIT_GLOW_PATH = "graphics/fx/hit_glow.png";
    static final CombatEngineLayers HIDE_LAYER = CombatEngineLayers.FF_INDICATORS_LAYER;
    static final CombatEngineLayers DRAW_LAYER = CombatEngineLayers.ABOVE_SHIPS_LAYER;
    static final CombatEngineLayers RESTORE_LAYER = CombatEngineLayers.ABOVE_SHIPS_AND_MISSILES_LAYER;
    private static final float RENDER_RADIUS = 1_000_000f;

    private final CombatEngineAPI engine;
    private final EnumSet<CombatEngineLayers> activeLayers = EnumSet.of(HIDE_LAYER, DRAW_LAYER, RESTORE_LAYER);
    private final List<HelixBeamWeapon> weapons = new ArrayList<>();
    private final BeamStroke stroke = new BeamStroke();
    private final SpriteCache spriteCache = new SpriteCache(HelixBeamRenderer.class);

    private HelixBeamRenderer(CombatEngineAPI engine) {
        super(DRAW_LAYER);
        this.engine = engine;
    }

    static HelixBeamRenderer in(CombatEngineAPI engine) {
        return CombatData.getOrCreate(engine, CUSTOM_DATA_KEY, HelixBeamRenderer.class, () -> {
            HelixBeamRenderer renderer = new HelixBeamRenderer(engine);
            engine.addLayeredRenderingPlugin(renderer);
            return renderer;
        });
    }

    void track(List<HelixBeamWeapon> added) {
        weapons.addAll(added);
    }

    List<HelixBeamWeapon> tracked() {
        return weapons;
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
    public boolean isExpired() {
        return false;
    }

    @Override
    public void advance(float amount) {
        weapons.removeIf(this::untrackIfGone);
    }

    private boolean untrackIfGone(HelixBeamWeapon weapon) {
        if (!weapon.gone(engine)) {
            return false;
        }
        weapon.restore();
        return true;
    }

    @Override
    public void render(CombatEngineLayers layer, ViewportAPI viewport) {
        if (layer == HIDE_LAYER) {
            weapons.forEach(HelixBeamWeapon::hide);
        } else if (layer == DRAW_LAYER) {
            draw(viewport);
        } else if (layer == RESTORE_LAYER) {
            weapons.forEach(HelixBeamWeapon::restore);
        }
    }

    private void draw(ViewportAPI viewport) {
        float elapsedSeconds = engine.getTotalElapsedTime(false);
        for (HelixBeamWeapon weapon : weapons) {
            weapon.drawStrands(stroke, viewport, elapsedSeconds);
        }
        stroke.flush();
        SpriteAPI glow = spriteCache.sprite(HIT_GLOW_PATH);
        if (glow == null) {
            return;
        }
        for (HelixBeamWeapon weapon : weapons) {
            weapon.drawHitGlows(glow, viewport);
        }
    }
}
