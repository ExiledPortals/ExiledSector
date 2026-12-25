package exiledsector.ui.atlas;

import com.fs.starfarer.api.impl.campaign.procgen.StarSystemGenerator.StarSystemType;
import exiledsector.charts.anomaly.StarAnomalies;
import exiledsector.charts.layout.sketch.ChartSystemSketch;
import exiledsector.ui.belt.BandArc;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

final class AtlasSystemArt {

    interface AnomalyArt {

        void queue(Piece piece, int index, Frame frame, DepthOrder<AtlasSystemPreview.Layer> order);

        void render(Piece piece, int part, Frame frame);
    }

    enum Kind {
        NEBULA_PUFF, ACCRETION, WRECK, PULSAR, RESEARCH_STATION, AURORA, FLARE, BREACH, BATTLE, RELAY, CONVOY, DEBRIS,
        EXCAVATION, STORM, FORGE, LISTENING_POST
    }

    record Piece(Kind kind, int planet, float orbit, float angle, float size, float speed, int variant) {
    }

    record Layout(String nebulaSheet, List<Piece> pieces) {

        Layout {
            pieces = List.copyOf(pieces);
        }
    }

    static final class Frame {
        final OrbitalPlaneCamera camera;
        float radius;
        float reach;
        float starX;
        float starY;
        float starPixels;
        float starPlaneX;
        float starPlaneY;
        float starPlanePixels;
        Color starColour = Color.WHITE;
        float elapsedSeconds;
        boolean stillOrbits;
        float alpha;
        float[] planetX = new float[0];
        float[] planetY = new float[0];
        float[] planetPixels = new float[0];
        float[] planetPlaneX = new float[0];
        float[] planetPlaneY = new float[0];
        float[] planetPlanePixels = new float[0];

        Frame(OrbitalPlaneCamera camera) {
            this.camera = camera;
        }

        void ensurePlanets(int count) {
            if (planetX.length < count) {
                planetX = new float[count];
                planetY = new float[count];
                planetPixels = new float[count];
                planetPlaneX = new float[count];
                planetPlaneY = new float[count];
                planetPlanePixels = new float[count];
            }
        }
    }

    static final float MIN_ART_RADIUS = 40f;
    static final String NEBULA_SHEET = "graphics/terrain/nebula.png";
    static final String NEBULA_BLUE_SHEET = "graphics/terrain/nebula512_blue.png";
    static final String NEBULA_AMBER_SHEET = "graphics/terrain/nebula_amber.png";
    static final String GLOW = "graphics/fx/starburst_glow1.png";
    static final String AURORA_TEXTURE = "graphics/planets/aurorae.png";
    static final int NEBULA_PUFFS = 10;
    static final int DENSE_NEBULA_PUFFS = 18;
    static final int SHEET_SIDE = 4;
    static final int CLOUD_SHEET_SIDE = 2;
    static final int SHEET_CELLS = 16;
    static final int FLARES = 3;
    static final Color AURORA_COLOUR = new Color(110, 255, 200);
    static final Color AURORA_SHIFT_COLOUR = new Color(180, 120, 255);
    static final Color STORM_TINT = new Color(110, 125, 185);
    static final Color LIGHTNING_COLOUR = new Color(190, 210, 255);
    private static final BandArc[] WHOLE = {BandArc.WHOLE};
    private static final BandArc[] HALVES = BandArc.split(2);

    private final AnomalyArtPen pen = new AnomalyArtPen();
    private final CloudAnomalyArt cloudArt = new CloudAnomalyArt(pen);
    private final BodyAnomalyArt bodyArt = new BodyAnomalyArt(pen);
    private final DebrisAnomalyArt debrisArt = new DebrisAnomalyArt(pen);
    private final SpriteAnomalyArt spriteArt = new SpriteAnomalyArt(pen);
    private final BreachAnomalyArt breachArt = new BreachAnomalyArt(pen);
    private final RelayAnomalyArt relayArt = new RelayAnomalyArt(pen);

