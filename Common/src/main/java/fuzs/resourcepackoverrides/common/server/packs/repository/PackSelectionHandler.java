package fuzs.resourcepackoverrides.common.server.packs.repository;

import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.config.PackConfigLoader;
import fuzs.resourcepackoverrides.common.config.PackOverridesConfig;
import fuzs.resourcepackoverrides.common.config.override.ResolvedPackOverride;
import fuzs.resourcepackoverrides.common.config.pack.PackPlacement;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import fuzs.resourcepackoverrides.common.services.ClientAbstractions;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;

import java.util.*;
import java.util.function.Consumer;

public final class PackSelectionHandler {

    private PackSelectionHandler() {
        // NO-OP
    }

    public static void applyOverrides(Map<String, Pack> availablePacks) {
        applyOverrides(availablePacks, ResourcePackOverrides.LOGGER::warn);
    }

    public static void applyOverrides(Map<String, Pack> availablePacks, Consumer<String> warnings) {
        PackOverridesConfig config = PackConfigLoader.get();
        config.validate(availablePacks.keySet(), warnings);
        for (Pack pack : availablePacks.values()) {
            config.resolveOverride(pack.getId()).apply(pack, warnings);
        }
    }

    /**
     * Runs after vanilla sanitizing, default injection, and our resolver have all run.
     *
     * @see net.minecraft.client.Options#updateResourcePacks(PackRepository)
     */
    public static void syncResolvedResourcePacks(PackRepository repository, List<String> resolvedPacks, List<String> resolvedIncompatiblePacks) {
        for (Pack pack : repository.getSelectedPacks()) {
            if (!pack.isFixedPosition()) {
                resolvedPacks.add(pack.getId());
                if (!pack.getCompatibility().isCompatible()) {
                    resolvedIncompatiblePacks.add(pack.getId());
                }
            }
        }
    }

    public static List<String> getDefaultSelection(PackRepository repository) {
        return getDefaultSelection(repository, ResourcePackOverrides.LOGGER::warn);
    }

    public static List<String> getDefaultSelection(PackRepository repository, Consumer<String> warnings) {
        List<String> defaultPackIds = PackConfigLoader.getDefaultResourcePacks(repository.getAvailableIds(), warnings);
        Set<String> groupIds = getGroupIds(repository);
        PackOverridesConfig config = PackConfigLoader.get();
        Set<String> protectedIds = ClientAbstractions.INSTANCE.getProtectedIds();
        List<String> defaultSelection = new ArrayList<>(defaultPackIds.size());
        for (int i = defaultPackIds.size() - 1; i >= 0; i--) {
            String id = defaultPackIds.get(i);
            if (!repository.isAvailable(id) || groupIds.contains(id)) {
                continue;
            }

            ResolvedPackOverride override = config.resolveOverride(id);
            if (protectedIds.contains(id) || override.getPackSelection().type() != PackSelection.Type.DISABLED) {
                defaultSelection.add(id);
            }
        }

        return defaultSelection;
    }

    public static List<Pack> resolve(Map<String, Pack> availablePacks, List<Pack> baseSelectedPacks) {
        Map<String, List<String>> children = new HashMap<>();
        for (Pack pack : availablePacks.values()) {
            List<Pack> packChildren = ClientAbstractions.INSTANCE.getChildren(pack);
            if (!packChildren.isEmpty()) {
                children.put(pack.getId(), packChildren.stream().map(Pack::getId).toList());
            }
        }

        return PackSelectionResolver.resolve(availablePacks.values(),
                baseSelectedPacks,
                PackConfigLoader.get(),
                children,
                !PackConfigLoader.isFailedReloadLimitExceeded(),
                ResourcePackOverrides.LOGGER::warn);
    }

    public static boolean isPlacementLimited(String firstId, String secondId) {
        return !firstId.equals(secondId) && (isAnchorFor(firstId, secondId) || isAnchorFor(secondId, firstId));
    }

    public static int findPlacementIndex(List<Pack> targetList, String subjectId) {
        Optional<PackPlacement.Anchor> anchor = getPlacementAnchor(subjectId);
        if (anchor.isEmpty()) {
            return -1;
        }

        Set<String> groupIds = new HashSet<>();
        for (Pack entry : targetList) {
            if (anchor.get().matches(entry.getId())) {
                collectGroupIds(entry, groupIds);
            }
        }

        int earliest = Integer.MAX_VALUE;
        int latest = -1;
        for (int i = 0; i < targetList.size(); i++) {
            if (groupIds.contains(targetList.get(i).getId())) {
                earliest = Math.min(earliest, i);
                latest = Math.max(latest, i);
            }
        }

        if (latest < 0) {
            return -1;
        }

        return anchor.get().before() ? earliest : latest + 1;
    }

    private static boolean isAnchorFor(String subjectId, String anchorId) {
        return getPlacementAnchor(subjectId).map(anchor -> anchor.matches(anchorId)).orElse(false);
    }

    private static Optional<PackPlacement.Anchor> getPlacementAnchor(String packId) {
        return PackConfigLoader.get().resolveOverride(packId).placement().flatMap(PackPlacement::anchor);
    }

    private static void collectGroupIds(Pack pack, Set<String> groupIds) {
        if (!groupIds.add(pack.getId())) {
            return;
        }

        for (Pack child : ClientAbstractions.INSTANCE.getChildren(pack)) {
            collectGroupIds(child, groupIds);
        }
    }

    private static Set<String> getGroupIds(PackRepository repository) {
        Set<String> groupIds = new HashSet<>();
        for (Pack pack : repository.getAvailablePacks()) {
            for (Pack child : ClientAbstractions.INSTANCE.getChildren(pack)) {
                groupIds.add(child.getId());
            }
        }

        return groupIds;
    }
}
