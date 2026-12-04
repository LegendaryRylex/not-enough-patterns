package dev.rylex.nep.compat.compactcrafting;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

final class InputMigration {
    static final String SPILL_KEY = "MigratedInput";

    private InputMigration() {}

    static List<ItemStack> beyond(CompoundTag inputTag, int slots, HolderLookup.Provider registries) {
        List<ItemStack> beyond = new ArrayList<>();
        ListTag items = inputTag.getList("Items", Tag.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            CompoundTag entry = items.getCompound(i);
            if (entry.getInt("Slot") >= slots) {
                ItemStack.parse(registries, entry).ifPresent(stack -> {
                    if (!stack.isEmpty()) {
                        beyond.add(stack);
                    }
                });
            }
        }
        return beyond;
    }

    static void refile(IItemHandler handler, List<ItemStack> stacks, List<ItemStack> leftovers) {
        for (ItemStack stack : stacks) {
            ItemStack rest = ItemHandlerHelper.insertItem(handler, stack, false);
            if (!rest.isEmpty()) {
                leftovers.add(rest);
            }
        }
    }

    static void save(List<ItemStack> pending, CompoundTag tag, HolderLookup.Provider registries) {
        if (pending.isEmpty()) {
            return;
        }
        ListTag list = new ListTag();
        for (ItemStack stack : pending) {
            list.add(stack.save(registries));
        }
        tag.put(SPILL_KEY, list);
    }

    static void load(List<ItemStack> pending, CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = tag.getList(SPILL_KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            ItemStack.parse(registries, list.getCompound(i)).ifPresent(pending::add);
        }
    }

    static void drop(Level level, BlockPos pos, List<ItemStack> pending) {
        if (pending.isEmpty()) {
            return;
        }
        for (ItemStack stack : pending) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
        }
        pending.clear();
    }
}
