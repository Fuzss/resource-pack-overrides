package fuzs.resourcepackoverrides.common.server.packs.repository;

import fuzs.resourcepackoverrides.common.config.PackOverridesConfig;
import fuzs.resourcepackoverrides.common.config.override.ResolvedPackOverride;
import fuzs.resourcepackoverrides.common.config.pack.PackPlacement;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import fuzs.resourcepackoverrides.common.services.ClientAbstractions;
import net.minecraft.server.packs.repository.Pack;

import java.util.*;
import java.util.function.Consumer;

/**
 * Resolves the effective selected resource pack order from the base selection and configured overrides in repository
 * order (bottom to top), keeping loader child packs with their parent and enforcing placement constraints within
 * fixed-position barriers.
 */
public final class PackSelectionResolver {
    private final Map<String, Pack> availablePacks;
    private final Set<String> availableIds;
    private final List<String> sortedAvailableIds;
    private final List<String> baseSelectedIds;
    private final PackOverridesConfig config;
    private final Map<String, ResolvedPackOverride> overrides = new HashMap<>();
    private final Map<String, List<String>> children;
    private final Map<String, String> parentByChild;
    private final boolean includeConfiguredPacks;
    private final Consumer<String> warnings;
    private final Set<String> dropped = new HashSet<>();
    private final List<String> resolved = new ArrayList<>();
    private final Set<String> resolvedIds = new HashSet<>();
    private Set<String> fixedIds = Set.of();

    private PackSelectionResolver(Collection<Pack> availablePacks, List<Pack> baseSelectedPacks, PackOverridesConfig config, Map<String, List<String>> children, boolean includeConfiguredPacks, Consumer<String> warnings) {
        this.availablePacks = new LinkedHashMap<>();
        for (Pack pack : availablePacks) {
            this.availablePacks.put(pack.getId(), pack);
        }

        this.availableIds = new LinkedHashSet<>(this.availablePacks.keySet());
        this.sortedAvailableIds = this.availableIds.stream().sorted().toList();
        this.baseSelectedIds = baseSelectedPacks.stream().map(Pack::getId).toList();
        this.config = config;
        this.children = children;
        this.parentByChild = mapParentByChild(children);
        this.includeConfiguredPacks = includeConfiguredPacks;
        this.warnings = warnings;
    }

    public static List<Pack> resolve(Collection<Pack> availablePacks, List<Pack> baseSelectedPacks, PackOverridesConfig config, Map<String, List<String>> children, boolean includeConfiguredPacks, Consumer<String> warnings) {
        return new PackSelectionResolver(availablePacks,
                baseSelectedPacks,
                config,
                children,
                includeConfiguredPacks,
                warnings).resolve();
    }

    private List<Pack> resolve() {
        this.collectDroppedPacks();
        this.addRoots(this.buildRootOrder());
        this.enforcePlacementConstraints();
        return this.resolved.stream().map(this.availablePacks::get).toList();
    }

    private void collectDroppedPacks() {
        Set<String> protectedIds = ClientAbstractions.INSTANCE.getProtectedIds();
        for (String id : this.availableIds) {
            if (this.override(id).getPackSelection().type() == PackSelection.Type.DISABLED
                    && !protectedIds.contains(id)) {
                this.dropped.addAll(this.getGroup(id, this.availableIds, Set.of()));
            }
        }
    }

