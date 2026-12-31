package fuzs.resourcepackoverrides.common.client.model;

import fuzs.resourcepackoverrides.common.config.pack.PackPlacement;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import net.minecraft.server.packs.repository.Pack;

import java.util.*;
import java.util.function.Consumer;

/**
 * Resolves the effective selected resource pack order from the base selection in repository order (bottom to top),
 * keeping loader child packs with their parent and enforcing placement constraints within fixed-position barriers.
 * Required packs are already inserted into the base selection by vanilla's rebuild step.
 */
public final class PackSelectionResolver {

    private PackSelectionResolver() {
        // NO-OP
    }

    public static List<Pack> resolve(Collection<Pack> availablePacks, List<Pack> baseSelectedPacks, PackOverridesModel overrides, Map<String, List<String>> children, Set<String> protectedIds, Consumer<String> warnings) {
        Map<String, Pack> availablePacksById = new LinkedHashMap<>();
        for (Pack pack : availablePacks) {
            availablePacksById.put(pack.getId(), pack);
        }

        Set<String> availableIds = new LinkedHashSet<>(availablePacksById.keySet());
        List<String> baseSelectedIds = baseSelectedPacks.stream().map(Pack::getId).toList();
        Map<String, String> parentByChild = mapParentByChild(children);
        Set<String> dropped = collectDroppedPacks(availableIds, overrides, protectedIds, children);
        List<String> rootOrder = buildRootOrder(availableIds, baseSelectedIds, dropped, parentByChild);
        List<String> resolved = addRoots(rootOrder, availableIds, dropped, children);
        enforcePlacementConstraints(resolved, availablePacksById, overrides, children, warnings);
        return resolved.stream().map(availablePacksById::get).toList();
    }

    private static Set<String> collectDroppedPacks(Set<String> availableIds, PackOverridesModel overrides, Set<String> protectedIds, Map<String, List<String>> children) {
        Set<String> dropped = new HashSet<>();
        for (String id : availableIds) {
            if (overrides.get(id).getPackSelection().type() == PackSelection.Type.DISABLED
                    && !protectedIds.contains(id)) {
                dropped.addAll(PackPlacementHelper.getGroup(id, availableIds, Set.of(), children));
            }
        }

        return dropped;
    }

    private static List<String> buildRootOrder(Set<String> availableIds, List<String> baseSelectedIds, Set<String> dropped, Map<String, String> parentByChild) {
        List<String> roots = new ArrayList<>();
        Set<String> baseIds = new HashSet<>();
        for (String id : baseSelectedIds) {
            if (availableIds.contains(id) && !dropped.contains(id) && !parentByChild.containsKey(id)
                    && baseIds.add(id)) {
                roots.add(id);
            }
        }

        return roots;
    }

    private static List<String> addRoots(List<String> rootOrder, Set<String> availableIds, Set<String> dropped, Map<String, List<String>> children) {
        // expand each loader child group once with its parent, skipping dropped packs and ids already included
        List<String> resolved = new ArrayList<>();
        Set<String> resolvedIds = new HashSet<>();
        for (String id : rootOrder) {
            for (String member : PackPlacementHelper.getGroup(id, availableIds, dropped, children)) {
                if (resolvedIds.add(member)) {
                    resolved.add(member);
                }
            }
        }

        return resolved;
    }

    private static void enforcePlacementConstraints(List<String> resolved, Map<String, Pack> availablePacks, PackOverridesModel overrides, Map<String, List<String>> children, Consumer<String> warnings) {
        if (!hasPlacementConstraints(resolved, overrides)) {
            return;
        }

        // fixed packs and their groups act as barriers; constraints crossing one are ignored with a warning
        Set<String> fixedIds = findFixedIds(resolved, overrides, availablePacks, children);
        warnIgnoredConstraints(resolved, fixedIds, overrides, warnings);
        int segmentStart = 0;
        for (int i = 0; i < resolved.size(); i++) {
            if (fixedIds.contains(resolved.get(i))) {
                enforceSegment(resolved.subList(segmentStart, i), overrides, children, warnings);
                segmentStart = i + 1;
            }
        }

        enforceSegment(resolved.subList(segmentStart, resolved.size()), overrides, children, warnings);
    }

    private static boolean hasPlacementConstraints(List<String> resolved, PackOverridesModel overrides) {
        for (String id : resolved) {
            if (!overrides.getAnchorIds(id).isEmpty()) {
                return true;
            }
        }

        return false;
    }

    private static Set<String> findFixedIds(List<String> resolved, PackOverridesModel overrides, Map<String, Pack> availablePacks, Map<String, List<String>> children) {
        Set<String> fixedIds = new HashSet<>();
        for (String id : resolved) {
            if (isFixed(id, overrides, availablePacks)) {
                fixedIds.addAll(PackPlacementHelper.getGroup(id, resolved, Set.of(), children));
            }
        }

        return fixedIds;
    }

