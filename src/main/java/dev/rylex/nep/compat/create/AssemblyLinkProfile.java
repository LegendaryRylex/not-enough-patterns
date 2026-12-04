package dev.rylex.nep.compat.create;

import dev.rylex.nep.NepConfig;
import dev.rylex.nep.linker.LinkProfile;
import dev.rylex.nep.util.SubLevels;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

final class AssemblyLinkProfile implements LinkProfile {

    static final AssemblyLinkProfile INSTANCE = new AssemblyLinkProfile();

    private AssemblyLinkProfile() {}

    @Override
    public String id() {
        return "assembly";
    }

    @Override
    public int modelIndex() {
        return 1;
    }

    @Override
    public boolean enabled() {
        return NepConfig.createSequencedAssembly();
    }

    @Override
    public boolean isController(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SequencedAssemblyControllerBlockEntity;
    }

    @Override
    public boolean hasPlan(ItemStack stack) {
        return input(stack) != null || output(stack) != null || !machines(stack).isEmpty();
    }

    @Override
    public void clearPlan(Player player, ItemStack stack) {
        stack.remove(NepCreateContent.LINKER_INPUT.get());
        stack.remove(NepCreateContent.LINKER_OUTPUT.get());
        stack.remove(NepCreateContent.LINKER_MACHINES.get());
        chat(player, ChatFormatting.YELLOW, "chat.nep.linker.cleared_plan");
    }

    @Override
    public void syncPlan(Player player, ItemStack stack, Level level, BlockPos controllerPos) {
        if (!(level.getBlockEntity(controllerPos) instanceof SequencedAssemblyControllerBlockEntity controller)) {
            return;
        }
        BlockPos in = input(stack);
        BlockPos out = output(stack);
        List<BlockPos> machines = machines(stack);
        List<Component> elsewhere = targets(
                in, out, machines, target -> target != null && !SubLevels.sameSubLevel(level, controllerPos, target));
        if (!elsewhere.isEmpty()) {
            chat(player, ChatFormatting.RED, "chat.nep.linker.different_sub_level", join(elsewhere));
            return;
        }

        int range = NepConfig.createSequencedAssemblyLinkRange();
        List<Component> tooFar = targets(in, out, machines, target -> outOfRange(controllerPos, target, range));
        if (!tooFar.isEmpty()) {
            chat(player, ChatFormatting.RED, "chat.nep.linker.too_far", range, join(tooFar));
            return;
        }
        controller.applyPlan(in, out, machines);
        chat(player, ChatFormatting.GREEN, "chat.nep.linker.synced");
        controller.sendStatus(player);
    }

    @Override
    public void clearController(Player player, Level level, BlockPos controllerPos) {
        if (level.getBlockEntity(controllerPos) instanceof SequencedAssemblyControllerBlockEntity controller) {
            controller.clearLinks();
            chat(player, ChatFormatting.YELLOW, "chat.nep.linker.cleared_controller");
        }
    }

    @Override
    public boolean cycleModeIfAny(Player player, ItemStack stack) {
        LinkerMode next = mode(stack).next();
        stack.set(NepCreateContent.LINKER_MODE.get(), next);
        player.displayClientMessage(
                entry("chat.nep.linker.mode_set", next.displayName().copy()), true);
        return true;
    }

    @Override
    public void record(Player player, ItemStack stack, Level level, BlockPos pos) {
        if (unlink(player, stack, pos)) {
            return;
        }
        switch (mode(stack)) {
            case INPUT -> setLink(player, stack, NepCreateContent.LINKER_INPUT.get(), "chat.nep.linker.input_set", pos);
            case OUTPUT ->
                setLink(player, stack, NepCreateContent.LINKER_OUTPUT.get(), "chat.nep.linker.output_set", pos);
            case MACHINE -> {
                List<BlockPos> updated = new ArrayList<>(machines(stack));
                updated.add(pos);
                stack.set(NepCreateContent.LINKER_MACHINES.get(), List.copyOf(updated));
                StationKind kind = Stations.detect(level.getBlockState(pos));
                player.displayClientMessage(
                        Component.translatable(
                                        "chat.nep.sequenced_assembly.step",
                                        updated.size(),
                                        kind.displayName()
                                                .copy()
                                                .withStyle(
                                                        kind.recognized() ? ChatFormatting.GREEN : ChatFormatting.RED),
                                        Component.literal(format(pos)).withStyle(ChatFormatting.DARK_GRAY))
                                .withStyle(ChatFormatting.GRAY),
                        false);
            }
        }
    }

