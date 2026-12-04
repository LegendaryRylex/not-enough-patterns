package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import dev.rylex.nep.NepConfig;
import dev.rylex.nep.machine.PushOutcome;
import java.util.Map;
import me.desht.pneumaticcraft.api.crafting.recipe.RefineryRecipe;
import me.desht.pneumaticcraft.common.block.entity.processing.RefineryControllerBlockEntity;
import me.desht.pneumaticcraft.common.block.entity.processing.RefineryOutputBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.IFluidTank;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

final class RefineryCraftingMachine extends PneumaticCraftingMachine<RefineryControllerBlockEntity> {

    RefineryCraftingMachine(RefineryControllerBlockEntity refinery) {
        super(refinery, NepConfig::pneumaticcraftRefinery, "Refinery");
    }

    @Override
    protected PushOutcome attempt(Level level, IPatternDetails pattern, Map<AEKey, Long> provided) {
        PneumaticRecipeResolver.Plan<RefineryRecipe> plan = PneumaticRecipeResolver.refinery(pattern, level);
        if (plan == null) {
            return PushOutcome.unsatisfiable("no refinery recipe matched the pattern");
        }
        String mismatch = mismatch(provided, plan);
        if (mismatch != null) {
            return PushOutcome.unsatisfiable(mismatch);
        }
        if (!(plan.inputs().get(0).what() instanceof AEFluidKey key)) {
            return PushOutcome.unsatisfiable("refinery recipes take one fluid");
        }
        FluidStack input = key.toStack((int) plan.amount(0));

        int outputs = outputCount(level);
        RecipeHolder<RefineryRecipe> chosen = chosenRecipe(level, input, outputs);
        if (chosen == null || !chosen.id().equals(plan.holder().id())) {
            return PushOutcome.retry("a refinery with " + outputs + " outputs runs "
                    + (chosen == null ? "nothing" : chosen.id()) + " on this fluid, not "
                    + plan.holder().id());
        }

        IFluidTank tank = machine.getInputTank();
        FluidStack stored = tank.getFluid();
        if (!stored.isEmpty() && !FluidStack.isSameFluidSameComponents(stored, input)) {
            return PushOutcome.retry(
                    "input tank still holds " + stored.getHoverName().getString());
        }
        if (tank.fill(input, IFluidHandler.FluidAction.SIMULATE) != input.getAmount()) {
            return PushOutcome.retry("input tank has no room for " + input.getAmount() + " mB");
        }
        tank.fill(input, IFluidHandler.FluidAction.EXECUTE);
        machine.setChanged();
        return PushOutcome.accepted(
                "refining " + plan.batch() + "x " + plan.holder().id());
    }

    private int outputCount(Level level) {
        RefineryOutputBlockEntity output = machine.findAdjacentOutput();
        int count = 0;
        while (output != null && count < RefineryRecipe.MAX_OUTPUTS) {
            count++;
            BlockPos above = output.getBlockPos().above();
            output = level.getBlockEntity(above) instanceof RefineryOutputBlockEntity next ? next : null;
        }
        return count;
    }

    /** Mirrors the Refinery's own choice: the matching recipe with the most outputs that still fits the stack. */
    @Nullable
    private static RecipeHolder<RefineryRecipe> chosenRecipe(Level level, FluidStack input, int outputs) {
        RecipeHolder<RefineryRecipe> best = null;
        for (RecipeHolder<RefineryRecipe> holder : PneumaticRecipeResolver.refineries(level)) {
            int size = holder.value().getOutputs().size();
            if (size <= outputs
                    && holder.value().getInput().test(input)
                    && (best == null || size > best.value().getOutputs().size())) {
                best = holder;
            }
        }
        return best;
    }
}