    private static void warnIgnoredConstraints(List<String> resolved, Set<String> fixedIds, PackOverridesModel overrides, Consumer<String> warnings) {
        Set<String> resolvedIds = new HashSet<>(resolved);
        for (String subjectId : resolved) {
            Optional<PackPlacement.Anchor> anchor = PackPlacementHelper.getAnchor(overrides, subjectId);
            if (anchor.isEmpty()) {
                continue;
            }

            boolean beforePlacement = anchor.get().before();
            for (String anchorId : overrides.getAnchorIds(subjectId)) {
                if (!resolvedIds.contains(anchorId)) {
                    continue;
                }

                if (isBarrier(resolved, fixedIds, subjectId, anchorId)
                        && PackPlacementHelper.violatesPlacement(resolved,
                        subjectId,
                        List.of(anchorId),
                        beforePlacement)) {
                    warnings.accept(
                            "Ignoring placement constraint for pack " + subjectId + (beforePlacement ? " before " :
                                    " after ") + anchorId + " across a fixed barrier");
                }
            }
        }
    }

    private static boolean isBarrier(List<String> resolved, Set<String> fixedIds, String subjectId, String anchorId) {
        if (fixedIds.contains(subjectId) || fixedIds.contains(anchorId)) {
            return true;
        }

        int subjectIndex = resolved.indexOf(subjectId);
        int anchorIndex = resolved.indexOf(anchorId);
        for (int i = Math.min(subjectIndex, anchorIndex) + 1; i < Math.max(subjectIndex, anchorIndex); i++) {
            if (fixedIds.contains(resolved.get(i))) {
                return true;
            }
        }

        return false;
    }

    private static void enforceSegment(List<String> segment, PackOverridesModel overrides, Map<String, List<String>> children, Consumer<String> warnings) {
        if (segment.isEmpty()) {
            return;
        }

        // moving one subject can change another constraint, so repeat passes until stable; a repeated state is a cycle
        Set<List<String>> seenStates = new HashSet<>();
        int maxPasses = segment.size() + 1;
        for (int pass = 0; pass < maxPasses; pass++) {
            List<String> state = List.copyOf(segment);
            if (!seenStates.add(state)) {
                warnings.accept("Placement constraints form a cycle for packs " + state);
                return;
            }

            boolean moved = false;
            for (String subjectId : state) {
                Optional<PackPlacement.Anchor> anchor = PackPlacementHelper.getAnchor(overrides, subjectId);
                if (anchor.isEmpty()) {
                    continue;
                }

                List<String> anchorIds = filterPresentAnchors(overrides.getAnchorIds(subjectId), segment);
                if (anchorIds.isEmpty()) {
                    continue;
                }

                if (PackPlacementHelper.violatesPlacement(segment, subjectId, anchorIds, anchor.get().before())) {
                    if (moveAdjacent(segment, subjectId, anchorIds, anchor.get().before(), children)) {
                        moved = true;
                    } else {
                        warnings.accept("Unable to enforce placement constraint for pack " + subjectId);
                    }
                }
            }

            if (!moved) {
                return;
            }
        }

        warnings.accept("Placement constraints did not converge for packs " + segment);
    }

    private static List<String> filterPresentAnchors(List<String> anchorIds, List<String> segment) {
        List<String> filtered = new ArrayList<>();
        for (String anchorId : anchorIds) {
            if (segment.contains(anchorId)) {
                filtered.add(anchorId);
            }
        }

        return filtered;
    }

    private static boolean moveAdjacent(List<String> segment, String subjectId, List<String> anchors, boolean afterAnchor, Map<String, List<String>> children) {
        List<String> subjectGroup = PackPlacementHelper.getGroup(subjectId, segment, Set.of(), children);
        // clear all anchors by moving against the extreme one: topmost for after-anchor, bottommost for before-anchor
        String extremeAnchor = null;
        int extremeIndex = afterAnchor ? -1 : Integer.MAX_VALUE;
        for (String anchorId : anchors) {
            if (subjectGroup.contains(anchorId)) {
                return false;
            }

            int index = segment.indexOf(anchorId);
            if (index < 0) {
                continue;
            }

            if (afterAnchor ? index > extremeIndex : index < extremeIndex) {
                extremeAnchor = anchorId;
                extremeIndex = index;
            }
        }

        if (extremeAnchor == null) {
            return false;
        }

        if (PackPlacementHelper.getGroup(extremeAnchor, segment, Set.of(), children).contains(subjectId)) {
            return false;
        }

        segment.removeAll(subjectGroup);
        List<String> anchorGroup = PackPlacementHelper.getGroup(extremeAnchor, segment, Set.of(), children);
        int insertIndex;
        if (afterAnchor) {
            int last = -1;
            for (String member : anchorGroup) {
                last = Math.max(last, segment.indexOf(member));
            }

            insertIndex = last + 1;
        } else {
            int first = Integer.MAX_VALUE;
            for (String member : anchorGroup) {
                first = Math.min(first, segment.indexOf(member));
            }

            insertIndex = first;
        }

        segment.addAll(insertIndex, subjectGroup);
        return true;
    }

    private static boolean isFixed(String id, PackOverridesModel overrides, Map<String, Pack> availablePacks) {
        return overrides.get(id).fixedPosition().orElse(availablePacks.get(id).isFixedPosition());
    }

    private static Map<String, String> mapParentByChild(Map<String, List<String>> children) {
        Map<String, String> parentByChild = new HashMap<>();
        for (Map.Entry<String, List<String>> entry : children.entrySet()) {
            for (String child : entry.getValue()) {
                parentByChild.put(child, entry.getKey());
            }
        }

        return parentByChild;
    }
}
