package exiledsector.skills.skilleffect;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.IntSupplier;

public final class ExpiringStacks {

    private record Stack(float expiresAtSeconds) {
    }

    private final IntSupplier maxStacks;
    private final float stackSeconds;
    private final Deque<Stack> stacks = new ArrayDeque<>();

    public ExpiringStacks(int maxStacks, float stackSeconds) {
        this(() -> maxStacks, stackSeconds);
    }

    public ExpiringStacks(IntSupplier maxStacks, float stackSeconds) {
        this.maxStacks = maxStacks;
        this.stackSeconds = stackSeconds;
    }

    public void add(float nowSeconds) {
        dropExpired(nowSeconds);
        if (stacks.size() >= maxStacks.getAsInt()) {
            stacks.pollFirst();
        }
        stacks.addLast(new Stack(nowSeconds + stackSeconds));
    }

    public void dropExpired(float nowSeconds) {
        while (!stacks.isEmpty() && stacks.peekFirst().expiresAtSeconds() <= nowSeconds) {
            stacks.pollFirst();
        }
    }

    public void clear() {
        stacks.clear();
    }

    public int size() {
        return stacks.size();
    }
}
