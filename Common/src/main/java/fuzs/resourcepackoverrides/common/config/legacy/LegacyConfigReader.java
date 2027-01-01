package fuzs.resourcepackoverrides.common.config.legacy;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.config.PackConfigLoader;
import fuzs.resourcepackoverrides.common.config.PackOverridesConfig;
import fuzs.resourcepackoverrides.common.config.override.PackOverride;
import fuzs.resourcepackoverrides.common.config.override.PackOverrideEntry;
import fuzs.resourcepackoverrides.common.config.pack.PackFilter;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.StrictJsonParser;
import org.jspecify.annotations.Nullable;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;

public final class LegacyConfigReader {
    private static final String SCHEMA_VERSION = String.valueOf(2);
    private static final String LEGACY_SCHEMA_VERSION = String.valueOf(1);
    public static final String FILE_NAME = ResourcePackOverrides.MOD_ID + PackConfigLoader.FILE_EXTENSION;
    private static final String GROUP_PREFIX = "$$";
    private static final String LEGACY_GROUP_PREFIX = "$";

    private LegacyConfigReader() {
        // NO-OP
    }

    public static @Nullable PackOverridesConfig load(Path path, Consumer<String> warnings) {
        Path legacyPath = path.resolveSibling(FILE_NAME);
        if (!Files.exists(legacyPath)) {
            return null;
        }

        ResourcePackOverrides.LOGGER.warn("Deprecated config file {} found, converting to {}", legacyPath, path);
        warnings.accept("Deprecated config file " + legacyPath + " found, converting to " + path);
        PackOverridesConfig legacyConfig;
        try {
            legacyConfig = read(legacyPath, warnings);
        } catch (Exception exception) {
            ResourcePackOverrides.LOGGER.error("Unable to read deprecated config {}", legacyPath, exception);
            warnings.accept("Unable to read deprecated config " + legacyPath + ": " + exception.getMessage());
            return PackOverridesConfig.EMPTY;
        }

        try {
            PackConfigLoader.write(legacyConfig, path);
        } catch (Exception exception) {
            ResourcePackOverrides.LOGGER.error("Unable to write converted config {}", path, exception);
            warnings.accept("Unable to write converted config " + path + ": " + exception.getMessage());
        }

        return legacyConfig;
    }

    public static PackOverridesConfig read(Path path, Consumer<String> warnings) throws IOException {
        JsonElement jsonElement;
        try (BufferedReader reader = Files.newBufferedReader(path)) {
            jsonElement = GsonHelper.parse(reader);
        }

        JsonObject jsonObject = GsonHelper.convertToJsonObject(jsonElement, "resource pack override");
        String schemaVersion = GsonHelper.getAsString(jsonObject, "schema_version", SCHEMA_VERSION);
        if (!schemaVersion.equals(SCHEMA_VERSION) && !schemaVersion.equals(LEGACY_SCHEMA_VERSION)) {
            warn(warnings,
                    "Outdated config schema! Config might not work correctly. Current schema is " + SCHEMA_VERSION
                            + ".");
        }

        Optional<Integer> failedReloads = Optional.empty();
        if (jsonObject.has("failed_reloads_per_session")) {
            failedReloads = Optional.of(GsonHelper.getAsInt(jsonObject, "failed_reloads_per_session"));
        }

        List<PackFilter> defaultPacks = readDefaultPacks(jsonObject);
        PackOverride defaultOverrides = jsonObject.has("default_overrides") ?
                readOverride(jsonObject.get("default_overrides"), warnings, "default_overrides") : PackOverride.EMPTY;
        List<PackOverrideEntry> packOverrides =
                jsonObject.has("pack_overrides") ? readPackOverrides(jsonObject, schemaVersion, warnings) : List.of();
        return new PackOverridesConfig(failedReloads, defaultOverrides, defaultPacks, packOverrides, false);
    }

    private static List<PackFilter> readDefaultPacks(JsonObject jsonObject) {
        if (!jsonObject.has("default_packs")) {
            return List.of();
        }

        JsonArray resourcePacks = GsonHelper.getAsJsonArray(jsonObject, "default_packs");
        List<PackFilter> defaultPacks = new ArrayList<>(resourcePacks.size());
        for (int i = resourcePacks.size() - 1; i >= 0; i--) {
            defaultPacks.add(new PackFilter.Name(resourcePacks.get(i).getAsString()));
        }

        return defaultPacks;
    }

    private static List<PackOverrideEntry> readPackOverrides(JsonObject jsonObject, String schemaVersion, Consumer<String> warnings) {
        JsonObject overridesObject = GsonHelper.getAsJsonObject(jsonObject, "pack_overrides");
        Map<String, List<String>> overrideGroups = new HashMap<>();
        Map<String, JsonObject> overrideEntries = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : overridesObject.entrySet()) {
            JsonElement value = entry.getValue();
            if (value.isJsonArray()) {
                List<String> groupIds = new ArrayList<>();
                for (JsonElement element : value.getAsJsonArray()) {
                    if (element.isJsonPrimitive()) {
                        groupIds.add(element.getAsString());
                    }
                }

                overrideGroups.put(entry.getKey(), groupIds);
            } else if (value.isJsonObject()) {
                overrideEntries.put(entry.getKey(), value.getAsJsonObject());
            }
        }

