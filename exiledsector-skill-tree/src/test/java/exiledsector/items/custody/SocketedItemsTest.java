package exiledsector.items.custody;

import exiledsector.skills.shiptree.ShipSkillData;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SocketedItemsTest {

    @Test
    void listsOnlyAllocatedSocketsInSocketIdOrder() {
        Map<String, String> socketedItems = new HashMap<>();
        socketedItems.put("socket_c", "item_c");
        socketedItems.put("socket_a", "item_a");
        socketedItems.put("socket_b", "item_b");
        ShipSkillData data = mock(ShipSkillData.class);
        when(data.getSocketedItems()).thenReturn(socketedItems);
        when(data.isAllocated("socket_a")).thenReturn(true);
        when(data.isAllocated("socket_c")).thenReturn(true);

        assertEquals(List.of(new SocketedItems.Socketed("socket_a", "item_a"), new SocketedItems.Socketed("socket_c", "item_c")),
                SocketedItems.inAllocatedSockets(data));
    }
}
