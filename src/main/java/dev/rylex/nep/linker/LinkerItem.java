package dev.rylex.nep.linker;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
        if (level.isClientSide() || player == null) {
            return InteractionResult.SUCCESS;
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
                    player.sendSystemMessage(Component.translatable(
                                    "chat.nep.linker.profile_set",
                                    controller.displayName().copy().withStyle(ChatFormatting.WHITE))
                            .withStyle(ChatFormatting.GREEN));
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
        LinkProfiles.select(stack, active);
        active.record(player, stack, level, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        return useOn(context);
    }

    @Override
    public boolean canDestroyBlock(ItemStack stack, BlockState state, Level level, BlockPos pos, LivingEntity user) {
        return false;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        LinkProfile active = LinkProfiles.active(stack);
        if (active == null) {
            return InteractionResult.PASS;
        }
        if (player.isShiftKeyDown()) {
            active.clearPlan(player, stack);
        } else {
            active.cycleModeIfAny(player, stack);
        }
        return InteractionResult.SUCCESS_SERVER;
    }
}
