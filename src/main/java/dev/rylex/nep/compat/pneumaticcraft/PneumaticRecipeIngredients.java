package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import dev.rylex.nep.pattern.encoding.EncodedIngredients;
import dev.rylex.nep.pattern.encoding.IngredientMatching;
import java.util.ArrayList;
import java.util.List;
import me.desht.pneumaticcraft.api.crafting.recipe.AmadronRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.AssemblyRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.FluidMixerRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.PressureChamberRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.RefineryRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.ThermoPlantRecipe;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;

final class PneumaticRecipeIngredients {
    private PneumaticRecipeIngredients() {}

    @Nullable
    static EncodedIngredients thermoPlant(ThermoPlantRecipe recipe) {
        List<List<GenericStack>> inputs = new ArrayList<>(2);
        if (recipe.getInputFluid().isPresent()) {
            List<GenericStack> fluid = fluidOptions(recipe.getInputFluid().get());
            if (fluid.isEmpty()) {
                return null;
            }
            inputs.add(fluid);
        }
        if (recipe.getInputItem().isPresent()) {
            List<GenericStack> item = itemOptions(recipe.getInputItem().get());
            if (item.isEmpty()) {
                return null;
            }
            inputs.add(item);
        }
        List<GenericStack> outputs = outputs(recipe.getOutputFluid(), recipe.getOutputItem());
        return inputs.isEmpty() || outputs.isEmpty() ? null : new EncodedIngredients(List.copyOf(inputs), outputs);
    }

    @Nullable
    static EncodedIngredients fluidMixer(FluidMixerRecipe recipe) {
        List<GenericStack> first = fluidOptions(recipe.getInput1());
        List<GenericStack> second = fluidOptions(recipe.getInput2());
        List<GenericStack> outputs = outputs(recipe.getOutputFluid(), recipe.getOutputItem());
        return first.isEmpty() || second.isEmpty() || outputs.isEmpty()
                ? null
                : new EncodedIngredients(List.of(first, second), outputs);
    }

    @Nullable
    static EncodedIngredients refinery(RefineryRecipe recipe) {
        List<GenericStack> input = fluidOptions(recipe.getInput());
        List<GenericStack> outputs = new ArrayList<>(recipe.getOutputs().size());
        for (FluidStack output : recipe.getOutputs()) {
            GenericStack stack = fluid(output);
            if (stack == null) {
                return null;
            }
            outputs.add(stack);
        }
        return input.isEmpty() || outputs.isEmpty()
                ? null
                : new EncodedIngredients(List.of(input), List.copyOf(outputs));
    }

    @Nullable
    static EncodedIngredients pressureChamber(PressureChamberRecipe recipe) {
        List<SizedIngredient> ingredients = recipe.getInputs();
        List<ItemStack> results = recipe.getOutputs();
        if (ingredients.isEmpty() || results.isEmpty()) {
            return null;
        }
        List<List<GenericStack>> inputs = new ArrayList<>(ingredients.size());
        for (SizedIngredient ingredient : ingredients) {
            List<GenericStack> options = sizedOptions(ingredient);
            if (options.isEmpty()) {
                return null;
            }
            inputs.add(options);
        }
        List<GenericStack> outputs = new ArrayList<>(results.size());
        for (ItemStack result : results) {
            GenericStack output = IngredientMatching.resultOf(result);
            if (output == null) {
                return null;
            }
            outputs.add(output);
        }
        return new EncodedIngredients(List.copyOf(inputs), List.copyOf(outputs));
    }

    @Nullable
    static EncodedIngredients assembly(AssemblyRecipe recipe) {
        List<GenericStack> input = sizedOptions(recipe.getInput());
        GenericStack output = IngredientMatching.resultOf(recipe.getOutput());
        return input.isEmpty() || output == null ? null : new EncodedIngredients(List.of(input), List.of(output));
    }

    @Nullable
    static EncodedIngredients amadron(AmadronRecipe recipe) {
        ItemStack payment = recipe.getInput().getItem();
        ItemStack goods = recipe.getOutput().getItem();
        if (payment.isEmpty() || goods.isEmpty()) {
            return null;
        }
        GenericStack input = IngredientMatching.resultOf(payment);
        GenericStack output = IngredientMatching.resultOf(goods);
        return input == null || output == null
                ? null
                : new EncodedIngredients(List.of(List.of(input)), List.of(output));
    }

    private static List<GenericStack> sizedOptions(SizedIngredient ingredient) {
        if (ingredient.count() <= 0) {
            return List.of();
        }
        List<AEItemKey> keys = IngredientMatching.itemOptions(ingredient.ingredient());
        return keys.isEmpty() ? List.of() : IngredientMatching.options(keys, ingredient.count());
    }

    private static List<GenericStack> outputs(FluidStack fluid, ItemStack item) {
        List<GenericStack> outputs = new ArrayList<>(2);
        GenericStack fluidOutput = fluid(fluid);
        if (fluidOutput != null) {
            outputs.add(fluidOutput);
        }
        GenericStack itemOutput = IngredientMatching.resultOf(item);
        if (itemOutput != null) {
            outputs.add(itemOutput);
        }
        return List.copyOf(outputs);
    }

    @Nullable
    private static GenericStack fluid(FluidStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        AEFluidKey key = AEFluidKey.of(stack);
        return key == null ? null : new GenericStack(key, stack.getAmount());
    }

    private static List<GenericStack> fluidOptions(SizedFluidIngredient ingredient) {
        if (ingredient.amount() <= 0) {
            return List.of();
        }
        List<GenericStack> options = new ArrayList<>();
        for (FluidStack stack : ingredient.ingredient().getStacks()) {
            AEFluidKey key = AEFluidKey.of(stack);
            if (key != null) {
                options.add(new GenericStack(key, ingredient.amount()));
            }
        }
        return List.copyOf(options);
    }

    private static List<GenericStack> itemOptions(Ingredient ingredient) {
        List<AEItemKey> keys = IngredientMatching.itemOptions(ingredient);
        return keys.isEmpty() ? List.of() : IngredientMatching.options(keys, 1);
    }
}
