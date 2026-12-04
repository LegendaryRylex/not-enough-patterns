package dev.rylex.nep.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.rylex.nep.Nep;
import dev.rylex.nep.linker.LinkProfile;
import dev.rylex.nep.linker.LinkProfiles;
import dev.rylex.nep.linker.LinkedController;
import dev.rylex.nep.linker.LinkerItem;
import dev.rylex.nep.util.SubLevels;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = Nep.MOD_ID, value = Dist.CLIENT)
public final class LinkLines {
    private LinkLines() {}

    public static final float[] INPUT = {0.32F, 0.90F, 0.38F};
    public static final float[] OUTPUT = {0.95F, 0.26F, 0.26F};
    public static final float[] OTHER = {1.00F, 0.82F, 0.28F};
    public static final float[] CONTROLLER = {0.88F, 0.90F, 1.00F};

    public static final float BOX_ALPHA = 0.85F;
    public static final float BEAM_ALPHA = 0.60F;

    private static final float PULSE_TICKS = 40.0F;
    private static final long PIN_TICKS = 200;

    @Nullable
    private static BlockPos pinned;

    private static long pinnedUntil;

    @SubscribeEvent
    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        if (!level.isClientSide() || event.getEntity() != Minecraft.getInstance().player) {
            return;
        }
        BlockPos pos = event.getPos();
        if (level.getBlockEntity(pos) instanceof LinkedController) {
            pinned = pos.immutable();
            pinnedUntil = level.getGameTime() + PIN_TICKS;
        }
    }

    @SubscribeEvent
    static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        pinned = null;
    }

    @SubscribeEvent
    static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        Level level = mc.level;
        if (player == null || level == null) {
            return;
        }
        BlockPos shown = shownController(mc, level, player);
        if (shown == null || !(level.getBlockEntity(shown) instanceof LinkedController controller)) {
            return;
        }
        List<LinkedController.Line> links = controller.linkLines();
        if (links.isEmpty()) {
            return;
        }

        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);

        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        pushSubLevel(pose, level, shown, partialTick);
        Vec3 center = Vec3.atCenterOf(shown);
        box(pose, lines, shown, 0.03F, CONTROLLER, pulse(level));
        for (LinkedController.Line link : links) {
            float[] color = color(link.role());
            box(pose, lines, link.pos(), 0.02F, color, BOX_ALPHA);
            beam(pose, lines, center, Vec3.atCenterOf(link.pos()), color, BEAM_ALPHA);
        }
        pose.popPose();
        pose.popPose();
        buffers.endBatch(RenderType.lines());
    }

    @Nullable
    private static BlockPos shownController(Minecraft mc, Level level, LocalPlayer player) {
        if (pinned != null) {
            if ((mc.screen != null || level.getGameTime() < pinnedUntil)
                    && level.getBlockEntity(pinned) instanceof LinkedController) {
                return pinned;
            }
            pinned = null;
        }
        if (holdingPlan(player.getMainHandItem()) || holdingPlan(player.getOffhandItem())) {
            return null;
        }
        if (mc.hitResult instanceof BlockHitResult hit
                && hit.getType() == HitResult.Type.BLOCK
                && level.getBlockEntity(hit.getBlockPos()) instanceof LinkedController) {
            return hit.getBlockPos();
        }
        return null;
    }

    private static boolean holdingPlan(ItemStack stack) {
        if (!(stack.getItem() instanceof LinkerItem)) {
            return false;
        }
        LinkProfile profile = LinkProfiles.active(stack);
        return profile != null && profile.hasPlan(stack);
    }

    public static float[] color(LinkedController.Role role) {
        return switch (role) {
            case INPUT -> INPUT;
            case OUTPUT -> OUTPUT;
            case OTHER -> OTHER;
        };
    }

    public static float pulse(Level level) {
        float phase = (level.getGameTime() % (long) PULSE_TICKS) / PULSE_TICKS;
        return 0.55F + 0.35F * (float) Math.sin(phase * 2.0F * Math.PI);
    }

    public static void pushSubLevel(PoseStack pose, Level level, BlockPos anchor, float partialTick) {
        pose.pushPose();
        SubLevels.Transform subLevel = SubLevels.renderTransform(level, anchor, partialTick);
        if (subLevel == null) {
            return;
        }
        Vec3 position = subLevel.position();
        Vec3 scale = subLevel.scale();
        Vec3 rotationPoint = subLevel.rotationPoint();
        pose.translate(position.x, position.y, position.z);
        pose.mulPose(subLevel.orientation());
        pose.scale((float) scale.x, (float) scale.y, (float) scale.z);
        pose.translate(-rotationPoint.x, -rotationPoint.y, -rotationPoint.z);
    }

    public static void box(
            PoseStack pose, VertexConsumer lines, BlockPos pos, float inflate, float[] rgb, float alpha) {
        LevelRenderer.renderLineBox(
                pose,
                lines,
                pos.getX() - inflate,
                pos.getY() - inflate,
                pos.getZ() - inflate,
                pos.getX() + 1.0 + inflate,
                pos.getY() + 1.0 + inflate,
                pos.getZ() + 1.0 + inflate,
                rgb[0],
                rgb[1],
                rgb[2],
                alpha);
    }

    public static void beam(PoseStack pose, VertexConsumer lines, Vec3 from, Vec3 to, float[] rgb, float alpha) {
        float dx = (float) (to.x - from.x);
        float dy = (float) (to.y - from.y);
        float dz = (float) (to.z - from.z);
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1.0e-4F) {
            return;
        }
        dx /= length;
        dy /= length;
        dz /= length;
        PoseStack.Pose last = pose.last();
        Matrix4f matrix = last.pose();
        lines.addVertex(matrix, (float) from.x, (float) from.y, (float) from.z)
                .setColor(rgb[0], rgb[1], rgb[2], alpha)
                .setNormal(last, dx, dy, dz);
        lines.addVertex(matrix, (float) to.x, (float) to.y, (float) to.z)
                .setColor(rgb[0], rgb[1], rgb[2], alpha)
                .setNormal(last, dx, dy, dz);
    }
}