    @Override
    public void appendTooltip(ItemStack stack, List<Component> tooltip) {
        BlockPos in = input(stack);
        BlockPos out = output(stack);
        tooltip.add(entry(
                "tooltip.nep.linker.mode", mode(stack).displayName().copy().withStyle(ChatFormatting.WHITE)));
        tooltip.add(entry("tooltip.nep.linker.input", in == null ? unset() : position(in)));
        tooltip.add(entry("tooltip.nep.linker.output", out == null ? unset() : position(out)));
        tooltip.add(entry(
                "tooltip.nep.linker.machines",
                Component.literal(String.valueOf(machines(stack).size())).withStyle(ChatFormatting.WHITE)));
        tooltip.add(Component.translatable("tooltip.nep.linker.usage.set").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.nep.linker.usage.sync").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static boolean unlink(Player player, ItemStack stack, BlockPos pos) {
        if (pos.equals(input(stack))) {
            clearLink(player, stack, NepCreateContent.LINKER_INPUT.get(), "chat.nep.linker.input_unlinked", pos);
            return true;
        }
        if (pos.equals(output(stack))) {
            clearLink(player, stack, NepCreateContent.LINKER_OUTPUT.get(), "chat.nep.linker.output_unlinked", pos);
            return true;
        }
        List<BlockPos> machines = machines(stack);
        int index = machines.lastIndexOf(pos);
        if (index < 0) {
            return false;
        }
        List<BlockPos> updated = new ArrayList<>(machines);
        updated.remove(index);
        if (updated.isEmpty()) {
            stack.remove(NepCreateContent.LINKER_MACHINES.get());
        } else {
            stack.set(NepCreateContent.LINKER_MACHINES.get(), List.copyOf(updated));
        }
        chat(player, ChatFormatting.YELLOW, "chat.nep.linker.machine_unlinked", format(pos), updated.size());
        return true;
    }

    @Nullable
    static BlockPos input(ItemStack stack) {
        return stack.get(NepCreateContent.LINKER_INPUT.get());
    }

    @Nullable
    static BlockPos output(ItemStack stack) {
        return stack.get(NepCreateContent.LINKER_OUTPUT.get());
    }

    static List<BlockPos> machines(ItemStack stack) {
        return stack.getOrDefault(NepCreateContent.LINKER_MACHINES.get(), List.of());
    }

    static LinkerMode mode(ItemStack stack) {
        return stack.getOrDefault(NepCreateContent.LINKER_MODE.get(), LinkerMode.INPUT);
    }

    private static Component entry(String key, Component value) {
        return Component.translatable(key, value.copy().withStyle(ChatFormatting.WHITE))
                .withStyle(ChatFormatting.GRAY);
    }

    private static Component position(BlockPos pos) {
        return Component.literal(format(pos)).withStyle(ChatFormatting.WHITE);
    }

    private static Component unset() {
        return Component.translatable("chat.nep.sequenced_assembly.unset").withStyle(ChatFormatting.DARK_GRAY);
    }

    private static void setLink(
            Player player, ItemStack stack, DataComponentType<BlockPos> type, String key, BlockPos pos) {
        stack.set(type, pos);
        chat(player, ChatFormatting.GREEN, key, format(pos));
    }

    private static void clearLink(
            Player player, ItemStack stack, DataComponentType<BlockPos> type, String key, BlockPos pos) {
        stack.remove(type);
        chat(player, ChatFormatting.YELLOW, key, format(pos));
    }

    private static void chat(Player player, ChatFormatting color, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args).withStyle(color), false);
    }

    private static List<Component> targets(
            @Nullable BlockPos in, @Nullable BlockPos out, List<BlockPos> machines, Predicate<BlockPos> flagged) {
        List<Component> named = new ArrayList<>();
        if (in != null && flagged.test(in)) {
            named.add(Component.translatable("chat.nep.linker.target.input", format(in)));
        }
        if (out != null && flagged.test(out)) {
            named.add(Component.translatable("chat.nep.linker.target.output", format(out)));
        }
        for (int i = 0; i < machines.size(); i++) {
            if (flagged.test(machines.get(i))) {
                named.add(Component.translatable("chat.nep.linker.target.step", i + 1, format(machines.get(i))));
            }
        }
        return named;
    }

    private static Component join(List<Component> parts) {
        MutableComponent list = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                list.append(", ");
            }
            list.append(parts.get(i));
        }
        return list;
    }

    private static boolean outOfRange(BlockPos origin, @Nullable BlockPos target, int range) {
        if (target == null) {
            return false;
        }
        int dx = Math.abs(target.getX() - origin.getX());
        int dy = Math.abs(target.getY() - origin.getY());
        int dz = Math.abs(target.getZ() - origin.getZ());
        return Math.max(dx, Math.max(dy, dz)) > range;
    }

    private static String format(BlockPos pos) {
        return Component.translatable("gui.nep.coords", pos.getX(), pos.getY(), pos.getZ())
                .getString();
    }
}
