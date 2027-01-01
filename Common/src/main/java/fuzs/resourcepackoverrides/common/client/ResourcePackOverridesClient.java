package fuzs.resourcepackoverrides.common.client;

import com.google.common.collect.ImmutableMap;
import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.client.handler.ConfigExportMode;
import fuzs.resourcepackoverrides.common.client.handler.PackOverrideManager;
import fuzs.resourcepackoverrides.common.client.handler.PackSelectionScreenHandler;
import fuzs.resourcepackoverrides.common.config.PackConfigLoader;
import fuzs.resourcepackoverrides.common.config.PackOverridesConfig;
import fuzs.resourcepackoverrides.common.config.override.PackOverride;
import fuzs.resourcepackoverrides.common.config.override.ResolvedPackOverride;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;

import java.util.*;
import java.util.function.Consumer;

public class ResourcePackOverridesClient {
    private static Map<String, PackOverride> originalOverrides = ImmutableMap.of();
    private static int failedReloads;

    public static boolean isResourcePackSelectionScreen(PackSelectionScreen screen) {
        return screen.model.repository == screen.minecraft.getResourcePackRepository();
    }

    public static int reloadConfig(Minecraft minecraft) {
        List<String> warnings = new ArrayList<>();
        PackOverrideManager.reload(minecraft.getResourcePackRepository().getAvailablePacks(), message -> {
            ResourcePackOverrides.LOGGER.warn(message);
            warnings.add(message);
        });
        failedReloads = 0;
        return warnings.size();
    }

    public static void applyOverrides(Map<String, Pack> availablePacks) {
        applyOverrides(availablePacks, ResourcePackOverrides.LOGGER::warn);
    }

    public static void applyOverrides(Map<String, Pack> availablePacks, Consumer<String> warnings) {
        Set<String> targetableIds = PackOverrideManager.getTargetableIds(availablePacks.values());
        originalOverrides = ConfigExportMode.Default.INSTANCE.collectOverrides(PackOverrideManager.getModel(),
                availablePacks.values(),
                targetableIds);
        PackOverrideManager.applyOverrides(availablePacks, !isFailedReloadLimitExceeded(), warnings);
    }

    public static Map<String, PackOverride> getOriginalOverrides() {
        return originalOverrides;
    }

    public static void resetRequiredSelection(Collection<Pack> availablePacks) {
        for (Pack pack : availablePacks) {
            PackOverride originalOverride = originalOverrides.get(pack.getId());
            if (originalOverride == null) {
                continue;
            }

            boolean required = ResolvedPackOverride.from(originalOverride).getPackSelection().isRequired();
            if (required != pack.isRequired()) {
                pack.selectionConfig = new PackSelectionConfig(required,
                        pack.getDefaultPosition(),
                        pack.isFixedPosition());
            }
        }
    }

    public static void incrementFailedReloads() {
        failedReloads++;
    }

    public static boolean isFailedReloadLimitExceeded() {
        return failedReloads > PackConfigLoader.get()
                .failedReloadsPerSession()
                .orElse(PackOverridesConfig.DEFAULT_FAILED_RELOADS_PER_SESSION);
    }

    public static void onScreenInit(Screen screen) {
        PackSelectionScreenHandler.onScreenInit(screen);
    }

    public static void onScreenExtract(Screen screen) {
        PackSelectionScreenHandler.onScreenExtract(screen);
    }

    public static void onScreenRemoved(Screen screen) {
        PackSelectionScreenHandler.onScreenRemoved(screen);
    }
}
