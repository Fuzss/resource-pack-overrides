package fuzs.resourcepackoverrides.common.client.model;

import fuzs.resourcepackoverrides.common.config.pack.PackPlacement;
import net.minecraft.server.packs.repository.Pack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Shared placement and loader-child group traversal helpers.
 * <p>
 * UI lists run top to bottom: "before" inserts before the earliest matching anchor entry and "after" inserts after the
 * latest matching anchor entry.
 * <p>
 * Repository order runs bottom to top, so UI "before" places a subject after its anchor and "after" places it before
 * its anchor.
 */
public final class PackPlacementHelper {

    private PackPlacementHelper() {
        // NO-OP
    }

    public static Optional<PackPlacement.Anchor> getAnchor(PackOverridesModel overrides, String packId) {
        return overrides.get(packId).placement().flatMap(PackPlacement::anchor);
    }

    public static boolean isPlacementLimited(PackOverridesModel overrides, String firstId, String secondId) {
        return !firstId.equals(secondId) && (overrides.getAnchorIds(firstId).contains(secondId)
                || overrides.getAnchorIds(secondId).contains(firstId));
    }

    public static int findPlacementIndex(PackOverridesModel overrides, List<Pack> targetList, String subjectId, Map<String, List<String>> children) {
        Optional<PackPlacement.Anchor> anchor = getAnchor(overrides, subjectId);
        if (anchor.isEmpty()) {
            return -1;
        }

        List<String> resolvedAnchorIds = overrides.getAnchorIds(subjectId);
        Set<String> groupIds = new HashSet<>();
        for (Pack entry : targetList) {
            if (resolvedAnchorIds.contains(entry.getId())) {
                groupIds.addAll(collectGroup(entry.getId(), children));
            }
        }

        int earliest = Integer.MAX_VALUE;
        int latest = -1;
        for (int i = 0; i < targetList.size(); i++) {
            if (groupIds.contains(targetList.get(i).getId())) {
                earliest = Math.min(earliest, i);
                latest = Math.max(latest, i);
            }
        }

        if (latest < 0) {
            return -1;
        }

        return anchor.get().before() ? earliest : latest + 1;
    }

    public static List<String> collectGroup(String id, Map<String, List<String>> children) {
        List<String> group = new ArrayList<>();
        collectGroup(id, group, children);
        return group;
    }

    public static List<String> getGroup(String id, Collection<String> present, Set<String> excluded, Map<String, List<String>> children) {
        if (!present.contains(id)) {
            return List.of();
        }

        List<String> group = new ArrayList<>();
        for (String member : collectGroup(id, children)) {
            if (present.contains(member) && !excluded.contains(member)) {
                group.add(member);
            }
        }

        return group;
    }

    public static boolean violatesPlacement(List<String> repositoryOrder, String subjectId, List<String> anchorIds, boolean beforePlacement) {
        int subjectIndex = repositoryOrder.indexOf(subjectId);
        if (subjectIndex < 0) {
            return false;
        }

        for (String anchorId : anchorIds) {
            int anchorIndex = repositoryOrder.indexOf(anchorId);
            if (anchorIndex < 0) {
                continue;
            }

            if (beforePlacement ? anchorIndex > subjectIndex : anchorIndex < subjectIndex) {
                return true;
            }
        }

        return false;
    }

    private static void collectGroup(String id, List<String> group, Map<String, List<String>> children) {
        if (group.contains(id)) {
            return;
        }

        group.add(id);
        for (String child : children.getOrDefault(id, List.of())) {
            collectGroup(child, group, children);
        }
    }
}
