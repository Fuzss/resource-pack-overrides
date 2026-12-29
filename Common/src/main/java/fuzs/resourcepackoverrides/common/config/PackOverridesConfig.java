package fuzs.resourcepackoverrides.common.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.config.override.PackOverride;
import fuzs.resourcepackoverrides.common.config.override.PackOverrideEntry;
import fuzs.resourcepackoverrides.common.config.override.ResolvedPackOverride;
import fuzs.resourcepackoverrides.common.config.pack.PackFilter;
import net.minecraft.util.ExtraCodecs;

import java.util.*;
import java.util.function.Consumer;

public record PackOverridesConfig(Optional<Integer> failedReloadsPerSession,
                                  PackOverride defaultOverrides,
                                  List<PackFilter> defaultPacks,
                                  List<PackOverrideEntry> packOverrides) {
    public static final int DEFAULT_FAILED_RELOADS_PER_SESSION = 5;
    public static final PackOverridesConfig EMPTY = new PackOverridesConfig(Optional.empty(),
            PackOverride.EMPTY,
            List.of(),
            List.of());
    public static final Codec<PackOverridesConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.NON_NEGATIVE_INT.optionalFieldOf("failed_reloads_per_session")
                    .forGetter(PackOverridesConfig::failedReloadsPerSession),
            PackOverride.CODEC.optionalFieldOf("default_overrides", PackOverride.EMPTY)
                    .forGetter(PackOverridesConfig::defaultOverrides),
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
        PackOverride override = this.defaultOverrides;
        for (PackOverrideEntry entry : this.packOverrides) {
            if (entry.matches(packId)) {
                override = override.merge(entry.overrides());
            }
        }

        return ResolvedPackOverride.from(override);
    }

    public void validate(Collection<String> availableIds, Consumer<String> warnings) {
        this.defaultOverrides.validate(availableIds, warnings);
        for (PackOverrideEntry entry : this.packOverrides) {
            entry.validate(availableIds, warnings);
        }
    }

    public List<String> resolveDefaultPacks(Collection<String> availableIds) {
        return this.resolveDefaultPacks(availableIds, ResourcePackOverrides.LOGGER::warn);
    }

    public List<String> resolveDefaultPacks(Collection<String> availableIds, Consumer<String> warnings) {
        List<String> sortedAvailableIds = availableIds.stream().sorted().toList();
        Set<String> resolvedPacks = new LinkedHashSet<>();
        for (PackFilter filter : this.defaultPacks) {
            List<String> matches = sortedAvailableIds.stream().filter(filter::matches).toList();
            if (matches.isEmpty()) {
                warnings.accept("Default pack filter " + filter.displayValue() + " did not match any available pack");
                continue;
            }

            resolvedPacks.addAll(matches);
        }

        return List.copyOf(resolvedPacks);
    }
}
