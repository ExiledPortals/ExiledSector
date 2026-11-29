package exiledsector.ui.decoration;

import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.tags.SkillTags;
import exiledsector.ui.TreeViewport;
import exiledsector.ui.hyperspace.HyperspaceAnchor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import java.util.stream.IntStream;

public final class MelodicGhostDance implements DecorationRenderer {

    static final int GHOST_COUNT = 12;
    static final int BLIPS_PER_GHOST = 7;
    static final float BLIP_SIZE_RATIO = 0.25f;
    static final float BLIP_SCATTER_RATIO = 0.35f;
    static final float GHOST_FOOTPRINT = FactionFleetRenderer.FLEET_RADIUS * 2f;
    private static final String SEED_KEY_PREFIX = "melodicGhost_";

    private final List<DancingGhost> ghosts;
    private final List<String> seedKeys;
    private final SensorGhostRenderer blips = new SensorGhostRenderer(BLIPS_PER_GHOST, BLIP_SIZE_RATIO, BLIP_SCATTER_RATIO);

    private MelodicGhostDance(List<DancingGhost> ghosts) {
        this.ghosts = ghosts;
        seedKeys = IntStream.range(0, ghosts.size()).mapToObj(index -> SEED_KEY_PREFIX + index).toList();
    }

    public static MelodicGhostDance forActiveTree(Predicate<SkillNode> nodeHidden) {
        if (!SecretsOfTheFrontierCompat.wonWaywardStar()) {
            return new MelodicGhostDance(List.of());
        }
        Collection<SkillNode> nodes = SkillTree.getAllNodes().values();
        if (HyperspaceAnchor.lockedVolumes(nodes, SkillNode::getVolume, nodeHidden).contains(SkillTags.MELODIC_VOLUME)) {
            return new MelodicGhostDance(List.of());
        }
        RoamVolume roamVolume = TreeRoamVolumes.volume(SkillTags.MELODIC_VOLUME, SkillTree.getDecorations().stars(), nodes);
        return new MelodicGhostDance(roamVolume == null ? List.of() : ghostsIn(roamVolume, new Random()));
    }

    static List<DancingGhost> ghostsIn(RoamVolume roamVolume, Random random) {
        List<DancingGhost> ghosts = new ArrayList<>(GHOST_COUNT);
        for (int i = 0; i < GHOST_COUNT; i++) {
            ghosts.add(new DancingGhost(roamVolume, random));
        }
        return List.copyOf(ghosts);
    }

    @Override
    public void advance(float amount) {
        if (ghosts.isEmpty()) {
            return;
        }
        blips.advance(amount);
        for (DancingGhost ghost : ghosts) {
            ghost.advance(amount);
        }
    }

    @Override
    public void render(DecorationScene scene, DecorationDepth depth) {
        float alphaMult = scene.sceneryAlpha() * scene.treeAlpha();
        if (depth != DecorationDepth.FLEETS || ghosts.isEmpty() || alphaMult <= 0f) {
            return;
        }
        TreeViewport viewport = scene.viewport();
        float footprint = GHOST_FOOTPRINT * viewport.zoom();
        for (int i = 0; i < ghosts.size(); i++) {
            DancingGhost ghost = ghosts.get(i);
            float visibility = ghost.visibility();
            float screenX = viewport.screenX(ghost.positionX());
            float screenY = viewport.screenY(ghost.positionY());
            if (visibility > 0f && viewport.isVisible(screenX, screenY, footprint)) {
                blips.draw(screenX, screenY, footprint, alphaMult * visibility, seedKeys.get(i));
            }
        }
    }
}
