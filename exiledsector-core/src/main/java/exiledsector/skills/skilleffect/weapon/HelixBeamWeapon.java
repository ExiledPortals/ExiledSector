package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ViewportAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import com.fs.starfarer.api.loading.BeamWeaponSpecAPI;
import exiledsector.skills.skilleffect.render.Fade;
import exiledsector.ui.node.BeamStroke;
import exiledsector.ui.refit.UiReflection;
import org.apache.log4j.Logger;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.List;

final class HelixBeamWeapon {

    static final float MIN_AMPLITUDE = 12f;
    static final float AMPLITUDE_PER_BEAM_WIDTH = 0.75f;
    static final float WAVELENGTH_PER_AMPLITUDE = 8f;
    static final float SPIN_TURNS_PER_SECOND = 1.5f;
    static final float OPEN_SECONDS = 0.2f;
    static final float MIN_SWEEP_LENGTH = 50f;
    static final float MUZZLE_RAMP_PER_AMPLITUDE = 3f;
    static final float IMPACT_RAMP_PER_AMPLITUDE = 2f;
    static final float STRAND_WIDTH_SHARE = 0.75f;
    static final float BACK_SHADE = 0.45f;
    static final float BACK_WIDTH = 0.6f;
    static final float TEXELS_PER_TILE = 128f;
    static final String DEFAULT_FRINGE_TEXTURE = "graphics/fx/beamfringe.png";
    static final String DEFAULT_CORE_TEXTURE = "graphics/fx/beamcore.png";
    private static final String TEXTURE_TYPE_GETTER = "getTextureType";
    private static final String TEXTURE_FOLDER = "graphics/";
    private static final Logger LOG = Logger.getLogger(HelixBeamWeapon.class);
    private static final float PER_BEAM_EFFECT_SHARE = 0.5f;
    private static final double TWO_PI = 2.0 * Math.PI;
    private static final float HALF_TURN = (float) Math.PI;

    record Textures(String fringe, String core) {
    }

    private final WeaponAPI weapon;
    private final int pairs;
    private final List<Float> angleOffsets;
    private final float[] baseAngles;
    private final boolean drawnAsHelix;
    private final boolean vanillaCoreHitGlow;
    private final Textures textures;
    private final float coreWidthMult;
    private final float textureScrollSpeed;
    private final float amplitude;
    private final float wavelength;
    private final float phaseOffset;
    private final float[] openShares;
    private final HelixBeams.Strand firstStrand;
    private final HelixBeams.Strand secondStrand;
    private List<BeamAPI> hiddenBeams = List.of();
    private Color[] fringeColours = new Color[0];
    private Color[] coreColours = new Color[0];

    HelixBeamWeapon(WeaponAPI weapon, BeamWeaponSpecAPI spec, int pairs, List<Float> angleOffsets, float phaseOffset) {
        this.weapon = weapon;
        this.pairs = pairs;
        this.angleOffsets = angleOffsets != null && angleOffsets.size() >= 2 * pairs ? angleOffsets : null;
        this.baseAngles = new float[pairs];
        for (int pair = 0; pair < pairs; pair++) {
            baseAngles[pair] = this.angleOffsets == null ? 0f : this.angleOffsets.get(pair);
        }
        this.drawnAsHelix = !spec.isDarkCore() && !spec.isConvergeOnPoint();
        this.vanillaCoreHitGlow = spec.isUseGlowColorForHitGlow();
        this.textures = textures(spec);
        this.coreWidthMult = spec.getCoreWidthMult();
        this.textureScrollSpeed = spec.getTextureScrollSpeed();
        this.amplitude = Math.max(MIN_AMPLITUDE, spec.getWidth() * AMPLITUDE_PER_BEAM_WIDTH);
        this.wavelength = amplitude * WAVELENGTH_PER_AMPLITUDE;
        this.phaseOffset = phaseOffset;
        this.openShares = new float[pairs];
        float strandDamageShare = spec.isBurstBeam() ? 0.5f : 1f;
        this.firstStrand = new HelixBeams.Strand(0, strandDamageShare, PER_BEAM_EFFECT_SHARE);
        this.secondStrand = new HelixBeams.Strand(1, strandDamageShare, PER_BEAM_EFFECT_SHARE);
    }

    HelixBeams.Strand strandOf(BeamAPI beam) {
        List<BeamAPI> beams = pairedBeams();
        int index = beams == null ? -1 : beams.indexOf(beam);
        if (index < 0) {
            return HelixBeams.Strand.PLAIN;
        }
        return index < pairs ? firstStrand : secondStrand;
    }

    WeaponAPI weapon() {
        return weapon;
    }

