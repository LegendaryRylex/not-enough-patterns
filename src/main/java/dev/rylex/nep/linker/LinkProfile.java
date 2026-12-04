package dev.rylex.nep.linker;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public interface LinkProfile {

    String id();

    int modelIndex();

    boolean enabled();

    boolean isController(Level level, BlockPos pos);

    boolean hasPlan(ItemStack stack);

    void clearPlan(Player player, ItemStack stack);

    void syncPlan(Player player, ItemStack stack, Level level, BlockPos controller);

    void clearController(Player player, Level level, BlockPos controller);

    boolean cycleModeIfAny(Player player, ItemStack stack);

    void record(Player player, ItemStack stack, Level level, BlockPos pos);

    void appendTooltip(ItemStack stack, List<Component> tooltip);

    default Component displayName() {
        return Component.translatable("linker.nep.profile." + id());
    }
}
