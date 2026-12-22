package fuzs.resourcepackoverrides.common.server.packs.repository;

import java.util.*;

public final class PackSelectionResolver {

    private PackSelectionResolver() {
        // NO-OP
    }

    public static List<String> resolve(Collection<String> availableIds, List<String> baseSelectedIds, Map<String, PackRule> rules, Map<String, List<String>> children, boolean includeConfiguredPacks) {
        Set<String> available = new LinkedHashSet<>(availableIds);
        Map<String, String> parentByChild = mapParentByChild(children);
        Set<String> dropped = findDroppedPacks(available, rules, children);

        List<String> anchors = new ArrayList<>();
        Set<String> baseIds = new HashSet<>();
        List<Segment> segments = buildSegments(baseSelectedIds, available, dropped, parentByChild, rules, anchors,
                baseIds);

        if (includeConfiguredPacks) {
            assignAlwaysOnPacks(available, rules, dropped, parentByChild, anchors, baseIds, segments);
        }

        List<String> resolved = new ArrayList<>();
        Set<String> resolvedIds = new HashSet<>();
        for (int i = 0; i < segments.size(); i++) {
            if (i > 0) {
                addGroup(resolved, resolvedIds, anchors.get(i - 1), children, available, dropped);
            }

            resolveSegment(segments.get(i), resolved, resolvedIds, children, available, dropped);
        }

        return List.copyOf(resolved);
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

    private static Set<String> findDroppedPacks(Set<String> available, Map<String, PackRule> rules, Map<String, List<String>> children) {
        Set<String> dropped = new HashSet<>();
        for (String id : available) {
            PackRule rule = rules.getOrDefault(id, PackRule.DEFAULT);
            if (rule.selection() == Selection.ALWAYS_OFF) {
                dropped.addAll(getGroup(id, children, available, Set.of()));
            }
        }

        return dropped;
    }

    private static List<Segment> buildSegments(List<String> baseSelectedIds, Set<String> available, Set<String> dropped, Map<String, String> parentByChild, Map<String, PackRule> rules, List<String> anchors, Set<String> baseIds) {
        List<Segment> segments = new ArrayList<>();
        segments.add(new Segment());
        for (String id : baseSelectedIds) {
            if (!available.contains(id) || dropped.contains(id) || parentByChild.containsKey(id)
                    || !baseIds.add(id)) {
                continue;
            }

            PackRule rule = rules.getOrDefault(id, PackRule.DEFAULT);
            if (rule.fixed()) {
                anchors.add(id);
                segments.add(new Segment());
            } else {
                segments.getLast().base.add(id);
            }
        }

        return segments;
    }

    private static void assignAlwaysOnPacks(Set<String> available, Map<String, PackRule> rules, Set<String> dropped, Map<String, String> parentByChild, List<String> anchors, Set<String> baseIds, List<Segment> segments) {
        int topEdgeSegment = segments.size() - 1;
        if (!anchors.isEmpty() && segments.get(topEdgeSegment).base.isEmpty()) {
            topEdgeSegment--;
        }

        int bottomEdgeSegment = 0;
        if (!anchors.isEmpty() && segments.get(bottomEdgeSegment).base.isEmpty()) {
            bottomEdgeSegment++;
        }

        for (String id : available) {
            if (dropped.contains(id) || parentByChild.containsKey(id) || baseIds.contains(id)) {
                continue;
            }

            PackRule rule = rules.getOrDefault(id, PackRule.DEFAULT);
            if (rule.selection() != Selection.ALWAYS_ON) {
                continue;
            }

            if (rule.top()) {
                segments.get(topEdgeSegment).topNew.add(id);
            } else {
                segments.get(bottomEdgeSegment).bottomNew.add(id);
            }
        }
    }

    private static void resolveSegment(Segment segment, List<String> resolved, Set<String> resolvedIds, Map<String, List<String>> children, Set<String> available, Set<String> dropped) {
        List<String> segmentOutput = new ArrayList<>();
        for (String id : segment.bottomNew) {
            List<String> group = getGroup(id, children, available, dropped);
            group.removeIf((String member) -> !resolvedIds.add(member));
            segmentOutput.addAll(0, group);
        }

        for (String id : segment.base) {
            addGroup(segmentOutput, resolvedIds, id, children, available, dropped);
        }

        for (String id : segment.topNew) {
            addGroup(segmentOutput, resolvedIds, id, children, available, dropped);
        }

        resolved.addAll(segmentOutput);
    }

    private static void addGroup(List<String> target, Set<String> included, String id, Map<String, List<String>> children, Set<String> available, Set<String> excluded) {
        for (String member : getGroup(id, children, available, excluded)) {
            if (included.add(member)) {
                target.add(member);
            }
        }
    }

    private static List<String> getGroup(String id, Map<String, List<String>> children, Set<String> available, Set<String> excluded) {
        List<String> group = new ArrayList<>();
        collectGroup(id, group, children, available, excluded);
        return group;
    }

    private static void collectGroup(String id, List<String> group, Map<String, List<String>> children, Set<String> available, Set<String> excluded) {
        if (!available.contains(id) || excluded.contains(id) || group.contains(id)) {
            return;
        }

        group.add(id);
        for (String child : children.getOrDefault(id, List.of())) {
            collectGroup(child, group, children, available, excluded);
        }
    }

    private static final class Segment {
        private final List<String> base = new ArrayList<>();
        private final List<String> topNew = new ArrayList<>();
        private final List<String> bottomNew = new ArrayList<>();
    }

    public enum Selection {
        ALWAYS_ON,
        ALWAYS_OFF,
        EDITABLE
    }

    public record PackRule(Selection selection, boolean top, boolean fixed) {
        public static final PackRule DEFAULT = new PackRule(Selection.EDITABLE, false, false);
    }
}
