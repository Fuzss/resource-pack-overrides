package fuzs.resourcepackoverrides.common.config.pack;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;

public sealed interface PackFilter {
    MapCodec<PackFilter> MAP_CODEC = Type.CODEC.dispatchMap(PackFilter::type, Type::codec);
    Codec<PackFilter> CODEC = Codec.either(MAP_CODEC.codec(), Codec.STRING)
            .xmap((Either<PackFilter, String> either) -> {
                return either.map(Function.identity(), Name::new);
            }, (PackFilter filter) -> {
                return filter instanceof Name(String name) ? Either.right(name) : Either.left(filter);
            });
    Codec<List<PackFilter>> LIST_CODEC = ExtraCodecs.compactListCodec(CODEC, ExtraCodecs.nonEmptyList(CODEC.listOf()));

    Type type();

    String displayValue();

    boolean matches(String packId);

    record Name(String name) implements PackFilter {
        public static final MapCodec<Name> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(Codec.STRING.fieldOf(
                "name").forGetter(Name::name)).apply(instance, Name::new));

        @Override
        public Type type() {
            return Type.NAME;
        }

        @Override
        public String displayValue() {
            return this.name;
        }

        @Override
        public boolean matches(String packId) {
            return this.name.equals(packId);
        }
    }

    record Pattern(java.util.regex.Pattern pattern) implements PackFilter {
        public static final MapCodec<Pattern> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(ExtraCodecs.PATTERN.fieldOf(
                "pattern").forGetter(Pattern::pattern)).apply(instance, Pattern::new));

        @Override
        public Type type() {
            return Type.PATTERN;
        }

        @Override
        public String displayValue() {
            return this.pattern.pattern();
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
