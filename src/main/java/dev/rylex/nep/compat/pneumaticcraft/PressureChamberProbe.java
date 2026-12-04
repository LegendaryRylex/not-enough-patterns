package dev.rylex.nep.compat.pneumaticcraft;

import me.desht.pneumaticcraft.common.block.entity.processing.PressureChamberInterfaceBlockEntity;
import me.desht.pneumaticcraft.common.block.entity.processing.PressureChamberInterfaceBlockEntity.InterfaceDirection;
import me.desht.pneumaticcraft.common.block.entity.processing.PressureChamberValveBlockEntity;
import me.desht.pneumaticcraft.common.block.entity.processing.PressureChamberWallBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

final class PressureChamberProbe {
    private PressureChamberProbe() {}

    static boolean isChamberBlock(Level level, BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        return entity instanceof PressureChamberValveBlockEntity || entity instanceof PressureChamberWallBlockEntity;
    }

    @Nullable
    static PressureChamberValveBlockEntity valve(Level level, BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        PressureChamberValveBlockEntity valve = null;
        if (entity instanceof PressureChamberValveBlockEntity found) {
            valve = found;
        } else if (entity instanceof PressureChamberWallBlockEntity wall) {
            valve = wall.getPrimaryValve();
        }
        return valve != null && !valve.isRemoved() && valve.multiBlockSize > 0 ? valve : null;
    }

    @Nullable
    static BlockPos findInterface(Level level, PressureChamberValveBlockEntity valve, InterfaceDirection mode) {
        int size = valve.multiBlockSize;
        int last = size - 1;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = 0; x < size; x++) {
            for (int y = 0; y < size; y++) {
                for (int z = 0; z < size; z++) {
                    boolean shell = x == 0 || x == last || y == 0 || y == last || z == 0 || z == last;
                    if (!shell) {
                        continue;
                    }
                    cursor.set(valve.multiBlockX + x, valve.multiBlockY + y, valve.multiBlockZ + z);
                    if (isInterface(level, cursor, mode)) {
                        return cursor.immutable();
                    }
                }
            }
        }
        return null;
    }

    static boolean isInterface(Level level, @Nullable BlockPos pos, InterfaceDirection mode) {
        return pos != null
                && level.getBlockEntity(pos) instanceof PressureChamberInterfaceBlockEntity chamberInterface
                && chamberInterface.interfaceMode == mode;
    }

    @Nullable
    static PressureChamberInterfaceBlockEntity interfaceAt(Level level, @Nullable BlockPos pos) {
        return pos != null && level.getBlockEntity(pos) instanceof PressureChamberInterfaceBlockEntity found
                ? found
                : null;
    }
}
