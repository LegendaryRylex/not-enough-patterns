package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import dev.rylex.nep.pattern.PatternStacks;
import dev.rylex.nep.pattern.RecipePattern;
import dev.rylex.nep.pattern.encoding.EncodedIngredients;
import dev.rylex.nep.pattern.encoding.IngredientMatching;
import dev.rylex.nep.util.RecipeCache;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import me.desht.pneumaticcraft.api.crafting.recipe.AmadronRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.AssemblyRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.FluidMixerRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.PressureChamberRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.RefineryRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.ThermoPlantRecipe;
import me.desht.pneumaticcraft.common.amadron.AmadronOfferManager;
import me.desht.pneumaticcraft.common.recipes.amadron.AmadronOffer;
import me.desht.pneumaticcraft.common.registry.ModRecipeTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

final class PneumaticRecipeResolver {
    private PneumaticRecipeResolver() {}

    private static final RecipeCache<List<RecipeHolder<ThermoPlantRecipe>>> THERMO_PLANT =
            RecipeCache.of(level -> List.copyOf(ModRecipeTypes.getRecipes(level, ModRecipeTypes.THERMO_PLANT)));

    private static final RecipeCache<List<RecipeHolder<FluidMixerRecipe>>> FLUID_MIXER =
            RecipeCache.of(level -> List.copyOf(ModRecipeTypes.getRecipes(level, ModRecipeTypes.FLUID_MIXER)));

    private static final RecipeCache<List<RecipeHolder<RefineryRecipe>>> REFINERY =
            RecipeCache.of(level -> List.copyOf(ModRecipeTypes.getRecipes(level, ModRecipeTypes.REFINERY)));

    private static final RecipeCache<List<RecipeHolder<PressureChamberRecipe>>> PRESSURE_CHAMBER =
            RecipeCache.of(level -> List.copyOf(ModRecipeTypes.getRecipes(level, ModRecipeTypes.PRESSURE_CHAMBER)));

    private static final RecipeCache<List<RecipeHolder<AssemblyRecipe>>> ASSEMBLY = RecipeCache.of(level -> {
        List<RecipeHolder<AssemblyRecipe>> all = new ArrayList<>();
        all.addAll(ModRecipeTypes.getRecipes(level, ModRecipeTypes.ASSEMBLY_DRILL));
        all.addAll(ModRecipeTypes.getRecipes(level, ModRecipeTypes.ASSEMBLY_LASER));
        all.addAll(ModRecipeTypes.getRecipes(level, ModRecipeTypes.ASSEMBLY_DRILL_LASER));
        return List.copyOf(all);
    });

    /**
     * {@code inputs} holds one craft's worth, in the order of the recipe's ingredient slots; {@code batch} crafts were
     * pushed.
     */
    record Plan<R extends Recipe<?>>(
            RecipeHolder<R> holder, long batch, List<GenericStack> inputs, List<GenericStack> outputs) {

        long amount(int slot) {
            return inputs.get(slot).amount() * batch;
        }
    }

    static void clearCache() {
        THERMO_PLANT.clear();
        FLUID_MIXER.clear();
        REFINERY.clear();
        PRESSURE_CHAMBER.clear();
        ASSEMBLY.clear();
    }

    static List<RecipeHolder<PressureChamberRecipe>> pressureChambers(Level level) {
        return PRESSURE_CHAMBER.get(level);
    }

    static List<RecipeHolder<AssemblyRecipe>> assemblies(Level level) {
        return ASSEMBLY.get(level);
    }

    @Nullable
    static Plan<PressureChamberRecipe> pressureChamber(IPatternDetails pattern, Level level) {
        return resolve(pattern, pressureChambers(level), PneumaticRecipeIngredients::pressureChamber);
    }

    static List<RecipeHolder<AmadronRecipe>> amadronOffers() {
        List<RecipeHolder<AmadronRecipe>> offers = new ArrayList<>();
        for (AmadronOffer offer : AmadronOfferManager.getInstance().getActiveOffers()) {
            offers.add(new RecipeHolder<>(offer.getOfferId(), offer));
        }
        return offers;
    }

