package exiledsector;

import com.thoughtworks.xstream.XStream;
import com.thoughtworks.xstream.io.xml.DomDriver;
import com.thoughtworks.xstream.security.AnyTypePermission;
import exiledsector.items.ItemSaveAliases;

public final class TestSaves {

    private TestSaves() {
    }

    public static XStream plain() {
        XStream xstream = new XStream(new DomDriver());
        XStream.setupDefaultSecurity(xstream);
        xstream.addPermission(AnyTypePermission.ANY);
        return xstream;
    }

    public static XStream withItemAliases() {
        XStream xstream = plain();
        ItemSaveAliases.register(xstream);
        return xstream;
    }

    @SuppressWarnings("unchecked") // XStream reads back an instance of the class it just wrote
    public static <T> T roundTrip(XStream xstream, T saved) {
        return (T) xstream.fromXML(xstream.toXML(saved));
    }
}
