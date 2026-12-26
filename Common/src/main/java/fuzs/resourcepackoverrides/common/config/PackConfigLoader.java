package fuzs.resourcepackoverrides.common.config;

import com.google.gson.JsonElement;
import com.google.gson.stream.JsonWriter;
import com.mojang.serialization.JsonOps;
import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.services.ClientAbstractions;
import net.minecraft.util.GsonHelper;
import org.jspecify.annotations.Nullable;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public final class PackConfigLoader {
    private static final String FILE_NAME = ResourcePackOverrides.MOD_ID + "_v3.json";

    @Nullable
    private static PackOverridesConfig config;
    private static int failedReloads;

    private PackConfigLoader() {
        // NO-OP
    }

    public static PackOverridesConfig get() {
        if (config == null) {
            config = load();
        }

        return config;
    }

    public static void reload() {
        config = load();
        failedReloads = 0;
    }

    public static void save(PackOverridesConfig config) {
        PackConfigLoader.config = config;
        write(config);
    }

    public static List<String> getDefaultResourcePacks(Collection<String> availableIds) {
        return get().resolveDefaultPacks(availableIds);
    }

    public static boolean isHidden(String packId) {
        return get().resolveOverride(packId).getPackSelection().isHidden();
    }

    public static boolean hasDescriptionOverride(String packId) {
        return get().resolveOverride(packId).description().isPresent();
    }

    public static void incrementFailedReloads() {
        failedReloads++;
    }

    public static boolean isFailedReloadLimitExceeded() {
        return failedReloads > get().failedReloadsPerSession()
                .orElse(PackOverridesConfig.DEFAULT_FAILED_RELOADS_PER_SESSION);
    }

    private static PackOverridesConfig load() {
        Path path = getConfigPath();
        if (Files.notExists(path)) {
            write(PackOverridesConfig.DEFAULT);
            return PackOverridesConfig.DEFAULT;
        }

        try (BufferedReader reader = Files.newBufferedReader(path)) {
            JsonElement jsonElement = GsonHelper.parse(reader);
            return PackOverridesConfig.CODEC.parse(JsonOps.INSTANCE, jsonElement)
                    .resultOrPartial(ResourcePackOverrides.LOGGER::error)
                    .orElse(PackOverridesConfig.DEFAULT);
        } catch (Exception exception) {
            ResourcePackOverrides.LOGGER.error("Unable to read {}", path, exception);
            return PackOverridesConfig.DEFAULT;
        }
    }

    private static void write(PackOverridesConfig config) {
        Optional<JsonElement> jsonElement = PackOverridesConfig.CODEC.encodeStart(JsonOps.INSTANCE, config)
                .resultOrPartial(ResourcePackOverrides.LOGGER::error);
        if (jsonElement.isEmpty()) {
            return;
        }

        Path path = getConfigPath();
        try {
            Files.createDirectories(path.getParent());
            try (BufferedWriter writer = Files.newBufferedWriter(path); JsonWriter jsonWriter = new JsonWriter(writer)) {
                jsonWriter.setSerializeNulls(false);
                jsonWriter.setIndent("  ");
                GsonHelper.writeValue(jsonWriter, jsonElement.get(), null);
            }
        } catch (Exception exception) {
            ResourcePackOverrides.LOGGER.error("Unable to write {}", path, exception);
        }
    }

    private static Path getConfigPath() {
        return ClientAbstractions.INSTANCE.getConfigDirectory().resolve(FILE_NAME);
    }
}