    private List<String> buildRootOrder() {
        List<String> roots = new ArrayList<>();
        Set<String> baseIds = new HashSet<>();
        int firstFixedIndex = -1;
        int lastFixedIndex = -1;
        for (String id : this.baseSelectedIds) {
            if (!this.availableIds.contains(id) || this.dropped.contains(id) || this.parentByChild.containsKey(id)
                    || !baseIds.add(id)) {
                continue;
            }

            if (this.isFixed(id)) {
                if (firstFixedIndex < 0) {
                    firstFixedIndex = roots.size();
                }

                lastFixedIndex = roots.size();
            }

            roots.add(id);
        }

        List<String> bottomNew = new ArrayList<>();
        List<String> topNew = new ArrayList<>();
        if (this.includeConfiguredPacks) {
            for (String id : this.availableIds) {
                if (this.dropped.contains(id) || this.parentByChild.containsKey(id) || baseIds.contains(id)) {
                    continue;
                }

                if (this.override(id).getPackSelection().type() != PackSelection.Type.ALWAYS_ON) {
                    continue;
                }

                if (this.defaultPosition(id) == Pack.Position.TOP) {
                    topNew.add(id);
                } else {
                    bottomNew.add(id);
                }
            }
        }

        // bottom-edge packs are collected in available order; reversing puts later matches lower in bottom-to-top order
        Collections.reverse(bottomNew);
        // repository order is bottom to top; keep leading/trailing fixed packs outermost so new edge packs sit inside
        int bottomGap = firstFixedIndex == 0 ? 1 : 0;
        int topGap = firstFixedIndex >= 0 && lastFixedIndex == roots.size() - 1 ? lastFixedIndex : roots.size();
        List<String> rootOrder = new ArrayList<>(roots.size() + bottomNew.size() + topNew.size());
        for (int gap = 0; gap <= roots.size(); gap++) {
            if (gap == bottomGap) {
                rootOrder.addAll(bottomNew);
            }

            if (gap == topGap) {
                rootOrder.addAll(topNew);
            }

            if (gap < roots.size()) {
                rootOrder.add(roots.get(gap));
            }
        }

        return rootOrder;
    }

    private void addRoots(List<String> rootOrder) {
        // expand each loader child group once with its parent, skipping dropped packs and ids already included
        for (String id : rootOrder) {
            for (String member : this.getGroup(id, this.availableIds, this.dropped)) {
                if (this.resolvedIds.add(member)) {
                    this.resolved.add(member);
                }
            }
        }
    }

    private void enforcePlacementConstraints() {
        if (!this.hasPlacementConstraints()) {
            return;
        }

        // fixed packs and their groups act as barriers; constraints crossing one are ignored with a warning
        this.fixedIds = this.findFixedIds();
        this.warnIgnoredConstraints();
        int segmentStart = 0;
        for (int i = 0; i < this.resolved.size(); i++) {
            if (this.fixedIds.contains(this.resolved.get(i))) {
                this.enforceSegment(this.resolved.subList(segmentStart, i));
                segmentStart = i + 1;
            }
        }

        this.enforceSegment(this.resolved.subList(segmentStart, this.resolved.size()));
    }

    private boolean hasPlacementConstraints() {
        for (String id : this.resolved) {
            if (!this.anchorIds(id).isEmpty()) {
                return true;
            }
        }

        return false;
    }

    private Set<String> findFixedIds() {
        Set<String> fixedIds = new HashSet<>();
        for (String id : this.resolved) {
            if (this.isFixed(id)) {
                fixedIds.addAll(this.getGroup(id, this.resolved, Set.of()));
            }
        }

        return fixedIds;
    }

    private void warnIgnoredConstraints() {
        for (String subjectId : this.resolved) {
            Optional<PackPlacement.Anchor> anchor = this.anchor(subjectId);
            if (anchor.isEmpty()) {
                continue;
            }

            boolean beforePlacement = anchor.get().before();
            for (String anchorId : this.anchorIds(subjectId)) {
                if (!this.resolvedIds.contains(anchorId)) {
                    continue;
                }

                if (this.isBarrier(subjectId, anchorId) && this.violatesPlacement(this.resolved,
                        subjectId,
                        List.of(anchorId),
                        beforePlacement)) {
                    this.warnings.accept(
                            "Ignoring placement constraint for pack " + subjectId + (beforePlacement ? " before " :
                                    " after ") + anchorId + " across a fixed barrier");
                }
            }
        }
    }

    private boolean isBarrier(String subjectId, String anchorId) {
        if (this.fixedIds.contains(subjectId) || this.fixedIds.contains(anchorId)) {
            return true;
        }

        int subjectIndex = this.resolved.indexOf(subjectId);
        int anchorIndex = this.resolved.indexOf(anchorId);
        for (int i = Math.min(subjectIndex, anchorIndex) + 1; i < Math.max(subjectIndex, anchorIndex); i++) {
            if (this.fixedIds.contains(this.resolved.get(i))) {
                return true;
            }
        }

        return false;
    }

