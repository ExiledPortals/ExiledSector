package exiledsector.skills.npc.report;

import exiledsector.testkit.paper.VanillaCombatData;
import exiledsector.skills.npc.inflate.VanillaShipData;
import exiledsector.skills.npc.modpool.GameContent;
import exiledsector.skills.npc.weapon.VanillaWeaponData;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class NpcShipPictures {

    private static final String PROJECTILE_FOLDER = "weapons/proj/";
    private static final String PROJECTILE_EXTENSION = ".proj";
    private static final Set<String> LOADED_MISSILE_HINTS = Set.of("RENDER_LOADED_MISSILES", "RENDER_LOADED_MISSILES_UNLESS_HIDDEN");
    private static final List<String> WEAPON_SPRITE_FIELDS = List.of("turretSprite", "turretUnderSprite", "turretGunSprite", "hardpointSprite",
            "hardpointUnderSprite", "hardpointGunSprite");
    private static final List<String> WEAPON_OFFSET_FIELDS = List.of("turretOffsets", "turretAngleOffsets", "hardpointOffsets", "hardpointAngleOffsets");

    private record SlotLayout(String id, float forward, float side, float angle, float arc, String type, String size, String mount, float renderOrderMod) {
    }

    private record HullLayout(String sprite, float width, float height, float centerX, float centerY, List<SlotLayout> slots,
                              Map<String, String> builtInWeapons) {
    }

    private final VanillaCombatData combatData;
    private Map<String, HullLayout> hullLayoutsById;
    private final Map<String, JSONObject> weaponSpritesById = new HashMap<>();

    public NpcShipPictures(VanillaCombatData combatData) {
        this.combatData = combatData;
    }

    public JSONObject pictureOf(String hullId, Map<String, String> fittedWeaponIdsBySlot, List<String> wingIds) throws JSONException {
        HullLayout hull = hullLayouts().get(hullId);
        if (hull == null) {
            return null;
        }
        Map<String, String> weaponIdsBySlot = new LinkedHashMap<>(hull.builtInWeapons());
        weaponIdsBySlot.putAll(fittedWeaponIdsBySlot);
        JSONArray slots = new JSONArray();
        for (SlotLayout slot : hull.slots()) {
            String weaponId = weaponIdsBySlot.get(slot.id());
            JSONObject weapon = weaponId == null ? null : weaponSprites(weaponId);
            slots.put(new JSONObject().put("id", slot.id()).put("x", slot.forward()).put("y", slot.side()).put("angle", slot.angle())
                    .put("arc", slot.arc()).put("type", slot.type()).put("size", slot.size()).put("mount", slot.mount())
                    .put("renderOrderMod", slot.renderOrderMod()).put("weapon", weapon == null ? JSONObject.NULL : weapon));
        }
        JSONArray wings = new JSONArray();
        for (String wingId : wingIds) {
            HullLayout fighter = fighterLayout(wingId);
            if (fighter != null) {
                wings.put(new JSONObject().put("id", wingId).put("sprite", fighter.sprite()).put("width", fighter.width())
                        .put("height", fighter.height()));
            }
        }
        return new JSONObject().put("hull", new JSONObject().put("sprite", hull.sprite()).put("width", hull.width()).put("height", hull.height())
                .put("centerX", hull.centerX()).put("centerY", hull.centerY())).put("slots", slots).put("wings", wings);
    }

    private HullLayout fighterLayout(String wingId) {
        VanillaCombatData.WingRow wing = combatData.wing(wingId);
        String fighterHullId = wing == null ? null : combatData.variantHull(wing.variantId());
        return fighterHullId == null ? null : hullLayouts().get(fighterHullId);
    }

    private Map<String, HullLayout> hullLayouts() {
        if (hullLayoutsById == null) {
            hullLayoutsById = readHullLayouts();
        }
        return hullLayoutsById;
    }

    private static Map<String, HullLayout> readHullLayouts() {
        GameContent content = GameContent.current();
        Map<String, JSONObject> shipsByHullId = new HashMap<>();
        Map<String, HullLayout> layoutsById = new HashMap<>();
        for (Path shipFile : content.files(VanillaShipData.HULLS_PATH, ".ship", false)) {
            JSONObject ship = content.json(shipFile);
            if (ship != null && !ship.optString("hullId").isEmpty()) {
                shipsByHullId.put(ship.optString("hullId"), ship);
                layoutsById.put(ship.optString("hullId"), layoutOrNull(ship, ship.optString("spriteName"), ship.optJSONArray("weaponSlots"),
                        ship.optJSONObject("builtInWeapons"), null));
            }
        }
        for (Path skinFile : content.files(VanillaShipData.SKINS_PATH, ".skin", false)) {
            JSONObject skin = content.json(skinFile);
            JSONObject base = skin == null ? null : shipsByHullId.get(skin.optString("baseHullId"));
            if (base != null) {
                layoutsById.put(skin.optString("skinHullId"), layoutOrNull(base, skin.optString("spriteName", base.optString("spriteName")),
                        base.optJSONArray("weaponSlots"), base.optJSONObject("builtInWeapons"), skin));
            }
        }
        layoutsById.values().removeIf(layout -> layout == null);
        return layoutsById;
    }

    private static HullLayout layoutOrNull(JSONObject ship, String sprite, JSONArray baseSlots, JSONObject baseBuiltInWeapons, JSONObject skin) {
        try {
            JSONArray slotsJson = skin == null ? baseSlots : VanillaShipData.skinnedSlots(baseSlots, skin);
            Map<String, String> builtInWeapons = VanillaShipData.stringMap(baseBuiltInWeapons);
            if (skin != null) {
                builtInWeapons = VanillaShipData.skinnedBuiltInWeapons(builtInWeapons, skin);
            }
            JSONArray center = ship.optJSONArray("center");
            return new HullLayout(sprite, (float) ship.optDouble("width", 0d), (float) ship.optDouble("height", 0d),
                    center == null ? 0f : (float) center.optDouble(0, 0d), center == null ? 0f : (float) center.optDouble(1, 0d),
                    slotLayouts(slotsJson), builtInWeapons);
        } catch (JSONException e) {
            return null;
        }
    }

    private static List<SlotLayout> slotLayouts(JSONArray slotsJson) {
        List<SlotLayout> slots = new ArrayList<>();
        for (int index = 0; slotsJson != null && index < slotsJson.length(); index++) {
            JSONObject slot = slotsJson.optJSONObject(index);
            if (slot == null) {
                continue;
            }
            JSONArray locations = slot.optJSONArray("locations");
            slots.add(new SlotLayout(slot.optString("id"), locations == null ? 0f : (float) locations.optDouble(0, 0d),
                    locations == null ? 0f : (float) locations.optDouble(1, 0d), (float) slot.optDouble("angle", 0d), (float) slot.optDouble("arc", 0d),
                    slot.optString("type"), slot.optString("size"), slot.optString("mount"), (float) slot.optDouble("renderOrderMod", 0d)));
        }
        return slots;
    }

    private JSONObject weaponSprites(String weaponId) throws JSONException {
        if (!weaponSpritesById.containsKey(weaponId)) {
            GameContent content = GameContent.current();
            JSONObject weaponFile = content.json(content.file(VanillaWeaponData.weaponFilePath(weaponId)));
            weaponSpritesById.put(weaponId, weaponFile == null ? null : weaponSpritesOf(weaponId, weaponFile));
        }
        return weaponSpritesById.get(weaponId);
    }

    private static JSONObject weaponSpritesOf(String weaponId, JSONObject weaponFile) throws JSONException {
        List<String> renderHints = VanillaWeaponData.strings(weaponFile.optJSONArray("renderHints"));
        JSONObject sprites = new JSONObject().put("id", weaponId).put("specClass", weaponFile.optString("specClass")).put("type", weaponFile.optString("type"))
                .put("size", weaponFile.optString("size")).put("visualRecoil", weaponFile.optDouble("visualRecoil", 0d))
                .put("renderHints", new JSONArray(renderHints)).put("renderBelowAllWeapons", weaponFile.optBoolean("renderBelowAllWeapons"))
                .put("renderAboveAllWeapons", weaponFile.optBoolean("renderAboveAllWeapons"));
        for (String spriteField : WEAPON_SPRITE_FIELDS) {
            String sprite = weaponFile.optString(spriteField);
            sprites.put(spriteField, sprite.isBlank() ? JSONObject.NULL : sprite);
        }
        for (String offsetField : WEAPON_OFFSET_FIELDS) {
            JSONArray offsets = weaponFile.optJSONArray(offsetField);
            sprites.put(offsetField, offsets == null ? new JSONArray() : offsets);
        }
        JSONObject loadedMissile = renderHints.stream().anyMatch(LOADED_MISSILE_HINTS::contains)
                ? loadedMissileOf(weaponFile.optString("projectileSpecId")) : null;
        return sprites.put("loadedMissile", loadedMissile == null ? JSONObject.NULL : loadedMissile);
    }

    private static JSONObject loadedMissileOf(String projectileSpecId) throws JSONException {
        GameContent content = GameContent.current();
        JSONObject projectile = projectileSpecId.isEmpty() ? null : content.json(content.file(PROJECTILE_FOLDER + projectileSpecId + PROJECTILE_EXTENSION));
        JSONArray size = projectile == null ? null : projectile.optJSONArray("size");
        JSONArray center = projectile == null ? null : projectile.optJSONArray("center");
        if (size == null || center == null || projectile.optString("sprite").isBlank()) {
            return null;
        }
        return new JSONObject().put("sprite", projectile.optString("sprite")).put("width", size.optDouble(0, 0d)).put("height", size.optDouble(1, 0d))
                .put("centerX", center.optDouble(0, 0d)).put("centerY", center.optDouble(1, 0d));
    }
}
