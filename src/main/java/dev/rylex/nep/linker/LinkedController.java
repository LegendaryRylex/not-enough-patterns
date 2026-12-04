package dev.rylex.nep.linker;

import java.util.List;
import net.minecraft.core.BlockPos;

public interface LinkedController {

    enum Role {
        INPUT,
        OUTPUT,
        OTHER
    }

    record Line(BlockPos pos, Role role) {}

    List<Line> linkLines();
}
