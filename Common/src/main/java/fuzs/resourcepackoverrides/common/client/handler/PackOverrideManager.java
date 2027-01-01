package fuzs.resourcepackoverrides.common.client.handler;

import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.client.model.PackOverridesModel;
import fuzs.resourcepackoverrides.common.client.model.PackPlacementHelper;
import fuzs.resourcepackoverrides.common.client.model.PackSelectionResolver;
import fuzs.resourcepackoverrides.common.config.PackConfigLoader;
import fuzs.resourcepackoverrides.common.config.PackOverridesConfig;
import fuzs.resourcepackoverrides.common.config.override.ResolvedPackOverride;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import fuzs.resourcepackoverrides.common.services.ClientAbstractions;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.function.Consumer;

public final class PackOverrideManager {
    @Nullable
    private static PackOverridesModel model;
    @Nullable
    private static Map<String, Boolean> originalRequired;
    private static int failedReloads;

    private PackOverrideManager() {
        // NO-OP
    }

    public static void reload(Collection<Pack> availablePacks) {
        reload(availablePacks, ResourcePackOverrides.LOGGER::warn);
    }

    public static void reload(Collection<Pack> availablePacks, Consumer<String> warnings) {
        Map<String, List<String>> children = getChildren(availablePacks);
        Set<String> targetableIds = getTargetableIds(availablePacks, children);
        PackConfigLoader.reload(warnings);
        failedReloads = 0;
        model = buildModel(targetableIds, warnings);
    }

    public static PackOverridesModel getModel() {
        return model != null ? model : PackOverridesModel.EMPTY;
    }

    public static void applyOverrides(Map<String, Pack> availablePacks) {
        applyOverrides(availablePacks, ResourcePackOverrides.LOGGER::warn);
    }

    public static void applyOverrides(Map<String, Pack> availablePacks, Consumer<String> warnings) {
        Map<String, List<String>> children = getChildren(availablePacks.values());
        Set<String> targetableIds = getTargetableIds(availablePacks.values(), children);
        Map<String, Boolean> originalRequiredBuilder = new HashMap<>();
        for (Pack pack : availablePacks.values()) {
            if (targetableIds.contains(pack.getId())) {
                originalRequiredBuilder.put(pack.getId(), pack.isRequired());
            }
        }

        originalRequired = Map.copyOf(originalRequiredBuilder);
        if (model == null || !model.getOverrides().keySet().equals(targetableIds)) {
            model = buildModel(targetableIds, warnings);
        }

        boolean includeConfiguredPacks = !isFailedReloadLimitExceeded();
        for (Pack pack : availablePacks.values()) {
            if (targetableIds.contains(pack.getId())) {
                model.get(pack.getId()).apply(pack, includeConfiguredPacks, warnings);
            }
        }
    }

    public static void resetRequiredSelection(Collection<Pack> availablePacks) {
        if (originalRequired == null) {
            return;
        }

        for (Pack pack : availablePacks) {
            Boolean required = originalRequired.get(pack.getId());
            if (required != null && required != pack.isRequired()) {
                pack.selectionConfig = new PackSelectionConfig(required,
                        pack.getDefaultPosition(),
                        pack.isFixedPosition());
            }
        }
    }

    public static List<Pack> resolve(Map<String, Pack> availablePacks, List<Pack> baseSelectedPacks) {
        return resolve(availablePacks, baseSelectedPacks, ResourcePackOverrides.LOGGER::warn);
    }

    public static List<Pack> resolve(Map<String, Pack> availablePacks, List<Pack> baseSelectedPacks, Consumer<String> warnings) {
        Map<String, List<String>> children = getChildren(availablePacks.values());
        Set<String> protectedIds = ClientAbstractions.INSTANCE.getProtectedIds();
        return PackSelectionResolver.resolve(availablePacks.values(),
                baseSelectedPacks,
                getModel(),
                children,
                protectedIds,
                warnings);
    }

    public static List<String> getDefaultSelection(PackRepository repository) {
        PackOverridesModel overrides = getModel();
        List<String> defaultPackIds = overrides.getDefaultPacks();
        Map<String, List<String>> children = getChildren(repository.getAvailablePacks());
        Set<String> targetableIds = getTargetableIds(repository.getAvailablePacks(), children);
        Set<String> protectedIds = ClientAbstractions.INSTANCE.getProtectedIds();
        List<String> defaultSelection = new ArrayList<>(defaultPackIds.size());
        for (int i = defaultPackIds.size() - 1; i >= 0; i--) {
            String id = defaultPackIds.get(i);
            if (!targetableIds.contains(id)) {
                continue;
            }

            ResolvedPackOverride override = overrides.get(id);
            if (protectedIds.contains(id) || override.getPackSelection().type() != PackSelection.Type.DISABLED) {
                defaultSelection.add(id);
            }
        }

        return defaultSelection;
    }

    /**
     * Runs after vanilla sanitizing, default injection, and our resolver have all run.
     *
     * @see net.minecraft.client.Options#updateResourcePacks(PackRepository)
     */
    public static void syncResolvedResourcePacks(PackRepository repository, List<String> resolvedPacks, List<String> resolvedIncompatiblePacks) {
        for (Pack pack : repository.getSelectedPacks()) {
            if (!pack.isFixedPosition() && !ClientAbstractions.INSTANCE.isHidden(pack)) {
                resolvedPacks.add(pack.getId());
                if (!pack.getCompatibility().isCompatible()) {
                    resolvedIncompatiblePacks.add(pack.getId());
                }
            }
        }
    }

    public static boolean isHidden(String packId) {
        return getModel().get(packId).getPackSelection().isHidden();
    }

    public static boolean hasDescriptionOverride(String packId) {
        return getModel().get(packId).description().isPresent();
    }

    public static void incrementFailedReloads() {
        failedReloads++;
    }

    public static boolean isFailedReloadLimitExceeded() {
        return failedReloads > PackConfigLoader.get()
                .failedReloadsPerSession()
                .orElse(PackOverridesConfig.DEFAULT_FAILED_RELOADS_PER_SESSION);
    }

    public static boolean isPlacementLimited(String firstId, String secondId) {
        return PackPlacementHelper.isPlacementLimited(getModel(), firstId, secondId);
    }

    public static int findPlacementIndex(List<Pack> targetList, String subjectId) {
        return PackPlacementHelper.findPlacementIndex(getModel(), targetList, subjectId);
    }

    private static PackOverridesModel buildModel(Collection<String> targetableIds, Consumer<String> warnings) {
        return PackOverridesModel.resolve(PackConfigLoader.get(), targetableIds, warnings);
    }

    private static Set<String> getTargetableIds(Collection<Pack> availablePacks, Map<String, List<String>> children) {
        Set<String> childIds = new HashSet<>();
        for (List<String> packChildren : children.values()) {
            childIds.addAll(packChildren);
        }

        Set<String> targetableIds = new LinkedHashSet<>();
        for (Pack pack : availablePacks) {
            if (!ClientAbstractions.INSTANCE.isHidden(pack) && !childIds.contains(pack.getId())) {
                targetableIds.add(pack.getId());
            }
        }

        return targetableIds;
    }

    private static Map<String, List<String>> getChildren(Collection<Pack> packs) {
        Map<String, List<String>> children = new HashMap<>();
        for (Pack pack : packs) {
            List<String> childIds = ClientAbstractions.INSTANCE.getChildren(pack)
                    .stream()
                    .map(Pack::getId)
                    .toList();
            if (!childIds.isEmpty()) {
                children.put(pack.getId(), childIds);
            }
        }

        return children;
    }
}
