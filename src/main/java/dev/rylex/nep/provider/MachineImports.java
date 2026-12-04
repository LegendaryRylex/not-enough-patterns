package dev.rylex.nep.provider;

import appeng.api.behaviors.StackImportStrategy;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.jetbrains.annotations.Nullable;

/** Import routes a compat module contributes, for a machine that finishes a craft without an inventory to pull from. */
public final class MachineImports {
    private MachineImports() {}

    public static final String DRACONIC_FUSION_CORE = "draconic_fusion_core";

    @FunctionalInterface
    public interface Factory {
        @Nullable
        StackImportStrategy create(ServerLevel level, BlockPos pos);
    }

    private record Adjacent(Class<? extends BlockEntity> type, Factory factory) {}

    private static final Map<String, Factory> FACTORIES = new ConcurrentHashMap<>();
    private static final List<Adjacent> ADJACENT = new CopyOnWriteArrayList<>();

    public static void register(String kind, Factory factory) {
        FACTORIES.put(kind, factory);
    }

    public static void registerAdjacent(Class<? extends BlockEntity> type, Factory factory) {
        ADJACENT.add(new Adjacent(type, factory));
    }

    static StackImportStrategy strategyFor(String kind, ServerLevel level, BlockPos pos) {
        Factory factory = FACTORIES.get(kind);
        StackImportStrategy strategy = factory == null ? null : factory.create(level, pos);
        return strategy == null ? context -> false : strategy;
    }

    static StackImportStrategy adjacent(ServerLevel level, BlockPos pos) {
        return context -> {
            if (ADJACENT.isEmpty()) {
                return false;
            }
            BlockEntity machine = level.getBlockEntity(pos);
            if (machine == null) {
                return false;
            }
            for (Adjacent route : ADJACENT) {
                if (route.type().isInstance(machine)) {
                    StackImportStrategy strategy = route.factory().create(level, pos);
                    return strategy != null && strategy.transfer(context);
                }
            }
            return false;
        };
    }
}
