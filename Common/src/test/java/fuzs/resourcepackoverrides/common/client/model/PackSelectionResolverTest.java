package fuzs.resourcepackoverrides.common.client.model;

import fuzs.resourcepackoverrides.common.config.PackOverridesConfig;
import fuzs.resourcepackoverrides.common.config.override.PackOverride;
import fuzs.resourcepackoverrides.common.config.override.PackOverrideEntry;
import fuzs.resourcepackoverrides.common.config.override.ResolvedPackOverride;
import fuzs.resourcepackoverrides.common.config.pack.PackFilter;
import fuzs.resourcepackoverrides.common.config.pack.PackPlacement;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.KnownPack;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class PackSelectionResolverTest {

    private static final Set<String> PROTECTED_IDS = Set.of("vanilla");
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
    void baseOrderAndSelectionModes() {
        List<Pack> available = List.of(pack("vanilla"),
                pack("a", Pack.Position.TOP, false),
                pack("b"),
                pack("c"),
                pack("d"),
                pack("e"));
        PackOverridesConfig config = config(entry("a", override(PackSelection.AlwaysOn.DEFAULT, null)),
                entry("c", override(PackSelection.AlwaysOn.DEFAULT, null)),
                entry("e", override(PackSelection.Disabled.DEFAULT, null)));
        assertEquals(List.of("c", "vanilla", "b", "a"),
                resolve(available, select(available, "vanilla", "b"), config, Map.of(), true),
                "always-on packs are inserted at their configured edge and disabled packs are dropped");

        List<Pack> simple = packs("a", "b");
        assertEquals(List.of("a", "b"),
                resolve(simple,
                        List.of(pack("missing"), simple.get(0), simple.get(0), simple.get(1), simple.get(1)),
                        config(),
                        Map.of(),
                        true),
                "base order is preserved, missing ids are ignored and duplicates are removed");
        assertEquals(List.of("b"),
                resolve(simple,
                        select(simple, "a", "b"),
                        config(entry("a", override(PackSelection.Disabled.DEFAULT, null))),
                        Map.of(),
                        true),
                "disabled packs are dropped from the base selection");

        List<Pack> topAvailable = List.of(pack("vanilla"), pack("a", Pack.Position.TOP, false), pack("b"));
        assertEquals(List.of("vanilla", "a", "b"),
                resolve(topAvailable,
                        select(topAvailable, "vanilla", "a", "b"),
                        config(entry("a", override(PackSelection.AlwaysOn.DEFAULT, null))),
                        Map.of(),
                        true),
                "always-on packs already selected keep their base position");

        Pack baseRequired = pack("base_required",
                Pack.Position.BOTTOM,
                false,
                true,
                PackSource.DEFAULT,
                Optional.<KnownPack>empty());
        Pack normal = pack("normal");
        assertEquals(List.of("base_required", "normal"),
                resolve(List.of(baseRequired, normal), List.of(normal), config(), Map.of(), true),
                "vanilla inserts base-required packs");
    }

    @Test
    void fixedAnchors() {
        List<Pack> available = List.of(pack("a"), fixed("f"), pack("b"), pack("x", Pack.Position.TOP, false));
        assertEquals(List.of("a", "f", "b", "x"),
                resolve(available,
                        select(available, "a", "f", "b"),
                        config(entry("x", override(PackSelection.AlwaysOn.DEFAULT, null))),
                        Map.of(),
                        true));

        available = List.of(pack("a"), fixed("f"), pack("x", Pack.Position.TOP, false));
        assertEquals(List.of("a", "f", "x"),
                resolve(available,
                        select(available, "a", "f"),
                        config(entry("x", override(PackSelection.AlwaysOn.DEFAULT, null))),
                        Map.of(),
                        true),
                "vanilla required insertion places a new top pack after a fixed bottom-default pack");

        available = List.of(pack("a"), fixed("f"), pack("b"), pack("x"));
        assertEquals(List.of("x", "a", "f", "b"),
                resolve(available,
                        select(available, "a", "f", "b"),
                        config(entry("x", override(PackSelection.AlwaysOn.DEFAULT, null))),
                        Map.of(),
                        true),
                "a new always-on bottom pack is added below the anchor");

        available = List.of(fixed("f"), pack("a"), pack("x"));
        assertEquals(List.of("f", "x", "a"),
                resolve(available,
                        select(available, "f", "a"),
                        config(entry("x", override(PackSelection.AlwaysOn.DEFAULT, null))),
                        Map.of(),
                        true),
                "a fixed bottom-edge anchor keeps new always-on bottom packs above it");

        Map<String, List<String>> children = Map.of("parent", List.of("child1", "child2"));
        available = List.of(fixed("parent"), pack("child1"), pack("child2"), pack("other"));
        assertEquals(List.of("parent", "child1", "child2", "other"),
                resolve(available,
                        select(available, "parent", "child1", "child2", "other"),
                        config(),
                        children,
                        true),
                "a fixed anchor keeps its children adjacent");

        children = Map.of("parent", List.of("child"));
        available = List.of(pack("parent"), fixed("child"), pack("other"));
        assertEquals(List.of("other", "parent", "child"),
                resolve(available,
                        select(available, "parent", "other"),
                        config(entry("parent", override(PackSelection.Editable.DEFAULT, before("other")))),
                        children,
                        true),
                "child fixedness does not act as a root barrier");
    }

    @Test
    void children() {
        Map<String, List<String>> children = Map.of("parent", List.of("child1", "child2"));
        List<Pack> available = List.of(pack("parent"), pack("child1"), pack("child2"), pack("other"));
        assertEquals(List.of("parent", "child1", "child2", "other"),
                resolve(available,
                        select(available, "parent", "child1", "child2", "other"),
                        config(),
                        children,
                        true));
        assertEquals(List.of("other"),
                resolve(available,
                        select(available, "parent", "child1", "child2", "other"),
                        config(entry("parent", override(PackSelection.Disabled.DEFAULT, null))),
                        children,
                        true),
                "dropping a disabled parent also drops its children");
        assertEquals(List.of("parent", "child1", "child2", "other"),
                resolve(available,
                        select(available, "parent", "child1", "child2", "other"),
                        config(entry("child1", override(PackSelection.Disabled.DEFAULT, null))),
                        children,
                        true),
                "child packs are never override targets and follow their parent");
        assertEquals(List.of("other"),
                resolve(available, select(available, "child1", "other"), config(), children, true),
                "a non-required child in the base selection is ignored without its parent");

        Pack requiredChild = pack("child1",
                Pack.Position.BOTTOM,
                false,
                true,
                PackSource.DEFAULT,
                Optional.<KnownPack>empty());
        List<String> warnings = new ArrayList<>();
        assertEquals(List.of("other"),
                resolve(List.of(pack("parent"), requiredChild, pack("child2"), pack("other")),
                        select(List.of(pack("parent"), requiredChild, pack("child2"), pack("other")), "child1", "other"),
                        config(),
                        children,
                        true,
                        warnings::add),
                "a required child in the base selection is ignored without its parent");
        assertTrue(warnings.isEmpty());

        List<Pack> topParent = List.of(pack("parent", Pack.Position.TOP, false),
                pack("child1"),
                pack("child2"),
                pack("other"));
        assertEquals(List.of("other", "parent", "child1", "child2"),
                resolve(topParent,
                        select(topParent, "other"),
                        config(entry("parent", override(PackSelection.AlwaysOn.DEFAULT, null))),
                        children,
                        true),
                "an inserted always-on parent carries its children");
    }

    @Test
    void recoverySuppression() {
        List<Pack> available = List.of(pack("vanilla"), pack("a", Pack.Position.TOP, false), pack("b"));
        PackOverridesConfig config = config(entry("a", override(PackSelection.AlwaysOn.DEFAULT, null)),
                entry("b", override(PackSelection.Disabled.DEFAULT, null)));
        assertEquals(List.of("vanilla"),
                resolve(available, select(available, "vanilla", "b"), config, Map.of(), false),
                "suppressed configured packs still drop disabled packs");
        assertEquals(List.of("vanilla", "a"),
                resolve(available, select(available, "vanilla", "b"), config, Map.of(), true),
                "unsuppressed configured packs add always-on packs");
    }

    @Test
    void placementConstraints() {
        List<Pack> available = List.of(pack("anchor"), pack("a"));
        assertEquals(List.of("anchor", "a"),
                resolve(available,
                        select(available, "anchor"),
                        config(entry("a", override(PackSelection.AlwaysOn.DEFAULT, before("anchor")))),
                        Map.of(),
                        true));

        available = List.of(pack("anchor"), pack("b", Pack.Position.TOP, false));
        assertEquals(List.of("b", "anchor"),
                resolve(available,
                        select(available, "anchor"),
                        config(entry("b", override(PackSelection.AlwaysOn.DEFAULT, after("anchor")))),
                        Map.of(),
                        true));

        List<String> warnings = new ArrayList<>();
        available = List.of(pack("a"));
        assertEquals(List.of("a"),
                resolve(available,
                        select(available, "a"),
                        config(entry("a", override(PackSelection.Editable.DEFAULT, before("missing")))),
                        Map.of(),
                        true,
                        warnings::add));
        assertTrue(warnings.isEmpty());

        available = List.of(pack("a"), pack("anchor"));
        assertEquals(List.of("a"),
                resolve(available,
                        select(available, "a"),
                        config(entry("a", override(PackSelection.Editable.DEFAULT, before("anchor")))),
                        Map.of(),
                        true,
                        warnings::add),
                "an unselected anchor is a no-op");
        assertTrue(warnings.isEmpty());

        warnings.clear();
        available = List.of(pack("subject"), fixed("f"), pack("anchor"));
        assertEquals(List.of("subject", "f", "anchor"),
                resolve(available,
                        select(available, "subject", "f", "anchor"),
                        config(entry("subject", override(PackSelection.Editable.DEFAULT, before("anchor")))),
                        Map.of(),
                        true,
                        warnings::add),
                "a placement constraint across a fixed barrier is ignored");
        assertTrue(warnings.stream().anyMatch(message -> message.contains("fixed barrier")));

        warnings.clear();
        available = List.of(fixed("subject"), pack("anchor"));
        assertEquals(List.of("subject", "anchor"),
                resolve(available,
                        select(available, "subject", "anchor"),
                        config(entry("subject", override(PackSelection.Editable.DEFAULT, before("anchor")))),
                        Map.of(),
                        true,
                        warnings::add));
        assertTrue(warnings.stream().anyMatch(message -> message.contains("fixed barrier")),
                "a fixed subject warns when its placement constraint is ignored");

        Map<String, List<String>> children = Map.of("parent", List.of("child"));
        available = List.of(pack("anchor"), pack("parent"), pack("child"));
        assertEquals(List.of("anchor", "parent", "child"),
                resolve(available,
                        select(available, "parent", "child", "anchor"),
                        config(entry("parent", override(PackSelection.Editable.DEFAULT, before("anchor")))),
                        children,
                        true),
                "a constrained parent moves together with its children");

        children = Map.of("anchor", List.of("anchorChild"));
        available = List.of(pack("subject"), pack("anchor"), pack("anchorChild"));
        assertEquals(List.of("anchor", "anchorChild", "subject"),
                resolve(available,
                        select(available, "subject", "anchor", "anchorChild"),
                        config(entry("subject", override(PackSelection.Editable.DEFAULT, before("anchor")))),
                        children,
                        true),
                "a constrained pack is placed relative to the anchor group including its children");

        warnings.clear();
        available = List.of(pack("a"), pack("b"));
        assertEquals(List.of("a", "b"),
                resolve(available,
                        select(available, "a", "b"),
                        config(entry("a", override(PackSelection.Editable.DEFAULT, before("b"))),
                                entry("b", override(PackSelection.Editable.DEFAULT, before("a")))),
                        Map.of(),
                        true,
                        warnings::add),
                "cyclic placement constraints resolve deterministically");
        assertTrue(warnings.stream().anyMatch(message -> message.contains("cycle")));
    }

    @Test
    void appliesCompatibilityAndUnlockOverrides() {
        Pack pack = pack("pack",
                Pack.Position.BOTTOM,
                true,
                false,
                PackSource.DEFAULT,
                Optional.<KnownPack>empty(),
                PackCompatibility.TOO_OLD);
        PackOverride override = new PackOverride(Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.of(Pack.Position.TOP),
                Optional.empty(),
                Optional.of(true),
                Optional.of(true));
        List<String> warnings = new ArrayList<>();
        ResolvedPackOverride.from(override).apply(pack, true, warnings::add);
        assertTrue(warnings.isEmpty());
        assertEquals(PackCompatibility.COMPATIBLE, pack.getCompatibility());
        assertFalse(pack.isFixedPosition());
        assertEquals(Pack.Position.TOP, pack.getDefaultPosition());

        PackOverridesConfig alwaysOnConfig = config(entry("optional", override(PackSelection.AlwaysOn.DEFAULT, null)));
        ResolvedPackOverride alwaysOnOverride = alwaysOnConfig.resolveOverride("optional");
        Pack optional = pack("optional");
        alwaysOnOverride.apply(optional, true, warnings::add);
        assertTrue(optional.isRequired(), "always-on requires the pack during normal operation");
        Pack suppressed = pack("suppressed");
        alwaysOnOverride.apply(suppressed, false, warnings::add);
        assertFalse(suppressed.isRequired(), "suppressed always-on preserves non-required packs");
        Pack baseRequired = pack("base_required",
                Pack.Position.BOTTOM,
                false,
                true,
                PackSource.DEFAULT,
                Optional.<KnownPack>empty());
        alwaysOnOverride.apply(baseRequired, false, warnings::add);
        assertTrue(baseRequired.isRequired(), "suppressed always-on keeps base-required packs required");

        Pack editableRequired = pack("editable_required",
                Pack.Position.BOTTOM,
                false,
                true,
                PackSource.DEFAULT,
                Optional.<KnownPack>empty());
        config(entry("editable_required", override(PackSelection.Editable.DEFAULT, null))).resolveOverride("editable_required")
                .apply(editableRequired, true, warnings::add);
        assertFalse(editableRequired.isRequired(), "editable selection clears the required flag");
        Pack disabledRequired = pack("disabled_required",
                Pack.Position.BOTTOM,
                false,
                true,
                PackSource.DEFAULT,
                Optional.<KnownPack>empty());
        config(entry("disabled_required", override(PackSelection.Disabled.DEFAULT, null))).resolveOverride("disabled_required")
                .apply(disabledRequired, true, warnings::add);
        assertFalse(disabledRequired.isRequired(), "disabled selection clears the required flag");

        assertEquals(List.of("optional"),
                resolve(List.of(pack("optional")), List.of(), alwaysOnConfig, Map.of(), true),
                "always-on packs are inserted by vanilla required insertion");
    }

    @Test
    void protectsVanillaCoreSelection() {
        for (PackSelection selection : List.of(PackSelection.Editable.DEFAULT,
                PackSelection.Disabled.DEFAULT,
                new PackSelection.AlwaysOn(true))) {
            Pack vanilla = pack("vanilla",
                    Pack.Position.BOTTOM,
                    false,
                    true,
                    PackSource.BUILT_IN,
                    Optional.of(new KnownPack("minecraft", "core", "1")));
            ResolvedPackOverride override = config(entry("vanilla",
                    override(selection, null, "Custom Vanilla", "Custom Description"))).resolveOverride("vanilla");
            List<String> warnings = new ArrayList<>();
            override.apply(vanilla, true, warnings::add);
            boolean unsafe = selection.type() != PackSelection.Type.ALWAYS_ON;
            assertEquals(unsafe,
                    warnings.stream().anyMatch(message -> message.contains("Ignoring unsafe selection override")),
                    "unsafe selection warning for protected pack: " + selection.type());
            assertTrue(vanilla.isRequired());
            assertEquals(Component.literal("Custom Vanilla"), vanilla.getTitle());
            assertEquals(Component.literal("Custom Description"), vanilla.getDescription());
        }

        Pack vanilla = pack("vanilla",
                Pack.Position.BOTTOM,
                false,
                true,
                PackSource.BUILT_IN,
                Optional.of(new KnownPack("minecraft", "core", "1")));
        Pack other = pack("other");
        assertEquals(List.of("vanilla", "other"),
                resolve(List.of(vanilla, other),
                        List.of(vanilla, other),
                        config(entry("vanilla", override(PackSelection.Editable.DEFAULT, null))),
                        Map.of(),
                        true),
                "protected vanilla remains in the resolved order");

        Pack modPack = pack("mod_builtin",
                Pack.Position.BOTTOM,
                false,
                true,
                PackSource.BUILT_IN,
                Optional.of(new KnownPack("minecraft", "mod_builtin", "1")));
        ResolvedPackOverride modOverride = config(entry("mod_builtin",
                override(PackSelection.Editable.DEFAULT, null))).resolveOverride("mod_builtin");
        List<String> warnings = new ArrayList<>();
        modOverride.apply(modPack, true, warnings::add);
        assertTrue(warnings.isEmpty());
        assertFalse(modPack.isRequired(), "ordinary built-in packs are not protected");

        Pack modPackAgain = pack("mod_builtin",
                Pack.Position.BOTTOM,
                false,
                true,
                PackSource.BUILT_IN,
                Optional.of(new KnownPack("minecraft", "mod_builtin", "1")));
        assertEquals(List.of("other"),
                resolve(List.of(modPackAgain, other),
                        List.of(modPackAgain, other),
                        config(entry("mod_builtin", override(PackSelection.Disabled.DEFAULT, null))),
                        Map.of(),
                        true),
                "ordinary built-in packs can be disabled and dropped");
    }

    private static List<String> resolve(List<Pack> availablePacks, List<Pack> baseSelectedPacks, PackOverridesConfig config, Map<String, List<String>> children, boolean includeConfiguredPacks) {
        return resolve(availablePacks, baseSelectedPacks, config, children, includeConfiguredPacks, message -> {});
    }

    private static List<String> resolve(List<Pack> availablePacks, List<Pack> baseSelectedPacks, PackOverridesConfig config, Map<String, List<String>> children, boolean includeConfiguredPacks, Consumer<String> warnings) {
        Set<String> childIds = new HashSet<>();
        for (List<String> packChildren : children.values()) {
            childIds.addAll(packChildren);
        }

        Set<String> targetableIds = new LinkedHashSet<>();
        for (Pack pack : availablePacks) {
            if (!childIds.contains(pack.getId())) {
                targetableIds.add(pack.getId());
            }
        }

        PackOverridesModel overrides = PackOverridesModel.resolve(config, targetableIds, message -> {
        });
        for (Pack pack : availablePacks) {
            if (targetableIds.contains(pack.getId())) {
                overrides.get(pack.getId()).apply(pack, includeConfiguredPacks, message -> {
                });
            }
        }

        List<Pack> selectedPacks = new ArrayList<>(baseSelectedPacks);
        for (Pack pack : availablePacks) {
            if (pack.isRequired() && !selectedPacks.contains(pack)) {
                pack.getDefaultPosition().insert(selectedPacks, pack, Pack::selectionConfig, false);
            }
        }

        return PackSelectionResolver.resolve(availablePacks,
                        selectedPacks,
                        overrides,
                        children,
                        PROTECTED_IDS,
                        warnings)
                .stream()
                .map(Pack::getId)
                .toList();
    }

    private static PackOverridesConfig config(PackOverrideEntry... entries) {
        return new PackOverridesConfig(Optional.empty(),
                PackOverride.EMPTY,
                List.of(),
                List.of(entries),
                false);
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
        return pack(id,
                defaultPosition,
                fixedPosition,
                required,
                packSource,
                knownPackInfo,
                PackCompatibility.COMPATIBLE);
    }

    private static Pack pack(String id, Pack.Position defaultPosition, boolean fixedPosition, boolean required, PackSource packSource, Optional<KnownPack> knownPackInfo, PackCompatibility compatibility) {
        return new Pack(new PackLocationInfo(id, Component.literal(id), packSource, knownPackInfo),
                EMPTY_RESOURCES,
                new Pack.Metadata(Component.empty(), compatibility, FeatureFlagSet.of(), List.of()),
                new PackSelectionConfig(required, defaultPosition, fixedPosition));
    }
}
