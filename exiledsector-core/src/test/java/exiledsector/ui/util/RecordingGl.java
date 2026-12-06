package exiledsector.ui.util;

import org.lwjgl.opengl.GL11;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.invocation.InvocationOnMock;

import java.util.ArrayList;
import java.util.List;

final class RecordingGl implements AutoCloseable {

    final List<String> calls = new ArrayList<>();
    private final MockedStatic<GL11> gl = Mockito.mockStatic(GL11.class, this::record);

    int depth() {
        int depth = 0;
        for (String call : calls) {
            if (call.startsWith("push ")) {
                depth++;
            } else if (call.equals("pop")) {
                depth--;
            }
        }
        return depth;
    }

    private Object record(InvocationOnMock invocation) {
        Object[] arguments = invocation.getArguments();
        String call = switch (invocation.getMethod().getName()) {
            case "glPushAttrib" -> "push " + arguments[0];
            case "glPopAttrib" -> "pop";
            case "glEnable" -> "enable " + arguments[0];
            case "glDisable" -> "disable " + arguments[0];
            case "glBlendFunc" -> "blend " + arguments[0] + " " + arguments[1];
            case "glLineWidth" -> "lineWidth " + arguments[0];
            case "glScissor" -> "scissor " + arguments[0] + " " + arguments[1] + " " + arguments[2] + " " + arguments[3];
            case "glBegin" -> "begin";
            case "glColor4ub" -> "color " + unsigned(arguments[0]) + " " + unsigned(arguments[1]) + " " + unsigned(arguments[2]) + " "
                    + unsigned(arguments[3]);
            case "glTexCoord2f" -> "tex " + arguments[0] + " " + arguments[1];
            case "glVertex2f" -> "vertex " + arguments[0] + " " + arguments[1];
            case "glEnd" -> "end";
            default -> invocation.getMethod().getName();
        };
        calls.add(call);
        return null;
    }

    private static int unsigned(Object value) {
        return (Byte) value & 0xFF;
    }

    @Override
    public void close() {
        gl.close();
    }
}
