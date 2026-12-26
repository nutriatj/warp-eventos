package evento.warp;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.render.*;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix4f;
import java.util.Random;

public class WarpClient implements ClientModInitializer {
    private static final int END = 140;
    private int age = -1;
    private boolean black;

    @Override public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(WarpPayload.ID, (payload, context) -> {
            if (payload.mode() != 0) { black = payload.mode() == 1; return; }
            age = 0;
            context.player().playSound(SoundEvents.BLOCK_PORTAL_TRIGGER, 0.6f, 1.4f);
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.world == null) { age = -1; black = false; }
            else if (age >= 0 && !client.isPaused() && ++age > END) age = -1;
        });
        WorldRenderEvents.LAST.register(context -> {
            if (black) onlyPlayers(context);
        });
        HudRenderCallback.EVENT.register((ctx, counter) -> {
            if (age >= 0) draw(ctx, age + counter.getTickDelta(false));
        });
    }

    // Borra el mundo ya dibujado y vuelve a pintar solo a los jugadores
    private static void onlyPlayers(WorldRenderContext context) {
        MinecraftClient client = MinecraftClient.getInstance();
        VertexConsumerProvider.Immediate consumers = client.getBufferBuilders().getEntityVertexConsumers();
        consumers.draw();
        RenderSystem.depthMask(true);
        RenderSystem.clearColor(0, 0, 0, 1);
        RenderSystem.clear(0x4100, MinecraftClient.IS_SYSTEM_MAC); // color y profundidad
        float delta = context.tickCounter().getTickDelta(false);
        Vec3d cam = context.camera().getPos();
        for (AbstractClientPlayerEntity p : context.world().getPlayers()) {
            if (p == context.camera().getFocusedEntity() && !context.camera().isThirdPerson()) continue;
            client.getEntityRenderDispatcher().render(p,
                MathHelper.lerp(delta, p.lastRenderX, p.getX()) - cam.x,
                MathHelper.lerp(delta, p.lastRenderY, p.getY()) - cam.y,
                MathHelper.lerp(delta, p.lastRenderZ, p.getZ()) - cam.z,
                MathHelper.lerp(delta, p.prevYaw, p.getYaw()),
                delta, context.matrixStack(), consumers, 15728880);
        }
        consumers.draw();
    }

    // 0-30 oscurece, 30-80 túnel negro, 80-100 invertido, 100-120 blanco, 120-140 llegada en negro
    private void draw(DrawContext ctx, float t) {
        ctx.draw();
        float w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();
        Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();
        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.disableDepthTest();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        if (t < 80) {
            RenderSystem.defaultBlendFunc();
            rect(m, w, h, argb(MathHelper.clamp(t / 30f, 0, 1), 0));
            streaks(m, w, h, t, 0xFFFFFF, 1);
        } else if (t < 100) {
            RenderSystem.blendFunc(GlStateManager.SrcFactor.ONE_MINUS_DST_COLOR, GlStateManager.DstFactor.ZERO);
            rect(m, w, h, 0xFFFFFFFF);
            RenderSystem.defaultBlendFunc();
            streaks(m, w, h, t, 0x202020, 1 - (t - 80) / 20f);
            rect(m, w, h, argb((t - 80) / 20f, 0xFFFFFF));
        } else if (t < 120) {
            RenderSystem.defaultBlendFunc();
            rect(m, w, h, argb(1 - (t - 100) / 20f, 0xFFFFFF));
        } else {
            RenderSystem.defaultBlendFunc();
            rect(m, w, h, argb(1 - (t - 120) / 20f, 0));
        }
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static int argb(float alpha, int rgb) {
        return ((int) (MathHelper.clamp(alpha, 0, 1) * 255) << 24) | rgb;
    }

    private static void rect(Matrix4f m, float w, float h, int c) {
        BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
        b.vertex(m, 0, 0, 0).color(c);
        b.vertex(m, 0, h, 0).color(c);
        b.vertex(m, w, h, 0).color(c);
        b.vertex(m, w, 0, 0).color(c);
        BufferRenderer.drawWithGlobalProgram(b.end());
    }

    private static void streaks(Matrix4f m, float w, float h, float t, int rgb, float alpha) {
        BufferBuilder b = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
        Random r = new Random(7);
        float max = (float) Math.hypot(w, h) / 2, cx = w / 2, cy = h / 2;
        int c = argb(alpha * MathHelper.clamp(t / 10f, 0, 1), rgb);
        for (int i = 0; i < 160; i++) {
            float a = r.nextFloat() * MathHelper.TAU;
            float p = (r.nextFloat() + t * (0.02f + r.nextFloat() * 0.03f)) % 1f;
            float near = 12 + p * p * max, far = near + 3 + p * max * 0.35f, half = 0.3f + p * p * 5;
            float dx = MathHelper.cos(a), dy = MathHelper.sin(a);
            b.vertex(m, cx + dx * near, cy + dy * near, 0).color(c);
            b.vertex(m, cx + dx * far - dy * half, cy + dy * far + dx * half, 0).color(c);
            b.vertex(m, cx + dx * far + dy * half, cy + dy * far - dx * half, 0).color(c);
        }
        BufferRenderer.drawWithGlobalProgram(b.end());
    }
}
