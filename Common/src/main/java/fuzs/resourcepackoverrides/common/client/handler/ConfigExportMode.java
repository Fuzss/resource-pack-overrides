package fuzs.resourcepackoverrides.common.client.handler;

import com.google.common.collect.ImmutableMap;
import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.client.ResourcePackOverridesClient;
import fuzs.resourcepackoverrides.common.client.model.PackOverridesModel;
import fuzs.resourcepackoverrides.common.config.PackConfigLoader;
import fuzs.resourcepackoverrides.common.config.PackOverridesConfig;
import fuzs.resourcepackoverrides.common.config.override.PackOverride;
import fuzs.resourcepackoverrides.common.config.override.PackOverrideEntry;
import fuzs.resourcepackoverrides.common.config.override.ResolvedPackOverride;
import fuzs.resourcepackoverrides.common.config.pack.PackFilter;
import fuzs.resourcepackoverrides.common.config.pack.PackPlacement;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;

import java.nio.file.Path;
import java.util.*;

public sealed interface ConfigExportMode {
    String EXPORT_SUCCESS_MESSAGE_TRANSLATION_KEY = ResourcePackOverrides.id("export")
            .toLanguageKey("toast", "success.message");
    String EXPORT_FAILURE_TITLE_TRANSLATION_KEY = ResourcePackOverrides.id("export").toLanguageKey("toast", "failure");
    String EXPORT_FAILURE_MESSAGE_TRANSLATION_KEY = ResourcePackOverrides.id("export")
            .toLanguageKey("toast", "failure.message");

    static ConfigExportMode get(boolean exportDefault) {
        return exportDefault ? Default.INSTANCE : Active.INSTANCE;
    }

    String getFileName();

    String getToastTitleTranslationKey();

    String getTooltipTranslationKey();

    default PackOverridesConfig createConfig(Minecraft minecraft) {
        Collection<Pack> availablePacks = minecraft.getResourcePackRepository().getAvailablePacks();
        return createConfig(this.collectOverrides(availablePacks));
    }

    static PackOverridesConfig createConfig(Map<String, PackOverride> overrides) {
        List<PackOverrideEntry> entries = new ArrayList<>(overrides.size());
        for (String packId : overrides.keySet().stream().sorted().toList()) {
            entries.add(new PackOverrideEntry(List.of(new PackFilter.Name(packId)), overrides.get(packId)));
        }

        return new PackOverridesConfig(Optional.empty(), PackOverride.EMPTY, List.of(), entries, false);
    }

    default PackOverride createOverride(ResolvedPackOverride override, Pack pack) {
        return new PackOverride(Optional.of(this.getTitle(override, pack)),
                Optional.of(this.getDescription(override, pack)),
                Optional.of(this.getSelection(override, pack)),
                Optional.of(this.getDefaultPosition(override, pack)),
                this.getPlacement(override, pack),
                this.getForceCompatible(override, pack),
                this.getUnlockPosition(override, pack));
    }

    default Map<String, PackOverride> collectOverrides(PackOverridesModel model, Collection<Pack> availablePacks, Set<String> targetableIds) {
        ImmutableMap.Builder<String, PackOverride> overrides = ImmutableMap.builder();
        for (Pack pack : availablePacks) {
            if (!targetableIds.contains(pack.getId())) {
                continue;
            }

            overrides.put(pack.getId(), this.createOverride(model.get(pack.getId()), pack));
        }

        return overrides.build();
    }

    Map<String, PackOverride> collectOverrides(Collection<Pack> availablePacks);

    Component getTitle(ResolvedPackOverride override, Pack pack);

    Component getDescription(ResolvedPackOverride override, Pack pack);

    PackSelection getSelection(ResolvedPackOverride override, Pack pack);

    Pack.Position getDefaultPosition(ResolvedPackOverride override, Pack pack);

    Optional<PackPlacement> getPlacement(ResolvedPackOverride override, Pack pack);

    Optional<Boolean> getForceCompatible(ResolvedPackOverride override, Pack pack);

    Optional<Boolean> getUnlockPosition(ResolvedPackOverride override, Pack pack);

    default void showExportToast(Gui gui, boolean success, Path path) {
        Component title = Component.translatable(
                success ? this.getToastTitleTranslationKey() : EXPORT_FAILURE_TITLE_TRANSLATION_KEY);
        Component message = Component.translatable(
                success ? EXPORT_SUCCESS_MESSAGE_TRANSLATION_KEY : EXPORT_FAILURE_MESSAGE_TRANSLATION_KEY,
                Component.literal(path.toString()));
        SystemToast.addOrUpdate(gui.toastManager(), ConfigExportHandler.EXPORT_TOAST_ID, title, message);
    }