    boolean gone(CombatEngineAPI engine) {
        ShipAPI ship = weapon.getShip();
        return ship == null || !engine.isEntityInPlay(ship);
    }

    void sweep(float amount, float elapsedSeconds) {
        List<BeamAPI> beams = pairedBeams();
        float phase = phase(elapsedSeconds);
        for (int pair = 0; pair < pairs; pair++) {
            boolean open = beams != null && drawnAsHelix && (hitsShip(beams.get(pair)) || hitsShip(beams.get(pair + pairs)));
            openShares[pair] = Fade.step(openShares[pair], open, amount / OPEN_SECONDS);
            if (angleOffsets == null) {
                continue;
            }
            float firstSwing = beams == null ? 0f : impactAngle(helix(phase, openShares[pair]), beams.get(pair).getLength());
            float secondSwing = beams == null ? 0f : impactAngle(helix(phase + HALF_TURN, openShares[pair]), beams.get(pair + pairs).getLength());
            angleOffsets.set(pair, baseAngles[pair] + firstSwing);
            angleOffsets.set(pair + pairs, baseAngles[pair] + secondSwing);
        }
    }

    static float impactAngle(BeamStroke.Helix helix, float length) {
        float reach = Math.max(MIN_SWEEP_LENGTH, length);
        float lateral = helix.envelope().share(reach, reach) * helix.offset(reach);
        return (float) Math.toDegrees(Math.atan2(lateral, reach));
    }

    BeamStroke.Helix helix(float strandPhase, float openShare) {
        BeamStroke.Envelope envelope = new BeamStroke.Envelope(amplitude * MUZZLE_RAMP_PER_AMPLITUDE, amplitude * IMPACT_RAMP_PER_AMPLITUDE, openShare);
        return new BeamStroke.Helix(amplitude, wavelength, strandPhase, BACK_SHADE, BACK_WIDTH, envelope);
    }

    float phase(float elapsedSeconds) {
        return (float) ((phaseOffset - TWO_PI * SPIN_TURNS_PER_SECOND * elapsedSeconds) % TWO_PI);
    }

    float openShare(int pair) {
        return openShares[pair];
    }

    float amplitude() {
        return amplitude;
    }

    Textures textures() {
        return textures;
    }

    void hide() {
        restore();
        ShipAPI ship = weapon.getShip();
        List<BeamAPI> beams = drawnAsHelix && (ship == null || ship.isAlive()) ? pairedBeams() : null;
        if (beams == null) {
            return;
        }
        if (fringeColours.length != beams.size()) {
            fringeColours = new Color[beams.size()];
            coreColours = new Color[beams.size()];
        }
        for (int index = 0; index < beams.size(); index++) {
            BeamAPI beam = beams.get(index);
            fringeColours[index] = beam.getFringeColor();
            coreColours[index] = beam.getCoreColor();
            beam.setFringeColor(transparent(fringeColours[index]));
            beam.setCoreColor(transparent(coreColours[index]));
        }
        hiddenBeams = beams;
    }

    void restore() {
        for (int index = 0; index < hiddenBeams.size(); index++) {
            BeamAPI beam = hiddenBeams.get(index);
            beam.setFringeColor(fringeColours[index]);
            beam.setCoreColor(coreColours[index]);
        }
        hiddenBeams = List.of();
    }

    void drawStrands(BeamStroke stroke, ViewportAPI viewport, float elapsedSeconds) {
        if (hiddenBeams.isEmpty()) {
            return;
        }
        float phase = phase(elapsedSeconds);
        for (int pair = 0; pair < pairs; pair++) {
            float axisRadians = (float) Math.toRadians(weapon.getCurrAngle() + baseAngles[pair]);
            float axisX = (float) Math.cos(axisRadians);
            float axisY = (float) Math.sin(axisRadians);
            drawStrand(stroke, viewport, pair, pair, phase, axisX, axisY, elapsedSeconds);
            drawStrand(stroke, viewport, pair, pair + pairs, phase + HALF_TURN, axisX, axisY, elapsedSeconds);
        }
    }

