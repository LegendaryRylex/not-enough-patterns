package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import dev.rylex.nep.machine.DemandTally;
import dev.rylex.nep.machine.StackColumns;
import dev.rylex.nep.util.ItemCounts;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;

/** Inputs and outputs of one craft; the map key holding it is the recipe's first output. */
record ControllerTemplate(ResourceLocation recipe, StackColumns inputs, StackColumns outputs) {
    private static final String RECIPE_KEY = "Recipe";
    private static final String INPUTS_KEY = "Inputs";
    private static final String OUTPUTS_KEY = "Outputs";

    static ControllerTemplate of(ResourceLocation recipe, Map<AEItemKey, Long> inputs, Map<AEItemKey, Long> outputs) {
        return new ControllerTemplate(recipe, columns(inputs), columns(outputs));
    }

    private static StackColumns columns(Map<AEItemKey, Long> stacks) {
        List<AEKey> keys = new ArrayList<>(stacks.size());
        List<Long> counts = new ArrayList<>(stacks.size());
        for (Map.Entry<AEItemKey, Long> entry : stacks.entrySet()) {
            keys.add(entry.getKey());
            counts.add(entry.getValue());
        }
        return new StackColumns(List.copyOf(keys), List.copyOf(counts));
    }

    Map<AEItemKey, Long> inputMap() {
        return map(inputs);
    }

    Map<AEItemKey, Long> outputMap() {
        return map(outputs);
    }

    private static Map<AEItemKey, Long> map(StackColumns columns) {
        Map<AEItemKey, Long> map = new LinkedHashMap<>();
        for (int i = 0; i < columns.keys().size(); i++) {
            if (columns.keys().get(i) instanceof AEItemKey item) {
                map.merge(item, columns.counts().get(i), Long::sum);
            }
        }
        return map;
    }

    long input(AEKey key) {
        return count(inputs, key);
    }

    long output(AEKey key) {
        return count(outputs, key);
    }

    private static long count(StackColumns columns, AEKey key) {
        int index = columns.keys().indexOf(key);
        return index >= 0 ? columns.counts().get(index) : 0;
    }

    void addDemand(DemandTally tally, long crafts) {
        for (int i = 0; i < inputs.keys().size(); i++) {
            tally.add(inputs.keys().get(i), inputs.counts().get(i) * crafts);
        }
    }

    static ListTag save(Map<AEItemKey, ControllerTemplate> templates, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Map.Entry<AEItemKey, ControllerTemplate> entry : templates.entrySet()) {
            CompoundTag tag = new CompoundTag();
            ItemCounts.putKey(tag, entry.getKey(), registries);
            tag.putString(RECIPE_KEY, entry.getValue().recipe().toString());
            tag.put(INPUTS_KEY, entry.getValue().inputs().write(registries));
            tag.put(OUTPUTS_KEY, entry.getValue().outputs().write(registries));
            list.add(tag);
        }
        return list;
    }

    static void load(Map<AEItemKey, ControllerTemplate> templates, ListTag list, HolderLookup.Provider registries) {
        templates.clear();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag tag = list.getCompound(i);
            AEItemKey item = ItemCounts.key(tag, ItemCounts.LEGACY_ID_TAG, registries);
            ResourceLocation recipe = ResourceLocation.tryParse(tag.getString(RECIPE_KEY));
            if (item == null || recipe == null) {
                continue;
            }
            StackColumns inputs = StackColumns.read(tag, INPUTS_KEY, registries);
            StackColumns outputs = StackColumns.read(tag, OUTPUTS_KEY, registries);
            if (!inputs.keys().isEmpty() && !outputs.keys().isEmpty()) {
                templates.put(item, new ControllerTemplate(recipe, inputs, outputs));
            }
        }
    }
}
