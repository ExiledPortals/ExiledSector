package exiledsector.skills.skilleffect.flux;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BaseCombatLayeredRenderingPlugin;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEngineLayers;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.skills.skilleffect.render.SpriteCache;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.EnumSet;

final class UndershieldBubble extends BaseCombatLayeredRenderingPlugin {

    static final String FILL_PATH = "graphics/fx/shields256.png";
    static final String RING_PATH = "graphics/fx/shields256ring.png";
    static final float FADE_SECONDS = 0.25f;
    private static final Color FILL_COLOUR = new Color(60, 200, 60, 110);
    private static final Color RING_COLOUR = new Color(150, 255, 150, 230);
    private static final float MIN_STRENGTH_ALPHA = 0.45f;
    private static final float RING_SPIN_DEGREES_PER_SECOND = 20f;
    private static final float RENDER_RADIUS = 1_000_000f;

    private final ShipAPI ownerShip;
    private final UndershieldFallbackListener fallback;
    private final EnumSet<CombatEngineLayers> activeLayers = EnumSet.of(CombatEngineLayers.ABOVE_SHIPS_LAYER);
    private final SpriteCache spriteCache = new SpriteCache(UndershieldBubble.class);
    private float presence;
    private float ringAngle;

    UndershieldBubble(ShipAPI ownerShip, UndershieldFallbackListener fallback) {
        super(CombatEngineLayers.ABOVE_SHIPS_LAYER);
        this.ownerShip = ownerShip;
        this.fallback = fallback;
    }

    float presence() {
        return presence;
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
        presence = Fade.step(presence, fallback.bubbleRaised(), amount / FADE_SECONDS);
        ringAngle = (ringAngle + RING_SPIN_DEGREES_PER_SECOND * amount) % 360f;
    }

    @Override
    public boolean isExpired() {
        if (presence > 0f) {
            return false;
        }
        CombatEngineAPI engine = Global.getCombatEngine();
        return !ownerShip.isAlive() || ownerShip.isHulk() || engine == null || !engine.isEntityInPlay(ownerShip);
    }

    @Override
    public void render(CombatEngineLayers layer, ViewportAPI viewport) {
        if (presence <= 0f) {
            return;
        }
        Vector2f centre = ownerShip.getShieldCenterEvenIfNoShield();
        float radius = ownerShip.getShieldRadiusEvenIfNoShield();
        if (centre == null || radius <= 0f || !viewport.isNearViewport(centre, radius)) {
            return;
        }
        float strength = MIN_STRENGTH_ALPHA + (1f - MIN_STRENGTH_ALPHA) * fallback.poolShare();
        float alpha = viewport.getAlphaMult() * Fade.smooth(presence) * strength;
        draw(FILL_PATH, centre, radius, FILL_COLOUR, alpha, 0f);
        draw(RING_PATH, centre, radius, RING_COLOUR, alpha, ringAngle);
    }

    private void draw(String path, Vector2f centre, float radius, Color colour, float alpha, float angle) {
        SpriteAPI sprite = spriteCache.sprite(path);
        if (sprite == null) {
            return;
        }
        sprite.setAdditiveBlend();
        sprite.setColor(colour);
        sprite.setAlphaMult(alpha);
        sprite.setAngle(angle);
        sprite.setSize(radius * 2f, radius * 2f);
        sprite.renderAtCenter(centre.x, centre.y);
    }
}
