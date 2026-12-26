package fuzs.resourcepackoverrides.common.config.pack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

public sealed interface PackFilter {
    MapCodec<PackFilter> MAP_CODEC = Type.CODEC.dispatchMap(PackFilter::type, Type::codec);
    Codec<PackFilter> CODEC = MAP_CODEC.codec()
            .withAlternative(Codec.STRING.xmap(Name::new, Name::name));

    Type type();

    boolean matches(String packId);

    record Name(String name) implements PackFilter {
        public static final MapCodec<Name> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("name").forGetter(Name::name)).apply(instance, Name::new));

        @Override
        public Type type() {
            return Type.NAME;
        }

        @Override
        public boolean matches(String packId) {
            return this.name.equals(packId);
        }
    }

    record Pattern(java.util.regex.Pattern pattern) implements PackFilter {
        public static final MapCodec<Pattern> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ExtraCodecs.PATTERN.fieldOf("pattern").forGetter(Pattern::pattern))
                .apply(instance, Pattern::new));

        @Override
        public Type type() {
            return Type.PATTERN;
        }

        @Override
        public boolean matches(String packId) {
            return this.pattern.matcher(packId).matches();
        }
    }

    enum Type implements StringRepresentable {
        NAME(Name.CODEC),
        PATTERN(Pattern.CODEC);

        public static final StringRepresentable.EnumCodec<Type> CODEC = StringRepresentable.fromEnum(Type::values);
        private final MapCodec<? extends PackFilter> codec;

        Type(MapCodec<? extends PackFilter> codec) {
            this.codec = codec;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public MapCodec<? extends PackFilter> codec() {
            return this.codec;
        }
    }
}
