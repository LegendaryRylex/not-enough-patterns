package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import dev.rylex.nep.NepConfig;
import dev.rylex.nep.machine.PushOutcome;
import java.util.Map;
import me.desht.pneumaticcraft.api.crafting.recipe.AssemblyRecipe;
import me.desht.pneumaticcraft.api.crafting.recipe.AssemblyRecipe.AssemblyProgramType;
import me.desht.pneumaticcraft.common.block.entity.processing.AssemblyControllerBlockEntity;
import me.desht.pneumaticcraft.common.block.entity.processing.AssemblyIOUnitBlockEntity;
import me.desht.pneumaticcraft.common.block.entity.processing.AssemblyPlatformBlockEntity;
import me.desht.pneumaticcraft.common.block.entity.processing.IAssemblyMachine;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** The drill and laser replace whatever the Platform holds with one recipe output, so each push carries exactly one craft. */
final class AssemblyLineCraftingMachine extends PneumaticCraftingMachine<AssemblyControllerBlockEntity> {

    private static final int SEARCH_LIMIT = 16;

    AssemblyLineCraftingMachine(AssemblyControllerBlockEntity controller) {
        super(controller, NepConfig::pneumaticcraftAssemblyLine, "Assembly Controller");
    }

    @Nullable
    static AssemblyProgramType installed(AssemblyControllerBlockEntity controller) {
        return controller.curProgram == null ? null : controller.curProgram.getType();
    }

    @Override
    protected PushOutcome attempt(Level level, IPatternDetails pattern, Map<AEKey, Long> provided) {
        PneumaticRecipeResolver.Plan<AssemblyRecipe> plan = PneumaticRecipeResolver.assembly(pattern, level);
        if (plan == null) {
            return PushOutcome.unsatisfiable("no assembly recipe matched the pattern");
        }
        if (plan.batch() != 1) {
            return PushOutcome.unsatisfiable(
                    "an Assembly Line runs one craft per push, the pattern asks for " + plan.batch());
        }
        String mismatch = mismatch(provided, plan);
        if (mismatch != null) {
            return PushOutcome.unsatisfiable(mismatch);
        }
        if (plan.inputs().size() != 1 || !(plan.inputs().getFirst().what() instanceof AEItemKey key)) {
            return PushOutcome.unsatisfiable("an Assembly recipe takes a single item input");
        }
        ItemStack input = key.toStack((int) plan.amount(0));
        AssemblyRecipe recipe = plan.holder().value();
        if (!recipe.matches(input)) {
            return PushOutcome.unsatisfiable(plan.holder().id() + " does not accept " + input);
        }

        AssemblyProgramType wanted = recipe.getProgramType();
        AssemblyProgramType program = installed(machine);
        if (program != wanted) {
            return PushOutcome.retry("the installed program is " + program + ", the recipe needs " + wanted);
        }
        if (machine.hasProblem) {
            return PushOutcome.retry("the Assembly Controller reports a problem");
        }

        AssemblyPlatformBlockEntity platform = null;
        for (IAssemblyMachine part : machine.findMachines(SEARCH_LIMIT)) {
            if (part instanceof AssemblyPlatformBlockEntity found) {
                platform = found;
            } else if (part instanceof AssemblyIOUnitBlockEntity unit && unit.isImportUnit()) {
                if (!unit.getItemHandler(null).getStackInSlot(0).isEmpty()) {
                    return PushOutcome.retry("the import IO Unit is carrying an item");
                }
            } else if (!part.isIdle()) {
                return PushOutcome.retry("the line is still working on the last craft");
            }
        }
        if (platform == null) {
            return PushOutcome.retry("no Assembly Platform is connected");
        }
        if (!platform.isIdle()) {
            return PushOutcome.retry("the Platform still holds " + platform.getHeldStack());
        }

        platform.setHeldStack(input);
        platform.setChanged();
        return PushOutcome.accepted(
                "placed " + input + " on the Platform for " + plan.holder().id());
    }
}