    static boolean isAmadronOffer(ResourceLocation id) {
        for (AmadronOffer offer : AmadronOfferManager.getInstance().getActiveOffers()) {
            if (offer.getOfferId().equals(id)) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    static Plan<AmadronRecipe> amadron(IPatternDetails pattern) {
        return resolve(pattern, amadronOffers(), PneumaticRecipeIngredients::amadron);
    }

    @Nullable
    static Plan<AssemblyRecipe> assembly(IPatternDetails pattern, Level level) {
        return resolve(pattern, assemblies(level), PneumaticRecipeIngredients::assembly);
    }

    static List<RecipeHolder<ThermoPlantRecipe>> thermoPlants(Level level) {
        return THERMO_PLANT.get(level);
    }

    static List<RecipeHolder<FluidMixerRecipe>> fluidMixers(Level level) {
        return FLUID_MIXER.get(level);
    }

    static List<RecipeHolder<RefineryRecipe>> refineries(Level level) {
        return REFINERY.get(level);
    }

    @Nullable
    static Plan<ThermoPlantRecipe> thermoPlant(IPatternDetails pattern, Level level) {
        return resolve(pattern, thermoPlants(level), PneumaticRecipeIngredients::thermoPlant);
    }

    @Nullable
    static Plan<FluidMixerRecipe> fluidMixer(IPatternDetails pattern, Level level) {
        return resolve(pattern, fluidMixers(level), PneumaticRecipeIngredients::fluidMixer);
    }

    @Nullable
    static Plan<RefineryRecipe> refinery(IPatternDetails pattern, Level level) {
        return resolve(pattern, refineries(level), PneumaticRecipeIngredients::refinery);
    }

    @Nullable
    static <R extends Recipe<?>> Plan<R> resolve(
            IPatternDetails pattern, List<RecipeHolder<R>> candidates, Function<R, EncodedIngredients> unitOf) {
        ResourceLocation id = pattern instanceof RecipePattern encoded ? encoded.recipe() : null;
        for (RecipeHolder<R> holder : candidates) {
            if (id != null && !id.equals(holder.id())) {
                continue;
            }
            EncodedIngredients unit = unitOf.apply(holder.value());
            Plan<R> plan = unit == null ? null : plan(holder, unit, pattern);
            if (plan != null || id != null) {
                return plan;
            }
        }
        return null;
    }

    @Nullable
    static <R extends Recipe<?>> Plan<R> plan(
            RecipeHolder<R> holder, EncodedIngredients unit, IPatternDetails pattern) {
        List<GenericStack> inputs = PatternStacks.condensedInputs(pattern);
        List<GenericStack> outputs = pattern.getOutputs();
        if (inputs == null || outputs.size() != unit.outputs().size()) {
            return null;
        }
        Map<AEKey, Long> produced = new HashMap<>();
        for (GenericStack output : outputs) {
            produced.merge(output.what(), output.amount(), Long::sum);
        }
        GenericStack primary = unit.outputs().get(0);
        long batch = produced.getOrDefault(primary.what(), 0L) / primary.amount();
        if (batch <= 0) {
            return null;
        }
        for (GenericStack expected : unit.outputs()) {
            if (produced.getOrDefault(expected.what(), 0L) != expected.amount() * batch) {
                return null;
            }
        }
        List<GenericStack> unitInputs = new ArrayList<>(inputs.size());
        for (GenericStack input : inputs) {
            if (input.amount() % batch != 0) {
                return null;
            }
            unitInputs.add(new GenericStack(input.what(), input.amount() / batch));
        }
        GenericStack[] chosen = IngredientMatching.assign(unit.inputs(), unitInputs);
        return chosen == null ? null : new Plan<>(holder, batch, List.of(chosen), List.copyOf(outputs));
    }
}
