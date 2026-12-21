package fuzs.resourcepackoverrides.common.server.packs.repository;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class PackSelectionResolverSelfCheck {

    private PackSelectionResolverSelfCheck() {
        // NO-OP
    }

    public static void main(String[] args) {
        checkDefaultBlockOrder();
        checkSelectionModes();
        checkAlwaysOffDropsAndWarns();
        checkAlwaysOnBasePosition();
        checkAlwaysOnInsertion();
        checkChildren();
        checkMissingAndDuplicateIds();
        checkRecoverySuppression();
        System.out.println("PackSelectionResolver self-check passed");
    }

    private static void checkDefaultBlockOrder() {
        List<String> result = resolve(List.of("vanilla", "a", "b", "c", "d"),
                List.of("vanilla", "c", "a"),
                List.of("a", "b"),
                Map.of(),
                Map.of(),
                true);
        check(result.equals(List.of("vanilla", "c", "b", "a")),
                "the default block is appended in reverse UI order after the unlisted base");
        List<String> uiOrder = new ArrayList<>(result);
        Collections.reverse(uiOrder);
        check(uiOrder.equals(List.of("a", "b", "c", "vanilla")),
                "the UI shows the configured default order at the top and unlisted packs below");
    }

    private static void checkSelectionModes() {
        Map<String, PackSelectionResolver.PackRule> rules = Map.of("a",
                new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, true),
                "b",
                new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.EDITABLE, false),
                "c",
                new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, false),
                "e",
                new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_OFF, false));
        List<String> result = resolve(List.of("vanilla", "a", "b", "c", "d", "e"),
                List.of("vanilla", "b"),
                List.of("d"),
                rules,
                Map.of(),
                true);
        check(result.equals(List.of("c", "vanilla", "b", "a", "d")),
                "editable packs keep their base position, always-on packs are inserted top or bottom, and the default block is appended");
        check(!result.contains("e"), "always-off packs are dropped from the selection");
    }

    private static void checkAlwaysOffDropsAndWarns() {
        List<String> warnings = new ArrayList<>();
        List<String> result = PackSelectionResolver.resolve(List.of("vanilla", "a", "b"),
                List.of("vanilla", "a"),
                List.of("a", "b"),
                Map.of("a", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_OFF, false)),
                Map.of(),
                true,
                warnings::add);
        check(result.equals(List.of("vanilla", "b")),
                "an always-off pack is dropped from the base selection and the default block");
        check(warnings.size() == 1 && warnings.getFirst().contains("a"),
                "a default_packs entry conflicting with always off logs one warning");
    }

    private static void checkAlwaysOnBasePosition() {
        List<String> result = resolve(List.of("vanilla", "a", "b"),
                List.of("vanilla", "a", "b"),
                List.of(),
                Map.of("a", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, true)),
                Map.of(),
                true);
        check(result.equals(List.of("vanilla", "a", "b")),
                "an always-on pack already in the unlisted base keeps its base position");
    }

    private static void checkAlwaysOnInsertion() {
        List<String> topResult = resolve(List.of("a"),
                List.of(),
                List.of(),
                Map.of("a", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, true)),
                Map.of(),
                true);
        check(topResult.equals(List.of("a")), "an always-on top pack is inserted at the high-priority end");
        List<String> bottomResult = resolve(List.of("vanilla", "a"),
                List.of("vanilla"),
                List.of(),
                Map.of("a", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, false)),
                Map.of(),
                true);
        check(bottomResult.equals(List.of("a", "vanilla")),
                "an always-on bottom pack is inserted at the low-priority end");
    }

    private static void checkChildren() {
        Map<String, List<String>> children = Map.of("parent", List.of("child1", "child2"));
        List<String> available = List.of("parent", "child1", "child2", "other");
        List<String> result = resolve(available,
                List.of("parent", "child1", "child2", "other"),
                List.of(),
                Map.of(),
                children,
                true);
        check(result.equals(List.of("parent", "child1", "child2", "other")),
                "children follow their parent in the unlisted base");

        result = resolve(available,
                List.of("parent", "child1", "child2", "other"),
                List.of("parent"),
                Map.of(),
                children,
                true);
        check(result.equals(List.of("other", "parent", "child1", "child2")),
                "a listed parent moves to the default block with its children adjacent");

        result = resolve(available,
                List.of("parent", "child1", "child2", "other"),
                List.of(),
                Map.of("parent",
                        new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_OFF, false)),
                children,
                true);
        check(result.equals(List.of("other")), "dropping an always-off parent also drops its children");

        result = resolve(available,
                List.of("parent", "child1", "child2", "other"),
                List.of(),
                Map.of("child1",
                        new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_OFF, false)),
                children,
                true);
        check(result.equals(List.of("parent", "child2", "other")),
                "an always-off child is dropped while its siblings stay adjacent to the parent");

        result = resolve(available, List.of("other"), List.of("child1"), Map.of(), children, true);
        check(result.equals(List.of("other")),
                "a child id in default_packs is ignored as a standalone entry");

        result = resolve(available, List.of("child1", "other"), List.of(), Map.of(), children, true);
        check(result.equals(List.of("other")), "a child id in the base selection is ignored without its parent");

        result = resolve(available,
                List.of("other"),
                List.of(),
                Map.of("parent", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, true)),
                children,
                true);
        check(result.equals(List.of("other", "parent", "child1", "child2")),
                "an inserted always-on parent carries its children");
    }

    private static void checkMissingAndDuplicateIds() {
        List<String> result = resolve(List.of("a", "b"),
                List.of("missing", "a", "a"),
                List.of("missing2", "b", "b"),
                Map.of(),
                Map.of(),
                true);
        check(result.equals(List.of("a", "b")),
                "missing ids are ignored and duplicate ids are deduped preserving first occurrence");
    }

    private static void checkRecoverySuppression() {
        Map<String, PackSelectionResolver.PackRule> rules = Map.of("a",
                new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, true),
                "b",
                new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_OFF, false));
        List<String> result = resolve(List.of("vanilla", "a", "b"),
                List.of("vanilla", "b"),
                List.of("a"),
                rules,
                Map.of(),
                false);
        check(result.equals(List.of("vanilla")),
                "suppressed configured packs skip defaults and always-on additions but still drop always-off packs");

        result = resolve(List.of("vanilla", "a", "b"),
                List.of("vanilla", "a"),
                List.of("a"),
                rules,
                Map.of(),
                false);
        check(result.equals(List.of("vanilla", "a")),
                "suppressed configured packs keep the base selection untouched");

        result = resolve(List.of("vanilla", "a", "b"),
                List.of("vanilla"),
                List.of("a"),
                rules,
                Map.of(),
                true);
        check(result.equals(List.of("vanilla", "a")), "without suppression the always-on pack is added");
    }

    private static List<String> resolve(Collection<String> availableIds, List<String> baseSelectedIds,
            List<String> defaultPackIds, Map<String, PackSelectionResolver.PackRule> rules,
            Map<String, List<String>> children, boolean includeConfiguredPacks) {
        return PackSelectionResolver.resolve(availableIds,
                baseSelectedIds,
                defaultPackIds,
                rules,
                children,
                includeConfiguredPacks,
                message -> {
                });
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
