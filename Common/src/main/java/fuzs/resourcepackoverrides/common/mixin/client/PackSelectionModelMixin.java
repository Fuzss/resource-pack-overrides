package fuzs.resourcepackoverrides.common.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import fuzs.resourcepackoverrides.common.client.handler.PackOverrideManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.server.packs.repository.PackRepository;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.stream.Stream;

// Run after Fabric Api, so loader-hidden packs are already filtered.
@Mixin(value = PackSelectionModel.class, priority = 2000)
abstract class PackSelectionModelMixin {
    @Shadow
    @Final
    public PackRepository repository;

    @ModifyReturnValue(method = "getSelected", at = @At("RETURN"))
    public Stream<PackSelectionModel.Entry> getSelected$filterHidden(Stream<PackSelectionModel.Entry> entries) {
        if (this.repository != Minecraft.getInstance().getResourcePackRepository()) {
            return entries;
        }

        return entries.filter((PackSelectionModel.Entry entry) -> {
            return !PackOverrideManager.isHidden(entry.getId());
        });
    }

    @ModifyReturnValue(method = "getUnselected", at = @At("RETURN"))
    public Stream<PackSelectionModel.Entry> getUnselected$filterHidden(Stream<PackSelectionModel.Entry> entries) {
        if (this.repository != Minecraft.getInstance().getResourcePackRepository()) {
            return entries;
        }

        return entries.filter((PackSelectionModel.Entry entry) -> {
            return !PackOverrideManager.isHidden(entry.getId());
        });
    }
}
