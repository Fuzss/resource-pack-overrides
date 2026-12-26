package fuzs.resourcepackoverrides.common.server.packs.repository;

import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.config.PackOverridesConfig;
import fuzs.resourcepackoverrides.common.config.override.PackOverride;
import fuzs.resourcepackoverrides.common.config.override.PackOverrideEntry;
import fuzs.resourcepackoverrides.common.config.override.ResolvedPackOverride;
import fuzs.resourcepackoverrides.common.config.pack.PackFilter;
import fuzs.resourcepackoverrides.common.config.pack.PackPlacement;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.KnownPack;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.appender.AbstractAppender;
import org.apache.logging.log4j.core.config.Property;
import org.apache.logging.log4j.core.layout.PatternLayout;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class PackSelectionResolverTest {

    private static final Pack.ResourcesSupplier EMPTY_RESOURCES = new Pack.ResourcesSupplier() {
        @Override
        public PackMetadataResources openMetadata(PackLocationInfo location) {
            return null;
        }

        @Override
        public Stream<PackResources> openResources(PackLocationInfo location, Pack.Metadata metadata) {
            return Stream.empty();
        }
    };

    @Test
    void baseOrder() {
        String vanilla = Identifier.withDefaultNamespace("vanilla").getPath();
        List<Pack> available = packs(vanilla, "a", "b", "c", "d");
        List<String> result = resolve(available, select(available, vanilla, "c", "a"), config(), Map.of(), true);
        assertEquals(List.of(vanilla, "c", "a"),
                result,
                "the base selection order is preserved without appending configured defaults");
        assertFalse(result.contains("b") || result.contains("d"),
                "packs that happen to be listed in defaults are not added by a normal rebuild");
    }

    @Test
    void selectionModes() {
        List<Pack> available = List.of(pack("vanilla"),
                pack("a", Pack.Position.TOP, false),
                pack("b"),
                pack("c"),
                pack("d"),
                pack("e"));
        PackOverridesConfig config = config(entry("a", override(PackSelection.AlwaysOn.DEFAULT, null)),
                entry("c", override(PackSelection.AlwaysOn.DEFAULT, null)),
                entry("e", override(PackSelection.Disabled.DEFAULT, null)));
        List<String> result = resolve(available, select(available, "vanilla", "b"), config, Map.of(), true);
        assertEquals(List.of("c", "vanilla", "b", "a"),
                result,
                "editable packs keep their base position and always-on packs are inserted top or bottom");
        assertFalse(result.contains("d") || result.contains("e"),
                "unlisted editable packs are not selected and always-off packs are dropped");
    }

    @Test
    void alwaysOffDrops() {
        List<Pack> available = packs("vanilla", "a", "b");
        PackOverridesConfig config = config(entry("a", override(PackSelection.Disabled.DEFAULT, null)));
        List<String> result = resolve(available, select(available, "vanilla", "a"), config, Map.of(), true);
        assertEquals(List.of("vanilla"), result, "an always-off pack is dropped from the base selection");
    }

    @Test
    void alwaysOnBasePosition() {
        List<Pack> available = List.of(pack("vanilla"), pack("a", Pack.Position.TOP, false), pack("b"));
        PackOverridesConfig config = config(entry("a", override(PackSelection.AlwaysOn.DEFAULT, null)));
        List<String> result = resolve(available, select(available, "vanilla", "a", "b"), config, Map.of(), true);
        assertEquals(List.of("vanilla", "a", "b"),
                result,
                "an always-on pack already in the base keeps its base position");
    }

    @Test
    void alwaysOnInsertion() {
        List<Pack> topAvailable = List.of(pack("a", Pack.Position.TOP, false));
        List<String> topResult = resolve(topAvailable,
                List.of(),
                config(entry("a", override(PackSelection.AlwaysOn.DEFAULT, null))),
                Map.of(),
                true);
        assertEquals(List.of("a"), topResult, "an always-on top pack is inserted at the high-priority end");

        List<Pack> bottomAvailable = List.of(pack("vanilla"), pack("a"));
        List<String> bottomResult = resolve(bottomAvailable,
                select(bottomAvailable, "vanilla"),
                config(entry("a", override(PackSelection.AlwaysOn.DEFAULT, null))),
                Map.of(),
                true);
        assertEquals(List.of("a", "vanilla"),
                bottomResult,
                "an always-on bottom pack is inserted at the low-priority end");
    }

    @Test
    void fixedAnchors() {
        List<Pack> available = List.of(pack("x"), pack("a"), pack("y"), fixed("f"), pack("b"), pack("c"));
        List<String> result = resolve(available, select(available, "x", "a", "y", "f", "b"), config(), Map.of(), true);
        assertEquals(List.of("x", "a", "y", "f", "b"),
                result,
                "base order is preserved around a fixed anchor without configured defaults");

        available = List.of(pack("a"), fixed("f"), pack("b"), pack("x", Pack.Position.TOP, false));
        result = resolve(available,
                select(available, "a", "f", "b"),
                config(entry("x", override(PackSelection.AlwaysOn.DEFAULT, null))),
                Map.of(),
                true);
        assertEquals(List.of("a", "f", "b", "x"),
                result,
                "a new always-on top pack is added above a fixed anchor");

        available = List.of(pack("a"), fixed("f"), pack("x", Pack.Position.TOP, false));
        result = resolve(available,
                select(available, "a", "f"),
                config(entry("x", override(PackSelection.AlwaysOn.DEFAULT, null))),
                Map.of(),
                true);
        assertEquals(List.of("a", "x", "f"), result, "a fixed top-edge anchor keeps new always-on top packs below it");

        available = List.of(fixed("f"), pack("a"), pack("x"));
        result = resolve(available,
                select(available, "f", "a"),
                config(entry("x", override(PackSelection.AlwaysOn.DEFAULT, null))),
                Map.of(),
                true);
        assertEquals(List.of("f", "x", "a"),
                result,
                "a fixed bottom-edge anchor keeps new always-on bottom packs above it");

        available = List.of(pack("a"), fixed("f"), pack("b"), pack("x"));
        result = resolve(available,
                select(available, "a", "f", "b"),
                config(entry("x", override(PackSelection.AlwaysOn.DEFAULT, null))),
                Map.of(),
                true);
        assertEquals(List.of("x", "a", "f", "b"),
                result,
                "a new always-on bottom pack is added below the anchor");

        available = List.of(pack("a"), fixed("f1"), fixed("f2"), pack("x", Pack.Position.TOP, false));
        result = resolve(available,
                select(available, "a", "f1", "f2"),
                config(entry("x", override(PackSelection.AlwaysOn.DEFAULT, null))),
                Map.of(),
                true);
        assertEquals(List.of("a", "f1", "x", "f2"),
                result,
                "a new always-on top pack chooses the segment inside a fixed top-edge barrier");

        available = List.of(fixed("f1"), fixed("f2"), pack("x"));
        result = resolve(available,
                select(available, "f1", "f2"),
                config(entry("x", override(PackSelection.AlwaysOn.DEFAULT, null))),
                Map.of(),
                true);
        assertEquals(List.of("f1", "x", "f2"),
                result,
                "a new always-on bottom pack chooses the segment inside a fixed bottom-edge barrier");

        Map<String, List<String>> children = Map.of("parent", List.of("child1", "child2"));
        available = List.of(fixed("parent"), pack("child1"), pack("child2"), pack("other"));
        result = resolve(available,
                select(available, "parent", "child1", "child2", "other"),
                config(),
                children,
                true);
        assertEquals(List.of("parent", "child1", "child2", "other"),
                result,
                "a fixed anchor keeps its children adjacent");
    }

    @Test
    void children() {
        Map<String, List<String>> children = Map.of("parent", List.of("child1", "child2"));
        List<Pack> available = List.of(pack("parent"), pack("child1"), pack("child2"), pack("other"));
        List<String> result = resolve(available,
                select(available, "parent", "child1", "child2", "other"),
                config(),
                children,
                true);
        assertEquals(List.of("parent", "child1", "child2", "other"),
                result,
                "children follow their parent in the base selection");

        result = resolve(available,
                select(available, "parent", "child1", "child2", "other"),
                config(entry("parent", override(PackSelection.Disabled.DEFAULT, null))),
                children,
                true);
        assertEquals(List.of("other"), result, "dropping an always-off parent also drops its children");

        result = resolve(available,
                select(available, "parent", "child1", "child2", "other"),
                config(entry("child1", override(PackSelection.Disabled.DEFAULT, null))),
                children,
                true);
        assertEquals(List.of("parent", "child2", "other"),
                result,
                "an always-off child is dropped while its siblings stay adjacent to the parent");

        result = resolve(available, select(available, "child1", "other"), config(), children, true);
        assertEquals(List.of("other"), result, "a child id in the base selection is ignored without its parent");

        List<Pack> topParentAvailable = List.of(pack("parent", Pack.Position.TOP, false),
                pack("child1"),
                pack("child2"),
                pack("other"));
        result = resolve(topParentAvailable,
                select(topParentAvailable, "other"),
                config(entry("parent", override(PackSelection.AlwaysOn.DEFAULT, null))),
                children,
                true);
        assertEquals(List.of("other", "parent", "child1", "child2"),
                result,
                "an inserted always-on parent carries its children");
    }

    @Test
    void missingAndDuplicateIds() {
        List<Pack> available = packs("a", "b");
        Pack a = available.get(0);
        Pack b = available.get(1);
        List<String> result = resolve(available, List.of(pack("missing"), a, a, b, b), config(), Map.of(), true);
        assertEquals(List.of("a", "b"),
                result,
                "missing ids are ignored and duplicate ids are deduped preserving first occurrence");
    }

    @Test
    void recoverySuppression() {
        List<Pack> available = List.of(pack("vanilla"), pack("a", Pack.Position.TOP, false), pack("b"));
        PackOverridesConfig config = config(entry("a", override(PackSelection.AlwaysOn.DEFAULT, null)),
                entry("b", override(PackSelection.Disabled.DEFAULT, null)));
        List<String> result = resolve(available,
                select(available, "vanilla", "b"),
                config,
                Map.of(),
                false);
        assertEquals(List.of("vanilla"),
                result,
                "suppressed configured packs skip always-on additions but still drop always-off packs");

        result = resolve(available, select(available, "vanilla", "a"), config, Map.of(), false);
        assertEquals(List.of("vanilla", "a"), result, "suppressed configured packs keep the base selection untouched");

        result = resolve(available, select(available, "vanilla"), config, Map.of(), false);
        assertEquals(List.of("vanilla"), result, "suppression skips new always-on packs");

        result = resolve(available, select(available, "vanilla"), config, Map.of(), true);
        assertEquals(List.of("vanilla", "a"), result, "without suppression the always-on pack is added");
    }

    @Test
    void placementConstraints() {
        List<String> warnings = new ArrayList<>();
        List<Pack> available = List.of(pack("anchor"), pack("a"));
        PackOverridesConfig config = config(entry("a",
                override(PackSelection.AlwaysOn.DEFAULT, before("anchor"))));
        List<String> result = resolve(available,
                select(available, "anchor"),
                config,
                Map.of(),
                true,
                warnings::add);
        assertEquals(List.of("anchor", "a"),
                result,
                "a new always-on pack is moved after its before anchor in repository order");
        assertTrue(warnings.isEmpty(), "a correctable placement emits no warning");

        available = List.of(pack("anchor"), pack("b", Pack.Position.TOP, false));
        config = config(entry("b", override(PackSelection.AlwaysOn.DEFAULT, after("anchor"))));
        result = resolve(available, select(available, "anchor"), config, Map.of(), true);
        assertEquals(List.of("b", "anchor"),
                result,
                "a new always-on pack is moved before its after anchor in repository order");

        available = List.of(pack("subject"), pack("anchor"));
        config = config(entry("subject", override(PackSelection.Editable.DEFAULT, before("anchor"))));
        result = resolve(available, select(available, "subject", "anchor"), config, Map.of(), true);
        assertEquals(List.of("anchor", "subject"),
                result,
                "an editable pack violating a before placement is moved after its anchor");

        available = List.of(pack("anchor"), pack("subject"));
        config = config(entry("subject", override(PackSelection.Editable.DEFAULT, after("anchor"))));
        result = resolve(available, select(available, "anchor", "subject"), config, Map.of(), true);
        assertEquals(List.of("subject", "anchor"),
                result,
                "an editable pack violating an after placement is moved before its anchor");

        warnings.clear();
        available = List.of(pack("a"));
        config = config(entry("a", override(PackSelection.Editable.DEFAULT, before("missing"))));
        result = resolve(available, select(available, "a"), config, Map.of(), true, warnings::add);
        assertTrue(result.equals(List.of("a")) && warnings.isEmpty(),
                "a missing placement anchor is a no-op without a warning");

        warnings.clear();
        available = List.of(pack("a"), pack("anchor"));
        config = config(entry("a", override(PackSelection.Editable.DEFAULT, before("anchor"))));
        result = resolve(available, select(available, "a"), config, Map.of(), true, warnings::add);
        assertTrue(result.equals(List.of("a")) && warnings.isEmpty(),
                "an unselected placement anchor is a no-op without a warning");

        warnings.clear();
        available = List.of(pack("subject"), fixed("f"), pack("anchor"));
        config = config(entry("subject", override(PackSelection.Editable.DEFAULT, before("anchor"))));
        result = resolve(available,
                select(available, "subject", "f", "anchor"),
                config,
                Map.of(),
                true,
                warnings::add);
        assertEquals(List.of("subject", "f", "anchor"),
                result,
                "a placement constraint across a fixed barrier is ignored");
        assertTrue(warnings.stream().anyMatch((String message) -> message.contains("fixed barrier")),
                "a placement constraint across a fixed barrier emits a warning");

        warnings.clear();
        available = List.of(fixed("subject"), pack("anchor"));
        config = config(entry("subject", override(PackSelection.Editable.DEFAULT, before("anchor"))));
        result = resolve(available, select(available, "subject", "anchor"), config, Map.of(), true, warnings::add);
        assertEquals(List.of("subject", "anchor"),
                result,
                "a fixed subject violating a placement constraint is ignored");
        assertTrue(warnings.stream().anyMatch((String message) -> message.contains("fixed barrier")),
                "a fixed subject placement constraint emits a warning");

        Map<String, List<String>> children = Map.of("parent", List.of("child"));
        available = List.of(pack("anchor"), pack("parent"), pack("child"));
        config = config(entry("parent", override(PackSelection.Editable.DEFAULT, before("anchor"))));
        result = resolve(available, select(available, "parent", "child", "anchor"), config, children, true);
        assertEquals(List.of("anchor", "parent", "child"),
                result,
                "a constrained parent moves together with its children");

        children = Map.of("anchor", List.of("anchorChild"));
        available = List.of(pack("subject"), pack("anchor"), pack("anchorChild"));
        config = config(entry("subject", override(PackSelection.Editable.DEFAULT, before("anchor"))));
        result = resolve(available,
                select(available, "subject", "anchor", "anchorChild"),
                config,
                children,
                true);
        assertEquals(List.of("anchor", "anchorChild", "subject"),
                result,
                "a constrained pack is placed after the anchor group including its children");

        warnings.clear();
        available = List.of(pack("a"), pack("b"));
        config = config(entry("a", override(PackSelection.Editable.DEFAULT, before("b"))),
                entry("b", override(PackSelection.Editable.DEFAULT, before("a"))));
        result = resolve(available, select(available, "a", "b"), config, Map.of(), true, warnings::add);
        assertEquals(List.of("a", "b"), result, "cyclic placement constraints resolve deterministically");
        assertTrue(warnings.stream().anyMatch((String message) -> message.contains("cycle")),
                "cyclic placement constraints emit a warning");
    }

    @Test
    void protectsVanillaCoreSelection() {
        for (PackSelection selection : List.of(PackSelection.Editable.DEFAULT,
                PackSelection.Disabled.DEFAULT,
                new PackSelection.AlwaysOn(true))) {
            boolean unsafe = selection.type() != PackSelection.Type.ALWAYS_ON;
            assertEquals(unsafe, selection.isUnsafe(), "unsafe state for " + selection.type());
            Pack vanilla = pack("vanilla",
                    Pack.Position.BOTTOM,
                    false,
                    true,
                    PackSource.BUILT_IN,
                    Optional.of(new KnownPack("minecraft", "core", "1")));
            Pack other = pack("other");
            PackOverridesConfig config = config(entry("vanilla",
                    override(selection, null, "Custom Vanilla", "Custom Description")));
            ResolvedPackOverride resolved = config.resolveOverride("vanilla");
            List<String> warnings = captureWarnings(() -> resolved.apply(vanilla));
            if (unsafe) {
                assertTrue(warnings.stream().anyMatch(message -> message.contains("Ignoring unsafe selection override")
                        && message.contains("protected packs must remain required")
                        && message.contains("vanilla")), "unsafe selection warns for protected pack: " + selection.type());
            } else {
                assertTrue(warnings.stream().noneMatch(message -> message.contains("Ignoring unsafe selection override")),
                        "hidden always-on is allowed on protected packs without warning");
            }

            assertTrue(vanilla.isRequired(), "vanilla remains required for " + selection.type());
            assertEquals(Component.literal("Custom Vanilla"), vanilla.getTitle());
            assertEquals(Component.literal("Custom Description"), vanilla.getDescription());

            List<String> result = resolve(List.of(vanilla, other),
                    List.of(vanilla, other),
                    config(entry("vanilla", override(selection, null))),
                    Map.of(),
                    true);
            assertEquals(List.of("vanilla", "other"),
                    result,
                    "protected vanilla appears in resolved order for " + selection.type());
        }
    }

    @Test
    void doesNotProtectOrdinaryBuiltInPack() {
        for (PackSelection selection : List.of(PackSelection.Editable.DEFAULT, PackSelection.Disabled.DEFAULT)) {
            Pack modPack = pack("mod_builtin",
                    Pack.Position.BOTTOM,
                    false,
                    true,
                    PackSource.BUILT_IN,
                    Optional.of(new KnownPack("minecraft", "mod_builtin", "1")));
            ResolvedPackOverride resolved = config(entry("mod_builtin", override(selection, null)))
                    .resolveOverride("mod_builtin");
            resolved.apply(modPack);
            assertFalse(modPack.isRequired(),
                    "ordinary built-in pack can be made unrequired for " + selection.type());
        }

        Pack modPack = pack("mod_builtin",
                Pack.Position.BOTTOM,
                false,
                true,
                PackSource.BUILT_IN,
                Optional.of(new KnownPack("minecraft", "mod_builtin", "1")));
        Pack other = pack("other");
        List<String> result = resolve(List.of(modPack, other),
                List.of(modPack, other),
                config(entry("mod_builtin", override(PackSelection.Disabled.DEFAULT, null))),
                Map.of(),
                true);
        assertEquals(List.of("other"), result, "ordinary built-in pack can be disabled and dropped");
    }

    private static List<String> captureWarnings(Runnable action) {
        Logger logger = (Logger) LogManager.getLogger(ResourcePackOverrides.MOD_NAME);
        List<String> warnings = new ArrayList<>();
        AbstractAppender appender = new AbstractAppender("resource-pack-overrides-test",
                null,
                PatternLayout.createDefaultLayout(),
                false,
                Property.EMPTY_ARRAY) {
            @Override
            public void append(LogEvent event) {
                if (event.getLevel().isMoreSpecificThan(Level.WARN)) {
                    warnings.add(event.getMessage().getFormattedMessage());
                }
            }
        };
        appender.start();
        logger.addAppender(appender);
        try {
            action.run();
        } finally {
            logger.removeAppender(appender);
            appender.stop();
        }

        return warnings;
    }

    private static List<String> resolve(List<Pack> availablePacks, List<Pack> baseSelectedPacks, PackOverridesConfig config, Map<String, List<String>> children, boolean includeConfiguredPacks) {
        return resolve(availablePacks,
                baseSelectedPacks,
                config,
                children,
                includeConfiguredPacks,
                message -> {});
    }

    private static List<String> resolve(List<Pack> availablePacks, List<Pack> baseSelectedPacks, PackOverridesConfig config, Map<String, List<String>> children, boolean includeConfiguredPacks, Consumer<String> warnings) {
        return PackSelectionResolver.resolve(availablePacks,
                        baseSelectedPacks,
                        config,
                        children,
                        includeConfiguredPacks,
                        warnings)
                .stream()
                .map(Pack::getId)
                .toList();
    }

    private static PackOverridesConfig config(PackOverrideEntry... entries) {
        return new PackOverridesConfig(Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(entries));
    }

    private static PackOverrideEntry entry(String packId, PackOverride override) {
        return new PackOverrideEntry(List.of(new PackFilter.Name(packId)), override);
    }

    private static PackOverride override(PackSelection selection, PackPlacement placement) {
        return new PackOverride(Optional.empty(),
                Optional.empty(),
                Optional.ofNullable(selection),
                Optional.empty(),
                Optional.ofNullable(placement),
                Optional.empty(),
                Optional.empty());
    }

    private static PackOverride override(PackSelection selection, PackPlacement placement, String title, String description) {
        return new PackOverride(Optional.of(Component.literal(title)),
                Optional.of(Component.literal(description)),
                Optional.ofNullable(selection),
                Optional.empty(),
                Optional.ofNullable(placement),
                Optional.empty(),
                Optional.empty());
    }

    private static PackPlacement before(String packId) {
        return new PackPlacement.Before(List.of(new PackFilter.Name(packId)));
    }

    private static PackPlacement after(String packId) {
        return new PackPlacement.After(List.of(new PackFilter.Name(packId)));
    }

    private static List<Pack> packs(String... ids) {
        return Arrays.stream(ids).map(PackSelectionResolverTest::pack).toList();
    }

    private static List<Pack> select(List<Pack> availablePacks, String... ids) {
        List<Pack> selected = new ArrayList<>(ids.length);
        for (String id : ids) {
            selected.add(availablePacks.stream()
                    .filter(pack -> pack.getId().equals(id))
                    .findFirst()
                    .orElseGet(() -> pack(id)));
        }

        return selected;
    }

    private static Pack fixed(String id) {
        return pack(id, Pack.Position.BOTTOM, true);
    }

    private static Pack pack(String id) {
        return pack(id, Pack.Position.BOTTOM, false);
    }

    private static Pack pack(String id, Pack.Position defaultPosition, boolean fixedPosition) {
        return pack(id, defaultPosition, fixedPosition, false, PackSource.DEFAULT, Optional.empty());
    }

    private static Pack pack(String id, Pack.Position defaultPosition, boolean fixedPosition, boolean required, PackSource packSource, Optional<KnownPack> knownPackInfo) {
        return new Pack(new PackLocationInfo(id, Component.literal(id), packSource, knownPackInfo),
                EMPTY_RESOURCES,
                new Pack.Metadata(Component.empty(), PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of()),
                new PackSelectionConfig(required, defaultPosition, fixedPosition));
    }
}
