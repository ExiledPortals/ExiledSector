package exiledsector.items.unlocked;

import exiledsector.i18n.Message;

import java.util.function.UnaryOperator;

public final class LineArgs {

    public static final LineArgs NONE = new LineArgs(false, line -> line);
    public static final LineArgs COUNTED = new LineArgs(true, line -> line);

    private final boolean counted;
    private final UnaryOperator<Message> extraArgs;

    private LineArgs(boolean counted, UnaryOperator<Message> extraArgs) {
        this.counted = counted;
        this.extraArgs = extraArgs;
    }

    public static LineArgs seconds(float seconds) {
        return args(line -> line.arg("seconds", seconds));
    }

    public static LineArgs args(UnaryOperator<Message> extraArgs) {
        return new LineArgs(false, extraArgs);
    }

    public Message describe(Message line, float magnitude) {
        if (counted) {
            line.count(Math.round(magnitude));
        }
        return addTo(line.arg("value", magnitude));
    }

    public Message addTo(Message line) {
        return extraArgs.apply(line);
    }
}
