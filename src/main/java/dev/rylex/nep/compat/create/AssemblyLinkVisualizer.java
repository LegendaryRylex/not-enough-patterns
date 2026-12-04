package dev.rylex.nep.compat.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.rylex.nep.client.LinkLines;
import dev.rylex.nep.linker.LinkProfiles;
import dev.rylex.nep.linker.LinkedController;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;

final class AssemblyLinkVisualizer {
    private AssemblyLinkVisualizer() {}

    private static final float[] UNLINK = {0.95F, 0.26F, 0.26F};

    private record Stop(BlockPos pos, LinkedController.Role role) {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(AssemblyLinkVisualizer::onRenderLevelStage);
    }

    private static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Level level = mc.level;
        if (player == null || level == null) {
            return;
        }
        ItemStack linker = findLinker(player);
        if (linker == null) {
            return;
        }

        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);

        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);

        List<Stop> chain = chain(linker);
        if (!chain.isEmpty()) {
            LinkLines.pushSubLevel(pose, level, chain.getFirst().pos(), partialTick);
            renderLinkerPlan(pose, lines, chain);
            pose.popPose();
        }
        renderHovered(mc, pose, lines, level, linker, partialTick);

        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }

    private static List<Stop> chain(ItemStack linker) {
        List<Stop> chain = new ArrayList<>();
        BlockPos input = AssemblyLinkProfile.input(linker);
        if (input != null) {
            chain.add(new Stop(input, LinkedController.Role.INPUT));
        }
        for (BlockPos machine : AssemblyLinkProfile.machines(linker)) {
            chain.add(new Stop(machine, LinkedController.Role.OTHER));
        }
        BlockPos output = AssemblyLinkProfile.output(linker);
        if (output != null) {
            chain.add(new Stop(output, LinkedController.Role.OUTPUT));
        }
        return chain;
    }

    private static void renderLinkerPlan(PoseStack pose, VertexConsumer lines, List<Stop> chain) {
        for (Stop stop : chain) {
            LinkLines.box(pose, lines, stop.pos(), 0.02F, LinkLines.color(stop.role()), LinkLines.BOX_ALPHA);
        }
        for (int i = 0; i + 1 < chain.size(); i++) {
            Stop from = chain.get(i);
            Stop to = chain.get(i + 1);
            LinkLines.beam(
                    pose,
                    lines,
                    Vec3.atCenterOf(from.pos()),
                    Vec3.atCenterOf(to.pos()),
                    LinkLines.color(segmentRole(from, to)),
                    LinkLines.BEAM_ALPHA);
        }
    }

    private static LinkedController.Role segmentRole(Stop from, Stop to) {
        if (from.role() == LinkedController.Role.INPUT) {
            return LinkedController.Role.INPUT;
        }
        if (to.role() == LinkedController.Role.OUTPUT) {
            return LinkedController.Role.OUTPUT;
        }
        return LinkedController.Role.OTHER;
    }

    private static void renderHovered(
            Minecraft mc, PoseStack pose, VertexConsumer lines, Level level, ItemStack linker, float partialTick) {
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos hovered = hit.getBlockPos();
        if (level.getBlockEntity(hovered) instanceof LinkedController) {
            return;
        }
        boolean linked = hovered.equals(AssemblyLinkProfile.input(linker))
                || hovered.equals(AssemblyLinkProfile.output(linker))
                || AssemblyLinkProfile.machines(linker).contains(hovered);
        LinkLines.pushSubLevel(pose, level, hovered, partialTick);
        LinkLines.box(
                pose,
                lines,
                hovered,
                0.03F,
                linked ? UNLINK : modeColor(AssemblyLinkProfile.mode(linker)),
                LinkLines.pulse(level));
        pose.popPose();
    }

    @Nullable
    private static ItemStack findLinker(LocalPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (LinkProfiles.holding(main, AssemblyLinkProfile.INSTANCE)) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (LinkProfiles.holding(off, AssemblyLinkProfile.INSTANCE)) {
            return off;
        }
        return null;
    }

    private static float[] modeColor(LinkerMode mode) {
        return switch (mode) {
            case INPUT -> LinkLines.INPUT;
            case OUTPUT -> LinkLines.OUTPUT;
            case MACHINE -> LinkLines.OTHER;
        };
    }
}
