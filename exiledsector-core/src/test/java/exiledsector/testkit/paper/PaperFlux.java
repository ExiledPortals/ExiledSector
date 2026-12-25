package exiledsector.testkit.paper;

public final class PaperFlux {

    private final float capacity;
    private float current;
    private float hard;

    public PaperFlux(float capacity) {
        this.capacity = capacity;
    }

    public float capacity() {
        return capacity;
    }

    public float current() {
        return current;
    }

    public float hard() {
        return hard;
    }

    public float level() {
        return capacity <= 0f ? 1f : current / capacity;
    }

    public boolean atMax() {
        return current >= capacity;
    }

    public boolean trySoft(float amount) {
        if (amount <= 0f) {
            return true;
        }
        if (current + amount > capacity) {
            return false;
        }
        current += amount;
        return true;
    }

    public boolean tryHard(float amount) {
        if (amount <= 0f) {
            return true;
        }
        if (current + amount > capacity) {
            return false;
        }
        current += amount;
        hard += amount;
        return true;
    }

    public float addShieldHit(float amount, boolean hardFlux, float softConversion) {
        current += amount;
        if (hardFlux) {
            hard += amount * (1f - Math.min(1f, Math.max(0f, softConversion)));
        }
        float excess = Math.max(0f, current - capacity);
        current = Math.min(current, capacity);
        hard = Math.min(hard, current);
        return excess;
    }

    public void dissipate(float amount, boolean shieldUp, float hardDissipationWithShield, boolean canDissipateHard) {
        if (amount <= 0f) {
            return;
        }
        current = Math.max(0f, current - amount);
        if (current >= hard) {
            return;
        }
        if (!canDissipateHard) {
            current = hard;
        } else if (shieldUp) {
            float cutIntoHard = hard - current;
            current = hard - cutIntoHard * Math.min(1f, Math.max(0f, hardDissipationWithShield));
            hard = current;
        } else {
            hard = current;
        }
    }

    public void vent(float amount) {
        current = Math.max(0f, current - amount);
        hard = Math.min(hard, current);
    }
}
