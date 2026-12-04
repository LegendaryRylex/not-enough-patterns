package dev.rylex.nep.compat.pneumaticcraft;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import dev.rylex.nep.machine.DemandTally;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** Every amount is for a single craft; {@code key} is the job's first output, item or fluid. */
record MatrixTemplate(
        AEKey key,
        ResourceLocation recipe,
        Map<AEItemKey, Long> items,
        Map<AEFluidKey, Long> fluids,
        List<GenericStack> outputs) {

    private static final String KEY_TAG = "Key";
    private static final String RECIPE_TAG = "Recipe";
    private static final String INPUTS_TAG = "Inputs";
    private static final String OUTPUTS_TAG = "Outputs";

    static MatrixTemplate of(ResourceLocation recipe, List<GenericStack> inputs, List<GenericStack> outputs) {
        Map<AEItemKey, Long> items = new LinkedHashMap<>();
        Map<AEFluidKey, Long> fluids = new LinkedHashMap<>();
        for (GenericStack input : inputs) {
            if (input.what() instanceof AEItemKey item) {
                items.merge(item, input.amount(), Long::sum);
            } else if (input.what() instanceof AEFluidKey fluid) {
                fluids.merge(fluid, input.amount(), Long::sum);
            }
        }
        return new MatrixTemplate(
                outputs.get(0).what(), recipe, Map.copyOf(items), Map.copyOf(fluids), List.copyOf(outputs));
    }

    long input(AEKey wanted) {
        if (wanted instanceof AEItemKey item) {
            return items.getOrDefault(item, 0L);
        }
        return wanted instanceof AEFluidKey fluid ? fluids.getOrDefault(fluid, 0L) : 0L;
    }

    long output(AEKey wanted) {
        long total = 0;
        for (GenericStack output : outputs) {
            if (output.what().equals(wanted)) {
                total += output.amount();
            }
        }
        return total;
    }

    void addDemand(DemandTally tally, long crafts) {
        for (Map.Entry<AEItemKey, Long> entry : items.entrySet()) {
            tally.add(entry.getKey(), entry.getValue() * crafts);
        }
        for (Map.Entry<AEFluidKey, Long> entry : fluids.entrySet()) {
            tally.add(entry.getKey(), entry.getValue() * crafts);
        }
    }

    CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.put(KEY_TAG, key.toTagGeneric(registries));
        tag.putString(RECIPE_TAG, recipe.toString());
        ListTag inputs = new ListTag();
        items.forEach((item, amount) -> inputs.add(GenericStack.writeTag(registries, new GenericStack(item, amount))));
        fluids.forEach(
                (fluid, amount) -> inputs.add(GenericStack.writeTag(registries, new GenericStack(fluid, amount))));
        tag.put(INPUTS_TAG, inputs);
        ListTag results = new ListTag();
        for (GenericStack output : outputs) {
            results.add(GenericStack.writeTag(registries, output));
        }
        tag.put(OUTPUTS_TAG, results);
        return tag;
    }

    @Nullable
    static MatrixTemplate load(CompoundTag tag, HolderLookup.Provider registries) {
        ResourceLocation recipe = ResourceLocation.tryParse(tag.getString(RECIPE_TAG));
        List<GenericStack> inputs = read(tag.getList(INPUTS_TAG, Tag.TAG_COMPOUND), registries);
        List<GenericStack> outputs = read(tag.getList(OUTPUTS_TAG, Tag.TAG_COMPOUND), registries);
        if (recipe == null || outputs.isEmpty()) {
            return null;
        }
        return of(recipe, inputs, outputs);
    }

    private static List<GenericStack> read(ListTag list, HolderLookup.Provider registries) {
        List<GenericStack> stacks = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            GenericStack stack = GenericStack.readTag(registries, list.getCompound(i));
            if (stack != null) {
                stacks.add(stack);
            }
        }
        return stacks;
    }

    static ListTag saveAll(Map<AEKey, MatrixTemplate> templates, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (MatrixTemplate template : templates.values()) {
            list.add(template.save(registries));
        }
        return list;
    }

    static void loadAll(Map<AEKey, MatrixTemplate> templates, ListTag list, HolderLookup.Provider registries) {
        templates.clear();
        for (int i = 0; i < list.size(); i++) {
            MatrixTemplate template = load(list.getCompound(i), registries);
            if (template != null) {
                templates.put(template.key(), template);
            }
        }
    }
}
