package fuzs.resourcepackoverrides.common.config.pack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.StringRepresentable;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public sealed interface PackPlacement {
    Codec<List<PackFilter>> PACKS_CODEC = ExtraCodecs.compactListCodec(PackFilter.CODEC,
            ExtraCodecs.nonEmptyList(PackFilter.CODEC.listOf()));
    MapCodec<PackPlacement> MAP_CODEC = Type.CODEC.dispatchMap(PackPlacement::type, Type::codec);
    Codec<PackPlacement> CODEC = MAP_CODEC.codec();

    Type type();

    Optional<Anchor> anchor();

    record Before(List<PackFilter> packs) implements PackPlacement {
        public static final MapCodec<Before> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                PACKS_CODEC.fieldOf("packs").forGetter(Before::packs)).apply(instance, Before::new));

        public Before {
            packs = List.copyOf(packs);
        }

        @Override
        public Type type() {
            return Type.BEFORE;
        }

        @Override
        public Optional<Anchor> anchor() {
            return Optional.of(new Anchor(this.packs, true));
        }
    }

    record After(List<PackFilter> packs) implements PackPlacement {
        public static final MapCodec<After> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                PACKS_CODEC.fieldOf("packs").forGetter(After::packs)).apply(instance, After::new));

        public After {
            packs = List.copyOf(packs);
        }

        @Override
        public Type type() {
            return Type.AFTER;
        }

        @Override
        public Optional<Anchor> anchor() {
            return Optional.of(new Anchor(this.packs, false));
        }
    }

    record Anchor(List<PackFilter> packs, boolean before) {
        public Anchor {
            packs = List.copyOf(packs);
        }

        public boolean matches(String packId) {
            return this.packs.stream().anyMatch(filter -> filter.matches(packId));
        }
    }

    enum Type implements StringRepresentable {
        BEFORE(Before.CODEC),
        AFTER(After.CODEC);

        public static final StringRepresentable.EnumCodec<Type> CODEC = StringRepresentable.fromEnum(Type::values);
        private final MapCodec<? extends PackPlacement> codec;

        Type(MapCodec<? extends PackPlacement> codec) {
            this.codec = codec;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }

        public MapCodec<? extends PackPlacement> codec() {
            return this.codec;
        }
    }
}
