package com.alieninvaders.ar.ar;

import android.opengl.GLES30;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Generates lightweight OpenGL ES 3.0 VAO/VBO-backed 3D meshes with surface normals
 * for the alien portal, normal/boss invaders, laser bolts, explosions, and AR reticle.
 */
public final class MeshFactory {

    public static final class GlMesh {
        public final int vaoId;
        public final int vboId;
        public final int vertexCount;

        GlMesh(int vaoId, int vboId, int vertexCount) {
            this.vaoId = vaoId;
            this.vboId = vboId;
            this.vertexCount = vertexCount;
        }

        public void draw() {
            GLES30.glBindVertexArray(vaoId);
            GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, vertexCount);
            GLES30.glBindVertexArray(0);
        }

        public void release() {
            int[] vaos = new int[]{vaoId};
            int[] vbos = new int[]{vboId};
            GLES30.glDeleteVertexArrays(1, vaos, 0);
            GLES30.glDeleteBuffers(1, vbos, 0);
        }
    }

    private MeshFactory() {
    }

    /**
     * Upright sci-fi portal gate ring + floor pedestal.
     */
    public static GlMesh createPortalGateMesh() {
        List<Float> v = new ArrayList<>();
        float centerY = 0.48f;
        float majorRadius = 0.42f;
        float tubeRadius = 0.055f;
        int majorSegs = 20;
        int minorSegs = 8;

        for (int i = 0; i < majorSegs; i++) {
            float a0 = (float) (2.0 * Math.PI * i / majorSegs);
            float a1 = (float) (2.0 * Math.PI * (i + 1) / majorSegs);
            for (int j = 0; j < minorSegs; j++) {
                float b0 = (float) (2.0 * Math.PI * j / minorSegs);
                float b1 = (float) (2.0 * Math.PI * (j + 1) / minorSegs);

                float[] p00 = torusPoint(majorRadius, tubeRadius, centerY, a0, b0);
                float[] p10 = torusPoint(majorRadius, tubeRadius, centerY, a1, b0);
                float[] p11 = torusPoint(majorRadius, tubeRadius, centerY, a1, b1);
                float[] p01 = torusPoint(majorRadius, tubeRadius, centerY, a0, b1);

                addQuad(v, p00, p10, p11, p01);
            }
        }

        // Base anchor pedestal platform on floor.
        addCylinder(v, 0f, 0f, 0f, 0.50f, 0.045f, 16);
        return buildMesh(v);
    }

    private static float[] torusPoint(float R, float r, float cy, float a, float b) {
        float cosA = (float) Math.cos(a);
        float sinA = (float) Math.sin(a);
        float cosB = (float) Math.cos(b);
        float sinB = (float) Math.sin(b);
        float radial = R + r * cosB;
        return new float[]{
                radial * cosA,
                cy + radial * sinA,
                r * sinB
        };
    }

    /**
     * Swirling 3D energy core inside the portal ring.
     */
    public static GlMesh createPortalCoreMesh() {
        List<Float> v = new ArrayList<>();
        // 8 energy blades radiating from center.
        int blades = 8;
        for (int i = 0; i < blades; i++) {
            float angle = (float) (2.0 * Math.PI * i / blades);
            float next = angle + 0.24f;
            float rIn = 0.05f;
            float rOut = 0.34f;
            float[] a = new float[]{(float) Math.cos(angle) * rIn, (float) Math.sin(angle) * rIn, -0.02f};
            float[] b = new float[]{(float) Math.cos(angle) * rOut, (float) Math.sin(angle) * rOut, 0.02f};
            float[] c = new float[]{(float) Math.cos(next) * rOut, (float) Math.sin(next) * rOut, -0.02f};
            float[] d = new float[]{(float) Math.cos(next) * rIn, (float) Math.sin(next) * rIn, 0.02f};
            addQuad(v, a, b, c, d);
            addQuad(v, d, c, b, a);
        }
        return buildMesh(v);
    }

    /**
     * Normal alien armored scout body (sleek sci-fi interceptor hull + twin swept wings).
     */
    public static GlMesh createNormalAlienBodyMesh() {
        List<Float> v = new ArrayList<>();
        // Central armored fuselage diamond.
        addBox(v, 0f, 0f, 0f, 0.16f, 0.10f, 0.24f);
        // Left & right swept wings.
        addWedgeWing(v, -0.08f, 0.01f, 0.02f, -0.24f, 0.05f, -0.10f, 0.035f);
        addWedgeWing(v, 0.08f, 0.01f, 0.02f, 0.24f, 0.05f, -0.10f, 0.035f);
        // Dorsal spine fin.
        addBox(v, 0f, 0.08f, -0.03f, 0.035f, 0.09f, 0.14f);
        // Twin forward mandibles.
        addBox(v, -0.06f, -0.04f, 0.14f, 0.028f, 0.035f, 0.10f);
        addBox(v, 0.06f, -0.04f, 0.14f, 0.028f, 0.035f, 0.10f);
        return buildMesh(v);
    }

    /**
     * Normal alien glowing plasma eye/visor core.
     */
    public static GlMesh createNormalAlienCoreMesh() {
        List<Float> v = new ArrayList<>();
        addOctahedron(v, 0f, 0.01f, 0.12f, 0.065f);
        return buildMesh(v);
    }

    /**
     * Boss Dreadnought heavy armored frame with horned prow and twin weapon pods.
     */
    public static GlMesh createBossBodyMesh() {
        List<Float> v = new ArrayList<>();
        // Heavy central citadel hull.
        addBox(v, 0f, 0f, 0f, 0.26f, 0.16f, 0.34f);
        // Upper crown armor.
        addBox(v, 0f, 0.12f, -0.04f, 0.16f, 0.10f, 0.22f);
        // Sweeping dreadnought wings.
        addWedgeWing(v, -0.13f, 0.03f, 0.04f, -0.36f, 0.10f, -0.14f, 0.055f);
        addWedgeWing(v, 0.13f, 0.03f, 0.04f, 0.36f, 0.10f, -0.14f, 0.055f);
        // Twin forward horns.
        addBox(v, -0.11f, 0.05f, 0.22f, 0.045f, 0.055f, 0.16f);
        addBox(v, 0.11f, 0.05f, 0.22f, 0.045f, 0.055f, 0.16f);
        // Dorsal command spikes.
        addOctahedron(v, -0.10f, 0.20f, -0.04f, 0.06f);
        addOctahedron(v, 0.10f, 0.20f, -0.04f, 0.06f);
        return buildMesh(v);
    }

    /**
     * Boss pulsing energy reactor core & twin eyes.
     */
    public static GlMesh createBossCoreMesh() {
        List<Float> v = new ArrayList<>();
        addOctahedron(v, 0f, 0.01f, 0.18f, 0.095f);
        addOctahedron(v, -0.09f, 0.05f, 0.17f, 0.04f);
        addOctahedron(v, 0.09f, 0.05f, 0.17f, 0.04f);
        return buildMesh(v);
    }

    /**
     * Laser projectile bolt aligned along local Z axis.
     */
    public static GlMesh createLaserMesh() {
        List<Float> v = new ArrayList<>();
        addBox(v, 0f, 0f, 0f, 0.032f, 0.032f, 0.34f);
        return buildMesh(v);
    }

    /**
     * Explosion shard octahedron.
     */
    public static GlMesh createExplosionShardMesh() {
        List<Float> v = new ArrayList<>();
        addOctahedron(v, 0f, 0f, 0f, 0.075f);
        return buildMesh(v);
    }

    /**
     * Segmented horizontal AR placement reticle ring on XZ plane.
     */
    public static GlMesh createReticleMesh() {
        List<Float> v = new ArrayList<>();
        int segments = 24;
        float rInner = 0.26f;
        float rOuter = 0.31f;
        float y = 0.008f;
        for (int i = 0; i < segments; i++) {
            // Leave gaps every 6th segment for sci-fi reticle look.
            if (i % 6 == 0) {
                continue;
            }
            float a0 = (float) (2.0 * Math.PI * i / segments);
            float a1 = (float) (2.0 * Math.PI * (i + 1) / segments);
            float[] p00 = new float[]{(float) Math.cos(a0) * rInner, y, (float) Math.sin(a0) * rInner};
            float[] p10 = new float[]{(float) Math.cos(a0) * rOuter, y, (float) Math.sin(a0) * rOuter};
            float[] p11 = new float[]{(float) Math.cos(a1) * rOuter, y, (float) Math.sin(a1) * rOuter};
            float[] p01 = new float[]{(float) Math.cos(a1) * rInner, y, (float) Math.sin(a1) * rInner};
            addQuad(v, p00, p01, p11, p10);
        }
        // Center cross ticks.
        addBox(v, 0f, y, 0f, 0.14f, 0.006f, 0.02f);
        addBox(v, 0f, y, 0f, 0.02f, 0.006f, 0.14f);
        return buildMesh(v);
    }

    /**
     * Thin flat ring marking the player's defense perimeter on the floor.
     */
    public static GlMesh createDefenseRingMesh() {
        List<Float> v = new ArrayList<>();
        int segments = 32;
        float rInner = 0.50f;
        float rOuter = 0.55f;
        float y = 0.008f;
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (2.0 * Math.PI * i / segments);
            float a1 = (float) (2.0 * Math.PI * (i + 1) / segments);
            float[] p00 = new float[]{(float) Math.cos(a0) * rInner, y, (float) Math.sin(a0) * rInner};
            float[] p10 = new float[]{(float) Math.cos(a0) * rOuter, y, (float) Math.sin(a0) * rOuter};
            float[] p11 = new float[]{(float) Math.cos(a1) * rOuter, y, (float) Math.sin(a1) * rOuter};
            float[] p01 = new float[]{(float) Math.cos(a1) * rInner, y, (float) Math.sin(a1) * rInner};
            addQuad(v, p00, p01, p11, p10);
        }
        return buildMesh(v);
    }

    /**
     * Unit quad centered at origin on XY plane for floating 3D health bars.
     */
    public static GlMesh createUnitQuadMesh() {
        List<Float> v = new ArrayList<>();
        float[] p00 = new float[]{-0.5f, -0.5f, 0f};
        float[] p10 = new float[]{0.5f, -0.5f, 0f};
        float[] p11 = new float[]{0.5f, 0.5f, 0f};
        float[] p01 = new float[]{-0.5f, 0.5f, 0f};
        addQuad(v, p00, p10, p11, p01);
        return buildMesh(v);
    }

    private static void addWedgeWing(
            List<Float> v,
            float rootX,
            float rootY,
            float rootZ,
            float tipX,
            float tipY,
            float tipZ,
            float thickness) {
        float minX = Math.min(rootX, tipX);
        float maxX = Math.max(rootX, tipX);
        float midX = (minX + maxX) * 0.5f;
        float midY = (rootY + tipY) * 0.5f;
        float midZ = (rootZ + tipZ) * 0.5f;
        addBox(v, midX, midY, midZ, Math.abs(tipX - rootX), thickness, 0.14f);
    }

    private static void addCylinder(
            List<Float> v,
            float cx,
            float baseY,
            float cz,
            float radius,
            float height,
            int segments) {
        float topY = baseY + height;
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (2.0 * Math.PI * i / segments);
            float a1 = (float) (2.0 * Math.PI * (i + 1) / segments);
            float x0 = cx + (float) Math.cos(a0) * radius;
            float z0 = cz + (float) Math.sin(a0) * radius;
            float x1 = cx + (float) Math.cos(a1) * radius;
            float z1 = cz + (float) Math.sin(a1) * radius;

            float[] b0 = new float[]{x0, baseY, z0};
            float[] b1 = new float[]{x1, baseY, z1};
            float[] t1 = new float[]{x1, topY, z1};
            float[] t0 = new float[]{x0, topY, z0};
            addQuad(v, b0, t0, t1, b1);

            float[] topCenter = new float[]{cx, topY, cz};
            addTriangle(v, topCenter, t1, t0);
        }
    }

    private static void addBox(
            List<Float> v,
            float cx,
            float cy,
            float cz,
            float sx,
            float sy,
            float sz) {
        float hx = sx * 0.5f;
        float hy = sy * 0.5f;
        float hz = sz * 0.5f;

        float[] p000 = new float[]{cx - hx, cy - hy, cz - hz};
        float[] p100 = new float[]{cx + hx, cy - hy, cz - hz};
        float[] p110 = new float[]{cx + hx, cy + hy, cz - hz};
        float[] p010 = new float[]{cx - hx, cy + hy, cz - hz};

        float[] p001 = new float[]{cx - hx, cy - hy, cz + hz};
        float[] p101 = new float[]{cx + hx, cy - hy, cz + hz};
        float[] p111 = new float[]{cx + hx, cy + hy, cz + hz};
        float[] p011 = new float[]{cx - hx, cy + hy, cz + hz};

        // Front (+Z), Back (-Z), Left (-X), Right (+X), Top (+Y), Bottom (-Y)
        addQuad(v, p001, p101, p111, p011);
        addQuad(v, p100, p000, p010, p110);
        addQuad(v, p000, p001, p011, p010);
        addQuad(v, p101, p100, p110, p111);
        addQuad(v, p011, p111, p110, p010);
        addQuad(v, p000, p100, p101, p001);
    }

    private static void addOctahedron(List<Float> v, float cx, float cy, float cz, float r) {
        float[] top = new float[]{cx, cy + r, cz};
        float[] bot = new float[]{cx, cy - r, cz};
        float[] px = new float[]{cx + r, cy, cz};
        float[] nx = new float[]{cx - r, cy, cz};
        float[] pz = new float[]{cx, cy, cz + r};
        float[] nz = new float[]{cx, cy, cz - r};

        addTriangle(v, top, pz, px);
        addTriangle(v, top, px, nz);
        addTriangle(v, top, nz, nx);
        addTriangle(v, top, nx, pz);

        addTriangle(v, bot, px, pz);
        addTriangle(v, bot, nz, px);
        addTriangle(v, bot, nx, nz);
        addTriangle(v, bot, pz, nx);
    }

    private static void addQuad(List<Float> v, float[] a, float[] b, float[] c, float[] d) {
        addTriangle(v, a, b, c);
        addTriangle(v, a, c, d);
    }

    private static void addTriangle(List<Float> v, float[] a, float[] b, float[] c) {
        float ux = b[0] - a[0];
        float uy = b[1] - a[1];
        float uz = b[2] - a[2];
        float vx = c[0] - a[0];
        float vy = c[1] - a[1];
        float vz = c[2] - a[2];

        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len > 1e-6f) {
            float inv = 1.0f / len;
            nx *= inv;
            ny *= inv;
            nz *= inv;
        } else {
            nx = 0f;
            ny = 1f;
            nz = 0f;
        }

        appendVertex(v, a, nx, ny, nz);
        appendVertex(v, b, nx, ny, nz);
        appendVertex(v, c, nx, ny, nz);
    }

    private static void appendVertex(List<Float> v, float[] p, float nx, float ny, float nz) {
        v.add(p[0]);
        v.add(p[1]);
        v.add(p[2]);
        v.add(nx);
        v.add(ny);
        v.add(nz);
    }

    private static GlMesh buildMesh(List<Float> vertices) {
        int floatCount = vertices.size();
        int vertexCount = floatCount / 6;

        FloatBuffer buffer = ByteBuffer.allocateDirect(floatCount * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer();
        for (int i = 0; i < floatCount; i++) {
            buffer.put(vertices.get(i));
        }
        buffer.position(0);

        int[] vaos = new int[1];
        int[] vbos = new int[1];
        GLES30.glGenVertexArrays(1, vaos, 0);
        GLES30.glGenBuffers(1, vbos, 0);

        GLES30.glBindVertexArray(vaos[0]);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbos[0]);
        GLES30.glBufferData(
                GLES30.GL_ARRAY_BUFFER,
                floatCount * 4,
                buffer,
                GLES30.GL_STATIC_DRAW);

        int stride = 6 * 4;
        GLES30.glEnableVertexAttribArray(0);
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0);
        GLES30.glEnableVertexAttribArray(1);
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4);

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0);
        GLES30.glBindVertexArray(0);

        return new GlMesh(vaos[0], vbos[0], vertexCount);
    }
}
