package fuzs.resourcepackoverrides.common.client.model;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import fuzs.resourcepackoverrides.common.config.PackOverridesConfig;
import fuzs.resourcepackoverrides.common.config.override.ResolvedPackOverride;
import fuzs.resourcepackoverrides.common.config.pack.PackPlacement;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class PackOverridesModel {
    public static final PackOverridesModel EMPTY = new PackOverridesModel(ImmutableMap.of(),
            ImmutableMap.of(),
            ImmutableList.of());

    private final Map<String, ResolvedPackOverride> overrides;
    private final Map<String, List<String>> anchorIds;
    private final List<String> defaultPacks;

    private PackOverridesModel(Map<String, ResolvedPackOverride> overrides, Map<String, List<String>> anchorIds, List<String> defaultPacks) {
        this.overrides = overrides;
        this.anchorIds = anchorIds;
        this.defaultPacks = defaultPacks;
    }

    public static PackOverridesModel resolve(PackOverridesConfig config, Collection<String> availableIds, Consumer<String> warnings) {
        config.validate(availableIds, warnings);
        ImmutableList<String> defaultPacks = config.resolveDefaultPacks(availableIds, warnings);
        List<String> sortedAvailableIds = availableIds.stream().distinct().sorted().toList();
        ImmutableMap.Builder<String, ResolvedPackOverride> resolvedOverrides = ImmutableMap.builder();
        ImmutableMap.Builder<String, List<String>> anchorIds = ImmutableMap.builder();
        for (String packId : sortedAvailableIds) {
            ResolvedPackOverride override = config.resolveOverride(packId);
            resolvedOverrides.put(packId, override);
            override.placement().flatMap(PackPlacement::anchor).ifPresent((PackPlacement.Anchor anchor) -> {
                ImmutableList.Builder<String> resolvedAnchorIds = ImmutableList.builder();
                for (String candidateId : sortedAvailableIds) {
                    if (!candidateId.equals(packId) && anchor.matches(candidateId)) {
                        resolvedAnchorIds.add(candidateId);
                    }
                }

                ImmutableList<String> anchorIdsList = resolvedAnchorIds.build();
                if (!anchorIdsList.isEmpty()) {
                    anchorIds.put(packId, anchorIdsList);
                }
            });
        }

        return new PackOverridesModel(resolvedOverrides.build(), anchorIds.build(), defaultPacks);
    }

    public Map<String, ResolvedPackOverride> getOverrides() {
        return this.overrides;
    }

    public List<String> getAnchorIds(String packId) {
        return this.anchorIds.getOrDefault(packId, ImmutableList.of());
    }

    public List<String> getDefaultPacks() {
        return this.defaultPacks;
    }

    public ResolvedPackOverride get(String packId) {
        return this.overrides.getOrDefault(packId, ResolvedPackOverride.EMPTY);
    }
}
