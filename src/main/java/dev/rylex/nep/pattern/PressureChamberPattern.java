package dev.rylex.nep.pattern;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import dev.rylex.nep.NepComponents;
import dev.rylex.nep.NepItems;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class PressureChamberPattern extends RecipePattern {

    public PressureChamberPattern(AEItemKey definition, Level level) {
        super(definition, NepComponents.ENCODED_PRESSURE_CHAMBER_PATTERN.get(), level);
    }

    @Override
    public boolean supportsPushInputsToExternalInventory() {
        return true;
    }

    public static ItemStack encode(
            ResourceLocation recipe, List<GenericStack> inputs, GenericStack result, List<GenericStack> byproducts) {
        return encode(
                NepItems.PRESSURE_CHAMBER_PATTERN.get(),
                NepComponents.ENCODED_PRESSURE_CHAMBER_PATTERN.get(),
                recipe,
                inputs,
                List.of(),
                List.of(),
                result,
                byproducts);
    }
}
