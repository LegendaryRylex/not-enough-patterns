package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.behaviors.StackImportStrategy;
import appeng.api.behaviors.StackTransferContext;
import appeng.api.config.Actionable;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKeyType;
import dev.rylex.nep.NepConfig;
import me.desht.pneumaticcraft.common.block.entity.processing.AssemblyControllerBlockEntity;
import me.desht.pneumaticcraft.common.block.entity.processing.AssemblyIOUnitBlockEntity;
import me.desht.pneumaticcraft.common.block.entity.processing.AssemblyPlatformBlockEntity;
import me.desht.pneumaticcraft.common.block.entity.processing.IAssemblyMachine;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

/** An export IO Unit that finds the Platform emptied under it keeps searching forever unless it is reset. */
final class AssemblyLineImport implements StackImportStrategy {

    private static final int SEARCH_LIMIT = 16;

    private final ServerLevel level;
    private final BlockPos pos;

    private AssemblyLineImport(ServerLevel level, BlockPos pos) {
        this.level = level;
        this.pos = pos;
    }

    @Nullable
    static StackImportStrategy create(ServerLevel level, BlockPos pos) {
        return NepConfig.pneumaticcraftAssemblyLine() ? new AssemblyLineImport(level, pos) : null;
    }

    @Override
    public boolean transfer(StackTransferContext context) {
        if (!context.isKeyTypeEnabled(AEKeyType.items())
                || !(level.getBlockEntity(pos) instanceof AssemblyControllerBlockEntity controller)) {
            return false;
        }
        AssemblyPlatformBlockEntity platform = null;
        AssemblyIOUnitBlockEntity export = null;
        for (IAssemblyMachine part : controller.findMachines(SEARCH_LIMIT)) {
            if (part instanceof AssemblyPlatformBlockEntity found) {
                platform = found;
            } else if (part instanceof AssemblyIOUnitBlockEntity unit && !unit.isImportUnit()) {
                export = unit;
            }
        }
        if (platform == null || export == null) {
            return false;
        }

        boolean moved = false;
        ItemStack held = platform.getHeldStack();
        int taken = take(context, held);
        if (taken > 0) {
            platform.setHeldStack(held.copyWithCount(held.getCount() - taken));
            platform.setChanged();
            moved = true;
        }
        if (export.getItemHandler(null) instanceof IItemHandlerModifiable claw) {
            ItemStack carried = claw.getStackInSlot(0);
            int fromClaw = take(context, carried);
            if (fromClaw > 0) {
                claw.setStackInSlot(0, carried.copyWithCount(carried.getCount() - fromClaw));
                export.setChanged();
                moved = true;
            }
            if (moved && claw.getStackInSlot(0).isEmpty() && !export.isIdle()) {
                export.reset();
            }
        }
        return moved;
    }

    private static int take(StackTransferContext context, ItemStack stack) {
        AEItemKey key = AEItemKey.of(stack);
        if (key == null || !context.isInFilter(key)) {
            return 0;
        }
        int wanted = Math.min(context.getOperationsRemaining(), stack.getCount());
        if (wanted <= 0) {
            return 0;
        }
        long inserted = context.getInternalStorage()
                .getInventory()
                .insert(key, wanted, Actionable.MODULATE, context.getActionSource());
        context.reduceOperationsRemaining(inserted);
        return (int) inserted;
    }
}
