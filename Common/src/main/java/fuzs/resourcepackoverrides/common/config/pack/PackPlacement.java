package fuzs.resourcepackoverrides.common.config.pack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.StringRepresentable;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

public sealed interface PackPlacement {
    MapCodec<PackPlacement> MAP_CODEC = Type.CODEC.dispatchMap(PackPlacement::type, Type::codec);
    Codec<PackPlacement> CODEC = MAP_CODEC.codec();

    Type type();

    Optional<Anchor> anchor();

    default void validate(Collection<String> availableIds, Consumer<String> warnings) {
        this.anchor().ifPresent((Anchor anchor) -> {
            for (PackFilter filter : anchor.packs()) {
                if (availableIds.stream().noneMatch(filter::matches)) {
                    warnings.accept(
                            "Placement anchor filter " + filter.displayValue() + " did not match any available pack");
                }
            }
        });
    }

    record Before(List<PackFilter> packs) implements PackPlacement {
        public static final MapCodec<Before> CODEC = RecordCodecBuilder.mapCodec((RecordCodecBuilder.Instance<Before> instance) -> instance.group(
                PackFilter.LIST_CODEC.fieldOf("packs").forGetter(Before::packs)).apply(instance, Before::new));

        public Before {
            if (packs.isEmpty()) {
                throw new IllegalArgumentException("Placement anchor filter must not be empty");
            }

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
        public static final MapCodec<After> CODEC = RecordCodecBuilder.mapCodec((RecordCodecBuilder.Instance<After> instance) -> instance.group(
                PackFilter.LIST_CODEC.fieldOf("packs").forGetter(After::packs)).apply(instance, After::new));

        public After {
            if (packs.isEmpty()) {
                throw new IllegalArgumentException("Placement anchor filter must not be empty");
            }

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
            return this.packs.stream().anyMatch((PackFilter filter) -> filter.matches(packId));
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