    static Layout layout(long seed, ChartSystemSketch sketch, List<String> anomalyIds) {
        List<Piece> pieces = new ArrayList<>();
        String nebulaSheet = nebulaSheet(sketch);
        List<Integer> orbiting = new ArrayList<>();
        for (int index = 0; index < sketch.planets().size(); index++) {
            if (sketch.planets().get(index).orbitRadius() > 0f) {
                orbiting.add(index);
            }
        }
        if (nebulaSheet != null) {
            addNebula(new Random(seed), anomalyIds.contains("dense_nebula") ? DENSE_NEBULA_PUFFS : NEBULA_PUFFS, pieces);
        }
        for (String anomalyId : anomalyIds) {
            addAnomaly(anomalyId, new Random(seed ^ ((long) anomalyId.hashCode() << 32)), orbiting, hasMagneticStar(sketch), pieces);
        }
        return new Layout(nebulaSheet, pieces);
    }

    static String nebulaSheet(ChartSystemSketch sketch) {
        for (ChartSystemSketch.Body star : sketch.stars()) {
            String typeId = star.typeId();
            if (typeId != null && typeId.startsWith("nebula_center")) {
                return typeId.contains("young") ? NEBULA_BLUE_SHEET : typeId.contains("old") ? NEBULA_AMBER_SHEET : NEBULA_SHEET;
            }
        }
        return null;
    }

    private static void addNebula(Random random, int puffs, List<Piece> pieces) {
        for (int index = 0; index < puffs; index++) {
            float spin = (1f + random.nextFloat() * 3f) * (random.nextBoolean() ? 1f : -1f);
            pieces.add(new Piece(Kind.NEBULA_PUFF, -1, (float) Math.sqrt(random.nextFloat()) * 0.95f, random.nextFloat() * 360f,
                    0.16f + random.nextFloat() * 0.18f, spin, random.nextInt(SHEET_CELLS)));
        }
    }

    private static int pickPlanet(Random random, List<Integer> orbiting) {
        return orbiting.isEmpty() ? -1 : orbiting.get(random.nextInt(orbiting.size()));
    }

    static boolean hasMagneticStar(ChartSystemSketch sketch) {
        if (sketch.systemType() == StarSystemType.NEBULA || sketch.stars().isEmpty()) {
            return false;
        }
        return !StarAnomalies.BLACK_HOLE.primaryStar().equals(sketch.stars().get(0).typeId());
    }

    private static void addAnomaly(String anomalyId, Random random, List<Integer> orbiting, boolean magneticStar, List<Piece> pieces) {
        switch (anomalyId) {
            case "black_hole" -> {
                pieces.add(new Piece(Kind.ACCRETION, -1, 0f, 0f, 0f, 0f, 0));
                for (int index = 0; index < 3; index++) {
                    pieces.add(new Piece(Kind.WRECK, -1, 0.25f + random.nextFloat() * 0.35f, random.nextFloat() * 360f, 0.035f,
                            6f + random.nextFloat() * 4f, random.nextInt(SHEET_CELLS)));
                }
            }
            case "neutron_star" -> {
                pieces.add(new Piece(Kind.PULSAR, -1, 0.95f, random.nextFloat() * 360f, 0f, 40f, 0));
                pieces.add(new Piece(Kind.RESEARCH_STATION, -1, 0.3f, random.nextFloat() * 360f, 0.06f, 8f, 0));
            }
            case "magnetic_storm" -> {
                if (magneticStar) {
                    pieces.add(new Piece(Kind.AURORA, -1, 0f, 0f, 0f, 0f, 0));
                }
                int planet = pickPlanet(random, orbiting);
                if (planet >= 0) {
                    pieces.add(new Piece(Kind.AURORA, planet, 0f, 0f, 0f, 0f, 1));
                }
            }
            case "stellar_flares" -> {
                for (int index = 0; index < FLARES; index++) {
                    pieces.add(new Piece(Kind.FLARE, -1, 0f, random.nextFloat() * 360f, 0f, 0f, index));
                }
            }
            case "spatial_breach" -> pieces.add(new Piece(Kind.BREACH, -1, 0.55f + random.nextFloat() * 0.25f, random.nextFloat() * 360f, 0.11f, 2f, 0));
            case "faction_skirmish" -> pieces.add(new Piece(Kind.BATTLE, -1, 0.5f + random.nextFloat() * 0.25f, random.nextFloat() * 360f, 0.035f, 3f,
                    random.nextInt(1000)));
            case "relay_network" -> {
                float start = random.nextFloat() * 360f;
                for (int index = 0; index < RelayAnomalyArt.RELAY_SPRITES.size(); index++) {
                    pieces.add(new Piece(Kind.RELAY, -1, 0.3f + 0.2f * index, start + 120f * index + random.nextFloat() * 30f, 0.045f, 4f, index));
                }
            }
            case "supply_convoy" -> pieces.add(new Piece(Kind.CONVOY, -1, 0.65f + random.nextFloat() * 0.2f, random.nextFloat() * 360f, 0.04f, 5f, 0));
            case "anomalous_debris" -> {
                int clusters = 2 + random.nextInt(2);
                for (int index = 0; index < clusters; index++) {
                    pieces.add(new Piece(Kind.DEBRIS, -1, 0.4f + random.nextFloat() * 0.45f, random.nextFloat() * 360f, 0.03f,
                            2f + random.nextFloat() * 3f, random.nextInt(1000)));
                }
            }
            case "excavation_sites" -> {
                List<Integer> free = new ArrayList<>(orbiting);
                for (int index = 0; index < 2 && !free.isEmpty(); index++) {
                    pieces.add(new Piece(Kind.EXCAVATION, free.remove(random.nextInt(free.size())), 0f, random.nextFloat() * 360f, 0f, 0f, index));
                }
            }
            case "storm_front" -> pieces.add(new Piece(Kind.STORM, -1, 0.6f + random.nextFloat() * 0.15f, random.nextFloat() * 360f, 0.22f, 3f,
                    random.nextInt(1000)));
            case "derelict_forge" -> pieces.add(new Piece(Kind.FORGE, -1, 0.35f, random.nextFloat() * 360f, 0.07f, 7f, 0));
            case "listening_post" -> pieces.add(new Piece(Kind.LISTENING_POST, -1, 0.6f, random.nextFloat() * 360f, 0.065f, 4f, 0));
            default -> {
            }
        }
    }

