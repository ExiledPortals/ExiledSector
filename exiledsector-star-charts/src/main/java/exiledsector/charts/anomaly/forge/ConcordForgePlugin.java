package exiledsector.charts.anomaly.forge;

import com.fs.starfarer.api.campaign.CampaignEngineLayers;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.impl.campaign.BaseCustomEntityPlugin;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.SierraLines;

import java.awt.Color;

public class ConcordForgePlugin extends BaseCustomEntityPlugin {

    static final String HALO_TEXTURE = "graphics/fx/star_halo.png";
    static final float HALO_SIZE = 220f;
    static final float HALO_ALPHA = 0.8f;
    static final float PULSE_SECONDS = 4f;
    static final float PULSE_DEPTH = 0.25f;
    static final float SILENCE_SECONDS = 10f;
    private static final SpriteCache SPRITES = new SpriteCache(ConcordForgePlugin.class);

    private boolean silenced;
    private transient float brightness = -1f;
    private transient float elapsedSeconds;
    private transient SpriteAPI haloSprite;
    private transient Color haloColour;

    void silence() {
        silenced = true;
    }

    boolean silenced() {
        return silenced;
    }

    float brightness() {
        if (brightness < 0f) {
            brightness = silenced ? 0f : 1f;
        }
        return brightness;
    }

    @Override
    public void advance(float amount) {
        elapsedSeconds = (elapsedSeconds + amount) % (PULSE_SECONDS * 120f);
        if (silenced && brightness() > 0f) {
            brightness = Math.max(0f, brightness - amount / SILENCE_SECONDS);
        }
    }

    @Override
    public float getRenderRange() {
        return HALO_SIZE;
    }

    @Override
    public void render(CampaignEngineLayers layer, ViewportAPI viewport) {
        if (layer != CampaignEngineLayers.BELOW_STATIONS || entity == null || brightness() <= 0f) {
            return;
        }
        float alpha = viewport.getAlphaMult() * entity.getSensorFaderBrightness() * entity.getSensorContactFaderBrightness() * brightness() * HALO_ALPHA;
        if (alpha <= 0f || !loadSprite()) {
            return;
        }
        float pulse = 1f - PULSE_DEPTH + PULSE_DEPTH * (float) Math.sin(elapsedSeconds / PULSE_SECONDS * Math.PI * 2d);
        haloSprite.setSize(HALO_SIZE * pulse, HALO_SIZE * pulse);
        haloSprite.setColor(haloColour);
        haloSprite.setAlphaMult(alpha);
        haloSprite.setAdditiveBlend();
        haloSprite.renderAtCenter(entity.getLocation().x, entity.getLocation().y);
    }

    private boolean loadSprite() {
        if (haloSprite == null) {
            haloSprite = SPRITES.sprite(HALO_TEXTURE);
            haloColour = SierraLines.sierraTextColor();
        }
        return haloSprite != null;
    }
}
