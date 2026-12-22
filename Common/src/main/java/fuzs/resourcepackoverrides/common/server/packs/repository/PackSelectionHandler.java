package fuzs.resourcepackoverrides.common.server.packs.repository;

import fuzs.resourcepackoverrides.common.config.PackConfigLoader;
import fuzs.resourcepackoverrides.common.config.PackOverride;
import fuzs.resourcepackoverrides.common.config.PackOverridesConfig;
import fuzs.resourcepackoverrides.common.config.PackSelectionMode;
import fuzs.resourcepackoverrides.common.services.ClientAbstractions;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;

import java.util.*;

public final class PackSelectionHandler {

    private PackSelectionHandler() {
        // NO-OP
    }

    public static void applyOverrides(Map<String, Pack> availablePacks) {
        PackOverridesConfig config = PackConfigLoader.get();
        for (Pack pack : availablePacks.values()) {
            PackOverrideApplier.apply(pack, config.resolveOverride(pack.getId()));
        }
    }

    public static List<String> getDefaultSelection(PackRepository repository) {
        List<String> defaultPackIds = PackConfigLoader.getDefaultResourcePacks(repository.getAvailableIds());
        Set<String> childIds = getChildIds(repository);
        PackOverridesConfig config = PackConfigLoader.get();
        List<String> defaultSelection = new ArrayList<>(defaultPackIds.size());
        for (int i = defaultPackIds.size() - 1; i >= 0; i--) {
            String id = defaultPackIds.get(i);
            if (!repository.isAvailable(id) || childIds.contains(id)) {
                continue;
            }

            PackOverride override = config.resolveOverride(id);
            if (override.effectiveSelection().orElse(PackSelectionMode.EDITABLE) == PackSelectionMode.ALWAYS_OFF) {
                continue;
            }

            defaultSelection.add(id);
        }

        return defaultSelection;
    }

    public static List<Pack> resolve(Map<String, Pack> availablePacks, List<Pack> baseSelectedPacks) {
        PackOverridesConfig config = PackConfigLoader.get();
        Collection<String> availableIds = availablePacks.keySet();
        List<String> baseSelectedIds = baseSelectedPacks.stream().map(Pack::getId).toList();
        Map<String, PackSelectionResolver.PackRule> rules = new HashMap<>();
        Map<String, List<String>> children = new HashMap<>();
        for (Pack pack : availablePacks.values()) {
            String id = pack.getId();
            PackOverride override = config.resolveOverride(id);
            rules.put(id,
                    new PackSelectionResolver.PackRule(toSelection(override.effectiveSelection()
                            .orElse(PackSelectionMode.EDITABLE)),
                            pack.getDefaultPosition() == Pack.Position.TOP,
                            pack.isFixedPosition()));
            List<Pack> packChildren = ClientAbstractions.INSTANCE.getChildren(pack);
            if (!packChildren.isEmpty()) {
                children.put(id, packChildren.stream().map(Pack::getId).toList());
            }
        }

        List<String> resolvedIds = PackSelectionResolver.resolve(availableIds,
                baseSelectedIds,
                rules,
                children,
                !PackConfigLoader.isFailedReloadLimitExceeded());
        List<Pack> resolvedPacks = new ArrayList<>(resolvedIds.size());
        for (String id : resolvedIds) {
            Pack pack = availablePacks.get(id);
            if (pack != null) {
                resolvedPacks.add(pack);
            }
        }

        return resolvedPacks;
    }

    private static Set<String> getChildIds(PackRepository repository) {
        Set<String> childIds = new HashSet<>();
        for (Pack pack : repository.getAvailablePacks()) {
            for (Pack child : ClientAbstractions.INSTANCE.getChildren(pack)) {
                childIds.add(child.getId());
            }
        }

        return childIds;
    }

    private static PackSelectionResolver.Selection toSelection(PackSelectionMode selection) {
        return switch (selection) {
            case ALWAYS_ON -> PackSelectionResolver.Selection.ALWAYS_ON;
            case ALWAYS_OFF -> PackSelectionResolver.Selection.ALWAYS_OFF;
            case EDITABLE -> PackSelectionResolver.Selection.EDITABLE;
        };
    }
}
