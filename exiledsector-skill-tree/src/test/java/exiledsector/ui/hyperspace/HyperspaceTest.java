package exiledsector.ui.hyperspace;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.decoration.Decoration;
import exiledsector.skills.decoration.Decorations;
import exiledsector.skills.decoration.ShroudedMaw;
import exiledsector.skills.decoration.Star;
import exiledsector.skills.decoration.StaticImage;
import exiledsector.skills.decoration.ThreatUnit;
import exiledsector.skills.layout.Rotation;
import exiledsector.skills.layout.SkillNodeDecoration;
import exiledsector.skills.layout.TreeTopology;
import exiledsector.skills.tags.SkillTags;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HyperspaceTest {

    private static Star star(String id, float x, float y, String volume) {
        return new Star(id, x, y, 400f, "star_yellow", null, null, true, SkillTags.treeTags(volume == null ? List.of() : List.of(volume)));
    }

    private static StaticImage image(String id, String volume) {
        return new StaticImage(id, 3000f, 7000f, new StaticImage.Shape(3400f, 2000f, "a.png", new Rotation(0f, 0f)), new StaticImage.Depth(false, 1f), SkillTags.treeTags(List.of(volume)));
    }

    private static List<HyperspaceAnchor> anchorsOf(Decoration... decorations) {
        return HyperspaceAnchor.collect(new Decorations(List.of(decorations)));
    }

    @Test
    void everyVolumeStarIsAnAnchorAndUntaggedStarsAreNot() {
        List<HyperspaceAnchor> anchors = anchorsOf(star("sun", 0f, 0f, "core"), star("stray", 5f, 5f, null), star("dictat", -6000f, -4000f, "sindrian_dictat"));

        assertEquals(List.of("sun", "dictat"), anchors.stream().map(HyperspaceAnchor::id).toList());
        assertEquals("sindrian_dictat", anchors.get(1).volume());
    }

    static Stream<Arguments> starlessVolumes() {
        return Stream.of(
                Arguments.of("a volume without a star is anchored on its first image",
                        List.of(star("sun", 0f, 0f, "core"), image("cloud", "core"), image("luddic_nebula", "luddic"), image("luddic_wisp", "luddic")),
                        List.of("sun", "luddic_nebula"), 500f),
                Arguments.of("a starless volume is anchored on its threat unit before any image",
                        List.of(star("sun", 0f, 0f, "core"), new ThreatUnit("fabricator", 100f, 200f, ThreatUnit.FABRICATOR, 600f, 0f,
                                SkillTags.treeTags(List.of("kesteven"))), image("kesteven_cloud", "kesteven")),
                        List.of("sun", "fabricator"), 300f),
                Arguments.of("a starless volume is anchored on its shrouded maw before any image",
                        List.of(image("kesteven_cloud", "kesteven"), new ShroudedMaw("maw", 100f, 200f, 620f, 0f, SkillTags.treeTags(List.of("kesteven")))),
                        List.of("maw"), 310f));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("starlessVolumes")
    void aStarlessVolumeIsAnchoredOnItsBestDecoration(String scenario, List<Decoration> decorations, List<String> expectedIds, float expectedRadius) {
        List<HyperspaceAnchor> anchors = HyperspaceAnchor.collect(new Decorations(decorations));
        HyperspaceAnchor starlessAnchor = anchors.get(anchors.size() - 1);

        assertEquals(expectedIds, anchors.stream().map(HyperspaceAnchor::id).toList());
        assertEquals(expectedRadius, starlessAnchor.radius());
        assertFalse(starlessAnchor.isStar());
    }

    @Test
    void theMapCameraFitsEveryAnchorAndLeavesRoomForLabelsAbove() {
        List<HyperspaceAnchor> anchors = List.of(
                new HyperspaceAnchor("a", "core", -1000f, 0f, 100f, true),
                new HyperspaceAnchor("b", "pirate", 1000f, 0f, 100f, true));

        HyperspaceCamera camera = HyperspaceCamera.fit(anchors, 150f, 1000f, 1000f, 50f, 40f);

        float spanX = 2000f + 2f * 150f * HyperspaceCamera.ANCHOR_REACH;
        assertEquals(900f / spanX, camera.zoom(), 1e-5f);
        assertEquals(0f, camera.x(), 1e-3f);
        assertEquals(-20f / camera.zoom(), camera.y(), 1e-2f);
    }

    @Test
    void theTransitionGlidesFromTheTreeToTheMapAndBack() {
        HyperspaceTransition transition = new HyperspaceTransition();
        HyperspaceCamera tree = new HyperspaceCamera(100f, 200f, 0.2f);
        HyperspaceCamera map = new HyperspaceCamera(0f, 0f, 0.05f);
        assertFalse(transition.isActive());

        transition.enter(tree, map);
        assertTrue(transition.isActive());
        assertEquals(tree, transition.camera());

        transition.advance(HyperspaceTransition.DURATION_SECONDS / 2f);
        HyperspaceCamera halfway = transition.camera();
        assertEquals(0.1f, halfway.zoom(), 1e-5f);
        assertEquals(50f, halfway.x(), 1e-3f);
        assertFalse(transition.isOnMap());

        transition.advance(HyperspaceTransition.DURATION_SECONDS);
        assertTrue(transition.isOnMap());
        assertEquals(0.05f, transition.camera().zoom(), 1e-6f);
        assertEquals(0f, transition.treeAlpha());
        assertEquals(1f, transition.labelAlpha());

        transition.leaveTo(transition.camera(), tree);
        transition.advance(HyperspaceTransition.DURATION_SECONDS * 2f);
        assertFalse(transition.isActive());
        assertEquals(tree, transition.camera());
        assertEquals(1f, transition.treeAlpha());
        assertEquals(0f, transition.labelAlpha());
    }

    @Test
    void leavingStartsFromWhereverTheMapWasPannedTo() {
        HyperspaceTransition transition = new HyperspaceTransition();
        transition.enter(new HyperspaceCamera(0f, 0f, 0.2f), new HyperspaceCamera(0f, 0f, 0.05f));
        transition.advance(HyperspaceTransition.DURATION_SECONDS);

        HyperspaceCamera panned = new HyperspaceCamera(3000f, -2000f, 0.05f);
        transition.leaveTo(panned, new HyperspaceCamera(0f, 0f, 0.2f));

        assertEquals(panned, transition.camera());
    }

    @Test
    void zoomingInFromTheMapKeepsThePointUnderTheCursorStillThroughout() {
        HyperspaceTransition transition = new HyperspaceTransition();
        HyperspaceCamera map = new HyperspaceCamera(0f, 0f, 0.05f);
        transition.enter(new HyperspaceCamera(0f, 0f, 0.2f), map);
        transition.advance(HyperspaceTransition.DURATION_SECONDS);
        float pivotX = 4000f;
        float pivotY = -2000f;
        float screenOffsetX = (pivotX - map.x()) * map.zoom();
        float screenOffsetY = (pivotY - map.y()) * map.zoom();

        transition.zoomInAbout(map, pivotX, pivotY, 0.2f);
        for (int step = 0; step < 4; step++) {
            transition.advance(HyperspaceTransition.DURATION_SECONDS / 4f);
            HyperspaceCamera camera = transition.camera();
            assertEquals(screenOffsetX, (pivotX - camera.x()) * camera.zoom(), 1e-2f);
            assertEquals(screenOffsetY, (pivotY - camera.y()) * camera.zoom(), 1e-2f);
        }
        assertFalse(transition.isActive());
        assertEquals(0.2f, transition.camera().zoom(), 1e-6f);
    }

    @Test
    void everyStarGrowsToTheSameSizeOnTheMapWhileNebulaeStayPut() {
        HyperspaceTransition transition = new HyperspaceTransition();
        transition.enter(new HyperspaceCamera(0f, 0f, 0.2f), new HyperspaceCamera(0f, 0f, 0.05f));
        assertEquals(0f, transition.mapAmount());

        transition.advance(HyperspaceTransition.DURATION_SECONDS);

        assertEquals(1f, transition.mapAmount());
        HyperspaceAnchor core = new HyperspaceAnchor("sun", "core", 0f, 0f, 150f, true);
        HyperspaceAnchor pirate = new HyperspaceAnchor("pirate", "pirate", 8000f, 0f, 400f, true);
        HyperspaceAnchor nebula = new HyperspaceAnchor("nebula", "luddic", 3000f, 7000f, 850f, false);
        float mapRadius = HyperspaceAnchor.mapStarRadius(List.of(core, pirate, nebula), 1.5f);
        assertEquals(600f, mapRadius);

        assertEquals(150f, core.displayRadius(mapRadius, 0f));
        assertEquals(375f, core.displayRadius(mapRadius, 0.5f));
        assertEquals(600f, core.displayRadius(mapRadius, 1f));
        assertEquals(600f, pirate.displayRadius(mapRadius, 1f));
        assertEquals(850f, nebula.displayRadius(mapRadius, 1f));
    }

    @Test
    void returningFliesBackToWhereTheTreeWasWhenTheMapOpened() {
        HyperspaceTransition transition = new HyperspaceTransition();
        HyperspaceCamera treeCamera = new HyperspaceCamera(1500f, -800f, 0.3f);
        transition.enter(treeCamera, new HyperspaceCamera(0f, 0f, 0.05f));
        assertTrue(transition.isMoving());
        transition.advance(HyperspaceTransition.DURATION_SECONDS);
        assertFalse(transition.isMoving());

        transition.returnFrom(new HyperspaceCamera(3000f, -2000f, 0.05f));
        assertTrue(transition.isMoving());
        transition.advance(HyperspaceTransition.DURATION_SECONDS);

        assertFalse(transition.isActive());
        assertFalse(transition.isMoving());
        assertEquals(treeCamera, transition.camera());
    }

    @Test
    void leavingTowardAnAnchorEndsCentredOnIt() {
        HyperspaceTransition transition = new HyperspaceTransition();
        transition.enter(new HyperspaceCamera(0f, 0f, 0.2f), new HyperspaceCamera(0f, 0f, 0.05f));
        transition.advance(HyperspaceTransition.DURATION_SECONDS);

        HyperspaceCamera destination = new HyperspaceCamera(-6000f, -4000f, 0.35f);
        transition.leaveTo(transition.camera(), destination);
        transition.advance(HyperspaceTransition.DURATION_SECONDS);

        assertFalse(transition.isActive());
        assertEquals(destination, transition.camera());
    }

    @Test
    void theTreeHasFadedBeforeTheLabelsAppear() {
        HyperspaceTransition transition = new HyperspaceTransition();
        transition.enter(new HyperspaceCamera(0f, 0f, 0.2f), new HyperspaceCamera(0f, 0f, 0.05f));

        transition.advance(HyperspaceTransition.DURATION_SECONDS * HyperspaceTransition.TREE_FADE_END);

        assertEquals(0f, transition.treeAlpha(), 1e-6f);
        assertEquals(0f, transition.labelAlpha(), 1e-6f);
    }

    private static SkillNode wormhole(String id, String volume) {
        SkillType type = new SkillType.Builder("wormhole", "Wormhole", "a.png", SkillTier.WORMHOLE).build();
        return new SkillNode(id, type, List.of(), 0f, 0f, SkillNodeDecoration.NONE, List.of(volume));
    }

    @Test
    void wormholePairsBecomeRoutesBetweenTheStarsOfTheirEndsVolumes() {
        HyperspaceAnchor core = new HyperspaceAnchor("sun", "core", 0f, 0f, 150f, true);
        HyperspaceAnchor league = new HyperspaceAnchor("league", "persean_league", -7800f, 1600f, 400f, true);
        HyperspaceAnchor kesteven = new HyperspaceAnchor("kesteven", "kesteven", -11200f, 6600f, 400f, true);
        List<HyperspaceAnchor> anchors = List.of(core, league, kesteven);

        List<HyperspaceRoute> routes = HyperspaceRoute.between(anchors, List.of(
                new TreeTopology.WormholePair<>(wormhole("league_1", "core"), wormhole("league_2", "persean_league")),
                new TreeTopology.WormholePair<>(wormhole("league_2b", "persean_league"), wormhole("league_1b", "core")),
                new TreeTopology.WormholePair<>(wormhole("kesteven_1", "kesteven"), wormhole("kesteven_2", "persean_league")),
                new TreeTopology.WormholePair<>(wormhole("inner_a", "core"), wormhole("inner_b", "core")),
                new TreeTopology.WormholePair<>(wormhole("lost_a", "core"), wormhole("lost_b", "luddic"))));

        assertEquals(List.of(new HyperspaceRoute(core, league), new HyperspaceRoute(kesteven, league)), routes);
    }

    @Test
    void framingAroundTheCoreCentresOnItAndReachesTheFarthestVolumeOnEitherSide() {
        List<HyperspaceAnchor> anchors = List.of(
                new HyperspaceAnchor("sun", "core", 0f, 0f, 100f, true),
                new HyperspaceAnchor("near", "pirate", 1000f, 0f, 100f, true),
                new HyperspaceAnchor("far", "kesteven", -3000f, 0f, 100f, true));

        HyperspaceCamera camera = HyperspaceCamera.fitAround(0f, 0f, anchors, 100f, 1000f, 1000f, 0f, 0f);

        assertEquals(0f, camera.x(), 0.001f);
        float reach = 100f * HyperspaceCamera.ANCHOR_REACH;
        assertEquals(1000f / ((3000f + reach) * 2f), camera.zoom(), 0.0001f, "the far side sets the zoom so both sides fit around the core");
    }

    private record Node(String volume, boolean hidden) {
    }

    @Test
    void aVolumeIsLockedOnlyWhileEveryOneOfItsNodesIsHidden() {
        List<Node> nodes = List.of(
                new Node("abyss", true), new Node("abyss", true),
                new Node("nightcross", true), new Node("nightcross", false),
                new Node("core", false),
                new Node(null, true));

        assertEquals(Set.of("abyss"), HyperspaceAnchor.lockedVolumes(nodes, Node::volume, Node::hidden));
    }
}
