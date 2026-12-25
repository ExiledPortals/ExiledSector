package exiledsector.items.unlocked.spec;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GameSpecTableTest {

    interface SpecApi {
        String id();
    }

    record BaseSpec(String id) implements SpecApi {
    }

    record OtherSpec(String id) {
    }

    static final class Rc8WeaponTables {
        static final Map<String, BaseSpec> WEAPONS = new HashMap<>();
        static final Map<String, OtherSpec> HULLS = new HashMap<>();
        static final Map<String, Object> ANYTHING = new HashMap<>();
        static final List<BaseSpec> WEAPON_LIST = List.of();
        final Map<String, BaseSpec> instanceTable = new HashMap<>();
    }

    static final class Rc9Decoy {
        static final Map<String, String> NAMES = new HashMap<>();
    }

    static final class Rc9WeaponTables {
        static final Map<String, BaseSpec> WEAPONS = new HashMap<>();
    }

    static final class SpareTable {
        static final Map<String, BaseSpec> COPIES = new HashMap<>();
    }

    @Test
    void theRc8AndRc10LayoutFindsTheOneStaticMapOfSpecsAndSkipsOtherMapsListsAndInstanceFields() {
        List<GameSpecTable.TableField> fields = GameSpecTable.tableFields(List.of(Rc8WeaponTables.class), SpecApi.class);

        assertEquals(1, fields.size());
        assertEquals("WEAPONS", fields.get(0).field().name());
        assertSame(BaseSpec.class, fields.get(0).valueType());
    }

    @Test
    void theRc9LayoutFindsTheTableInWhicheverClassHoldsIt() {
        List<GameSpecTable.TableField> fields = GameSpecTable.tableFields(List.of(Rc9Decoy.class, Rc9WeaponTables.class), SpecApi.class);

        assertEquals(1, fields.size());
        assertSame(Rc9WeaponTables.class, fields.get(0).field().owner());
    }

    @Test
    void theTableHoldingTheAnchorSpecWinsOverAnotherMapOfTheSameType() throws Throwable {
        BaseSpec anchor = new BaseSpec("anchor");
        SpareTable.COPIES.put("anchor", new BaseSpec("anchor"));
        Rc9WeaponTables.WEAPONS.put("anchor", anchor);
        List<GameSpecTable.TableField> fields = GameSpecTable.tableFields(List.of(SpareTable.class, Rc9WeaponTables.class), SpecApi.class);

        Map<String, Object> table = GameSpecTable.tableHolding(fields, "anchor", anchor);

        assertSame(Rc9WeaponTables.WEAPONS, table);
        assertThrows(IllegalStateException.class, () -> GameSpecTable.tableHolding(fields, "anchor", new BaseSpec("anchor")));
    }

    @Test
    void onlyTopLevelClassesDirectlyInThePackageAreCandidates() {
        String packagePath = "com/fs/starfarer/loading/";

        assertEquals("Q", GameSpecTable.topLevelClassName(packagePath + "Q.class", packagePath));
        assertEquals("interface", GameSpecTable.topLevelClassName(packagePath + "interface.class", packagePath));
        assertNull(GameSpecTable.topLevelClassName(packagePath + "Q$1.class", packagePath));
        assertNull(GameSpecTable.topLevelClassName(packagePath + "specs/BaseWeaponSpec.class", packagePath));
        assertNull(GameSpecTable.topLevelClassName("com/fs/starfarer/Other.class", packagePath));
    }
}
