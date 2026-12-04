package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import dev.rylex.nep.NepConfig;
import dev.rylex.nep.machine.PushOutcome;
import java.util.Map;
import me.desht.pneumaticcraft.api.crafting.recipe.ThermoPlantRecipe;
import me.desht.pneumaticcraft.common.block.entity.processing.ThermoPlantBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.IFluidTank;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

final class ThermoPlantCraftingMachine extends PneumaticCraftingMachine<ThermoPlantBlockEntity> {

    ThermoPlantCraftingMachine(ThermoPlantBlockEntity plant) {
        super(plant, NepConfig::pneumaticcraftThermoPlant, "Thermopneumatic Processing Plant");
    }

    @Override
    protected PushOutcome attempt(Level level, IPatternDetails pattern, Map<AEKey, Long> provided) {
        PneumaticRecipeResolver.Plan<ThermoPlantRecipe> plan = PneumaticRecipeResolver.thermoPlant(pattern, level);
        if (plan == null) {
            return PushOutcome.unsatisfiable("no thermopneumatic recipe matched the pattern");
        }
        String mismatch = mismatch(provided, plan);
        if (mismatch != null) {
            return PushOutcome.unsatisfiable(mismatch);
        }

        FluidStack fluid = FluidStack.EMPTY;
        ItemStack item = ItemStack.EMPTY;
        for (int slot = 0; slot < plan.inputs().size(); slot++) {
            GenericStack stack = scaled(plan, slot);
            if (stack.what() instanceof AEFluidKey key) {
                fluid = key.toStack((int) stack.amount());
            } else if (stack.what() instanceof AEItemKey key) {
                item = key.toStack((int) stack.amount());
            }
        }

        IFluidTank tank = machine.getInputTank();
        IItemHandler items = machine.getInputItemHandler();
        ItemStack held = items.getStackInSlot(0);
        FluidStack stored = tank.getFluid();
        if (!stored.isEmpty() && !FluidStack.isSameFluidSameComponents(stored, fluid)) {
            return PushOutcome.retry(
                    "input tank still holds " + stored.getHoverName().getString());
        }
        if (!held.isEmpty() && !ItemStack.isSameItemSameComponents(held, item)) {
            return PushOutcome.retry("input slot still holds " + held);
        }
        if (!item.isEmpty() && fluid.isEmpty() && !stored.isEmpty()) {
            return PushOutcome.retry(
                    "input tank still holds " + stored.getHoverName().getString());
        }
        if (!fluid.isEmpty() && item.isEmpty() && !held.isEmpty()) {
            return PushOutcome.retry("input slot still holds " + held);
        }

        RecipeHolder<ThermoPlantRecipe> chosen = firstMatch(level, fluid, item);
        if (chosen == null || !chosen.id().equals(plan.holder().id())) {
            return PushOutcome.unsatisfiable(
                    "the plant would run " + (chosen == null ? "nothing" : chosen.id()) + " on these inputs");
        }

        if (!fluid.isEmpty() && tank.fill(fluid, IFluidHandler.FluidAction.SIMULATE) != fluid.getAmount()) {
            return PushOutcome.retry("input tank has no room for " + fluid.getAmount() + " mB");
        }
        if (!item.isEmpty() && !items.insertItem(0, item.copy(), true).isEmpty()) {
            return PushOutcome.retry("input slot has no room for " + item);
        }

        if (!fluid.isEmpty()) {
            tank.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
        }
        if (!item.isEmpty()) {
            items.insertItem(0, item, false);
        }
        machine.setChanged();
        return PushOutcome.accepted(
                "processing " + plan.batch() + "x " + plan.holder().id());
    }

    private static RecipeHolder<ThermoPlantRecipe> firstMatch(Level level, FluidStack fluid, ItemStack item) {
        for (RecipeHolder<ThermoPlantRecipe> holder : PneumaticRecipeResolver.thermoPlants(level)) {
            if (holder.value().matches(fluid, item)) {
                return holder;
            }
        }
        return null;
    }
}
