package dev.itemfinder.client;

import com.mojang.blaze3d.opengl.GlStateManager;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ItemFinderWorldRenderer {
    private ItemFinderWorldRenderer() {}

    public static void register() {
        WorldRenderEvents.LAST.register(ItemFinderWorldRenderer::render);
    }

    private static void render(WorldRenderContext context) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || client.player == null || !ItemFinderClient.isSearching()) return;
        PoseStack matrices = context.matrixStack();
        if (matrices == null) return;

        Vec3 camera = context.camera().getPosition();
        MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());

        GlStateManager._disableDepthTest();
        try {
            matrices.pushPose();
            matrices.translate(-camera.x, -camera.y, -camera.z);
            for (BlockPos pos : ItemFinderClient.renderTargets()) {
                AABB box = new AABB(pos).inflate(0.002);
                ShapeRenderer.renderLineBox(matrices, lines, box, 0.12F, 0.92F, 0.82F, 1.0F);
            }
            matrices.popPose();
            buffers.endBatch(RenderType.lines());
        } finally {
            GlStateManager._enableDepthTest();
        }
    }
}