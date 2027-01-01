package fuzs.resourcepackoverrides.common.client.handler;

import fuzs.resourcepackoverrides.common.client.model.PackOverridesModel;
import fuzs.resourcepackoverrides.common.config.PackOverridesConfig;
import fuzs.resourcepackoverrides.common.config.override.PackOverride;
import fuzs.resourcepackoverrides.common.config.override.PackOverrideEntry;
import fuzs.resourcepackoverrides.common.config.pack.PackFilter;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.world.flag.FeatureFlagSet;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class ConfigExportModeTest {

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
    void modesResolveInstancesAndMetadata() {
        assertSame(ConfigExportMode.Active.INSTANCE, ConfigExportMode.get(false));
        assertSame(ConfigExportMode.Default.INSTANCE, ConfigExportMode.get(true));
        assertEquals("resourcepackoverrides_active_v3.json", ConfigExportMode.Active.INSTANCE.getFileName());
        assertEquals("resourcepackoverrides_defaults_v3.json", ConfigExportMode.Default.INSTANCE.getFileName());
        assertEquals("screen.resourcepackoverrides.pack_selection.export_active.tooltip",
                ConfigExportMode.Active.INSTANCE.getTooltipTranslationKey());
        assertEquals("screen.resourcepackoverrides.pack_selection.export_default.tooltip",
                ConfigExportMode.Default.INSTANCE.getTooltipTranslationKey());
        assertEquals("toast.resourcepackoverrides.export.active",
                ConfigExportMode.Active.INSTANCE.getToastTitleTranslationKey());
        assertEquals("toast.resourcepackoverrides.export.default",
                ConfigExportMode.Default.INSTANCE.getToastTitleTranslationKey());
    }

    @Test
    void defaultExportCollectsBasePackValuesForTargetablePacks() {
        Set<String> targetableIds = new LinkedHashSet<>(List.of("beta", "alpha"));
        List<Pack> availablePacks = List.of(pack("beta", Pack.Position.TOP, true),
                pack("alpha", Pack.Position.BOTTOM, false),
                pack("child", Pack.Position.BOTTOM, false));
        PackOverridesConfig exported = ConfigExportMode.createConfig(
                ConfigExportMode.Default.INSTANCE.collectOverrides(PackOverridesModel.EMPTY,
                        availablePacks,
                        targetableIds));
        assertEquals(Optional.empty(), exported.failedReloadsPerSession());
        assertEquals(PackOverride.EMPTY, exported.defaultOverrides());
        assertTrue(exported.defaultPacks().isEmpty());
        assertFalse(exported.debug());
        assertEquals(List.of(new PackOverrideEntry(List.of(new PackFilter.Name("alpha")),
                                new PackOverride(Optional.of(Component.literal("alpha")),
                                        Optional.of(Component.literal("alpha description")),
                                        Optional.of(PackSelection.Editable.DEFAULT),
                                        Optional.of(Pack.Position.BOTTOM),
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.empty())),
                        new PackOverrideEntry(List.of(new PackFilter.Name("beta")),
                                new PackOverride(Optional.of(Component.literal("beta")),
                                        Optional.of(Component.literal("beta description")),
                                        Optional.of(PackSelection.AlwaysOn.DEFAULT),
                                        Optional.of(Pack.Position.TOP),
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.empty()))),
                exported.packOverrides());
    }

    @Test
    void activeExportEmitsEffectiveOverridesForTargetablePacks() {
        PackOverridesConfig config = new PackOverridesConfig(Optional.empty(),
                PackOverride.EMPTY,
                List.of(),
                List.of(new PackOverrideEntry(List.of(new PackFilter.Name("alpha")),
                                new PackOverride(Optional.of(Component.literal("Configured Alpha")),
                                        Optional.of(Component.literal("Configured description")),
                                        Optional.of(new PackSelection.AlwaysOn(true)),
                                        Optional.of(Pack.Position.TOP),
                                        Optional.empty(),
                                        Optional.of(true),
                                        Optional.of(true))),
                        new PackOverrideEntry(List.of(new PackFilter.Name("beta")),
                                new PackOverride(Optional.empty(),
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.of(false),
                                        Optional.of(false)))),
                false);
        Set<String> targetableIds = new LinkedHashSet<>(List.of("alpha", "beta", "gamma"));
        List<Pack> availablePacks = List.of(pack("alpha", Pack.Position.BOTTOM, false),
                pack("beta", Pack.Position.BOTTOM, false),
                pack("gamma", Pack.Position.BOTTOM, true),
                pack("child", Pack.Position.BOTTOM, false));
        List<String> warnings = new ArrayList<>();
        PackOverridesModel model = PackOverridesModel.resolve(config, targetableIds, warnings::add);
        assertTrue(warnings.isEmpty());

        PackOverridesConfig exported = ConfigExportMode.createConfig(
                ConfigExportMode.Active.INSTANCE.collectOverrides(model, availablePacks, targetableIds));
        assertEquals(Optional.empty(), exported.failedReloadsPerSession());
        assertEquals(PackOverride.EMPTY, exported.defaultOverrides());
        assertTrue(exported.defaultPacks().isEmpty());
        assertFalse(exported.debug());
        assertEquals(List.of(new PackOverrideEntry(List.of(new PackFilter.Name("alpha")),
                                new PackOverride(Optional.of(Component.literal("Configured Alpha")),
                                        Optional.of(Component.literal("Configured description")),
                                        Optional.of(new PackSelection.AlwaysOn(true)),
                                        Optional.of(Pack.Position.TOP),
                                        Optional.empty(),
                                        Optional.of(true),
                                        Optional.of(true))),
                        new PackOverrideEntry(List.of(new PackFilter.Name("beta")),
                                new PackOverride(Optional.of(Component.literal("beta")),
                                        Optional.of(Component.literal("beta description")),
                                        Optional.of(PackSelection.Editable.DEFAULT),
                                        Optional.of(Pack.Position.BOTTOM),
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.empty())),
                        new PackOverrideEntry(List.of(new PackFilter.Name("gamma")),
                                new PackOverride(Optional.of(Component.literal("gamma")),
                                        Optional.of(Component.literal("gamma description")),
                                        Optional.of(PackSelection.AlwaysOn.DEFAULT),
                                        Optional.of(Pack.Position.BOTTOM),
                                        Optional.empty(),
                                        Optional.empty(),
                                        Optional.empty()))),
                exported.packOverrides());
    }

    private static Pack pack(String id, Pack.Position defaultPosition, boolean required) {
        return new Pack(new PackLocationInfo(id, Component.literal(id), PackSource.DEFAULT, Optional.empty()),
                EMPTY_RESOURCES,
                new Pack.Metadata(Component.literal(id + " description"),
                        PackCompatibility.COMPATIBLE,
                        FeatureFlagSet.of(),
                        List.of()),
                new PackSelectionConfig(required, defaultPosition, false));
    }
}
