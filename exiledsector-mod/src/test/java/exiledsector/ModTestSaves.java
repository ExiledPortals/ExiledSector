package exiledsector;

import com.thoughtworks.xstream.XStream;

public final class ModTestSaves {

    private ModTestSaves() {
    }

    public static XStream withPlugin() {
        XStream xstream = TestSaves.plain();
        new ExiledSectorModPlugin().configureXStream(xstream);
        return xstream;
    }
}
