package fuzs.resourcepackoverrides.common.config.pack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;
import java.util.Optional;

public sealed interface PackSelection {
    MapCodec<PackSelection> MAP_CODEC = Type.CODEC.dispatchMap(PackSelection::type, Type::codec);
    Codec<PackSelection> CODEC = MAP_CODEC.codec()
            .withAlternative(Type.CODEC.xmap(Type::fallbackSelection, PackSelection::type));

    Type type();

    Optional<Boolean> isRequired();

    default boolean isUnsafe() {
        return !this.isRequired().orElse(true);
    }

    boolean isHidden();

    record Editable() implements PackSelection {
        public static final Editable DEFAULT = new Editable();
        public static final MapCodec<Editable> CODEC = MapCodec.unit(DEFAULT);

        @Override
        public Type type() {
            return Type.EDITABLE;
        }

        @Override
        public Optional<Boolean> isRequired() {
            return Optional.of(false);
        }

        @Override
        public boolean isHidden() {
            return false;
        }
    }

    record AlwaysOn(boolean hidden) implements PackSelection {
        public static final AlwaysOn DEFAULT = new AlwaysOn(false);
        public static final MapCodec<AlwaysOn> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(Codec.BOOL.optionalFieldOf(
                "hidden",
                false).forGetter(AlwaysOn::hidden)).apply(instance, AlwaysOn::new));

        @Override
        public Type type() {
            return Type.ALWAYS_ON;
        }

        @Override
        public Optional<Boolean> isRequired() {
            return Optional.of(true);
        }

        @Override
        public boolean isHidden() {
            return this.hidden;
        }
    }

    record Disabled() implements PackSelection {
        public static final Disabled DEFAULT = new Disabled();
        public static final MapCodec<Disabled> CODEC = MapCodec.unit(DEFAULT);

        @Override
        public Type type() {
            return Type.DISABLED;
        }

        @Override
        public Optional<Boolean> isRequired() {
            return Optional.of(false);
        }

        @Override
        public boolean isHidden() {
            return true;
        }
    }

    enum Type implements StringRepresentable {
        EDITABLE(Editable.CODEC, Editable.DEFAULT),
        ALWAYS_ON(AlwaysOn.CODEC, AlwaysOn.DEFAULT),
        DISABLED(Disabled.CODEC, Disabled.DEFAULT);

        public static final StringRepresentable.EnumCodec<Type> CODEC = StringRepresentable.fromEnum(Type::values);

        private final MapCodec<? extends PackSelection> codec;
        private final PackSelection fallbackSelection;

        Type(MapCodec<? extends PackSelection> codec, PackSelection fallbackSelection) {
            this.codec = codec;
            this.fallbackSelection = fallbackSelection;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public MapCodec<? extends PackSelection> codec() {
            return this.codec;
        }

        public PackSelection fallbackSelection() {
            return this.fallbackSelection;
        }
    }
}
