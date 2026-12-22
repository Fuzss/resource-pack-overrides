package fuzs.resourcepackoverrides.common.server.packs.repository;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public final class PackSelectionResolverSelfCheck {

    private PackSelectionResolverSelfCheck() {
        // NO-OP
    }

    public static void main(String[] args) {
        checkBaseOrder();
        checkSelectionModes();
        checkAlwaysOffDrops();
        checkAlwaysOnBasePosition();
        checkAlwaysOnInsertion();
        checkFixedAnchors();
        checkChildren();
        checkMissingAndDuplicateIds();
        checkRecoverySuppression();
        System.out.println("PackSelectionResolver self-check passed");
    }

    private static void checkBaseOrder() {
        List<String> result = resolve(List.of("vanilla", "a", "b", "c", "d"),
                List.of("vanilla", "c", "a"),
                Map.of(),
                Map.of(),
                true);
        check(result.equals(List.of("vanilla", "c", "a")),
                "the base selection order is preserved without appending configured defaults");
        check(!result.contains("b") && !result.contains("d"),
                "packs that happen to be listed in defaults are not added by a normal rebuild");
    }

    private static void checkSelectionModes() {
        Map<String, PackSelectionResolver.PackRule> rules = Map.of("a",
                new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, true, false),
                "b",
                new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.EDITABLE, false, false),
                "c",
                new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, false, false),
                "e",
                new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_OFF, false, false));
        List<String> result = resolve(List.of("vanilla", "a", "b", "c", "d", "e"),
                List.of("vanilla", "b"),
                rules,
                Map.of(),
                true);
        check(result.equals(List.of("c", "vanilla", "b", "a")),
                "editable packs keep their base position and always-on packs are inserted top or bottom");
        check(!result.contains("d") && !result.contains("e"),
                "unlisted editable packs are not selected and always-off packs are dropped");
    }

    private static void checkAlwaysOffDrops() {
        List<String> result = resolve(List.of("vanilla", "a", "b"),
                List.of("vanilla", "a"),
                Map.of("a", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_OFF, false, false)),
                Map.of(),
                true);
        check(result.equals(List.of("vanilla")),
                "an always-off pack is dropped from the base selection");
    }

    private static void checkAlwaysOnBasePosition() {
        List<String> result = resolve(List.of("vanilla", "a", "b"),
                List.of("vanilla", "a", "b"),
                Map.of("a", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, true, false)),
                Map.of(),
                true);
        check(result.equals(List.of("vanilla", "a", "b")),
                "an always-on pack already in the base keeps its base position");
    }

    private static void checkAlwaysOnInsertion() {
        List<String> topResult = resolve(List.of("a"),
                List.of(),
                Map.of("a", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, true, false)),
                Map.of(),
                true);
        check(topResult.equals(List.of("a")), "an always-on top pack is inserted at the high-priority end");
        List<String> bottomResult = resolve(List.of("vanilla", "a"),
                List.of("vanilla"),
                Map.of("a", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, false, false)),
                Map.of(),
                true);
        check(bottomResult.equals(List.of("a", "vanilla")),
                "an always-on bottom pack is inserted at the low-priority end");
    }

    private static void checkFixedAnchors() {
        List<String> result = resolve(List.of("x", "a", "y", "f", "b", "c"),
                List.of("x", "a", "y", "f", "b"),
                Map.of("f", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.EDITABLE, false, true)),
                Map.of(),
                true);
        check(result.equals(List.of("x", "a", "y", "f", "b")),
                "base order is preserved around a fixed anchor without configured defaults");

        result = resolve(List.of("a", "f", "b", "x"),
                List.of("a", "f", "b"),
                Map.of("f", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.EDITABLE, false, true),
                        "x", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, true, false)),
                Map.of(),
                true);
        check(result.equals(List.of("a", "f", "b", "x")),
                "a new always-on top pack is added in the top edge segment above the anchor");

        result = resolve(List.of("a", "f", "x"),
                List.of("a", "f"),
                Map.of("f", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.EDITABLE, false, true),
                        "x", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, true, false)),
                Map.of(),
                true);
        check(result.equals(List.of("a", "x", "f")),
                "a fixed top-edge anchor keeps new always-on top packs below it");

        result = resolve(List.of("f", "a", "x"),
                List.of("f", "a"),
                Map.of("f", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.EDITABLE, false, true),
                        "x", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, false, false)),
                Map.of(),
                true);
        check(result.equals(List.of("f", "x", "a")),
                "a fixed bottom-edge anchor keeps new always-on bottom packs above it");

        result = resolve(List.of("a", "f", "b", "x"),
                List.of("a", "f", "b"),
                Map.of("f", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.EDITABLE, false, true),
                        "x", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, false, false)),
                Map.of(),
                true);
        check(result.equals(List.of("x", "a", "f", "b")),
                "a new always-on bottom pack is added in the bottom edge segment below the anchor");

        result = resolve(List.of("a", "f1", "f2", "x"),
                List.of("a", "f1", "f2"),
                Map.of("f1", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.EDITABLE, false, true),
                        "f2", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.EDITABLE, false, true),
                        "x", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, true, false)),
                Map.of(),
                true);
        check(result.equals(List.of("a", "f1", "x", "f2")),
                "a new always-on top pack chooses the segment inside a fixed top-edge barrier");

        Map<String, List<String>> children = Map.of("parent", List.of("child1", "child2"));
        result = resolve(List.of("parent", "child1", "child2", "other"),
                List.of("parent", "child1", "child2", "other"),
                Map.of("parent", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.EDITABLE, false, true)),
                children,
                true);
        check(result.equals(List.of("parent", "child1", "child2", "other")),
                "a fixed anchor keeps its children adjacent");
    }

    private static void checkChildren() {
        Map<String, List<String>> children = Map.of("parent", List.of("child1", "child2"));
        List<String> available = List.of("parent", "child1", "child2", "other");
        List<String> result = resolve(available,
                List.of("parent", "child1", "child2", "other"),
                Map.of(),
                children,
                true);
        check(result.equals(List.of("parent", "child1", "child2", "other")),
                "children follow their parent in the base selection");

        result = resolve(available,
                List.of("parent", "child1", "child2", "other"),
                Map.of("parent",
                        new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_OFF, false, false)),
                children,
                true);
        check(result.equals(List.of("other")), "dropping an always-off parent also drops its children");

        result = resolve(available,
                List.of("parent", "child1", "child2", "other"),
                Map.of("child1",
                        new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_OFF, false, false)),
                children,
                true);
        check(result.equals(List.of("parent", "child2", "other")),
                "an always-off child is dropped while its siblings stay adjacent to the parent");

        result = resolve(available, List.of("child1", "other"), Map.of(), children, true);
        check(result.equals(List.of("other")), "a child id in the base selection is ignored without its parent");

        result = resolve(available,
                List.of("other"),
                Map.of("parent", new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, true, false)),
                children,
                true);
        check(result.equals(List.of("other", "parent", "child1", "child2")),
                "an inserted always-on parent carries its children");
    }

    private static void checkMissingAndDuplicateIds() {
        List<String> result = resolve(List.of("a", "b"),
                List.of("missing", "a", "a", "b", "b"),
                Map.of(),
                Map.of(),
                true);
        check(result.equals(List.of("a", "b")),
                "missing ids are ignored and duplicate ids are deduped preserving first occurrence");
    }

    private static void checkRecoverySuppression() {
        Map<String, PackSelectionResolver.PackRule> rules = Map.of("a",
                new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_ON, true, false),
                "b",
                new PackSelectionResolver.PackRule(PackSelectionResolver.Selection.ALWAYS_OFF, false, false));
        List<String> result = resolve(List.of("vanilla", "a", "b"),
                List.of("vanilla", "b"),
                rules,
                Map.of(),
                false);
        check(result.equals(List.of("vanilla")),
                "suppressed configured packs skip always-on additions but still drop always-off packs");

        result = resolve(List.of("vanilla", "a", "b"),
                List.of("vanilla", "a"),
                rules,
                Map.of(),
                false);
        check(result.equals(List.of("vanilla", "a")),
                "suppressed configured packs keep the base selection untouched");

        result = resolve(List.of("vanilla", "a", "b"),
                List.of("vanilla"),
                rules,
                Map.of(),
                false);
        check(result.equals(List.of("vanilla")), "suppression skips new always-on packs");

        result = resolve(List.of("vanilla", "a", "b"),
                List.of("vanilla"),
                rules,
                Map.of(),
                true);
        check(result.equals(List.of("vanilla", "a")), "without suppression the always-on pack is added");
    }

    private static List<String> resolve(Collection<String> availableIds, List<String> baseSelectedIds,
            Map<String, PackSelectionResolver.PackRule> rules, Map<String, List<String>> children,
            boolean includeConfiguredPacks) {
        return PackSelectionResolver.resolve(availableIds,
                baseSelectedIds,
                rules,
                children,
                includeConfiguredPacks);
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
