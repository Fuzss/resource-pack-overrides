package fuzs.resourcepackoverrides.common.util;

import com.google.common.collect.ImmutableMap;
import com.mojang.serialization.Codec;
import net.minecraft.util.ExtraCodecs;

import java.util.Arrays;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Additional codecs similar to {@link ExtraCodecs}.
 */
public final class CodecExtras {
    private CodecExtras() {
        // NO-OP
    }

    /**
     * Create an {@link Enum} codec.
     *
     * @param enumValues the enum values
     * @param <E>        the enum type
     * @return the codec
     */
    public static <E extends Enum<E>> Codec<E> fromEnum(Supplier<E[]> enumValues) {
        return fromEnumWithMapping(enumValues, (E enumConstant) -> enumConstant.name().toLowerCase(Locale.ROOT));
    }

    /**
     * Create an {@link Enum} codec.
     *
     * @param enumValues  the enum values
     * @param keyFunction the string key extractor
     * @param <E>         the enum type
     * @return the codec
     */
    public static <E extends Enum<E>> Codec<E> fromEnumWithMapping(Supplier<E[]> enumValues, Function<E, String> keyFunction) {
        E[] enums = enumValues.get();
        Function<String, E> function = Arrays.stream(enums)
                .collect(ImmutableMap.toImmutableMap(keyFunction, Function.identity()))::get;
        return Codec.stringResolver(keyFunction, function);
    }
}
