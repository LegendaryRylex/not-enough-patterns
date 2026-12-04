package dev.rylex.nep.linker;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public class LinkerItem extends Item {

    public LinkerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (level.isClientSide || player == null) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }

        ItemStack stack = context.getItemInHand();
        BlockPos pos = context.getClickedPos().immutable();
        boolean sneaking = player.isShiftKeyDown();

        LinkProfile controller = LinkProfiles.controllerAt(level, pos);
        if (controller != null) {
            if (sneaking) {
                controller.clearController(player, level, pos);
            } else {
                LinkProfiles.select(stack, controller);
                if (controller.hasPlan(stack)) {
                    controller.syncPlan(player, stack, level, pos);
                } else {
                    player.displayClientMessage(
                            Component.translatable(
                                            "chat.nep.linker.profile_set",
                                            controller.displayName().copy().withStyle(ChatFormatting.WHITE))
                                    .withStyle(ChatFormatting.GREEN),
                            false);
                }
            }
            return InteractionResult.SUCCESS;
        }

        LinkProfile active = LinkProfiles.active(stack);
        if (active == null) {
            return InteractionResult.PASS;
        }
        if (sneaking && active.cycleModeIfAny(player, stack)) {
            return InteractionResult.SUCCESS;
        }
        active.record(player, stack, level, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return useOn(context);
    }

    @Override
    public boolean canAttackBlock(BlockState state, Level level, BlockPos pos, Player player) {
        return false;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.sidedSuccess(stack, true);
        }
        LinkProfile active = LinkProfiles.active(stack);
        if (active == null) {
            return InteractionResultHolder.pass(stack);
        }
        if (player.isShiftKeyDown()) {
            active.clearPlan(player, stack);
        } else {
            active.cycleModeIfAny(player, stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        LinkProfile active = LinkProfiles.active(stack);
        if (active == null) {
            return;
        }
        tooltip.add(Component.translatable(
                        "tooltip.nep.linker.profile",
                        active.displayName().copy().withStyle(ChatFormatting.WHITE))
                .withStyle(ChatFormatting.GRAY));
        active.appendTooltip(stack, tooltip);
        if (LinkProfiles.enabled().size() > 1) {
            tooltip.add(
                    Component.translatable("tooltip.nep.linker.usage.switch").withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
