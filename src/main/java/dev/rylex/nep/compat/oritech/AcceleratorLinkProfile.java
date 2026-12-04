package dev.rylex.nep.compat.oritech;

import dev.rylex.nep.NepConfig;
import dev.rylex.nep.linker.LinkProfile;
import dev.rylex.nep.util.SubLevels;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import rearth.oritech.block.entity.accelerator.AcceleratorControllerBlockEntity;

final class AcceleratorLinkProfile implements LinkProfile {

    static final AcceleratorLinkProfile INSTANCE = new AcceleratorLinkProfile();

    private AcceleratorLinkProfile() {}

    @Override
    public String id() {
        return "accelerator";
    }

    @Override
    public int modelIndex() {
        return 2;
    }

    @Override
    public boolean enabled() {
        return NepConfig.oritechParticleCollisionController();
    }

    @Override
    public boolean isController(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ParticleCollisionControllerBlockEntity;
    }

    @Override
    public boolean hasPlan(ItemStack stack) {
        return !accelerators(stack).isEmpty();
    }

    @Override
    public void clearPlan(Player player, ItemStack stack) {
        stack.remove(NepOritechContent.LINKER_ACCELERATORS.get());
        message(
                player,
                Component.translatable("chat.nep.accelerator_linker.cleared_plan")
                        .withStyle(ChatFormatting.YELLOW));
    }

    @Override
    public void syncPlan(Player player, ItemStack stack, Level level, BlockPos origin) {
        if (!(level.getBlockEntity(origin) instanceof ParticleCollisionControllerBlockEntity controller)) {
            return;
        }
        List<BlockPos> linked = accelerators(stack);
        if (linked.size() < ParticleCollisionControllerBlockEntity.LINKS) {
            message(
                    player,
                    Component.translatable("chat.nep.accelerator_linker.incomplete")
                            .withStyle(ChatFormatting.RED));
            return;
        }
        int range = NepConfig.oritechControllerLinkRange();
        for (BlockPos target : linked) {
            if (!SubLevels.sameSubLevel(level, origin, target)) {
                message(
                        player,
                        Component.translatable("chat.nep.accelerator_linker.different_sub_level", format(target))
                                .withStyle(ChatFormatting.RED));
                return;
            }
            if (outOfRange(origin, target, range)) {
                message(
                        player,
                        Component.translatable("chat.nep.accelerator_linker.too_far", range, format(target))
                                .withStyle(ChatFormatting.RED));
                return;
            }
        }
        if (!controller.applyLinks(linked)) {
            message(
                    player,
                    Component.translatable("chat.nep.accelerator_linker.busy").withStyle(ChatFormatting.RED));
            return;
        }
        message(
                player,
                Component.translatable("chat.nep.accelerator_linker.synced", controller.topSpeed())
                        .withStyle(ChatFormatting.GREEN));
    }

    @Override
    public void clearController(Player player, Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof ParticleCollisionControllerBlockEntity controller) {
            message(
                    player,
                    controller.clearLinks()
                            ? Component.translatable("chat.nep.accelerator_linker.cleared_controller")
                                    .withStyle(ChatFormatting.YELLOW)
                            : Component.translatable("chat.nep.accelerator_linker.busy")
                                    .withStyle(ChatFormatting.RED));
        }
    }

    @Override
    public boolean cycleModeIfAny(Player player, ItemStack stack) {
        return false;
    }

    @Override
    public void record(Player player, ItemStack stack, Level level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof AcceleratorControllerBlockEntity)) {
            message(
                    player,
                    Component.translatable("chat.nep.accelerator_linker.not_an_accelerator", format(pos))
                            .withStyle(ChatFormatting.RED));
            return;
        }

        List<BlockPos> linked = new ArrayList<>(accelerators(stack));
        if (linked.remove(pos)) {
            save(stack, linked);
            message(
                    player,
                    Component.translatable("chat.nep.accelerator_linker.unlinked", format(pos), linked.size())
                            .withStyle(ChatFormatting.YELLOW));
            return;
        }
        if (linked.size() >= ParticleCollisionControllerBlockEntity.LINKS) {
            message(
                    player,
                    Component.translatable(
                                    "chat.nep.accelerator_linker.full", ParticleCollisionControllerBlockEntity.LINKS)
                            .withStyle(ChatFormatting.RED));
            return;
        }
        linked.add(pos);
        save(stack, linked);
        message(
                player,
                Component.translatable(
                                linked.size() == 1
                                        ? "chat.nep.accelerator_linker.linked_fast"
                                        : "chat.nep.accelerator_linker.linked_slow",
                                format(pos))
                        .withStyle(ChatFormatting.GREEN));
    }

    @Override
    public void appendTooltip(ItemStack stack, List<Component> tooltip) {
        List<BlockPos> linked = accelerators(stack);
        for (int i = 0; i < ParticleCollisionControllerBlockEntity.LINKS; i++) {
            Component value = i < linked.size()
                    ? format(linked.get(i)).copy().withStyle(ChatFormatting.WHITE)
                    : Component.translatable("tooltip.nep.accelerator_linker.unset")
                            .withStyle(ChatFormatting.DARK_GRAY);
            tooltip.add(Component.translatable(
                            i == 0 ? "tooltip.nep.accelerator_linker.fast" : "tooltip.nep.accelerator_linker.slow",
                            value)
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.nep.accelerator_linker.usage.set")
                .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.nep.accelerator_linker.usage.sync")
                .withStyle(ChatFormatting.DARK_GRAY));
    }

    private static List<BlockPos> accelerators(ItemStack stack) {
        return stack.getOrDefault(NepOritechContent.LINKER_ACCELERATORS.get(), List.of());
    }

    private static void save(ItemStack stack, List<BlockPos> linked) {
        if (linked.isEmpty()) {
            stack.remove(NepOritechContent.LINKER_ACCELERATORS.get());
        } else {
            stack.set(NepOritechContent.LINKER_ACCELERATORS.get(), List.copyOf(linked));
        }
    }

    private static void message(Player player, Component text) {
        player.displayClientMessage(text, false);
    }

    private static boolean outOfRange(BlockPos origin, BlockPos target, int range) {
        int dx = Math.abs(target.getX() - origin.getX());
        int dy = Math.abs(target.getY() - origin.getY());
        int dz = Math.abs(target.getZ() - origin.getZ());
        return Math.max(dx, Math.max(dy, dz)) > range;
    }

    private static Component format(BlockPos pos) {
        return Component.translatable("gui.nep.coords", pos.getX(), pos.getY(), pos.getZ());
    }
}
