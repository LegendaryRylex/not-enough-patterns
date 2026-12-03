package dev.rylex.nep.compat.occultism;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public final class RitualClaims {
    private RitualClaims() {}

    private record Bowl(ResourceKey<Level> dimension, BlockPos pos) {}

    private static final Map<Bowl, WeakReference<RitualControllerBlockEntity>> CLAIMS = new HashMap<>();

    static void claim(Level level, BlockPos bowl, RitualControllerBlockEntity controller) {
        CLAIMS.values().removeIf(held -> held.get() == null);
        CLAIMS.put(new Bowl(level.dimension(), bowl.immutable()), new WeakReference<>(controller));
    }

    static void release(Level level, BlockPos bowl, RitualControllerBlockEntity controller) {
        Bowl key = new Bowl(level.dimension(), bowl.immutable());
        WeakReference<RitualControllerBlockEntity> held = CLAIMS.get(key);
        if (held != null && (held.get() == null || held.get() == controller)) {
            CLAIMS.remove(key);
        }
    }

    /** Also answers for a drop one block above a claimed bowl, where Occultism hands out a Book of Calling for a spirit summoned on a chalice. */
    public static boolean deliver(Level level, BlockPos pos, ItemStack result) {
        if (level.isClientSide() || CLAIMS.isEmpty() || result.isEmpty()) {
            return false;
        }
        RitualControllerBlockEntity atBowl = claimant(level, pos);
        if (atBowl != null) {
            return atBowl.receiveResult(pos, result.copy(), false);
        }
        RitualControllerBlockEntity below = claimant(level, pos.below());
        return below != null && below.receiveResult(pos.below(), result.copy(), true);
    }

    @Nullable
    private static RitualControllerBlockEntity claimant(Level level, BlockPos bowl) {
        WeakReference<RitualControllerBlockEntity> held = CLAIMS.get(new Bowl(level.dimension(), bowl.immutable()));
        RitualControllerBlockEntity controller = held == null ? null : held.get();
        return controller == null || controller.isRemoved() ? null : controller;
    }
}
