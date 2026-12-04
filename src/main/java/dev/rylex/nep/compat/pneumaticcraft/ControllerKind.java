package dev.rylex.nep.compat.pneumaticcraft;

import com.mojang.serialization.Codec;
import dev.rylex.nep.NepConfig;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.entity.BlockEntityType;

enum ControllerKind implements StringRepresentable {
    PRESSURE_CHAMBER("pressure_chamber_controller", NepConfig::pneumaticcraftPressureController),
    AMADRON("amadron_controller", NepConfig::pneumaticcraftAmadronController);

    static final Codec<ControllerKind> CODEC = StringRepresentable.fromEnum(ControllerKind::values);

    private final String id;
    private final BooleanSupplier enabled;

    ControllerKind(String id, BooleanSupplier enabled) {
        this.id = id;
        this.enabled = enabled;
    }

    String id() {
        return id;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    boolean enabled() {
        return enabled.getAsBoolean();
    }

    Supplier<? extends Item> item() {
        return switch (this) {
            case PRESSURE_CHAMBER -> NepPneumaticContent.PRESSURE_CONTROLLER_ITEM;
            case AMADRON -> NepPneumaticContent.AMADRON_CONTROLLER_ITEM;
        };
    }

    BlockEntityType<? extends PneumaticControllerBlockEntity> entityType() {
        return switch (this) {
            case PRESSURE_CHAMBER -> NepPneumaticContent.PRESSURE_CONTROLLER_ENTITY.get();
            case AMADRON -> NepPneumaticContent.AMADRON_CONTROLLER_ENTITY.get();
        };
    }
}
