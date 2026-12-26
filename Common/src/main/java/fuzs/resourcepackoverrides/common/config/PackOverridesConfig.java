package fuzs.resourcepackoverrides.common.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.config.pack.PackFilter;
import fuzs.resourcepackoverrides.common.config.override.PackOverride;
import fuzs.resourcepackoverrides.common.config.override.PackOverrideEntry;
import fuzs.resourcepackoverrides.common.config.override.ResolvedPackOverride;
import net.minecraft.util.ExtraCodecs;

import java.util.*;

public record PackOverridesConfig(Optional<Integer> failedReloadsPerSession,
                                  Optional<PackOverride> defaultOverrides,
                                  List<PackFilter> defaultPacks,
                                  List<PackOverrideEntry> packOverrides) {
    public static final int DEFAULT_FAILED_RELOADS_PER_SESSION = 5;
    public static final PackOverridesConfig DEFAULT = new PackOverridesConfig(Optional.of(
            DEFAULT_FAILED_RELOADS_PER_SESSION),
            Optional.of(new PackOverride(Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.of(true),
                    Optional.empty())),
            List.of(),
            List.of());
    public static final Codec<PackOverridesConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("failed_reloads_per_session")
                    .forGetter(PackOverridesConfig::failedReloadsPerSession),
            PackOverride.CODEC.optionalFieldOf("default_overrides").forGetter(PackOverridesConfig::defaultOverrides),
            PackFilter.CODEC.listOf()
                    .optionalFieldOf("default_packs", List.of())
                    .forGetter(PackOverridesConfig::defaultPacks),
            PackOverrideEntry.CODEC.listOf()
                    .optionalFieldOf("pack_overrides", List.of())
                    .forGetter(PackOverridesConfig::packOverrides)).apply(instance, PackOverridesConfig::new));

    public PackOverridesConfig {
        defaultPacks = List.copyOf(defaultPacks);
        packOverrides = List.copyOf(packOverrides);
    }

    public ResolvedPackOverride resolveOverride(String packId) {
        PackOverride override = PackOverride.EMPTY.merge(this.defaultOverrides.orElse(PackOverride.EMPTY));
        for (PackOverrideEntry entry : this.packOverrides) {
            if (entry.packs().stream().anyMatch(filter -> filter.matches(packId))) {
                override = override.merge(entry.overrides());
            }
        }

        return ResolvedPackOverride.from(override);
    }

    public List<String> resolveDefaultPacks(Collection<String> availableIds) {
        List<String> sortedAvailableIds = availableIds.stream().sorted().toList();
        Set<String> resolvedPacks = new LinkedHashSet<>();
        for (PackFilter filter : this.defaultPacks) {
            List<String> matches = sortedAvailableIds.stream().filter(filter::matches).toList();
            if (matches.isEmpty()) {
                ResourcePackOverrides.LOGGER.warn("Default pack filter {} did not match any available pack", filter);
                continue;
            }

            resolvedPacks.addAll(matches);
        }

        return List.copyOf(resolvedPacks);
    }
}
