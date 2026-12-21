package fuzs.resourcepackoverrides.common.server.packs.repository;

import java.util.*;
import java.util.function.Consumer;

public final class PackSelectionResolver {

    private PackSelectionResolver() {
        // NO-OP
    }

    public static List<String> resolve(Collection<String> availableIds, List<String> baseSelectedIds, List<String> defaultPackIds, Map<String, PackRule> rules, Map<String, List<String>> children, boolean includeConfiguredPacks, Consumer<String> warningConsumer) {
        Set<String> available = new LinkedHashSet<>(availableIds);
        Map<String, String> parentByChild = new HashMap<>();
        for (Map.Entry<String, List<String>> entry : children.entrySet()) {
            for (String child : entry.getValue()) {
                parentByChild.put(child, entry.getKey());
            }
        }

        Set<String> dropped = new HashSet<>();
        for (String id : available) {
            PackRule rule = rules.getOrDefault(id, PackRule.DEFAULT);
            if (rule.selection() == Selection.ALWAYS_OFF) {
                dropped.addAll(getGroup(id, children, available, Set.of()));
            }
        }

        List<String> unlisted = new ArrayList<>();
        Set<String> unlistedIds = new HashSet<>();
        for (String id : baseSelectedIds) {
            if (!available.contains(id) || dropped.contains(id) || parentByChild.containsKey(id)
                    || !unlistedIds.add(id)) {
                continue;
            }

            unlisted.add(id);
        }

        List<String> listed = new ArrayList<>();
        Set<String> listedIds = new HashSet<>();
        if (includeConfiguredPacks) {
            Set<String> seenDefaultIds = new HashSet<>();
            for (String id : defaultPackIds) {
                if (!available.contains(id) || parentByChild.containsKey(id) || !seenDefaultIds.add(id)) {
                    continue;
                }

                PackRule rule = rules.getOrDefault(id, PackRule.DEFAULT);
                if (rule.selection() == Selection.ALWAYS_OFF) {
                    warningConsumer.accept("Pack " + id
                            + " is configured as always off and in default_packs; ignoring default_packs entry");
                    continue;
                }

                listed.add(id);
                listedIds.add(id);
            }

            for (String id : listed) {
                unlisted.removeAll(getGroup(id, children, available, dropped));
            }
        }

        List<String> resolved = new ArrayList<>();
        Set<String> resolvedIds = new HashSet<>();
        for (String id : unlisted) {
            addGroup(resolved, resolvedIds, id, children, available, dropped);
        }

        if (includeConfiguredPacks) {
            for (String id : available) {
                if (dropped.contains(id) || parentByChild.containsKey(id) || listedIds.contains(id)
                        || resolvedIds.contains(id)) {
                    continue;
                }

                PackRule rule = rules.getOrDefault(id, PackRule.DEFAULT);
                if (rule.selection() != Selection.ALWAYS_ON) {
                    continue;
                }

                List<String> group = getGroup(id, children, available, dropped);
                group.removeIf((String member) -> !resolvedIds.add(member));
                if (rule.top()) {
                    resolved.addAll(group);
                } else {
                    resolved.addAll(0, group);
                }
            }
        }

        if (includeConfiguredPacks) {
            for (int i = listed.size() - 1; i >= 0; i--) {
                addGroup(resolved, resolvedIds, listed.get(i), children, available, dropped);
            }
        }

        return List.copyOf(resolved);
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

    public enum Selection {
        ALWAYS_ON,
        ALWAYS_OFF,
        EDITABLE
    }

    public record PackRule(Selection selection, boolean top) {
        public static final PackRule DEFAULT = new PackRule(Selection.EDITABLE, false);
    }
}
