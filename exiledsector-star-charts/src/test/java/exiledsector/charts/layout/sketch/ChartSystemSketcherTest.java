package exiledsector.charts.layout.sketch;

import com.fs.starfarer.api.impl.campaign.procgen.StarSystemGenerator.StarSystemType;
import exiledsector.charts.layout.ChartDeepSpace;
import exiledsector.charts.layout.ChartLayoutGenerator;
import exiledsector.charts.layout.ChartLayoutRecipe;
import exiledsector.charts.layout.ChartLayoutRequest;
import exiledsector.charts.layout.ChartLook;
import exiledsector.charts.layout.ChartShape;
import exiledsector.charts.layout.abyss.AbyssPalette;
import exiledsector.charts.layout.abyss.ChartAbyss;
import exiledsector.charts.ChartTables;
import exiledsector.charts.layout.sketch.ChartSketchPalette.BodyKind;
import exiledsector.charts.layout.sketch.ChartSketchPalette.MoonOdds;
import exiledsector.charts.layout.sketch.ChartSketchPalette.StarKind;
import exiledsector.charts.layout.sketch.ChartSystemSketch.Body;
import exiledsector.charts.layout.sketch.ChartSystemSketch.Moon;
import exiledsector.charts.layout.sketch.ChartSystemSketch.PlanetRing;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChartSystemSketcherTest {

    private static final ChartSketchPalette PALETTE = new ChartSketchPalette(
            List.of(new StarKind("star_red_dwarf", 75f, 65f, 55f, 500f, 600f, false), new StarKind("star_white", 10f, 20f, 50f, 400f, 700f, false),
                    new StarKind("nebula_center_old", 0f, 0f, 3f, 0f, 0f, true)),
            Map.of("cat_giant", 100f, "cat_frozen", 30f, "cat_terrain_rings", 200f, "cat_nothing", 150f),
            Map.of("cat_giant", List.of(new BodyKind("gas_giant", 10f, 250f, 350f, MoonOdds.NONE, Map.of(), false)),
                    "cat_frozen", List.of(new BodyKind("frozen", 10f, 130f, 130f, MoonOdds.NONE, Map.of(), false)),
                    "cat_terrain_rings", List.of(new BodyKind("asteroid_belt", 150f, 0f, 0f, MoonOdds.NONE, Map.of(), false),
                            new BodyKind("ring_ice", 100f, 0f, 0f, MoonOdds.NONE, Map.of(), false))));

    private static ChartLayoutRecipe recipe(Map<String, Float> starWeights, Map<String, Float> planetWeights, ChartShape shape) {
        ChartLook look = new ChartLook(List.of(), List.of(), Float.NaN, null, 0f, starWeights, planetWeights, false, "");
        return new ChartLayoutRecipe(look, shape);
    }

    @Test
    void aNebulaKeepsBeltsOffItsCentreAndHoldsItsWorldsStill() throws Exception {
        ChartTables.loadAnomalies();
        assertNebulaKeepsBeltsOffItsCentreAndHoldsItsWorldsStill();
    }

    private static void assertNebulaKeepsBeltsOffItsCentreAndHoldsItsWorldsStill() {
        ChartSketchPalette palette = new ChartSketchPalette(List.of(new StarKind("nebula_center_old", 1f, 1f, 1f, 0f, 0f, true)),
                Map.of("cat_giant", 100f, "cat_terrain_rings", 200f),
                Map.of("cat_giant", List.of(new BodyKind("gas_giant", 10f, 250f, 350f, MoonOdds.NONE, Map.of(), false)),
                        "cat_terrain_rings", List.of(new BodyKind("asteroid_belt", 150f, 0f, 0f, MoonOdds.NONE, Map.of(), true))));
        ChartLayoutRecipe sixOrbits = recipe(Map.of(), Map.of(), new ChartShape(Map.of(), 6, 6, Float.NaN, Map.of(), ""));
        int worlds = 0;
        for (long seed = 0; seed < 20; seed++) {
            ChartSystemSketch sketch = ChartSystemSketcher.sketch(seed, sixOrbits, List.of("dense_nebula"), palette);

            assertEquals(StarSystemType.NEBULA, sketch.systemType());
            assertTrue(sketch.belts().isEmpty());
            assertTrue(sketch.planets().stream().allMatch(planet -> planet.orbitDays() == 0f));
            worlds += sketch.planets().size();
        }
        assertTrue(worlds > 0);
    }

    @Test
    void theSameSeedSketchesTheSameSystemWithTheRealGeneratorsStarCount() {
        for (long seed = 0; seed < 200; seed++) {
            ChartSystemSketch sketch = ChartSystemSketcher.sketch(seed, ChartLayoutRecipe.ORDINARY, List.of(), PALETTE);

            assertEquals(sketch, ChartSystemSketcher.sketch(seed, ChartLayoutRecipe.ORDINARY, List.of(), PALETTE));
            StarSystemType type = ChartLayoutGenerator.typeFor(new ChartLayoutRequest(seed, null));
            assertEquals(type, sketch.systemType());
            assertEquals(1 + ChartSystemSketcher.closeStars(type) + ChartSystemSketcher.farStars(type), sketch.stars().size());
        }
    }

    @Test
    void aDeepSpaceSketchHasNoStarAndOneWorldAtTheCentre() {
        ChartLayoutRecipe starless = recipe(Map.of(), Map.of(), new ChartShape(Map.of(StarSystemType.DEEP_SPACE, 1f), 0, 0, Float.NaN, Map.of(), ""));
        Set<String> centres = new HashSet<>();

        for (long seed = 0; seed < 200; seed++) {
            ChartSystemSketch sketch = ChartSystemSketcher.sketch(seed, starless, List.of(), PALETTE);

            assertEquals(StarSystemType.DEEP_SPACE, sketch.systemType());
            assertTrue(sketch.stars().isEmpty());
            assertEquals(1, sketch.planets().size());
            assertEquals(0f, sketch.planets().get(0).orbitRadius());
            centres.add(sketch.planets().get(0).typeId());
        }
        assertTrue(centres.contains("gas_giant") || centres.contains("ice_giant"), centres.toString());
        assertTrue(centres.contains("frozen"), centres.toString());
        assertTrue(ChartDeepSpace.PLANETOIDS.keySet().containsAll(centres.stream().filter(type -> !ChartDeepSpace.GIANTS.containsKey(type)).toList()));
    }

    @Test
    void anAbyssalDeepSpaceSketchShowsThePhotosphereTheRealSystemPicksInsteadOfACentreWorld() {
        AbyssPalette red = new AbyssPalette(new Color(255, 0, 50), new Color(77, 0, 15), 1f);
        AbyssPalette amber = new AbyssPalette(new Color(255, 123, 0), new Color(77, 37, 0), 1f);
        Map<AbyssPalette, Float> palettes = new LinkedHashMap<>();
        palettes.put(red, 1f);
        palettes.put(amber, 1f);
        ChartLook look = new ChartLook(List.of(), List.of(), Float.NaN, null, 0f, Map.of(), Map.of(), false, "", palettes);
        ChartLayoutRecipe abyssal = new ChartLayoutRecipe(look, new ChartShape(Map.of(StarSystemType.DEEP_SPACE, 1f), 0, 2, 12000f, Map.of(), ""));
        Set<Color> seen = new HashSet<>();

        for (long seed = 0; seed < 100; seed++) {
            ChartSystemSketch sketch = ChartSystemSketcher.sketch(seed, abyssal, List.of(), PALETTE);

            assertTrue(sketch.stars().isEmpty());
            assertEquals(ChartLayoutGenerator.abyssPalette(seed, abyssal).colour(), sketch.photosphere());
            assertTrue(sketch.planets().stream().allMatch(planet -> planet.orbitRadius() > ChartAbyss.CENTRE_CLEARANCE));
            seen.add(sketch.photosphere());
        }
        assertEquals(Set.of(red.colour(), amber.colour()), seen);
        assertNull(ChartSystemSketcher.sketch(1L, ChartLayoutRecipe.ORDINARY, List.of(), PALETTE).photosphere());
    }

    @Test
    void theRegionLeaningsDecideWhichStarsAndPlanetsAppear() {
        ChartLayoutRecipe frozenOnly = recipe(Map.of("star_red_dwarf", 0f),
                Map.of("cat_giant", 0f, "cat_terrain_rings", 0f, "cat_nothing", 0f), new ChartShape(Map.of(), 4, 4, Float.NaN, Map.of(), ""));

        for (long seed = 0; seed < 50; seed++) {
            ChartSystemSketch sketch = ChartSystemSketcher.sketch(seed, frozenOnly, List.of(), PALETTE);

            assertTrue(sketch.stars().stream().allMatch(star -> star.typeId().equals("star_white")));
            assertEquals(4, sketch.planets().size());
            assertTrue(sketch.planets().stream().allMatch(planet -> planet.typeId().equals("frozen")));
            assertTrue(sketch.belts().isEmpty());
        }
    }

    @Test
    void orbitsStartInsideTheShapesRadiusLimit() {
        ChartLayoutRecipe tight = recipe(Map.of(), Map.of("cat_nothing", 0f), new ChartShape(Map.of(), 12, 12, 5000f, Map.of(), ""));

        for (long seed = 0; seed < 50; seed++) {
            ChartSystemSketch sketch = ChartSystemSketcher.sketch(seed, tight, List.of(), PALETTE);

            assertTrue(sketch.planets().size() + sketch.belts().size() < 12);
            for (Body planet : sketch.planets()) {
                assertTrue(planet.orbitRadius() - planet.radius() < 5000f);
            }
        }
    }

    @Test
    void beltsUseTheRingTerrainKindsAndPlanetsOrbitOutsideTheStars() {
        Set<String> seenBelts = new HashSet<>();
        for (long seed = 0; seed < 100; seed++) {
            ChartSystemSketch sketch = ChartSystemSketcher.sketch(seed, ChartLayoutRecipe.ORDINARY, List.of(), PALETTE);
            sketch.belts().forEach(belt -> seenBelts.add(belt.typeId()));
            float centreReach = sketch.stars().stream().filter(star -> star.orbitDays() < ChartSystemSketcher.CLOSE_STAR_DAYS * 2f + 1f)
                    .map(star -> star.orbitRadius() + star.radius()).max(Float::compare).orElse(0f);
            for (Body planet : sketch.planets()) {
                assertTrue(planet.orbitRadius() > centreReach);
                assertTrue(planet.orbitDays() > 0f);
            }
        }
        assertEquals(Set.of("asteroid_belt", "ring_ice"), seenBelts);
    }

    @Test
    void anEmptyPaletteFallsBackToALoneWhiteStar() {
        ChartSystemSketch sketch = ChartSystemSketcher.sketch(7L, recipe(Map.of(), Map.of(), new ChartShape(Map.of(
                StarSystemType.SINGLE, 1f), -1, -1, Float.NaN, Map.of(), "")), List.of(), ChartSketchPalette.EMPTY);

        assertEquals(List.of(new Body(ChartSystemSketcher.FALLBACK_STAR, ChartSystemSketcher.FALLBACK_STAR_RADIUS, 0f, 0f, 0f)), sketch.stars());
        assertTrue(sketch.planets().isEmpty());
        assertFalse(sketch.outerRadius() <= 0f);
    }

    @Test
    void giantsGetMoonsAndRingsTheVanillaWayAndArePushedOutSoNeighboursNeverOverlap() {
        ChartSketchPalette palette = new ChartSketchPalette(PALETTE.stars(),
                Map.of("cat_giant", 100f, "cat_barren", 60f, "cat_terrain_rings", 60f, "cat_nothing", 40f),
                Map.of("cat_giant", List.of(new BodyKind("gas_giant", 10f, 250f, 400f, new MoonOdds(1f, 2f, 4f), Map.of(), false)),
                        "cat_barren", List.of(new BodyKind("barren", 10f, 90f, 150f, MoonOdds.NONE, Map.of(), false)),
                        "cat_terrain_rings", List.of(new BodyKind("ring_ice", 100f, 0f, 0f, MoonOdds.NONE, Map.of("cat_giant", 2f), false),
                                new BodyKind("asteroid_belt", 150f, 0f, 0f, MoonOdds.NONE, Map.of("cat_giant", 0f), false))),
                Map.of("cat_giant", Map.of("cat_giant", 0f)));
        ChartLayoutRecipe fourOrbits = recipe(Map.of(), Map.of(), new ChartShape(Map.of(StarSystemType.SINGLE, 1f), 4, 4, Float.NaN, Map.of(), ""));
        int moonsSeen = 0;
        int ringsSeen = 0;

        for (long seed = 0; seed < 100; seed++) {
            ChartSystemSketch sketch = ChartSystemSketcher.sketch(seed, fourOrbits, List.of(), palette);

            for (Moon moon : sketch.moons()) {
                Body parent = sketch.planets().get(moon.planet());
                assertEquals("gas_giant", parent.typeId());
                assertEquals("barren", moon.body().typeId());
                assertTrue(moon.body().radius() >= ChartSystemSketcher.MOON_MIN_RADIUS);
                assertTrue(moon.body().radius() <= parent.radius() * ChartSystemSketcher.MOON_MAX_FRACTION_OF_PARENT + 0.01f);
                assertTrue(moon.body().orbitRadius() - moon.body().radius() >= parent.radius() + ChartSystemSketcher.MOON_START_BASE);
                moonsSeen++;
            }
            for (PlanetRing ring : sketch.planetRings()) {
                Body parent = sketch.planets().get(ring.planet());
                assertEquals("gas_giant", parent.typeId());
                assertEquals("ring_ice", ring.belt().typeId());
                assertTrue(ring.belt().orbitRadius() - ring.belt().width() / 2f >= parent.radius() + ChartSystemSketcher.MOON_START_BASE);
                ringsSeen++;
            }
            List<Integer> byOrbit = new ArrayList<>();
            for (int index = 0; index < sketch.planets().size(); index++) {
                byOrbit.add(index);
            }
            byOrbit.sort(Comparator.comparingDouble(index -> sketch.planets().get(index).orbitRadius()));
            for (int i = 1; i < byOrbit.size(); i++) {
                int inner = byOrbit.get(i - 1);
                int outer = byOrbit.get(i);
                assertTrue(sketch.planets().get(inner).orbitRadius() + sketch.reachAround(inner)
                        <= sketch.planets().get(outer).orbitRadius() - sketch.reachAround(outer), "planet systems overlap at seed " + seed);
            }
        }
        assertTrue(moonsSeen > 0);
        assertTrue(ringsSeen > 0);
    }

    @Test
    void aWorldWithoutMoonOddsNeverGetsMoons() {
        for (long seed = 0; seed < 50; seed++) {
            ChartSystemSketch sketch = ChartSystemSketcher.sketch(seed, ChartLayoutRecipe.ORDINARY, List.of(), PALETTE);

            assertTrue(sketch.moons().isEmpty());
            assertTrue(sketch.planetRings().isEmpty());
        }
    }

    @Test
    void theSketchedMoonCountFollowsTheVanillaBellBetweenTheMinimumAndMaximum() {
        Random random = new Random(3L);
        for (int roll = 0; roll < 1000; roll++) {
            float moons = ChartSystemSketcher.normalBetween(2f, 4f, random);

            assertTrue(moons >= 2f && moons <= 4f);
        }
    }

    @Test
    void thePaletteKeepsTheTablesOrderSoSketchesSurviveARestart() {
        Map<String, Float> categories = new LinkedHashMap<>();
        for (int i = 0; i < 20; i++) {
            categories.put("cat_" + i, 1f);
        }

        ChartSketchPalette palette = new ChartSketchPalette(List.of(), categories, Map.of());

        assertEquals(List.copyOf(categories.keySet()), List.copyOf(palette.categories().keySet()));
    }
}