    private void drawStrand(BeamStroke stroke, ViewportAPI viewport, int pair, int index, float strandPhase, float axisX, float axisY,
                            float elapsedSeconds) {
        BeamAPI beam = hiddenBeams.get(index);
        Vector2f from = beam.getFrom();
        Vector2f to = beam.getTo();
        float length = (to.x - from.x) * axisX + (to.y - from.y) * axisY;
        float brightness = beam.getBrightness();
        float width = beam.getWidth() * brightness * STRAND_WIDTH_SHARE;
        if (length <= 1f || width <= 0f) {
            return;
        }
        Vector2f middle = new Vector2f(from.x + axisX * length / 2f, from.y + axisY * length / 2f);
        if (!viewport.isNearViewport(middle, length / 2f + amplitude + width)) {
            return;
        }
        Color fringe = fringeColours[index];
        Color core = coreColours[index];
        float alpha = brightness * brightness * viewport.getAlphaMult();
        float tile = beam.getPixelsPerTexel() * TEXELS_PER_TILE;
        BeamStroke.Style style = new BeamStroke.Style(textures.fringe(), textures.core(), width, width * coreWidthMult, tile / width,
                -textureScrollSpeed * beam.getPixelsPerTexel());
        BeamStroke.Look look = new BeamStroke.Look(fringe, core, fringe.getAlpha() / 255f * alpha, core.getAlpha() / 255f * alpha);
        BeamStroke.Helix helix = helix(strandPhase, openShares[pair]);
        float impactLateral = (to.y - from.y) * axisX - (to.x - from.x) * axisY;
        float drawnLateral = helix.envelope().share(length, length) * helix.offset(length);
        BeamStroke.Helix landing = new BeamStroke.Helix(helix.amplitude(), helix.wavelength(), helix.phase(), helix.backShade(), helix.backWidth(),
                helix.envelope().withEndShift(impactLateral - drawnLateral));
        stroke.addHelix(from.x, from.y, from.x + axisX * length, from.y + axisY * length, 0f, landing, style, look, 1f, 1f, elapsedSeconds, 1f);
    }

    void drawHitGlows(SpriteAPI glow, ViewportAPI viewport) {
        for (int index = 0; index < hiddenBeams.size(); index++) {
            BeamAPI beam = hiddenBeams.get(index);
            float glowBrightness = Math.min(beam.getHitGlowBrightness(), beam.getBrightness());
            float radius = beam.getHitGlowRadius() * STRAND_WIDTH_SHARE;
            Vector2f to = beam.getTo();
            if (glowBrightness <= 0f || radius <= 0f || !viewport.isNearViewport(to, radius)) {
                continue;
            }
            glow.setAdditiveBlend();
            glow.setAngle(0f);
            glow.setAlphaMult(glowBrightness * viewport.getAlphaMult());
            glow.setSize(radius * 2f, radius * 2f);
            glow.setColor(fringeColours[index]);
            glow.renderAtCenter(to.x, to.y);
            if (!vanillaCoreHitGlow) {
                glow.setSize(radius * 0.5f, radius * 0.5f);
                glow.setColor(coreColours[index]);
                glow.renderAtCenter(to.x, to.y);
            }
        }
    }

    private List<BeamAPI> pairedBeams() {
        List<BeamAPI> beams = weapon.getBeams();
        return beams != null && beams.size() == 2 * pairs ? beams : null;
    }

    private static boolean hitsShip(BeamAPI beam) {
        return beam.getDamageTarget() instanceof ShipAPI ship && !ship.isFighter();
    }

    private static Color transparent(Color colour) {
        return new Color(colour.getRed(), colour.getGreen(), colour.getBlue(), 0);
    }

    static Textures textures(BeamWeaponSpecAPI spec) {
        if (spec.getFringeTex() != null && spec.getCoreTex() != null) {
            return new Textures(spec.getFringeTex(), spec.getCoreTex());
        }
        Textures typed = textureTypeTextures(spec);
        return typed != null ? typed : new Textures(DEFAULT_FRINGE_TEXTURE, DEFAULT_CORE_TEXTURE);
    }

    private static Textures textureTypeTextures(BeamWeaponSpecAPI spec) {
        try {
            if (!UiReflection.hasMethod(spec, TEXTURE_TYPE_GETTER, 0)) {
                return null;
            }
            Object type = UiReflection.call(spec, TEXTURE_TYPE_GETTER);
            if (type == null) {
                return null;
            }
            String fringe = null;
            String core = null;
            for (UiReflection.DeclaredField field : UiReflection.instanceFields(type.getClass())) {
                if (field.owner() != type.getClass() || field.type() != String.class) {
                    continue;
                }
                String path = UiReflection.fieldNamed(type, field.name(), String.class);
                if (path != null && path.contains(TEXTURE_FOLDER)) {
                    if (path.contains("fringe")) {
                        fringe = path;
                    } else {
                        core = path;
                    }
                }
            }
            return fringe != null && core != null ? new Textures(fringe, core) : null;
        } catch (Throwable e) {
            LOG.debug("Couldn't read the beam texture type of " + spec.getWeaponId() + ": " + e.getMessage());
            return null;
        }
    }
}
