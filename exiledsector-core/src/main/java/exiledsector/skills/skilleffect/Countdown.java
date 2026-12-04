package exiledsector.skills.skilleffect;

import exiledsector.skills.skilleffect.render.Fade;

public final class Countdown {

    private float durationSeconds;
    private float secondsLeft;

    public void start(float durationSeconds) {
        this.durationSeconds = durationSeconds;
        this.secondsLeft = durationSeconds;
    }

    public void stop() {
        secondsLeft = 0f;
    }

    public float advance(float amount) {
        float elapsedSeconds = Math.max(0f, Math.min(amount, secondsLeft));
        secondsLeft -= elapsedSeconds;
        return elapsedSeconds;
    }

    public boolean isRunning() {
        return secondsLeft > 0f;
    }

    public float secondsLeft() {
        return secondsLeft;
    }

    public float share() {
        return durationSeconds <= 0f ? 0f : Fade.unit(secondsLeft / durationSeconds);
    }
}
