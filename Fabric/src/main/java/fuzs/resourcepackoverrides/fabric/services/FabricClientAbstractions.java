package fuzs.resourcepackoverrides.fabric.services;

import fuzs.resourcepackoverrides.common.services.ClientAbstractions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.List;

public final class FabricClientAbstractions implements ClientAbstractions {
    private static final Class<?> FABRIC_PACK_CLASS;
    private static final Method FABRIC_PACK_IS_HIDDEN_METHOD;

    static {
        Class<?> fabricPackClass = null;
        Method fabricPackIsHiddenMethod = null;
        try {
            fabricPackClass = Class.forName("net.fabricmc.fabric.impl.resource.pack.FabricPack");
            fabricPackIsHiddenMethod = fabricPackClass.getMethod("fabric$isHidden");
        } catch (Throwable throwable) {
            // Fabric API internals may be absent or change between versions.
        }

        FABRIC_PACK_CLASS = fabricPackClass;
        FABRIC_PACK_IS_HIDDEN_METHOD = fabricPackIsHiddenMethod;
    }

    @Override
    public ModLoader getModLoader() {
        return ModLoader.FABRIC;
    }

    @Override
    public Path getConfigDirectory() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public List<Pack> getChildren(Pack pack) {
        return List.of();
    }

    @Override
    public boolean isHidden(Pack pack) {
        if (FABRIC_PACK_CLASS == null || FABRIC_PACK_IS_HIDDEN_METHOD == null || !FABRIC_PACK_CLASS.isInstance(pack)) {
            return false;
        }

        try {
            return Boolean.TRUE.equals(FABRIC_PACK_IS_HIDDEN_METHOD.invoke(pack));
        } catch (Throwable throwable) {
            return false;
        }
    }

    @Override
    public Pack.Metadata createPackMetadata(Component descriptionComponent, PackCompatibility packCompatibility, Pack.Metadata existingMetadata) {
        return new Pack.Metadata(descriptionComponent,
                packCompatibility,
                existingMetadata.requestedFeatures(),
                existingMetadata.overlays());
    }
}
