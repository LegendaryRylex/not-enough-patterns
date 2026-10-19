package dev.rylex.nep.compat.jei;

import appeng.menu.me.items.PatternEncodingTermMenu;
import dev.rylex.nep.Nep;
import dev.rylex.nep.client.MachineHubScreen;
import dev.rylex.nep.client.MatrixScreen;
import dev.rylex.nep.compat.ae2wtlib.Ae2WtLibJeiCompat;
import dev.rylex.nep.compat.apothic.ApothicJeiCompat;
import dev.rylex.nep.compat.mysticalagriculture.MysticalJeiCompat;
import dev.rylex.nep.compat.occultism.OccultismJeiCompat;
import dev.rylex.nep.compat.oritech.OritechJeiCompat;
import dev.rylex.nep.util.Recipes;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.Identifier;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

@JeiPlugin
public final class NepJeiPlugin implements IModPlugin {

    @Override
    public Identifier getPluginUid() {
        return Nep.id("jei");
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        List<JeiTransferSource> sources = sources();
        if (sources.isEmpty()) {
            return;
        }
        IRecipeTransferHandlerHelper helper = registration.getTransferHelper();
        PatternMenuBinder binder = new PatternMenuBinder() {
            @Override
            public <T extends PatternEncodingTermMenu> void bind(Class<T> menuClass, MenuType<T> menuType) {
                JeiTransferSource.TransferCollector collector = new JeiTransferSource.TransferCollector() {
                    @Override
                    public <R extends Recipe<?>> void add(
                            IRecipeType<RecipeHolder<R>> recipeType,
                            PatternTransferHandler.Extractor<RecipeHolder<R>> extractor) {
                        addUnwrapped(recipeType, extractor, (holder, level) -> Recipes.idOf(holder));
                    }

                    @Override
                    public <T> void addUnwrapped(
                            IRecipeType<T> recipeType,
                            PatternTransferHandler.Extractor<T> extractor,
                            PatternTransferHandler.RecipeId<T> identifier) {
                        registration.addRecipeTransferHandler(
                                new PatternTransferHandler<>(
                                        menuClass, menuType, recipeType, helper, extractor, identifier),
                                recipeType);
                    }
                };
                for (JeiTransferSource source : sources) {
                    source.addTransfers(collector);
                }
            }
        };
        binder.bind(PatternEncodingTermMenu.class, PatternEncodingTermMenu.TYPE);
        if (ModList.get().isLoaded("ae2wtlib")) {
            Ae2WtLibJeiCompat.bindPatternMenus(binder);
        }
        for (Integration integration : INTEGRATIONS) {
            if (integration.manualTransfers() != null && ModList.get().isLoaded(integration.modId())) {
                integration.manualTransfers().add(registration, helper);
            }
        }
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGhostIngredientHandler(MachineHubScreen.class, new HubGhostIngredientHandler());
        registration.addGenericGuiContainerHandler(MatrixScreen.class, new IGuiContainerHandler<MatrixScreen<?>>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(MatrixScreen<?> screen) {
                return screen.extraAreas();
            }
        });
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        ConfigJeiVisibility.attach(runtime);
    }

    @Override
    public void onRuntimeUnavailable() {
        ConfigJeiVisibility.detach();
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        for (JeiTransferSource source : sources()) {
            source.addSubtypes(registration);
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (JeiTransferSource source : sources()) {
            source.addCatalysts(registration);
        }
    }

    private static List<JeiTransferSource> sources() {
        List<JeiTransferSource> sources = new ArrayList<>();
        for (Integration integration : INTEGRATIONS) {
            if (ModList.get().isLoaded(integration.modId())) {
                sources.add(integration.source().get());
            }
        }
        return List.copyOf(sources);
    }

    @FunctionalInterface
    private interface ManualTransfers {
        void add(IRecipeTransferRegistration registration, IRecipeTransferHandlerHelper helper);
    }

    private record Integration(
            String modId,
            Supplier<JeiTransferSource> source,
            @Nullable ManualTransfers manualTransfers) {}

    private static final List<Integration> INTEGRATIONS = List.of(
            new Integration("apothic_enchanting", ApothicJeiCompat::source, null),
            new Integration("mysticalagriculture", MysticalJeiCompat::source, MysticalJeiCompat::addManualTransfers),
            new Integration("oritech", OritechJeiCompat::source, OritechJeiCompat::addManualTransfers),
            new Integration("occultism", OccultismJeiCompat::source, OccultismJeiCompat::addManualTransfers));
}
