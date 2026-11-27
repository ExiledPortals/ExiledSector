package exiledsector.ui.stardust;

import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillTreeTopology;
import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.skills.skilleffect.render.SpriteCache;
import exiledsector.ui.TreeViewport;
import exiledsector.ui.node.SkillTreeNodeGeometry;
import exiledsector.ui.util.TexturedQuadBatch;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static exiledsector.ui.node.NodeMetrics.NODE_SIZE;

public final class StardustMotes {

    static final String MOTE_GLOW_PATH = "graphics/fx/hit_glow.png";
    private static final float FADE_SECONDS = 0.6f;
    private static final float FAINTEST_RING_RADIUS_PX = 8f;
    private static final float CLEAREST_RING_RADIUS_PX = 14f;
    private static final float HALO_SIZE_MULT = 4f;
    private static final float HALO_ALPHA = 0.3f;
    private static final float CORE_ALPHA = 0.8f;
    private static final float FLASH_HALO_GROWTH = 0.8f;
    private static final float FLASH_HALO_ALPHA = 0.25f;
    private static final float FLASH_CORE_ALPHA = 0.3f;

    private final SpriteCache spriteCache = new SpriteCache(StardustMotes.class);
    private final TexturedQuadBatch quadBatch = new TexturedQuadBatch();
    private final List<StardustCloud> fadingClouds = new ArrayList<>();
    private final List<StardustCloud> drawnClouds = new ArrayList<>();
    private final float[] moteOffset = new float[2];
    private SkillTreeTopology cloudTopology;
    private Map<String, StardustCloud> cloudsByNodeId = Map.of();
    private float elapsedSeconds;

    public void advance(float amount) {
        refreshClouds();
        if (amount <= 0f) {
            return;
        }
        elapsedSeconds += amount;
        float fadeStep = amount / FADE_SECONDS;
        for (int cloudIndex = fadingClouds.size() - 1; cloudIndex >= 0; cloudIndex--) {
            if (!fadingClouds.get(cloudIndex).advanceFade(fadeStep)) {
                fadingClouds.remove(cloudIndex);
            }
        }
    }

    public void observe(SkillNode node, TreeViewport viewport, float nodeAlpha, boolean allocated) {
        if (cloudsByNodeId.isEmpty()) {
            return;
        }
        StardustCloud cloud = cloudsByNodeId.get(node.getId());
        if (cloud == null) {
            return;
        }
        if (cloud.observe(allocated)) {
            fadingClouds.add(cloud);
        }
        if (cloud.fadeLevel() <= 0f || nodeAlpha <= 0f) {
            return;
        }
        SkillTier tier = node.getTier();
        float zoom = viewport.zoom();
        float ringRadius = SkillTreeNodeGeometry.ringRadius(tier, NODE_SIZE * zoom * tier.getSizeMultiplier(), zoom);
        float zoomFade = Fade.window(FAINTEST_RING_RADIUS_PX, CLEAREST_RING_RADIUS_PX, ringRadius);
        if (zoomFade <= 0f) {
            return;
        }
        cloud.placeOnScreen(viewport.screenX(node.getOffsetX()), viewport.screenY(node.getOffsetY()), ringRadius,
                nodeAlpha * zoomFade * Fade.smooth(cloud.fadeLevel()));
        drawnClouds.add(cloud);
    }

    public void render() {
        if (drawnClouds.isEmpty()) {
            return;
        }
        SpriteAPI glowTexture = spriteCache.texture(MOTE_GLOW_PATH);
        if (glowTexture != null) {
            try (TexturedQuadBatch quads = quadBatch.beginAdditive(glowTexture)) {
                for (StardustCloud cloud : drawnClouds) {
                    drawCloud(quads, cloud);
                }
            }
        }
        drawnClouds.clear();
    }

    private void refreshClouds() {
        SkillTreeTopology topology = SkillTree.topology();
        if (topology != cloudTopology) {
            cloudTopology = topology;
            cloudsByNodeId = StardustLayout.cloudsOf(topology.nonRoots());
            fadingClouds.clear();
            drawnClouds.clear();
        }
    }

    private void drawCloud(TexturedQuadBatch quads, StardustCloud cloud) {
        float ringRadius = cloud.screenRingRadius();
        float cloudAlpha = cloud.drawnAlpha();
        for (StardustMote mote : cloud.motes()) {
            StardustMotion.place(mote, elapsedSeconds, moteOffset);
            float moteX = cloud.screenCentreX() + moteOffset[0] * ringRadius;
            float moteY = cloud.screenCentreY() + moteOffset[1] * ringRadius;
            float coreSize = mote.sizeShare() * ringRadius;
            float twinkle = StardustMotion.twinkle(mote, elapsedSeconds);
            float flash = StardustMotion.flash(mote, elapsedSeconds);
            float haloSize = coreSize * HALO_SIZE_MULT * (1f + FLASH_HALO_GROWTH * flash);
            quads.quadAtCenter(moteX, moteY, haloSize, haloSize, 0f, StardustPalette.halo(mote.tintIndex()),
                    Math.min(1f, cloudAlpha * (HALO_ALPHA * twinkle + FLASH_HALO_ALPHA * flash)));
            quads.quadAtCenter(moteX, moteY, coreSize, coreSize, 0f, StardustPalette.core(mote.tintIndex()),
                    Math.min(1f, cloudAlpha * (CORE_ALPHA * twinkle + FLASH_CORE_ALPHA * flash)));
        }
    }
}
