package exiledsector.charts.tree;

import exiledsector.ProjectFiles;
import org.json.JSONObject;

import java.util.Map;

public final class ShippedAtlasTree {

    private ShippedAtlasTree() {
    }

    public static AtlasTreeData load() throws Exception {
        return AtlasTreeData.parse(typesJson(), treeJson(), bodiesJson());
    }

    public static JSONObject typesJson() throws Exception {
        return ProjectFiles.readJson(ProjectFiles.gameFile(AtlasTreeData.TYPES_PATH));
    }

    public static JSONObject treeJson() throws Exception {
        return ProjectFiles.readJson(ProjectFiles.gameFile(AtlasTreeData.TREE_PATH));
    }

    public static Map<String, AtlasBody> bodies() throws Exception {
        return AtlasBodyReader.parse(bodiesJson());
    }

    private static JSONObject bodiesJson() throws Exception {
        return ProjectFiles.readJson(ProjectFiles.gameFile(AtlasBodyReader.BODIES_PATH));
    }

    public static boolean followsTheStarRing(AtlasTreeBodies bodies, AtlasTreeBodies.Link link) {
        AtlasTreeBodies.Body star = bodies.star();
        AtlasTreeBodies.Body first = bodies.bodies().get(link.first());
        double ring = Math.hypot(first.x() - star.x(), first.y() - star.y());
        AtlasLinkPath path = link.path();
        for (int point = 0; point < path.size(); point++) {
            if (Math.abs(Math.hypot(path.x(point) - star.x(), path.y(point) - star.y()) - ring) > 0.01) {
                return false;
            }
        }
        return path.size() > 2;
    }
}
