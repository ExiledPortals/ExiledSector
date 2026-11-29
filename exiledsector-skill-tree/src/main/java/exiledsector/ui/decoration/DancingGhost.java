package exiledsector.ui.decoration;

import exiledsector.Seeds;
import exiledsector.skills.skilleffect.render.Fade;

import java.util.Random;

final class DancingGhost {

    static final float MIN_SPEED = 250f;
    static final float MAX_SPEED = 350f;
    static final float ACCELERATION = 400f;
    static final float MIN_DART_SECONDS = 2.5f;
    static final float MAX_DART_SECONDS = 5f;
    static final float ARRIVAL_DISTANCE = 20f;
    static final float FADE_SECONDS = 2f;
    static final float MIN_SHOWN_SECONDS = 12f;
    static final float MAX_SHOWN_SECONDS = 24f;
    static final float MIN_HIDDEN_SECONDS = 2f;
    static final float MAX_HIDDEN_SECONDS = 6f;
    static final float STARTS_SHOWN_CHANCE = 0.6f;

    enum Phase { FADING_IN, SHOWN, FADING_OUT, HIDDEN }

    private final RoamVolume roamVolume;
    private final Random random;
    private final float speed;
    private final float[] destination = new float[2];
    private float positionX;
    private float positionY;
    private float velocityX;
    private float velocityY;
    private float dartSecondsLeft;
    private Phase phase;
    private float phaseSecondsLeft;

    DancingGhost(RoamVolume roamVolume, Random random) {
        this.roamVolume = roamVolume;
        this.random = random;
        speed = Seeds.between(random, MIN_SPEED, MAX_SPEED);
        relocate();
        if (random.nextFloat() < STARTS_SHOWN_CHANCE) {
            phase = Phase.SHOWN;
            phaseSecondsLeft = Seeds.between(random, 0f, MAX_SHOWN_SECONDS);
        } else {
            phase = Phase.HIDDEN;
            phaseSecondsLeft = Seeds.between(random, 0f, MAX_HIDDEN_SECONDS);
        }
    }

    Phase phase() {
        return phase;
    }

    float positionX() {
        return positionX;
    }

    float positionY() {
        return positionY;
    }

    float visibility() {
        return switch (phase) {
            case FADING_IN -> Fade.smooth(Fade.unit(1f - phaseSecondsLeft / FADE_SECONDS));
            case SHOWN -> 1f;
            case FADING_OUT -> Fade.smooth(Fade.unit(phaseSecondsLeft / FADE_SECONDS));
            case HIDDEN -> 0f;
        };
    }

    void advance(float amount) {
        phaseSecondsLeft -= amount;
        if (phaseSecondsLeft <= 0f) {
            nextPhase();
        }
        if (phase == Phase.HIDDEN) {
            return;
        }
        dartSecondsLeft -= amount;
        if (dartSecondsLeft <= 0f || Math.hypot(destination[0] - positionX, destination[1] - positionY) <= ARRIVAL_DISTANCE) {
            pickDestination();
        }
        steer(amount);
        positionX += velocityX * amount;
        positionY += velocityY * amount;
    }

    private void nextPhase() {
        switch (phase) {
            case FADING_IN -> enter(Phase.SHOWN, Seeds.between(random, MIN_SHOWN_SECONDS, MAX_SHOWN_SECONDS));
            case SHOWN -> enter(Phase.FADING_OUT, FADE_SECONDS);
            case FADING_OUT -> enter(Phase.HIDDEN, Seeds.between(random, MIN_HIDDEN_SECONDS, MAX_HIDDEN_SECONDS));
            case HIDDEN -> {
                relocate();
                enter(Phase.FADING_IN, FADE_SECONDS);
            }
        }
    }

    private void enter(Phase nextPhase, float seconds) {
        phase = nextPhase;
        phaseSecondsLeft = seconds;
    }

    private void relocate() {
        roamVolume.randomPoint(random, destination);
        positionX = destination[0];
        positionY = destination[1];
        velocityX = 0f;
        velocityY = 0f;
        pickDestination();
    }

    private void pickDestination() {
        roamVolume.randomPoint(random, destination);
        dartSecondsLeft = Seeds.between(random, MIN_DART_SECONDS, MAX_DART_SECONDS);
    }

    private void steer(float amount) {
        float towardX = destination[0] - positionX;
        float towardY = destination[1] - positionY;
        float distance = (float) Math.hypot(towardX, towardY);
        float wantedX = distance <= 0f ? 0f : towardX / distance * speed;
        float wantedY = distance <= 0f ? 0f : towardY / distance * speed;
        float changeX = wantedX - velocityX;
        float changeY = wantedY - velocityY;
        float change = (float) Math.hypot(changeX, changeY);
        float maxChange = ACCELERATION * amount;
        if (change > maxChange) {
            changeX *= maxChange / change;
            changeY *= maxChange / change;
        }
        velocityX += changeX;
        velocityY += changeY;
    }
}
