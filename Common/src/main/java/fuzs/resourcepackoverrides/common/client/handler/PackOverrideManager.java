package fuzs.resourcepackoverrides.common.client.handler;

import fuzs.resourcepackoverrides.common.ResourcePackOverrides;
import fuzs.resourcepackoverrides.common.client.model.PackOverridesModel;
import fuzs.resourcepackoverrides.common.client.model.PackPlacementHelper;
import fuzs.resourcepackoverrides.common.client.model.PackSelectionResolver;
import fuzs.resourcepackoverrides.common.config.PackConfigLoader;
import fuzs.resourcepackoverrides.common.config.override.ResolvedPackOverride;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import fuzs.resourcepackoverrides.common.services.ClientAbstractions;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.function.Consumer;

public final class PackOverrideManager {
    @Nullable
    private static PackOverridesModel model;

    private PackOverrideManager() {
        // NO-OP
    }

    public static void reload(Collection<Pack> availablePacks, Consumer<String> warnings) {
        Map<String, List<String>> children = getChildren(availablePacks);
        Set<String> targetableIds = getTargetableIds(availablePacks, children);
        PackConfigLoader.reload(warnings);
        model = buildModel(targetableIds, warnings);
    }

    public static PackOverridesModel getModel() {
        return model != null ? model : PackOverridesModel.EMPTY;
    }

    public static void applyOverrides(Map<String, Pack> availablePacks, boolean includeConfiguredPacks, Consumer<String> warnings) {
        Map<String, List<String>> children = getChildren(availablePacks.values());
        Set<String> targetableIds = getTargetableIds(availablePacks.values(), children);
        if (model == null || !model.getOverrides().keySet().equals(targetableIds)) {
            model = buildModel(targetableIds, warnings);
        }

        for (Pack pack : availablePacks.values()) {
            if (targetableIds.contains(pack.getId())) {
                model.get(pack.getId()).apply(pack, includeConfiguredPacks, warnings);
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

    public static boolean isPlacementLimited(String firstId, String secondId) {
        return PackPlacementHelper.isPlacementLimited(getModel(), firstId, secondId);
    }

    public static int findPlacementIndex(List<Pack> targetList, String subjectId) {
        return PackPlacementHelper.findPlacementIndex(getModel(), targetList, subjectId);
    }

    public static boolean canMoveWhileSkippingHidden(List<Pack> list, Pack pack, int direction) {
        int index = list.indexOf(pack);
        if (index < 0) {
            return false;
        }

        int scanIndex = index + direction;
        while (scanIndex >= 0 && scanIndex < list.size()) {
            Pack entry = list.get(scanIndex);
            if (entry.isFixedPosition() || isPlacementLimited(pack.getId(), entry.getId())) {
                return false;
            }

            if (!isHidden(entry.getId())) {
                return true;
            }

            scanIndex += direction;
        }

        return false;
    }

    public static int findMoveIndex(List<Pack> list, String packId, int index, int direction) {
        int currentPos = index - direction;
        int scanIndex = direction < 0 ? index : index - 1;
        while (scanIndex >= 0 && scanIndex < list.size()) {
            Pack entry = list.get(scanIndex);
            if (entry.isFixedPosition() || isPlacementLimited(packId, entry.getId())) {
                return currentPos;
            }

            if (!isHidden(entry.getId())) {
                return direction < 0 ? scanIndex : scanIndex + 1;
            }

            scanIndex += direction;
        }

        return currentPos;
    }

    public static boolean requiresCustomInsertion(List<Pack> list, String packId) {
        return PackPlacementHelper.getAnchor(getModel(), packId).isPresent() || list.stream()
                .anyMatch(pack -> isHidden(pack.getId()));
    }

    public static int insertPack(List<Pack> list, Pack pack, Pack.Position position, boolean reverse) {
        int placementIndex = PackPlacementHelper.findPlacementIndex(getModel(), list, pack.getId());
        if (placementIndex >= 0) {
            list.add(placementIndex, pack);
            return placementIndex;
        }

        Pack.Position self = reverse ? position.opposite() : position;
        int index;
        if (self == Pack.Position.BOTTOM) {
            index = 0;
            while (index < list.size() && isHiddenOrFixed(list.get(index))) {
                index++;
            }
        } else {
            index = list.size() - 1;
            while (index >= 0 && isHiddenOrFixed(list.get(index))) {
                index--;
            }
            index++;
        }

        list.add(index, pack);
        return index;
    }

    private static boolean isHiddenOrFixed(Pack pack) {
        return pack.isFixedPosition() || isHidden(pack.getId());
    }

    private static PackOverridesModel buildModel(Collection<String> targetableIds, Consumer<String> warnings) {
        return PackOverridesModel.resolve(PackConfigLoader.get(), targetableIds, warnings);
    }

    public static Set<String> getTargetableIds(Collection<Pack> availablePacks) {
        return getTargetableIds(availablePacks, getChildren(availablePacks));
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
            List<String> childIds = ClientAbstractions.INSTANCE.getChildren(pack).stream().map(Pack::getId).toList();
            if (!childIds.isEmpty()) {
                children.put(pack.getId(), childIds);
            }
        }

        return children;
    }
}
