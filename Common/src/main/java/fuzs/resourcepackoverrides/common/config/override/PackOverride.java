package fuzs.resourcepackoverrides.common.config.override;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fuzs.resourcepackoverrides.common.config.pack.PackPlacement;
import fuzs.resourcepackoverrides.common.config.pack.PackSelection;
import fuzs.resourcepackoverrides.common.util.CodecExtras;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.server.packs.repository.Pack;

import java.util.Collection;
import java.util.Optional;
import java.util.function.Consumer;

public record PackOverride(Optional<Component> title,
                           Optional<Component> description,
                           Optional<PackSelection> selection,
                           Optional<Pack.Position> defaultPosition,
                           Optional<PackPlacement> placement,
                           Optional<Boolean> forceCompatible,
                           Optional<Boolean> unlockPosition) {
    public static final PackOverride EMPTY = new PackOverride(Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty());
    public static final Codec<PackOverride> CODEC = RecordCodecBuilder.create((RecordCodecBuilder.Instance<PackOverride> instance) -> {
        return instance.group(ComponentSerialization.CODEC.optionalFieldOf("title").forGetter(PackOverride::title),
                        ComponentSerialization.CODEC.optionalFieldOf("description").forGetter(PackOverride::description),
                        PackSelection.CODEC.optionalFieldOf("selection").forGetter(PackOverride::selection),
                        CodecExtras.fromEnum(Pack.Position::values)
                                .optionalFieldOf("default_position")
                                .forGetter(PackOverride::defaultPosition),
                        PackPlacement.CODEC.optionalFieldOf("placement").forGetter(PackOverride::placement),
                        Codec.BOOL.optionalFieldOf("force_compatible").forGetter(PackOverride::forceCompatible),
                        Codec.BOOL.optionalFieldOf("unlock_position").forGetter(PackOverride::unlockPosition))
                .apply(instance, PackOverride::new);
    });

    public void validate(Collection<String> availableIds, Consumer<String> warnings) {
        this.placement().ifPresent((PackPlacement placement) -> {
            placement.validate(availableIds, warnings);
        });
    }

    public PackOverride merge(PackOverride other) {
        return new PackOverride(other.title.isPresent() ? other.title : this.title,
                other.description.isPresent() ? other.description : this.description,
                other.selection.isPresent() ? other.selection : this.selection,
                other.defaultPosition.isPresent() ? other.defaultPosition : this.defaultPosition,
                other.placement.isPresent() ? other.placement : this.placement,
                other.forceCompatible.isPresent() ? other.forceCompatible : this.forceCompatible,
                other.unlockPosition.isPresent() ? other.unlockPosition : this.unlockPosition);
    }
}