    void renderNebula(Layout layout, Frame frame) {
        cloudArt.renderNebula(layout, frame);
    }

    void queueAnomalies(Layout layout, Frame frame, DepthOrder<AtlasSystemPreview.Layer> order) {
        relayArt.startFrame();
        if (frame.radius < MIN_ART_RADIUS) {
            return;
        }
        List<Piece> pieces = layout.pieces();
        for (int index = 0; index < pieces.size(); index++) {
            Piece piece = pieces.get(index);
            artFor(piece.kind()).queue(piece, index, frame, order);
        }
        relayArt.queueLinks(frame, order);
    }

    void renderPiece(Layout layout, int pieceIndex, int part, Frame frame) {
        Piece piece = layout.pieces().get(pieceIndex);
        artFor(piece.kind()).render(piece, part, frame);
    }

    private AnomalyArt artFor(Kind kind) {
        return switch (kind) {
            case NEBULA_PUFF, STORM -> cloudArt;
            case ACCRETION, PULSAR, AURORA, FLARE, EXCAVATION -> bodyArt;
            case WRECK, DEBRIS -> debrisArt;
            case RESEARCH_STATION, FORGE, LISTENING_POST, CONVOY, BATTLE -> spriteArt;
            case BREACH -> breachArt;
            case RELAY -> relayArt;
        };
    }

    static void queue(DepthOrder<AtlasSystemPreview.Layer> order, Frame frame, int pieceIndex, int part, float planeY) {
        AtlasSystemPreview.Layer layer = AtlasSystemPreview.Layer.ANOMALY;
        order.add(layer, pieceIndex, part, frame.camera.tilted() ? planeY : layer.untiltedDepth);
    }

    static void queueAround(DepthOrder<AtlasSystemPreview.Layer> order, Frame frame, int pieceIndex, float centreDepth, float radius) {
        BandArc[] arcs = arcs(frame);
        for (int part = 0; part < arcs.length; part++) {
            queue(order, frame, pieceIndex, part, AtlasSystemPreview.arcDepth(centreDepth, radius, arcs[part]));
        }
    }

    static BandArc[] arcs(Frame frame) {
        return frame.camera.tilted() ? HALVES : WHOLE;
    }
}
