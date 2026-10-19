package dev.rylex.nep.compat.occultism;

import com.klikli_dev.occultism.crafting.recipe.RitualRecipe;
import com.klikli_dev.occultism.integration.jei.impl.JeiRecipeTypes;
import dev.rylex.nep.NepConfig;
import dev.rylex.nep.compat.jei.JeiTransferSource;
import dev.rylex.nep.compat.jei.ManualTransferHandler;
import dev.rylex.nep.machine.ManualRequirement;
import dev.rylex.nep.pattern.encoding.EncodedIngredients;
import java.util.List;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class OccultismJeiCompat {
    private OccultismJeiCompat() {}

    public static void addManualTransfers(
            IRecipeTransferRegistration registration, IRecipeTransferHandlerHelper helper) {
        addManualTransfer(registration, helper, JeiRecipeTypes.SPIRIT_FIRE);
        addManualTransfer(registration, helper, JeiRecipeTypes.CRUSHING);
        addManualTransfer(registration, helper, JeiRecipeTypes.CRYSTALLIZE);
    }

    private static <R extends Recipe<?>> void addManualTransfer(
            IRecipeTransferRegistration registration,
            IRecipeTransferHandlerHelper helper,
            RecipeType<RecipeHolder<R>> type) {
        registration.addRecipeTransferHandler(
                new ManualTransferHandler<>(
                        BoundSpiritMatrixMenu.class,
                        NepOccultismContent.MATRIX_MENU.get(),
                        type,
                        helper,
                        OccultismJeiCompat::requirements,
                        (holder, level) -> holder.id()),
                type);
    }

    @Nullable
    private static List<ManualRequirement> requirements(RecipeHolder<? extends Recipe<?>> holder, Level level) {
        Ingredient ingredient = OccultismMatrixRecipes.singleIngredient(holder.value());
        return ingredient == null ? null : List.of(new ManualRequirement(ingredient, 1, true));
    }

    @Nullable
    private static EncodedIngredients ritual(RecipeHolder<RitualRecipe> holder, Level level) {
        return NepConfig.occultismRitualController() ? OccultismRituals.ingredients(level, holder.value()) : null;
    }

    public static JeiTransferSource source() {
        return new JeiTransferSource() {
            @Override
            public void addTransfers(TransferCollector collector) {
                collector.add(JeiRecipeTypes.RITUAL, OccultismJeiCompat::ritual);
            }

            @Override
            public void addCatalysts(IRecipeCatalystRegistration registration) {
                if (NepConfig.occultismMatrix()) {
                    ItemStack matrix = new ItemStack(NepOccultismContent.MATRIX_ITEM.get());
                    registration.addRecipeCatalyst(matrix, JeiRecipeTypes.SPIRIT_FIRE);
                    registration.addRecipeCatalyst(matrix, JeiRecipeTypes.CRUSHING);
                    registration.addRecipeCatalyst(matrix, JeiRecipeTypes.CRYSTALLIZE);
                }
                if (NepConfig.occultismRitualController()) {
                    registration.addRecipeCatalyst(
                            new ItemStack(NepOccultismContent.CONTROLLER_ITEM.get()), JeiRecipeTypes.RITUAL);
                }
                if (NepConfig.occultismSpiritProvider()) {
                    ItemStack provider = new ItemStack(NepOccultismContent.SPIRIT_PROVIDER_ITEM.get());
                    registration.addRecipeCatalyst(provider, JeiRecipeTypes.CRUSHING);
                    registration.addRecipeCatalyst(provider, JeiRecipeTypes.CRYSTALLIZE);
                    registration.addRecipeCatalyst(provider, JeiRecipeTypes.SPIRIT_TRADE);
                }
            }

            @Override
            public void addSubtypes(ISubtypeRegistration registration) {
                registration.registerSubtypeInterpreter(
                        NepOccultismContent.SPIRIT_INFUSED_BOOK.get(), new BoundSpiritSubtypes());
            }
        };
    }

    private static final class BoundSpiritSubtypes implements ISubtypeInterpreter<ItemStack> {
        @Override
        public @Nullable Object getSubtypeData(ItemStack stack, UidContext context) {
            return stack.get(NepOccultismContent.BOUND_SPIRIT.get());
        }

        @Override
        public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
            BoundSpirit spirit = stack.get(NepOccultismContent.BOUND_SPIRIT.get());
            return spirit == null
                    ? ""
                    : spirit.tier().getSerializedName() + "_" + spirit.work().getSerializedName();
        }
    }
}
