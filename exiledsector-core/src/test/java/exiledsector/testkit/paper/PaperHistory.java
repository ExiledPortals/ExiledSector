package exiledsector.testkit.paper;

final class PaperHistory {

    private final float[] values;
    private int nextIndex;
    private int filled;

    PaperHistory(int length) {
        values = new float[Math.max(2, length)];
    }

    void add(float value) {
        values[nextIndex] = value;
        nextIndex = (nextIndex + 1) % values.length;
        filled = Math.min(filled + 1, values.length);
    }

    boolean full() {
        return filled == values.length;
    }

    float sum() {
        float total = 0f;
        for (int index = 0; index < filled; index++) {
            total += values[index];
        }
        return total;
    }

    float changePerSample() {
        if (filled < 2) {
            return 0f;
        }
        float latest = values[(nextIndex - 1 + values.length) % values.length];
        float oldest = filled < values.length ? values[0] : values[nextIndex];
        return (latest - oldest) / (filled - 1);
    }
}
