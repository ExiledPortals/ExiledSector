package exiledsector.items.subroutine;

import exiledsector.items.SocketOrigin;
import exiledsector.skills.AllocatedNode;

public record SubroutineOrigin(AllocatedNode socket) implements SocketOrigin {

    @Override
    public String category() {
        return SUBROUTINE;
    }

    @Override
    public String slotId() {
        return socket.node().getId();
    }
}