    final class Active implements ConfigExportMode {
        public static final String FILE_NAME =
                ResourcePackOverrides.MOD_ID + "_active" + PackConfigLoader.SCHEMA_EXTENSION;
        public static final String TOAST_TITLE_TRANSLATION_KEY = ResourcePackOverrides.id("export")
                .toLanguageKey("toast", "active");
        public static final String TOOLTIP_TRANSLATION_KEY = ResourcePackOverrides.id("pack_selection")
                .toLanguageKey("screen", "export_active.tooltip");
        public static final Active INSTANCE = new Active();

        private Active() {
            // NO-OP
        }

        @Override
        public String getFileName() {
            return FILE_NAME;
        }

        @Override
        public String getToastTitleTranslationKey() {
            return TOAST_TITLE_TRANSLATION_KEY;
        }

        @Override
        public String getTooltipTranslationKey() {
            return TOOLTIP_TRANSLATION_KEY;
        }

        @Override
        public Map<String, PackOverride> collectOverrides(Collection<Pack> availablePacks) {
            return this.collectOverrides(PackOverrideManager.getModel(),
                    availablePacks,
                    PackOverrideManager.getTargetableIds(availablePacks));
        }

        @Override
        public Component getTitle(ResolvedPackOverride override, Pack pack) {
            return override.title().orElse(pack.getTitle());
        }

        @Override
        public Component getDescription(ResolvedPackOverride override, Pack pack) {
            return override.description().orElse(pack.getDescription());
        }

        @Override
        public PackSelection getSelection(ResolvedPackOverride override, Pack pack) {
            return override.selection()
                    .orElse(pack.isRequired() ? PackSelection.AlwaysOn.DEFAULT : PackSelection.Editable.DEFAULT);
        }

        @Override
        public Pack.Position getDefaultPosition(ResolvedPackOverride override, Pack pack) {
            return override.defaultPosition().orElse(pack.getDefaultPosition());
        }

        @Override
        public Optional<PackPlacement> getPlacement(ResolvedPackOverride override, Pack pack) {
            return override.placement();
        }

        @Override
        public Optional<Boolean> getForceCompatible(ResolvedPackOverride override, Pack pack) {
            return override.compatibility().isPresent() ? Optional.of(true) : Optional.empty();
        }

        @Override
        public Optional<Boolean> getUnlockPosition(ResolvedPackOverride override, Pack pack) {
            return override.fixedPosition().isPresent() ? Optional.of(true) : Optional.empty();
        }
    }

    final class Default implements ConfigExportMode {
        public static final String FILE_NAME =
                ResourcePackOverrides.MOD_ID + "_defaults" + PackConfigLoader.SCHEMA_EXTENSION;
        public static final String TOAST_TITLE_TRANSLATION_KEY = ResourcePackOverrides.id("export")
                .toLanguageKey("toast", "default");
        public static final String TOOLTIP_TRANSLATION_KEY = ResourcePackOverrides.id("pack_selection")
                .toLanguageKey("screen", "export_default.tooltip");
        public static final Default INSTANCE = new Default();

        private Default() {
            // NO-OP
        }

        @Override
        public String getFileName() {
            return FILE_NAME;
        }

        @Override
        public String getToastTitleTranslationKey() {
            return TOAST_TITLE_TRANSLATION_KEY;
        }

        @Override
        public String getTooltipTranslationKey() {
            return TOOLTIP_TRANSLATION_KEY;
        }

        @Override
        public Map<String, PackOverride> collectOverrides(Collection<Pack> availablePacks) {
            return ResourcePackOverridesClient.getOriginalOverrides();
        }

        @Override
        public Component getTitle(ResolvedPackOverride override, Pack pack) {
            return pack.getTitle();
        }

        @Override
        public Component getDescription(ResolvedPackOverride override, Pack pack) {
            return pack.getDescription();
        }

        @Override
        public PackSelection getSelection(ResolvedPackOverride override, Pack pack) {
            return pack.isRequired() ? PackSelection.AlwaysOn.DEFAULT : PackSelection.Editable.DEFAULT;
        }

        @Override
        public Pack.Position getDefaultPosition(ResolvedPackOverride override, Pack pack) {
            return pack.getDefaultPosition();
        }

        @Override
        public Optional<PackPlacement> getPlacement(ResolvedPackOverride override, Pack pack) {
            return Optional.empty();
        }

        @Override
        public Optional<Boolean> getForceCompatible(ResolvedPackOverride override, Pack pack) {
            return Optional.empty();
        }

        @Override
        public Optional<Boolean> getUnlockPosition(ResolvedPackOverride override, Pack pack) {
            return Optional.empty();
        }
    }
}
