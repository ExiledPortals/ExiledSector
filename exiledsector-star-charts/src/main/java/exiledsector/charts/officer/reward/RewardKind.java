package exiledsector.charts.officer.reward;

import exiledsector.data.EnumKeys;

public enum RewardKind {
    HULL_ITEM("hull_item", false),
    BIOME_HULL_ITEM("biome_hull_item", false),
    CRAFTING_ITEM("crafting_item", true),
    INHIBITOR("inhibitor", true),
    ENGRAM("engram", true),
    FEEDSTOCK("feedstock", true),
    STAR_CHART("star_chart", false),
    DOCTRINE_ARCHIVE("doctrine_archive", false),
    UNIQUE("unique", false);

    private final String id;
    private final boolean material;

    RewardKind(String id, boolean material) {
        this.id = id;
        this.material = material;
    }

    public String id() {
        return id;
    }

    public boolean material() {
        return material;
    }

    public static RewardKind byId(String id) {
        return EnumKeys.byId(values(), RewardKind::id, id);
    }
}
