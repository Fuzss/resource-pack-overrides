package fuzs.resourcepackoverrides.common.config.pack;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public sealed interface PackSelection {
    MapCodec<PackSelection> MAP_CODEC = Type.CODEC.dispatchMap(PackSelection::type, Type::codec);
    Codec<PackSelection> SHORT_CODEC = Type.CODEC.xmap(Type::getDefaultInstance, PackSelection::type);
    Codec<PackSelection> CODEC = Codec.either(MAP_CODEC.codec(), SHORT_CODEC)
            .xmap(Either::unwrap, (PackSelection selection) -> {
                return selection.type().getDefaultInstance().equals(selection) ? Either.right(selection) :
                        Either.left(selection);
            });

    Type type();

    boolean isRequired();

    boolean isHidden();

    record Editable() implements PackSelection {
        public static final Editable DEFAULT = new Editable();
        public static final MapCodec<Editable> CODEC = MapCodec.unit(DEFAULT);

        @Override
        public Type type() {
            return Type.EDITABLE;
        }

        @Override
        public boolean isRequired() {
            return false;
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
        public boolean isRequired() {
            return true;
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
        public boolean isRequired() {
            return false;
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
        private final PackSelection defaultInstance;

        Type(MapCodec<? extends PackSelection> codec, PackSelection defaultInstance) {
            this.codec = codec;
            this.defaultInstance = defaultInstance;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public MapCodec<? extends PackSelection> codec() {
            return this.codec;
        }

        public PackSelection getDefaultInstance() {
            return this.defaultInstance;
        }
    }
}
