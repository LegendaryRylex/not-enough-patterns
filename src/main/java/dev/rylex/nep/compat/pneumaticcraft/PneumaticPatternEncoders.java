package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.GenericStack;
import dev.rylex.nep.NepConfig;
import dev.rylex.nep.decoder.DecoderModule;
import dev.rylex.nep.pattern.AmadronPattern;
import dev.rylex.nep.pattern.AssemblyLinePattern;
import dev.rylex.nep.pattern.EtchingPattern;
import dev.rylex.nep.pattern.FluidMixingPattern;
import dev.rylex.nep.pattern.PatternStacks;
import dev.rylex.nep.pattern.PressureChamberPattern;
import dev.rylex.nep.pattern.RefiningPattern;
import dev.rylex.nep.pattern.ThermopneumaticPattern;
import dev.rylex.nep.pattern.encoding.EncodedIngredients;
import dev.rylex.nep.pattern.encoding.PatternConverters;
import dev.rylex.nep.pattern.encoding.PatternFallback;
import dev.rylex.nep.pattern.encoding.SyntheticRecipes;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import me.desht.pneumaticcraft.api.crafting.recipe.AmadronRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.AssemblyRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.FluidMixerRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.PressureChamberRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.RefineryRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.ThermoPlantRecipe;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

final class PneumaticPatternEncoders {
    private PneumaticPatternEncoders() {}

    @FunctionalInterface
    private interface Encoder {
        ItemStack encode(
                ResourceLocation recipe, List<GenericStack> inputs, GenericStack result, List<GenericStack> byproducts);
    }

    static void register() {
        SyntheticRecipes.register((recipe, level) -> PcbEtching.byId(recipe) != null);
        SyntheticRecipes.register((recipe, level) -> PneumaticRecipeResolver.isAmadronOffer(recipe));
        PatternConverters.register(
                DecoderModule.PNEUMATICCRAFT,
                ThermoPlantRecipe.class,
                (encoded, holder, level) -> convert(
                        encoded,
                        holder,
                        NepConfig::pneumaticcraftThermoPlantPatterns,
                        PneumaticRecipeIngredients::thermoPlant,
                        ThermopneumaticPattern::encode));
        PatternConverters.register(
                DecoderModule.PNEUMATICCRAFT,
                FluidMixerRecipe.class,
                (encoded, holder, level) -> convert(
                        encoded,
                        holder,
                        NepConfig::pneumaticcraftFluidMixingPatterns,
                        PneumaticRecipeIngredients::fluidMixer,
                        FluidMixingPattern::encode));
        PatternConverters.register(
                DecoderModule.PNEUMATICCRAFT,
                RefineryRecipe.class,
                (encoded, holder, level) -> convert(
                        encoded,
                        holder,
                        NepConfig::pneumaticcraftRefinery,
                        PneumaticRecipeIngredients::refinery,
                        RefiningPattern::encode));
        PatternConverters.register(
                DecoderModule.PNEUMATICCRAFT,
                PressureChamberRecipe.class,
                (encoded, holder, level) -> convert(
                        encoded,
                        holder,
                        NepConfig::pneumaticcraftPressureChamberPatterns,
                        PneumaticRecipeIngredients::pressureChamber,
                        PressureChamberPattern::encode));
        PatternConverters.register(
                DecoderModule.PNEUMATICCRAFT,
                AssemblyRecipe.class,
                (encoded, holder, level) -> convert(
                        encoded,
                        holder,
                        NepConfig::pneumaticcraftAssemblyLine,
                        PneumaticRecipeIngredients::assembly,
                        AssemblyLinePattern::encode));
        PatternConverters.register(
                DecoderModule.PNEUMATICCRAFT,
                AmadronRecipe.class,
                (encoded, holder, level) -> convert(
                        encoded,
                        holder,
                        NepConfig::pneumaticcraftAmadronController,
                        PneumaticRecipeIngredients::amadron,
                        AmadronPattern::encode));
        PatternConverters.registerFallback(DecoderModule.PNEUMATICCRAFT, PneumaticPatternEncoders::byResult);
    }

    @Nullable
    private static <R extends Recipe<?>> ItemStack convert(
            IPatternDetails encoded,
            RecipeHolder<R> holder,
            BooleanSupplier enabled,
            Function<R, EncodedIngredients> unitOf,
            Encoder encoder) {
        if (!enabled.getAsBoolean()) {
            return null;
        }
        EncodedIngredients unit = unitOf.apply(holder.value());
        if (unit == null || PneumaticRecipeResolver.plan(holder, unit, encoded) == null) {
            return null;
        }
        return encode(holder.id(), encoded, encoder);
    }

    @Nullable
    private static PatternFallback.Result byResult(IPatternDetails encoded, Level level) {
        if (NepConfig.pneumaticcraftThermoPlantPatterns()) {
            PneumaticRecipeResolver.Plan<ThermoPlantRecipe> plan = PneumaticRecipeResolver.thermoPlant(encoded, level);
            if (plan != null) {
                return result(plan.holder().id(), encoded, ThermopneumaticPattern::encode);
            }
        }
        if (NepConfig.pneumaticcraftFluidMixingPatterns()) {
            PneumaticRecipeResolver.Plan<FluidMixerRecipe> plan = PneumaticRecipeResolver.fluidMixer(encoded, level);
            if (plan != null) {
                return result(plan.holder().id(), encoded, FluidMixingPattern::encode);
            }
        }
        if (NepConfig.pneumaticcraftRefinery()) {
            PneumaticRecipeResolver.Plan<RefineryRecipe> plan = PneumaticRecipeResolver.refinery(encoded, level);
            if (plan != null) {
                return result(plan.holder().id(), encoded, RefiningPattern::encode);
            }
        }
        if (NepConfig.pneumaticcraftPressureChamberPatterns()) {
            PneumaticRecipeResolver.Plan<PressureChamberRecipe> plan =
                    PneumaticRecipeResolver.pressureChamber(encoded, level);
            if (plan != null) {
                return result(plan.holder().id(), encoded, PressureChamberPattern::encode);
            }
        }
        if (NepConfig.pneumaticcraftAssemblyLine()) {
            PneumaticRecipeResolver.Plan<AssemblyRecipe> plan = PneumaticRecipeResolver.assembly(encoded, level);
            if (plan != null) {
                return result(plan.holder().id(), encoded, AssemblyLinePattern::encode);
            }
        }
        if (NepConfig.pneumaticcraftPressureMatrix()) {
            PcbEtching.Plan plan = PcbEtching.plan(encoded);
            if (plan != null) {
                return result(plan.board().id(), encoded, EtchingPattern::encode);
            }
        }
        return null;
    }

    @Nullable
    private static PatternFallback.Result result(ResourceLocation recipe, IPatternDetails encoded, Encoder encoder) {
        ItemStack stack = encode(recipe, encoded, encoder);
        return stack == null ? null : PatternFallback.Result.of(stack);
    }

    @Nullable
    private static ItemStack encode(ResourceLocation recipe, IPatternDetails encoded, Encoder encoder) {
        List<GenericStack> inputs = PatternStacks.condensedInputs(encoded);
        List<GenericStack> outputs = encoded.getOutputs();
        if (inputs == null || outputs.isEmpty()) {
            return null;
        }
        return encoder.encode(recipe, inputs, outputs.get(0), List.copyOf(outputs.subList(1, outputs.size())));
    }
}
