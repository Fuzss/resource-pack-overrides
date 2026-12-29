package fuzs.resourcepackoverrides.common.config;

import com.google.gson.JsonElement;
import com.google.gson.stream.JsonWriter;
import com.mojang.serialization.JsonOps;
import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.config.override.PackOverride;
import fuzs.resourcepackoverrides.common.services.ClientAbstractions;
import net.minecraft.util.GsonHelper;
import org.apache.commons.lang3.function.Consumers;
import org.jspecify.annotations.Nullable;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

public final class PackConfigLoader {
    private static final int SCHEMA_VERSION = 3;
    private static final String FILE_EXTENSION = ".json";
    public static final String SCHEMA_EXTENSION = "_v" + SCHEMA_VERSION + FILE_EXTENSION;
    public static final String FILE_NAME = ResourcePackOverrides.MOD_ID + SCHEMA_EXTENSION;
    private static final PackOverridesConfig DEFAULT = new PackOverridesConfig(Optional.of(PackOverridesConfig.DEFAULT_FAILED_RELOADS_PER_SESSION),
            new PackOverride(Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.of(true),
                    Optional.empty()),
            List.of(),
            List.of());

    @Nullable
    private static PackOverridesConfig config;
    private static int failedReloads;

    private PackConfigLoader() {
        // NO-OP
    }

    public static PackOverridesConfig get() {
        if (config == null) {
            config = load(Consumers.nop());
        }

        return config;
    }

    public static void reload() {
        reload(Consumers.nop());
    }

    public static void reload(Consumer<String> warnings) {
        config = load(warnings);
        failedReloads = 0;
    }

    public static void save(PackOverridesConfig config) {
        PackConfigLoader.config = config;
        write(config);
    }

    public static List<String> getDefaultResourcePacks(Collection<String> availableIds) {
        return getDefaultResourcePacks(availableIds, ResourcePackOverrides.LOGGER::warn);
    }

    public static List<String> getDefaultResourcePacks(Collection<String> availableIds, Consumer<String> warnings) {
        return get().resolveDefaultPacks(availableIds, warnings);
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

    public static PackOverridesConfig load(Consumer<String> warnings) {
        Path path = getConfigPath();
        if (Files.notExists(path)) {
            write(DEFAULT);
            return DEFAULT;
        }

        try (BufferedReader reader = Files.newBufferedReader(path)) {
            JsonElement jsonElement = GsonHelper.parse(reader);
            return PackOverridesConfig.CODEC.parse(JsonOps.INSTANCE, jsonElement).resultOrPartial((String message) -> {
                ResourcePackOverrides.LOGGER.error(message);
                warnings.accept(message);
            }).orElse(PackOverridesConfig.EMPTY);
        } catch (Exception exception) {
            ResourcePackOverrides.LOGGER.error("Unable to read {}", path, exception);
            warnings.accept("Unable to read " + path + ": " + exception.getMessage());
            return PackOverridesConfig.EMPTY;
        }
    }

    public static void write(PackOverridesConfig config, Path path) throws IOException {
        Optional<JsonElement> jsonElement = PackOverridesConfig.CODEC.encodeStart(JsonOps.INSTANCE, config)
                .resultOrPartial(ResourcePackOverrides.LOGGER::error);
        if (jsonElement.isEmpty()) {
            throw new IOException("Unable to encode config");
        }

        Files.createDirectories(path.getParent());
        Path tempPath = Files.createTempFile(path.getParent(), path.getFileName().toString(), ".tmp");
        try {
            try (BufferedWriter writer = Files.newBufferedWriter(tempPath); JsonWriter jsonWriter = new JsonWriter(
                    writer)) {
                jsonWriter.setSerializeNulls(false);
                jsonWriter.setIndent("  ");
                GsonHelper.writeValue(jsonWriter, jsonElement.get(), null);
            }
            Files.move(tempPath, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tempPath);
        }
    }

    private static void write(PackOverridesConfig config) {
        Path path = getConfigPath();
        try {
            write(config, path);
        } catch (Exception exception) {
            ResourcePackOverrides.LOGGER.error("Unable to write {}", path, exception);
        }
    }

    private static Path getConfigPath() {
        return ClientAbstractions.INSTANCE.getConfigDirectory().resolve(FILE_NAME);
    }
}
