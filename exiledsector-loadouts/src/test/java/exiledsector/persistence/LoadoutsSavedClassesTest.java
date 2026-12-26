package exiledsector.persistence;

import com.thoughtworks.xstream.XStream;
import exiledsector.TestSaves;
import exiledsector.items.ItemSaveAliases;
import exiledsector.items.ItemTypeSupport;
import exiledsector.items.ItemTypes;
import exiledsector.items.unlocked.UnlockedItemsDomain;
import exiledsector.testkit.SavedClassGuard;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LoadoutsSavedClassesTest {

    private static final Map<String, String> NEVER_SAVED = Map.of();

    @Test
    void everyClassTheLoadoutsSaveStillLoadsUnderEveryNameAReleaseSavedItUnder() {
        UnlockedItemsDomain domain = new UnlockedItemsDomain();
        domain.itemTypes().forEach(ItemTypes::register);
        XStream xstream = TestSaves.plain();
        MovedClassAliases.register(xstream);
        ItemSaveAliases.register(xstream);
        domain.configureXStream(xstream);
        List<Class<?>> itemClasses = domain.itemTypes().stream().<Class<?>>map(ItemTypeSupport::itemClass).toList();
        SavedClassGuard guard = new SavedClassGuard(UnlockedItemsDomain.class, NEVER_SAVED);
        assertEquals(List.of(), guard.problems(SavedClassGuard.withCoreRecords(itemClasses), xstream));
    }
}
