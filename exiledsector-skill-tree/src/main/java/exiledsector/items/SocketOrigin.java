package exiledsector.items;

import exiledsector.skills.AllocatedNode;
import exiledsector.skills.SocketedItem;

public interface SocketOrigin extends SocketedItem {

    AllocatedNode socket();
}