        String prefix = schemaVersion.equals(LEGACY_SCHEMA_VERSION) ? LEGACY_GROUP_PREFIX : GROUP_PREFIX;
        List<PackOverrideEntry> packOverrides = new ArrayList<>();
        for (Map.Entry<String, JsonObject> entry : overrideEntries.entrySet()) {
            String id = entry.getKey();
            List<PackFilter> packs = new ArrayList<>();
            if (id.startsWith(prefix)) {
                String groupId = id.substring(prefix.length());
                List<String> groupIds = overrideGroups.get(groupId);
                if (groupIds == null) {
                    warn(warnings, "Unknown legacy pack override group " + groupId + " for entry " + id + ", skipping");
                    continue;
                }

                if (groupIds.isEmpty()) {
                    warn(warnings, "Empty legacy pack override group " + groupId + " for entry " + id + ", skipping");
                    continue;
                }

                for (String groupIdEntry : groupIds) {
                    packs.add(new PackFilter.Name(groupIdEntry));
                }
            } else {
                packs.add(new PackFilter.Name(id));
            }

            packOverrides.add(new PackOverrideEntry(packs, readOverride(entry.getValue(), warnings, id)));
        }

        return packOverrides;
    }

    private static PackOverride readOverride(JsonElement jsonElement, Consumer<String> warnings, String context) {
        if (!jsonElement.isJsonObject()) {
            return PackOverride.EMPTY;
        }

        JsonObject jsonObject = jsonElement.getAsJsonObject();
        return new PackOverride(readComponent(jsonObject, "title"),
                readComponent(jsonObject, "description"),
                readSelection(jsonObject, warnings, context),
                readDefaultPosition(jsonObject),
                Optional.empty(),
                readForceCompatible(jsonObject),
                readUnlockPosition(jsonObject, warnings, context));
    }

    private static Optional<Component> readComponent(JsonObject jsonObject, String memberName) {
        if (!jsonObject.has(memberName)) {
            return Optional.empty();
        }

        try {
            String json = GsonHelper.getAsString(jsonObject, memberName);
            if (json.isEmpty()) {
                return Optional.empty();
            }

            JsonElement jsonElement = StrictJsonParser.parse(json);
            return ComponentSerialization.CODEC.parse(RegistryAccess.EMPTY.createSerializationContext(JsonOps.INSTANCE),
                    jsonElement).resultOrPartial();
        } catch (RuntimeException ignored) {
            return Optional.empty();
        }
    }

    private static Optional<PackSelection> readSelection(JsonObject jsonObject, Consumer<String> warnings, String context) {
        boolean required = readBooleanFlag(jsonObject, "required");
        boolean hidden = readBooleanFlag(jsonObject, "hidden");
        if (required) {
            return Optional.of(new PackSelection.AlwaysOn(hidden));
        }

        if (hidden) {
            warn(warnings,
                    "Legacy hidden=true without required=true for " + context + " converted to always_on hidden");
            return Optional.of(new PackSelection.AlwaysOn(true));
        }

        return Optional.empty();
    }

    private static boolean readBooleanFlag(JsonObject jsonObject, String memberName) {
        return jsonObject.has(memberName) && GsonHelper.getAsBoolean(jsonObject, memberName, false);
    }

    private static Optional<Pack.Position> readDefaultPosition(JsonObject jsonObject) {
        if (!jsonObject.has("default_position")) {
            return Optional.empty();
        }

        try {
            String value = GsonHelper.getAsString(jsonObject, "default_position");
            return Optional.of(Pack.Position.valueOf(value.toUpperCase(Locale.ROOT)));
        } catch (RuntimeException ignored) {
            return Optional.empty();
        }
    }

    private static Optional<Boolean> readForceCompatible(JsonObject jsonObject) {
        return GsonHelper.getAsBoolean(jsonObject, "force_compatible", false) ? Optional.of(true) : Optional.empty();
    }

    private static Optional<Boolean> readUnlockPosition(JsonObject jsonObject, Consumer<String> warnings, String context) {
        if (!jsonObject.has("fixed_position")) {
            return Optional.empty();
        }

        if (!GsonHelper.getAsBoolean(jsonObject, "fixed_position", false)) {
            return Optional.of(true);
        }

        warn(warnings, "Legacy fixed_position=true for " + context + " cannot be represented in schema 3, ignoring");
        return Optional.empty();
    }

    private static void warn(Consumer<String> warnings, String message) {
        ResourcePackOverrides.LOGGER.warn(message);
        warnings.accept(message);
    }
}
