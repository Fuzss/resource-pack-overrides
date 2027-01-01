package fuzs.resourcepackoverrides.common.client;

import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.client.handler.PackActionsHandler;
import fuzs.resourcepackoverrides.common.client.handler.PackOverrideManager;
import fuzs.resourcepackoverrides.common.config.PackConfigLoader;
import fuzs.resourcepackoverrides.common.config.PackOverridesConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public class ResourcePackOverridesClient {
    private static Map<String, Boolean> originalRequired = Map.of();
    private static int failedReloads;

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
        Map<String, Boolean> originalRequiredBuilder = new HashMap<>();
        for (Pack pack : availablePacks.values()) {
            if (targetableIds.contains(pack.getId())) {
                originalRequiredBuilder.put(pack.getId(), pack.isRequired());
            }
        }

        originalRequired = Map.copyOf(originalRequiredBuilder);
        PackOverrideManager.applyOverrides(availablePacks, !isFailedReloadLimitExceeded(), warnings);
    }

    public static void resetRequiredSelection(Collection<Pack> availablePacks) {
        for (Pack pack : availablePacks) {
            Boolean required = originalRequired.get(pack.getId());
            if (required != null && required != pack.isRequired()) {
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

    public static void onBeforeRenderScreen(Minecraft minecraft, PackSelectionScreen screen, GuiGraphicsExtractor guiGraphics) {
        PackActionsHandler.onBeforeRenderScreen(minecraft, screen, guiGraphics);
    }

    public static void onAfterKeyPressed(Minecraft minecraft, PackSelectionScreen screen, KeyEvent keyEvent) {
        PackActionsHandler.onAfterKeyPressed(minecraft, screen, keyEvent);
    }

    public static void onEndClientTick(Minecraft minecraft) {
        PackActionsHandler.onEndClientTick(minecraft);
    }
}
