package fuzs.resourcepackoverrides.common.client.handler;

import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.config.PackConfigLoader;
import fuzs.resourcepackoverrides.common.config.PackOverridesConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.util.Util;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ConfigExportHandler {
    static final SystemToast.SystemToastId EXPORT_TOAST_ID = new SystemToast.SystemToastId();
    private static final AtomicBoolean EXPORT_IN_FLIGHT = new AtomicBoolean();

    private ConfigExportHandler() {
        // NO-OP
    }

    public static void export(Minecraft minecraft, ConfigExportMode mode) {
        if (!EXPORT_IN_FLIGHT.compareAndSet(false, true)) {
            return;
        }

        Path path = PackConfigLoader.getConfigPath(mode.getFileName());
        PackOverridesConfig config;
        try {
            config = mode.createConfig(minecraft);
        } catch (RuntimeException exception) {
            ResourcePackOverrides.LOGGER.error("Unable to build resource pack overrides config for {}", path, exception);
            finalizeExport(minecraft, mode, false, path);
            return;
        }

        Util.ioPool().execute(() -> {
            boolean success = false;
            try {
                PackConfigLoader.write(config, path);
                ResourcePackOverrides.LOGGER.info("Exported resource pack overrides config to {}", path);
                success = true;
            } catch (Exception exception) {
                ResourcePackOverrides.LOGGER.error("Unable to write {}", path, exception);
            } finally {
                finalizeExport(minecraft, mode, success, path);
            }
        });
    }

    private static void finalizeExport(Minecraft minecraft, ConfigExportMode mode, boolean success, Path path) {
        EXPORT_IN_FLIGHT.set(false);
        minecraft.execute(() -> mode.showExportToast(minecraft.gui, success, path));
    }
}
