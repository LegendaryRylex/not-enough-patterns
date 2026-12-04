package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import dev.rylex.nep.NepConfig;
import dev.rylex.nep.machine.PushOutcome;
import java.util.Map;
import me.desht.pneumaticcraft.api.crafting.recipe.FluidMixerRecipe;
import me.desht.pneumaticcraft.common.block.entity.processing.FluidMixerBlockEntity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.IFluidTank;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

final class FluidMixerCraftingMachine extends PneumaticCraftingMachine<FluidMixerBlockEntity> {

    FluidMixerCraftingMachine(FluidMixerBlockEntity mixer) {
        super(mixer, NepConfig::pneumaticcraftFluidMixer, "Fluid Mixer");
    }

    @Override
    protected PushOutcome attempt(Level level, IPatternDetails pattern, Map<AEKey, Long> provided) {
        PneumaticRecipeResolver.Plan<FluidMixerRecipe> plan = PneumaticRecipeResolver.fluidMixer(pattern, level);
        if (plan == null) {
            return PushOutcome.unsatisfiable("no fluid mixer recipe matched the pattern");
        }
        String mismatch = mismatch(provided, plan);
        if (mismatch != null) {
            return PushOutcome.unsatisfiable(mismatch);
        }
        FluidStack first = fluid(scaled(plan, 0));
        FluidStack second = fluid(scaled(plan, 1));
        if (first == null || second == null) {
            return PushOutcome.unsatisfiable("fluid mixer recipes take two fluids");
        }

        IFluidTank tank1 = machine.getInputTank1();
        IFluidTank tank2 = machine.getInputTank2();
        IFluidTank forFirst = tankFor(first, tank1, tank2, null);
        IFluidTank forSecond = tankFor(second, tank1, tank2, forFirst);
        if (forFirst == null || forSecond == null) {
            return PushOutcome.retry("the mixer's input tanks still hold other fluids");
        }
        if (forFirst.fill(first, IFluidHandler.FluidAction.SIMULATE) != first.getAmount()
                || forSecond.fill(second, IFluidHandler.FluidAction.SIMULATE) != second.getAmount()) {
            return PushOutcome.retry("the mixer's input tanks have no room for another batch");
        }
        forFirst.fill(first, IFluidHandler.FluidAction.EXECUTE);
        forSecond.fill(second, IFluidHandler.FluidAction.EXECUTE);
        machine.setChanged();
        return PushOutcome.accepted(
                "mixing " + plan.batch() + "x " + plan.holder().id());
    }

    @Nullable
    private static IFluidTank tankFor(
            FluidStack fluid, IFluidTank tank1, IFluidTank tank2, @Nullable IFluidTank taken) {
        for (IFluidTank tank : new IFluidTank[] {tank1, tank2}) {
            if (tank != taken && FluidStack.isSameFluidSameComponents(tank.getFluid(), fluid)) {
                return tank;
            }
        }
        for (IFluidTank tank : new IFluidTank[] {tank1, tank2}) {
            if (tank != taken && tank.getFluid().isEmpty()) {
                return tank;
            }
        }
        return null;
    }

    @Nullable
    private static FluidStack fluid(GenericStack stack) {
        return stack.what() instanceof AEFluidKey key ? key.toStack((int) stack.amount()) : null;
    }
}
