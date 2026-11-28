package exiledsector.data;

import java.util.Objects;
import java.util.function.Function;

public final class LastDecoded<I, T> {

    private final Function<I, T> decoder;
    private boolean decodedOnce;
    private I lastInput;
    private T lastDecoded;

    public LastDecoded(Function<I, T> decoder) {
        this.decoder = decoder;
    }

    public synchronized T decoded(I input) {
        if (!decodedOnce || !Objects.equals(input, lastInput)) {
            lastDecoded = decoder.apply(input);
            lastInput = input;
            decodedOnce = true;
        }
        return lastDecoded;
    }
}
