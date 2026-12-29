package dev.itemfinder.client;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
public final class ItemFinderWorldRenderer{
 private ItemFinderWorldRenderer(){}
 public static void register(){WorldRenderEvents.LAST.register(ItemFinderWorldRenderer::render);}
 private static void render(WorldRenderContext c){
  Minecraft client=Minecraft.getInstance();if(client.level==null||client.player==null||!ItemFinderClient.isSearching())return;
  PoseStack m=c.matrixStack();if(m==null)return;Vec3 camera=c.camera().getPosition();
  MultiBufferSource.BufferSource buffers=client.renderBuffers().bufferSource();VertexConsumer lines=buffers.getBuffer(RenderType.lines());
  RenderSystem.disableDepthTest();
  try{
   m.pushPose();m.translate(-camera.x,-camera.y,-camera.z);
   for(BlockPos p:ItemFinderClient.renderTargets())LevelRenderer.renderLineBox(m,lines,new AABB(p).inflate(.002),ItemFinderClient.outlineRed(),ItemFinderClient.outlineGreen(),ItemFinderClient.outlineBlue(),1f);
   for(var e:ItemFinderClient.renderEntityTargets())LevelRenderer.renderLineBox(m,lines,e.getBoundingBox().inflate(.045),ItemFinderClient.outlineRed(),ItemFinderClient.outlineGreen(),ItemFinderClient.outlineBlue(),1f);
   m.popPose();buffers.endBatch(RenderType.lines());
  }finally{RenderSystem.enableDepthTest();}
 }
}