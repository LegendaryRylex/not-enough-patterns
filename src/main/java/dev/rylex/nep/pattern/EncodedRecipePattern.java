package dev.rylex.nep.pattern;

import appeng.api.stacks.GenericStack;
import appeng.core.definitions.AEItems;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

public record EncodedRecipePattern(
        ResourceLocation recipe,
        List<GenericStack> inputs,
        List<GenericStack> retained,
        List<GenericStack> worn,
        GenericStack result,
        List<GenericStack> byproducts) {

    public EncodedRecipePattern {
        inputs = List.copyOf(inputs);
        retained = List.copyOf(retained);
        worn = List.copyOf(worn);
        byproducts = List.copyOf(byproducts);
    }

    public EncodedRecipePattern(
            ResourceLocation recipe,
            List<GenericStack> inputs,
            List<GenericStack> retained,
            List<GenericStack> worn,
            GenericStack result) {
        this(recipe, inputs, retained, worn, result, List.of());
    }

    public EncodedRecipePattern(ResourceLocation recipe, List<GenericStack> inputs, GenericStack result) {
        this(recipe, inputs, List.of(), List.of(), result);
    }

    public EncodedRecipePattern(
            ResourceLocation recipe, List<GenericStack> inputs, List<GenericStack> retained, GenericStack result) {
        this(recipe, inputs, retained, List.of(), result);
    }

    public static final Codec<EncodedRecipePattern> CODEC = RecordCodecBuilder.create(builder -> builder.group(
                    ResourceLocation.CODEC.fieldOf("recipe").forGetter(EncodedRecipePattern::recipe),
                    GenericStack.FAULT_TOLERANT_LIST_CODEC.fieldOf("inputs").forGetter(EncodedRecipePattern::inputs),
                    GenericStack.FAULT_TOLERANT_LIST_CODEC
                            .optionalFieldOf("retained", List.of())
                            .forGetter(EncodedRecipePattern::retained),
                    GenericStack.FAULT_TOLERANT_LIST_CODEC
                            .optionalFieldOf("worn", List.of())
                            .forGetter(EncodedRecipePattern::worn),
                    GenericStackCodecs.FAULT_TOLERANT.fieldOf("result").forGetter(EncodedRecipePattern::result),
                    GenericStack.FAULT_TOLERANT_LIST_CODEC
                            .optionalFieldOf("byproducts", List.of())
                            .forGetter(EncodedRecipePattern::byproducts))
            .apply(builder, EncodedRecipePattern::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, EncodedRecipePattern> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC,
            EncodedRecipePattern::recipe,
            GenericStack.STREAM_CODEC.apply(ByteBufCodecs.list()),
            EncodedRecipePattern::inputs,
            GenericStack.STREAM_CODEC.apply(ByteBufCodecs.list()),
            EncodedRecipePattern::retained,
            GenericStack.STREAM_CODEC.apply(ByteBufCodecs.list()),
            EncodedRecipePattern::worn,
            GenericStack.STREAM_CODEC,
            EncodedRecipePattern::result,
            GenericStack.STREAM_CODEC.apply(ByteBufCodecs.list()),
            EncodedRecipePattern::byproducts,
            EncodedRecipePattern::new);

    public boolean containsMissingContent() {
        if (AEItems.MISSING_CONTENT.is(result.what())) {
            return true;
        }
        return Stream.of(inputs, retained, worn, byproducts)
                .flatMap(List::stream)
                .anyMatch(stack -> AEItems.MISSING_CONTENT.is(stack.what()));
    }
}
