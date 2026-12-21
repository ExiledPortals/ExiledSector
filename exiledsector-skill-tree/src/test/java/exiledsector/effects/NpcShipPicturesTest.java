package exiledsector.effects;

import exiledsector.skills.npc.combat.VanillaCombatData;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class NpcShipPicturesTest {

    private static NpcShipPictures pictures;

    @BeforeAll
    static void loadVanillaData() throws Exception {
        assumeTrue(VanillaWeaponData.available(), "no vanilla game data");
        pictures = new NpcShipPictures(VanillaCombatData.load());
    }

    @AfterAll
    static void releaseVanillaData() {
        pictures = null;
    }

    @Test
    void anEagleShowsItsFittedTurretHardpointAndLoadedMissilesOnTheirSlots() throws Exception {
        JSONObject picture = pictures.pictureOf("eagle", Map.of("WS 009", "gravitonbeam", "WS 007", "heavymauler", "WS 001", "harpoon"),
                List.of("broadsword_wing"));

        JSONObject hull = picture.getJSONObject("hull");
        assertEquals("graphics/ships/eagle/eagle_base.png", hull.getString("sprite"));
        assertEquals(168, hull.getDouble("width"), 0.001);
        assertEquals(218, hull.getDouble("height"), 0.001);
        assertEquals(84, hull.getDouble("centerX"), 0.001);
        assertEquals(86, hull.getDouble("centerY"), 0.001);

        JSONObject turret = slot(picture, "WS 009");
        assertEquals("TURRET", turret.getString("mount"));
        assertEquals(34, turret.getDouble("x"), 0.001);
        assertEquals(0, turret.getDouble("y"), 0.001);
        assertEquals("graphics/weapons/graviton_beam_turret_base.png", turret.getJSONObject("weapon").getString("turretSprite"));
        assertEquals("beam", turret.getJSONObject("weapon").getString("specClass"));

        JSONObject hardpoint = slot(picture, "WS 007");
        assertEquals("HARDPOINT", hardpoint.getString("mount"));
        assertEquals(119, hardpoint.getDouble("x"), 0.001);
        assertEquals(26, hardpoint.getDouble("y"), 0.001);
        JSONObject mauler = hardpoint.getJSONObject("weapon");
        assertEquals("graphics/weapons/assault_chaingun_hardpoint_base.png", mauler.getString("hardpointSprite"));
        assertEquals("graphics/weapons/assault_chaingun_hardpoint_recoil.png", mauler.getString("hardpointGunSprite"));
        assertTrue(mauler.isNull("hardpointUnderSprite"));
        assertEquals(7, mauler.getDouble("visualRecoil"), 0.001);

        JSONObject harpoon = slot(picture, "WS 001").getJSONObject("weapon");
        assertEquals("RENDER_LOADED_MISSILES", harpoon.getJSONArray("renderHints").getString(0));
        assertEquals(6, harpoon.getJSONArray("hardpointOffsets").length());
        assertEquals("graphics/missiles/missile_harpoon.png", harpoon.getJSONObject("loadedMissile").getString("sprite"));
        assertEquals(12, harpoon.getJSONObject("loadedMissile").getDouble("centerY"), 0.001);

        assertTrue(slot(picture, "WS 013").isNull("weapon"));
        JSONArray wings = picture.getJSONArray("wings");
        assertEquals(1, wings.length());
        assertEquals("broadsword_wing", wings.getJSONObject(0).getString("id"));
        assertTrue(wings.getJSONObject(0).getString("sprite").contains("broadsword"));
    }

    @Test
    void anOnslaughtCarriesItsBuiltInsAndItsSkinsSpriteAndSlotChanges() throws Exception {
        JSONObject baseHull = pictures.pictureOf("onslaught", Map.of(), List.of());
        JSONObject builtIn = slot(baseHull, "WS 016");
        assertEquals("HARDPOINT", builtIn.getString("mount"));
        assertEquals("tpc", builtIn.getJSONObject("weapon").getString("id"));
        assertTrue(builtIn.getJSONObject("weapon").isNull("hardpointSprite"));
        assertEquals("graphics/weapons/onslaught_thermal_turret_base.png", builtIn.getJSONObject("weapon").getString("turretSprite"));

        JSONObject skin = pictures.pictureOf("onslaught_xiv", Map.of(), List.of());
        assertEquals("graphics/ships/onslaught/onslaught_hegemony.png", skin.getJSONObject("hull").getString("sprite"));
        assertEquals("COMPOSITE", slot(skin, "WS 021").getString("type"));
        assertEquals("tpc", slot(skin, "WS 017").getJSONObject("weapon").getString("id"));
        assertNull(pictures.pictureOf("no_such_hull", Map.of(), List.of()));
    }

    private static JSONObject slot(JSONObject picture, String slotId) throws Exception {
        JSONArray slots = picture.getJSONArray("slots");
        for (int index = 0; index < slots.length(); index++) {
            if (slotId.equals(slots.getJSONObject(index).getString("id"))) {
                return slots.getJSONObject(index);
            }
        }
        return fail("no slot " + slotId);
    }
}
