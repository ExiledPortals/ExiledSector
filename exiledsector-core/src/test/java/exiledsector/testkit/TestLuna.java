package exiledsector.testkit;

import exiledsector.ExiledSector;
import lunalib.lunaSettings.LunaSettings;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.invocation.InvocationOnMock;

import java.util.HashMap;
import java.util.Map;

public final class TestLuna implements AutoCloseable {

    private final Map<String, Object> valuesByField = new HashMap<>();
    private final MockedStatic<LunaSettings> luna = Mockito.mockStatic(LunaSettings.class, this::answer);

    public TestLuna set(String fieldId, Object value) {
        return set(ExiledSector.MOD_ID, fieldId, value);
    }

    public TestLuna set(String modId, String fieldId, Object value) {
        valuesByField.put(modId + "/" + fieldId, value);
        return this;
    }

    public MockedStatic<LunaSettings> mock() {
        return luna;
    }

    private Object answer(InvocationOnMock invocation) throws Throwable {
        Object[] arguments = invocation.getArguments();
        if (arguments.length != 2 || !(arguments[0] instanceof String) || !(arguments[1] instanceof String)) {
            return Mockito.RETURNS_DEFAULTS.answer(invocation);
        }
        Object value = valuesByField.get(arguments[0] + "/" + arguments[1]);
        if (value == null) {
            return null;
        }
        return switch (invocation.getMethod().getName()) {
            case "getInt" -> ((Number) value).intValue();
            case "getFloat" -> ((Number) value).floatValue();
            case "getDouble" -> ((Number) value).doubleValue();
            case "getBoolean" -> (Boolean) value;
            case "getString" -> String.valueOf(value);
            default -> value;
        };
    }

    @Override
    public void close() {
        luna.close();
    }
}
