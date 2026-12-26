package fuzs.resourcepackoverrides.common.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import fuzs.resourcepackoverrides.common.config.PackConfigLoader;
import fuzs.resourcepackoverrides.common.server.packs.repository.PackSelectionHandler;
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
                && screen.model.repository == minecraft.getResourcePackRepository() && (
                this.getSelfList() == screen.model.selected || this.getOtherList() == screen.model.selected);
    }

    @Shadow
    protected abstract List<Pack> getSelfList();

    @Shadow
    protected abstract List<Pack> getOtherList();

    @ModifyReturnValue(method = "canMoveUp", at = @At("RETURN"))
    public boolean canMoveUp$skipHidden(boolean canMoveUp) {
        return this.resourcepackoverrides$isResourcePackModel() ?
                this.resourcepackoverrides$canMoveWhileSkippingHidden(-1) : canMoveUp;
    }

    @ModifyReturnValue(method = "canMoveDown", at = @At("RETURN"))
    public boolean canMoveDown$skipHidden(boolean canMoveDown) {
        return this.resourcepackoverrides$isResourcePackModel() ?
                this.resourcepackoverrides$canMoveWhileSkippingHidden(1) : canMoveDown;
    }

    @Unique
    private boolean resourcepackoverrides$canMoveWhileSkippingHidden(int direction) {
        List<Pack> list = this.getSelfList();
        int index = list.indexOf(this.pack);
        if (index < 0) {
            return false;
        }

        int scanIndex = index + direction;
        while (scanIndex >= 0 && scanIndex < list.size()) {
            Pack entry = list.get(scanIndex);
            if (entry.isFixedPosition() || PackSelectionHandler.isPlacementLimited(this.pack.getId(), entry.getId())) {
                return false;
            }

            if (!PackConfigLoader.isHidden(entry.getId())) {
                return true;
            }

            scanIndex += direction;
        }

        return false;
    }

    @ModifyArg(method = "move",
               at = @At(value = "INVOKE", target = "Ljava/util/List;add(ILjava/lang/Object;)V"),
               index = 0)
    protected int move$skipHidden(int index, @Local(argsOnly = true) int direction) {
        if (!this.resourcepackoverrides$isResourcePackModel()) {
            return index;
        }

        List<Pack> list = this.getSelfList();
        int currentPos = index - direction;
        int scanIndex = direction < 0 ? index : index - 1;
        while (scanIndex >= 0 && scanIndex < list.size()) {
            Pack entry = list.get(scanIndex);
            if (entry.isFixedPosition() || PackSelectionHandler.isPlacementLimited(this.pack.getId(), entry.getId())) {
                return currentPos;
            }

            if (!PackConfigLoader.isHidden(entry.getId())) {
                return direction < 0 ? scanIndex : scanIndex + 1;
            }

            scanIndex += direction;
        }

        return currentPos;
    }

    @WrapOperation(method = "toggleSelection",
                   at = @At(value = "INVOKE",
                            target = "Lnet/minecraft/server/packs/repository/Pack$Position;insert(Ljava/util/List;Ljava/lang/Object;Ljava/util/function/Function;Z)I"))
    protected int toggleSelection$insertVisible(Pack.Position position, List<Pack> list, Object value, Function<Pack, PackSelectionConfig> converter, boolean reverse, Operation<Integer> original) {
        if (!this.resourcepackoverrides$isResourcePackModel()) {
            return original.call(position, list, value, converter, reverse);
        }

        Pack pack = (Pack) value;
        int placementIndex = PackSelectionHandler.findPlacementIndex(list, pack.getId());
        if (placementIndex >= 0) {
            list.add(placementIndex, pack);
            return placementIndex;
        }

        Pack.Position self = reverse ? position.opposite() : position;
        int index;
        if (self == Pack.Position.BOTTOM) {
            index = 0;
            while (index < list.size() && this.resourcepackoverrides$isHiddenOrFixed(list.get(index))) {
                index++;
            }
        } else {
            index = list.size() - 1;
            while (index >= 0 && this.resourcepackoverrides$isHiddenOrFixed(list.get(index))) {
                index--;
            }
            index++;
        }

        list.add(index, pack);
        return index;
    }

    @Unique
    private boolean resourcepackoverrides$isHiddenOrFixed(Pack pack) {
        return pack.isFixedPosition() || PackConfigLoader.isHidden(pack.getId());
    }
}
