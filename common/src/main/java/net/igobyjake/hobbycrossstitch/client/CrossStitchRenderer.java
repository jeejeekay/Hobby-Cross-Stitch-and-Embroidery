package net.igobyjake.hobbycrossstitch.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.igobyjake.hobbycrossstitch.block.CrossStitchBlockEntity;
import net.igobyjake.hobbycrossstitch.block.FramedCrossStitchBlock;
import net.igobyjake.hobbycrossstitch.pattern.StitchRaster;
import net.igobyjake.hobbycrossstitch.platform.Platform;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws a framed cross stitch: a board half a pixel (1/32 block) thick with the piece's cached texture
 * on its face, either flat against a wall or leaning back with a single prop behind it, like a photo
 * frame on a shelf. Everything uses the one texture: the edges show the frame's wood just as the front
 * does (the frame's band wraps round the edge), and the back and the prop are a plain wood pixel.
 *
 * <p>Minecraft has changed how block entities are drawn several times; the top half of this class fits each
 * version's way, and {@link #draw} is the same for all.
 */
public class CrossStitchRenderer implements BlockEntityRenderer<CrossStitchBlockEntity, CrossStitchRenderer.State> {
    /** How thick the piece is: half a pixel of a block. */
    private static final float THICKNESS = 1F / 32F;
    /** A standing piece leans back this far from upright. */
    private static final float LEAN = (float) Math.toRadians(30);
    private static final float LEAN_COS = (float) Math.cos(LEAN), LEAN_SIN = (float) Math.sin(LEAN);
    /** The prop slopes back this far from upright, from the back of the piece to the ground. */
    private static final float PROP = (float) Math.toRadians(15);
    /** How far up the back of the piece the prop is fixed, as a share of the piece's height. */
    private static final float PROP_AT = 0.55F;
    /** A round piece's edge is made of this many flat strips. */
    private static final int ROUND_SIDES = 24;

    public CrossStitchRenderer(BlockEntityRendererProvider.Context context) {}

    /** What is drawn: worked out from the block entity, then handed on. */
    private record Look(PatternTextures.Piece piece, Identifier texture, boolean round, boolean standing, float yaw) {
        private static Look of(CrossStitchBlockEntity blockEntity) {
            BlockState block = blockEntity.getBlockState();
            PatternTextures.Piece piece = PatternTextures.get(blockEntity.getPattern(), blockEntity.isRound(), blockEntity.getDisplay());
            return new Look(piece, piece.texture(System.currentTimeMillis()), blockEntity.isRound(),
                    block.getValue(FramedCrossStitchBlock.STANDING), block.getValue(FramedCrossStitchBlock.ROTATION) * 22.5F);
        }
    }

    /** One bunch of corners, all with the same texture. */
    private interface Shape {
        void draw(PoseStack.Pose pose, VertexConsumer vertices);
    }

    /** Where shapes go in this version of the game. */
    private interface Canvas {
        void add(PoseStack poseStack, RenderType type, Shape shape);
    }

    public static class State extends BlockEntityRenderState {
        private @Nullable Look look;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CrossStitchBlockEntity blockEntity, State state, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(blockEntity, state, partialTicks, cameraPosition, breakProgress);
        state.look = Look.of(blockEntity);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.look != null) draw(state.look, poseStack, state.lightCoords, (pose, type, shape) -> collector.submitCustomGeometry(pose, type, shape::draw));
    }

    // NeoForge asks for this (by this very name). Fabric has nothing like it and would stop drawing a piece as soon
    // as the part of the world its block is in goes off screen, so there it is always drawn.
    public AABB getRenderBoundingBox(CrossStitchBlockEntity blockEntity) {
        return blockEntity.getRenderBoundingBox();
    }

    @Override
    public boolean shouldRenderOffScreen() {
        return !Platform.INSTANCE.hasRenderBounds();
    }

    // ---------------------------------------------------------------- the shapes, the same on every version

    private static void draw(Look look, PoseStack poseStack, int light, Canvas canvas) {
        PatternTextures.Piece piece = look.piece;
        RenderType type = RenderTypes.entityCutout(look.texture);
        float w = piece.width(), h = piece.height();
        Vector3f up = new Vector3f(0F, 1F, 0F);
        Edge edge = new Edge(piece.woodU(), piece.woodV(), piece.frameU(), piece.frameV(), look.round, up);

        poseStack.pushPose();
        // unrotated, the picture faces south (+z)
        poseStack.translate(0.5F, 0F, 0.5F);
        poseStack.mulPose(new Quaternionf().rotateY((float) Math.toRadians(-look.yaw)));

        if (!look.standing) {
            // flat against the block behind it, centred on its own block
            poseStack.translate(0F, 0.5F - h / 2F, -0.5F);
            board(canvas, poseStack, look.texture, type, w, h, edge, false, light);
            poseStack.popPose();
            return;
        }

        // Standing: the bottom of the piece on the ground, leaning back, with one prop from its back to
        // the ground behind. The whole thing is centred front to back on its block.
        float propTop = h * PROP_AT;
        float propY = propTop * LEAN_COS;
        float propLength = propY / (float) Math.cos(PROP);
        float reachBack = Math.max(h * LEAN_SIN, propTop * LEAN_SIN + propY * (float) Math.tan(PROP));
        poseStack.translate(0F, 0F, reachBack / 2F);
        poseStack.pushPose();
        poseStack.mulPose(new Quaternionf().rotateX(-LEAN));
        board(canvas, poseStack, look.texture, type, w, h, edge, true, light);
        poseStack.popPose();

        float propWidth = Math.min(w * 0.6F, Math.max(1F / 16F, Math.min(3F / 16F, w * 0.3F)));
        poseStack.translate(0F, propY, -propTop * LEAN_SIN);
        poseStack.mulPose(new Quaternionf().rotateX(PROP));
        canvas.add(poseStack, type, (pose, vertices) ->
                box(vertices, pose, -propWidth / 2F, -propLength, -THICKNESS, propWidth / 2F, 0F, 0F, edge.woodU, edge.woodV, light));
        poseStack.popPose();
    }

    /** The framed cloth: its face, and its edges (and back, when that can be seen). */
    private static void board(Canvas canvas, PoseStack poseStack, Identifier texture, RenderType type, float w, float h, Edge edge, boolean withBack, int light) {
        canvas.add(poseStack, type, (pose, vertices) -> {
            face(vertices, pose, w, h, edge.up, light);
            piece(vertices, pose, w, h, edge, withBack, light);
        });
    }

    /** Where the wood is in the piece's texture, and which way is up as the light sees it. */
    private record Edge(float woodU, float woodV, float frameU, float frameV, boolean round, Vector3f up) {}

    /**
     * The picture side. Its normal points straight up whichever way the piece is turned, so the cloth is lit
     * the same (and at full brightness for the light level) everywhere instead of going grey on some walls.
     */
    private static void face(VertexConsumer vertices, PoseStack.Pose pose, float w, float h, Vector3f up, int light) {
        float x0 = -w / 2F, x1 = w / 2F, z = THICKNESS;
        corner(vertices, pose, x0, 0F, z, 0F, 1F, light, up);
        corner(vertices, pose, x1, 0F, z, 1F, 1F, light, up);
        corner(vertices, pose, x1, h, z, 1F, 0F, light, up);
        corner(vertices, pose, x0, h, z, 0F, 0F, light, up);
    }

    private static void corner(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float z, float u, float v, int light, Vector3f up) {
        vertex(vertices, pose, x, y, z, u, v, light, up.x, up.y, up.z, false);
    }

    /**
     * The edges of the framed piece, which stands on y = 0 with its back at z = 0 and its face at z = THICKNESS.
     * The back is only drawn when it can be seen (standing).
     */
    private static void piece(VertexConsumer vertices, PoseStack.Pose pose, float w, float h, Edge edge, boolean withBack, int light) {
        float x0 = -w / 2F, x1 = w / 2F, z = THICKNESS;
        float u = edge.woodU, v = edge.woodV;
        if (!edge.round) {
            // Each edge shows the frame's band along that side of the face: the outside of the frame at
            // the front corner, its inside at the back (half a texel in so nothing from next door shows).
            float outU = edge.frameU / (2 * StitchRaster.FRAME), inU = edge.frameU - outU;
            float outV = edge.frameV / (2 * StitchRaster.FRAME), inV = edge.frameV - outV;
            // right, left, top, bottom
            vertex(vertices, pose, x1, 0F, z, 1F - outU, 1F, light, 1F, 0F, 0F, true);
            vertex(vertices, pose, x1, 0F, 0F, 1F - inU, 1F, light, 1F, 0F, 0F, true);
            vertex(vertices, pose, x1, h, 0F, 1F - inU, 0F, light, 1F, 0F, 0F, true);
            vertex(vertices, pose, x1, h, z, 1F - outU, 0F, light, 1F, 0F, 0F, true);

            vertex(vertices, pose, x0, 0F, 0F, inU, 1F, light, -1F, 0F, 0F, true);
            vertex(vertices, pose, x0, 0F, z, outU, 1F, light, -1F, 0F, 0F, true);
            vertex(vertices, pose, x0, h, z, outU, 0F, light, -1F, 0F, 0F, true);
            vertex(vertices, pose, x0, h, 0F, inU, 0F, light, -1F, 0F, 0F, true);

            vertex(vertices, pose, x0, h, z, 0F, outV, light, 0F, 1F, 0F, true);
            vertex(vertices, pose, x1, h, z, 1F, outV, light, 0F, 1F, 0F, true);
            vertex(vertices, pose, x1, h, 0F, 1F, inV, light, 0F, 1F, 0F, true);
            vertex(vertices, pose, x0, h, 0F, 0F, inV, light, 0F, 1F, 0F, true);

            vertex(vertices, pose, x0, 0F, 0F, 0F, 1F - inV, light, 0F, -1F, 0F, true);
            vertex(vertices, pose, x1, 0F, 0F, 1F, 1F - inV, light, 0F, -1F, 0F, true);
            vertex(vertices, pose, x1, 0F, z, 1F, 1F - outV, light, 0F, -1F, 0F, true);
            vertex(vertices, pose, x0, 0F, z, 0F, 1F - outV, light, 0F, -1F, 0F, true);
            if (!withBack) return;
            vertex(vertices, pose, x1, 0F, 0F, u, v, light, 0F, 0F, -1F, true);
            vertex(vertices, pose, x0, 0F, 0F, u, v, light, 0F, 0F, -1F, true);
            vertex(vertices, pose, x0, h, 0F, u, v, light, 0F, 0F, -1F, true);
            vertex(vertices, pose, x1, h, 0F, u, v, light, 0F, 0F, -1F, true);
            return;
        }
        float radius = w / 2F, midY = h / 2F;
        // The round frame's band in the texture: the outside of the ring at the front, its inside at the
        // back. Read a pixel and a half in from the very edge: right at the edge, between the axes, the
        // pixels are see-through corners of the square picture, which left holes in the edge.
        float texelUV = edge.frameU / StitchRaster.FRAME;
        float outR = 0.5F - 1.5F * texelUV, inR = 0.5F - (StitchRaster.FRAME - 0.5F) * texelUV;
        for (int i = 0; i < ROUND_SIDES; i++) {
            double a0 = 2 * Math.PI * i / ROUND_SIDES, a1 = 2 * Math.PI * (i + 1) / ROUND_SIDES, am = (a0 + a1) / 2;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float ax = radius * c0, ay = midY + radius * s0;
            float bx = radius * c1, by = midY + radius * s1;
            float nx = (float) Math.cos(am), ny = (float) Math.sin(am);
            // one strip of the edge
            vertex(vertices, pose, bx, by, z, 0.5F + outR * c1, 0.5F - outR * s1, light, nx, ny, 0F, true);
            vertex(vertices, pose, ax, ay, z, 0.5F + outR * c0, 0.5F - outR * s0, light, nx, ny, 0F, true);
            vertex(vertices, pose, ax, ay, 0F, 0.5F + inR * c0, 0.5F - inR * s0, light, nx, ny, 0F, true);
            vertex(vertices, pose, bx, by, 0F, 0.5F + inR * c1, 0.5F - inR * s1, light, nx, ny, 0F, true);
            if (withBack) {
                // one slice of the round back
                vertex(vertices, pose, 0F, midY, 0F, u, v, light, 0F, 0F, -1F, true);
                vertex(vertices, pose, bx, by, 0F, u, v, light, 0F, 0F, -1F, true);
                vertex(vertices, pose, ax, ay, 0F, u, v, light, 0F, 0F, -1F, true);
                vertex(vertices, pose, ax, ay, 0F, u, v, light, 0F, 0F, -1F, true);
            }
        }
    }

    /** A plain wood-coloured box (the prop). */
    private static void box(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1, float u, float v, int light) {
        quad(vc, pose, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, u, v, light, 0F, 0F, 1F);
        quad(vc, pose, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, u, v, light, 0F, 0F, -1F);
        quad(vc, pose, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, u, v, light, 1F, 0F, 0F);
        quad(vc, pose, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, u, v, light, -1F, 0F, 0F);
        quad(vc, pose, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, u, v, light, 0F, 1F, 0F);
        quad(vc, pose, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, u, v, light, 0F, -1F, 0F);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
            float dx, float dy, float dz, float u, float v, int light, float nx, float ny, float nz) {
        vertex(vc, pose, ax, ay, az, u, v, light, nx, ny, nz, true);
        vertex(vc, pose, bx, by, bz, u, v, light, nx, ny, nz, true);
        vertex(vc, pose, cx, cy, cz, u, v, light, nx, ny, nz, true);
        vertex(vc, pose, dx, dy, dz, u, v, light, nx, ny, nz, true);
    }

    /** @param turnNormal true for a normal that turns with the piece (real shading), false to use it as given */
    private static void vertex(VertexConsumer vertices, PoseStack.Pose pose, float x, float y, float z, float u, float v, int light, float nx, float ny, float nz, boolean turnNormal) {
        VertexConsumer vertex = vertices.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light);
        if (turnNormal) vertex.setNormal(pose, nx, ny, nz);
        else vertex.setNormal(nx, ny, nz);
    }
}