    private void enforceSegment(List<String> segment) {
        if (segment.isEmpty()) {
            return;
        }

        // moving one subject can change another constraint, so repeat passes until stable; a repeated state is a cycle
        Set<List<String>> seenStates = new HashSet<>();
        int maxPasses = segment.size() + 1;
        for (int pass = 0; pass < maxPasses; pass++) {
            List<String> state = List.copyOf(segment);
            if (!seenStates.add(state)) {
                this.warnings.accept("Placement constraints form a cycle for packs " + state);
                return;
            }

            boolean moved = false;
            for (String subjectId : state) {
                Optional<PackPlacement.Anchor> anchor = this.anchor(subjectId);
                if (anchor.isEmpty()) {
                    continue;
                }

                List<String> anchorIds = this.filterPresentAnchors(this.anchorIds(subjectId), segment);
                if (anchorIds.isEmpty()) {
                    continue;
                }

                if (this.violatesPlacement(segment, subjectId, anchorIds, anchor.get().before())) {
                    if (this.moveAdjacent(segment, subjectId, anchorIds, anchor.get().before())) {
                        moved = true;
                    } else {
                        this.warnings.accept("Unable to enforce placement constraint for pack " + subjectId);
                    }
                }
            }

            if (!moved) {
                return;
            }
        }

        this.warnings.accept("Placement constraints did not converge for packs " + segment);
    }

    private List<String> filterPresentAnchors(List<String> anchorIds, List<String> segment) {
        List<String> filtered = new ArrayList<>();
        for (String anchorId : anchorIds) {
            if (segment.contains(anchorId)) {
                filtered.add(anchorId);
            }
        }

        return filtered;
    }

    private boolean violatesPlacement(List<String> list, String subjectId, List<String> anchorIds, boolean beforePlacement) {
        // UI "before" places the subject after its anchor in bottom-to-top repository order; "after" is the reverse
        int subjectIndex = list.indexOf(subjectId);
        if (subjectIndex < 0) {
            return false;
        }

        for (String anchorId : anchorIds) {
            int anchorIndex = list.indexOf(anchorId);
            if (anchorIndex < 0) {
                continue;
            }

            if (beforePlacement ? anchorIndex > subjectIndex : anchorIndex < subjectIndex) {
                return true;
            }
        }

        return false;
    }

    private boolean moveAdjacent(List<String> segment, String subjectId, List<String> anchors, boolean afterAnchor) {
        List<String> subjectGroup = this.getGroup(subjectId, segment, Set.of());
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

        if (this.getGroup(extremeAnchor, segment, Set.of()).contains(subjectId)) {
            return false;
        }

        segment.removeAll(subjectGroup);
        List<String> anchorGroup = this.getGroup(extremeAnchor, segment, Set.of());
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

    private Optional<PackPlacement.Anchor> anchor(String id) {
        return this.override(id).placement().flatMap(PackPlacement::anchor);
    }

    private List<String> anchorIds(String subjectId) {
        Optional<PackPlacement.Anchor> anchor = this.anchor(subjectId);
        if (anchor.isEmpty()) {
            return List.of();
        }

        List<String> anchorIds = new ArrayList<>();
        for (String candidateId : this.sortedAvailableIds) {
            if (!candidateId.equals(subjectId) && anchor.get().matches(candidateId)) {
                anchorIds.add(candidateId);
            }
        }

        return anchorIds;
    }

    private Pack.Position defaultPosition(String id) {
        return this.override(id).defaultPosition().orElse(this.availablePacks.get(id).getDefaultPosition());
    }

    private boolean isFixed(String id) {
        return this.override(id).fixedPosition().orElse(this.availablePacks.get(id).isFixedPosition());
    }

    private ResolvedPackOverride override(String id) {
        return this.overrides.computeIfAbsent(id, this.config::resolveOverride);
    }

    private List<String> getGroup(String id, Collection<String> present, Set<String> excluded) {
        List<String> group = new ArrayList<>();
        this.collectGroup(id, group, present, excluded);
        return group;
    }

    private void collectGroup(String id, List<String> group, Collection<String> present, Set<String> excluded) {
        if (!present.contains(id) || excluded.contains(id) || group.contains(id)) {
            return;
        }

        group.add(id);
        for (String child : this.children.getOrDefault(id, List.of())) {
            this.collectGroup(child, group, present, excluded);
        }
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
