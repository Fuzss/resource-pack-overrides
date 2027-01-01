package fuzs.resourcepackoverrides.common.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fuzs.resourcepackoverrides.common.client.ResourcePackOverridesClient;
import fuzs.resourcepackoverrides.common.client.handler.PackOverrideManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.packs.PackSelectionModel;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.repository.Pack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import java.util.List;
import java.util.function.Function;

@Mixin(PackSelectionModel.EntryBase.class)
abstract class PackSelectionModelEntryBaseMixin {
    @Shadow
    @Final
    private Pack pack;

    @Unique
    private boolean resourcepackoverrides$isResourcePackModel() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.gui.screen() instanceof PackSelectionScreen screen
                && ResourcePackOverridesClient.isResourcePackSelectionScreen(screen) && (
                this.getSelfList() == screen.model.selected || this.getOtherList() == screen.model.selected);
    }

    @Shadow
    protected abstract List<Pack> getSelfList();

    @Shadow
    protected abstract List<Pack> getOtherList();

    @ModifyReturnValue(method = "canMoveUp", at = @At("RETURN"))
    public boolean canMoveUp$skipHidden(boolean canMoveUp) {
        return this.resourcepackoverrides$isResourcePackModel() ?
                PackOverrideManager.canMoveWhileSkippingHidden(this.getSelfList(), this.pack, -1) : canMoveUp;
    }

    @ModifyReturnValue(method = "canMoveDown", at = @At("RETURN"))
    public boolean canMoveDown$skipHidden(boolean canMoveDown) {
        return this.resourcepackoverrides$isResourcePackModel() ?
                PackOverrideManager.canMoveWhileSkippingHidden(this.getSelfList(), this.pack, 1) : canMoveDown;
    }

    @ModifyArg(method = "move",
               at = @At(value = "INVOKE", target = "Ljava/util/List;add(ILjava/lang/Object;)V"),
               index = 0)
    protected int move$skipHidden(int index, @Local(argsOnly = true) int direction) {
        return this.resourcepackoverrides$isResourcePackModel() ?
                PackOverrideManager.findMoveIndex(this.getSelfList(), this.pack.getId(), index, direction) : index;
    }

    @WrapOperation(method = "toggleSelection",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/server/packs/repository/Pack$Position;insert(Ljava/util/List;Ljava/lang/Object;Ljava/util/function/Function;Z)I"))
    protected int toggleSelection$insertVisible(Pack.Position position, List<Pack> list, Object value, Function<Pack, PackSelectionConfig> converter, boolean reverse, Operation<Integer> original) {
        if (!this.resourcepackoverrides$isResourcePackModel()) {
            return original.call(position, list, value, converter, reverse);
        }

        Pack pack = (Pack) value;
        if (!PackOverrideManager.requiresCustomInsertion(list, pack.getId())) {
            return original.call(position, list, value, converter, reverse);
        }

        return PackOverrideManager.insertPack(list, pack, position, reverse);
    }
}
