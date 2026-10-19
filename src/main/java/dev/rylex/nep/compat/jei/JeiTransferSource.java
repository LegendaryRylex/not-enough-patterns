package dev.rylex.nep.compat.jei;

import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;

public interface JeiTransferSource {

    void addTransfers(TransferCollector collector);

    default void addCatalysts(IRecipeCatalystRegistration registration) {}

    default void addSubtypes(ISubtypeRegistration registration) {}

    interface TransferCollector {
        <R extends Recipe<?>> void add(
                IRecipeType<RecipeHolder<R>> recipeType, PatternTransferHandler.Extractor<RecipeHolder<R>> extractor);

        <T> void addUnwrapped(
                IRecipeType<T> recipeType,
                PatternTransferHandler.Extractor<T> extractor,
                PatternTransferHandler.RecipeId<T> identifier);
    }
}
