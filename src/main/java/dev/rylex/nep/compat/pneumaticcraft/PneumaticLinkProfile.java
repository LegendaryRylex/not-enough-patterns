package dev.rylex.nep.compat.pneumaticcraft;

import dev.rylex.nep.NepConfig;
import dev.rylex.nep.linker.LinkProfile;
import dev.rylex.nep.util.SubLevels;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

final class PneumaticLinkProfile implements LinkProfile {

    static final PneumaticLinkProfile PRESSURE_CHAMBER = new PneumaticLinkProfile(
            "pressure_chamber",
            3,
            NepConfig::pneumaticcraftPressureController,
            ControllerKind.PRESSURE_CHAMBER,
            NepPneumaticContent.LINKER_VALVE,
            PressureChamberProbe::isChamberBlock);

    private final String id;
    private final int modelIndex;
    private final BooleanSupplier enabled;
    private final ControllerKind kind;
    private final Supplier<DataComponentType<BlockPos>> component;
    private final BiPredicate<Level, BlockPos> target;

    private PneumaticLinkProfile(
            String id,
            int modelIndex,
            BooleanSupplier enabled,
            ControllerKind kind,
            Supplier<DataComponentType<BlockPos>> component,
            BiPredicate<Level, BlockPos> target) {
        this.id = id;
        this.modelIndex = modelIndex;
        this.enabled = enabled;
        this.kind = kind;
        this.component = component;
        this.target = target;
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public int modelIndex() {
        return modelIndex;
    }

    @Override
    public boolean enabled() {
        return enabled.getAsBoolean();
    }

    @Override
    public boolean isController(Level level, BlockPos pos) {
        return controllerAt(level, pos) != null;
    }

    @Nullable
    private PneumaticControllerBlockEntity controllerAt(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof PneumaticControllerBlockEntity controller
                        && controller.kind() == kind
                ? controller
                : null;
    }

    @Override
    public boolean hasPlan(ItemStack stack) {
        return stack.has(component.get());
    }

    @Override
    public void clearPlan(Player player, ItemStack stack) {
        stack.remove(component.get());
        message(player, Component.translatable(key("cleared_plan")).withStyle(ChatFormatting.YELLOW));
    }

    @Override
    public void syncPlan(Player player, ItemStack stack, Level level, BlockPos origin) {
        PneumaticControllerBlockEntity controller = controllerAt(level, origin);
        BlockPos linked = stack.get(component.get());
        if (controller == null || linked == null) {
            return;
        }
        if (!SubLevels.sameSubLevel(level, origin, linked)) {
            message(
                    player,
                    Component.translatable("chat.nep.pneumatic_linker.different_sub_level", format(linked))
                            .withStyle(ChatFormatting.RED));
            return;
        }
        int range = NepConfig.pneumaticcraftControllerLinkRange();
        if (outOfRange(origin, linked, range)) {
            message(
                    player,
                    Component.translatable("chat.nep.pneumatic_linker.too_far", range, format(linked))
                            .withStyle(ChatFormatting.RED));
            return;
        }
        if (!controller.applyLink(linked)) {
            message(
                    player,
                    Component.translatable("chat.nep.pneumatic_linker.busy").withStyle(ChatFormatting.RED));
            return;
        }
        message(
                player,
                Component.translatable("chat.nep.pneumatic_linker.synced", format(linked))
                        .withStyle(ChatFormatting.GREEN));
    }

    @Override
    public void clearController(Player player, Level level, BlockPos pos) {
        PneumaticControllerBlockEntity controller = controllerAt(level, pos);
        if (controller != null) {
            message(
                    player,
                    controller.applyLink(null)
                            ? Component.translatable("chat.nep.pneumatic_linker.cleared_controller")
                                    .withStyle(ChatFormatting.YELLOW)
                            : Component.translatable("chat.nep.pneumatic_linker.busy")
                                    .withStyle(ChatFormatting.RED));
        }
    }

    @Override
    public boolean cycleModeIfAny(Player player, ItemStack stack) {
        return false;
    }

    @Override
    public void record(Player player, ItemStack stack, Level level, BlockPos pos) {
        if (!target.test(level, pos)) {
            message(
                    player,
                    Component.translatable(key("not_a_target"), format(pos)).withStyle(ChatFormatting.RED));
            return;
        }
        if (pos.equals(stack.get(component.get()))) {
            stack.remove(component.get());
            message(player, Component.translatable(key("unlinked"), format(pos)).withStyle(ChatFormatting.YELLOW));
            return;
        }
        stack.set(component.get(), pos.immutable());
        message(player, Component.translatable(key("linked"), format(pos)).withStyle(ChatFormatting.GREEN));
    }

    @Override
    public void appendTooltip(ItemStack stack, List<Component> tooltip) {
        BlockPos linked = stack.get(component.get());
        Component value = linked != null
                ? format(linked).copy().withStyle(ChatFormatting.WHITE)
                : Component.translatable("tooltip.nep.pneumatic_linker.unset").withStyle(ChatFormatting.DARK_GRAY);
        tooltip.add(Component.translatable(tooltip("target"), value).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(tooltip("usage.set")).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable(tooltip("usage.sync")).withStyle(ChatFormatting.DARK_GRAY));
    }

    private String key(String suffix) {
        return "chat.nep." + id + "_linker." + suffix;
    }

    private String tooltip(String suffix) {
        return "tooltip.nep." + id + "_linker." + suffix;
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
