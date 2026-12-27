package exiledsector.skills.npc.report;

import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import exiledsector.testkit.paper.PaperWeapon;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class NpcPaperFleetsModuleShipsTest {

    private static final String FACTION_ID = "module_faction";
    private static final String MODULE_SHIP_VARIANT_ID = "onslaught_mk1_Gunned";
    private static final String ESCORT_VARIANT_ID = "enforcer_Assault";
    private static final String ARMOUR_MODULE_HULL_ID = "module_onslaught_armor_left";
    private static final String GUN_MODULE_HULL_ID = "test_gun_module";
    private static final String GUN_MODULE_VARIANT_ID = "test_gun_module_Standard";
    private static final String MODULE_WEAPON_ID = "lightmg";
    private static final String GUN_MODULE_ORDNANCE_POINTS = "10";

    @TempDir
    Path modFolder;

    @Test
    void aShipWithModulesJoinsTheStockShipsRunsThroughThePipelineAndListsItsModulesWeapons() throws Exception {
        assumeTrue(NpcPaperFleets.available());
        writeGunModuleShip();
        GameContent contentBefore = GameContent.current();
        GameContent.use(GameContent.withMods(List.of(new GameContent.Source("mod", modFolder))));
        try (NpcPaperFleets fleets = NpcPaperFleets.open()) {
            assertTrue(fleets.stockShips(FACTION_ID).stream().anyMatch(stockShip -> stockShip.variantId().equals(MODULE_SHIP_VARIANT_ID)),
                    fleets.stockShips(FACTION_ID).toString());

            NpcPaperFleets.PipelineFleet fleet = fleets.pipeline(FACTION_ID, 1L, NpcPaperFleets.Build.rolledLikeTheGame(),
                    new NpcPaperFleets.Roster(List.of(NpcPaperFleets.RosterShip.of(MODULE_SHIP_VARIANT_ID, true),
                            NpcPaperFleets.RosterShip.of(ESCORT_VARIANT_ID, false)), "patrolMedium", FACTION_ID + "_1"));

            assertEquals(2, fleet.ships().size());
            NpcPaperFleets.ShipOrdnance moduleShip = fleet.ordnanceByShip().get(MODULE_SHIP_VARIANT_ID + "#0");
            assertEquals(List.of(MODULE_WEAPON_ID), moduleShip.moduleWeapons().stream().map(PaperWeapon::id).toList());
            assertEquals(List.of(), fleet.ordnanceByShip().get(ESCORT_VARIANT_ID + "#1").moduleWeapons());
        } finally {
            GameContent.use(contentBefore);
        }
    }

    private void writeGunModuleShip() throws Exception {
        write(modFolder.resolve("world/factions/" + FACTION_ID + ".faction"), "{\"id\": \"" + FACTION_ID + "\", \"displayName\": \"Module Faction\","
                + " \"knownShips\": {\"hulls\": [\"onslaught_mk1\", \"enforcer\"]}, \"knownWeapons\": {\"tags\": [\"base_bp\", \"lowtech_bp\"]}}");
        List<String> shipData = Files.readAllLines(VanillaWeaponData.GAME_DATA_FOLDER.resolve("hulls/ship_data.csv"));
        String armourRow = shipData.stream().filter(line -> line.contains("," + ARMOUR_MODULE_HULL_ID + ",")).findFirst().orElseThrow();
        List<String> header = List.of(shipData.get(0).split(",", -1));
        String[] gunModuleRow = armourRow.replace("," + ARMOUR_MODULE_HULL_ID + ",", "," + GUN_MODULE_HULL_ID + ",").split(",", -1);
        gunModuleRow[header.indexOf("ordnance points")] = GUN_MODULE_ORDNANCE_POINTS;
        write(modFolder.resolve("hulls/ship_data.csv"), shipData.get(0) + "\n" + String.join(",", gunModuleRow) + "\n");
        JSONObject gunModule = VanillaWeaponData.readLenientJson(VanillaWeaponData.GAME_DATA_FOLDER.resolve("hulls/" + ARMOUR_MODULE_HULL_ID + ".ship"));
        gunModule.put("hullId", GUN_MODULE_HULL_ID).put("weaponSlots", new JSONArray().put(new JSONObject("{\"id\": \"WS 001\", \"type\": \"BALLISTIC\","
                + " \"size\": \"SMALL\", \"mount\": \"TURRET\", \"arc\": 180, \"angle\": 0, \"locations\": [0, 0]}")));
        write(modFolder.resolve("hulls/" + GUN_MODULE_HULL_ID + ".ship"), gunModule.toString());
        write(modFolder.resolve("variants/" + GUN_MODULE_VARIANT_ID + ".variant"), "{\"variantId\": \"" + GUN_MODULE_VARIANT_ID + "\", \"hullId\": \""
                + GUN_MODULE_HULL_ID + "\", \"weaponGroups\": [{\"weapons\": {\"WS 001\": \"" + MODULE_WEAPON_ID + "\"}}]}");
        JSONObject parent = VanillaWeaponData.readLenientJson(VanillaWeaponData.GAME_DATA_FOLDER.resolve("variants/onslaught/onslaught_mk1_Ancient.variant"));
        parent.put("variantId", MODULE_SHIP_VARIANT_ID).put("modules", new JSONArray().put(new JSONObject().put("WS 026", GUN_MODULE_VARIANT_ID))
                .put(new JSONObject().put("WS 027", "module_onslaught_armor_right_Standard")));
        write(modFolder.resolve("variants/" + MODULE_SHIP_VARIANT_ID + ".variant"), parent.toString());
    }

    private static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }
}
