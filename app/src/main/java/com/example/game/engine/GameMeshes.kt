package com.example.game.engine

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Compact GPU vertex-buffer mesh holding interleaved (px, py, pz, nx, ny, nz).
 */
class GlMesh(data: FloatArray) {
    val vertexCount: Int = data.size / 6
    private val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(data)
            position(0)
        }
    private var vboId: Int = 0

    fun resetGpuHandle() {
        vboId = 0
    }

    fun ensureUploaded() {
        if (vboId != 0) return
        val ids = IntArray(1)
        GLES20.glGenBuffers(1, ids, 0)
        vboId = ids[0]
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, buffer.capacity() * 4, buffer, GLES20.GL_STATIC_DRAW)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
    }

    fun bind(posLoc: Int, normLoc: Int) {
        ensureUploaded()
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, 24, 0)
        if (normLoc >= 0) {
            GLES20.glEnableVertexAttribArray(normLoc)
            GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, 24, 12)
        }
    }

    fun drawBound() {
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    fun draw(posLoc: Int, normLoc: Int) {
        bind(posLoc, normLoc)
        drawBound()
    }
}

object MeshFactory {

    private class Builder {
        private val out = ArrayList<Float>(1024)
        fun vert(px: Float, py: Float, pz: Float, nx: Float, ny: Float, nz: Float) {
            out.add(px); out.add(py); out.add(pz)
            out.add(nx); out.add(ny); out.add(nz)
        }

        fun tri(
            p1x: Float, p1y: Float, p1z: Float, n1x: Float, n1y: Float, n1z: Float,
            p2x: Float, p2y: Float, p2z: Float, n2x: Float, n2y: Float, n2z: Float,
            p3x: Float, p3y: Float, p3z: Float, n3x: Float, n3y: Float, n3z: Float
        ) {
            vert(p1x, p1y, p1z, n1x, n1y, n1z)
            vert(p2x, p2y, p2z, n2x, n2y, n2z)
            vert(p3x, p3y, p3z, n3x, n3y, n3z)
        }

        fun quadFace(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            dx: Float, dy: Float, dz: Float,
            nx: Float, ny: Float, nz: Float
        ) {
            tri(ax, ay, az, nx, ny, nz, bx, by, bz, nx, ny, nz, cx, cy, cz, nx, ny, nz)
            tri(ax, ay, az, nx, ny, nz, cx, cy, cz, nx, ny, nz, dx, dy, dz, nx, ny, nz)
        }

        fun build(): GlMesh = GlMesh(out.toFloatArray())
    }

    fun unitBox(): GlMesh {
        val b = Builder()
        val s = 0.5f
        // Front (+Z)
        b.quadFace(-s, -s, s, s, -s, s, s, s, s, -s, s, s, 0f, 0f, 1f)
        // Back (-Z)
        b.quadFace(s, -s, -s, -s, -s, -s, -s, s, -s, s, s, -s, 0f, 0f, -1f)
        // Right (+X)
        b.quadFace(s, -s, s, s, -s, -s, s, s, -s, s, s, s, 1f, 0f, 0f)
        // Left (-X)
        b.quadFace(-s, -s, -s, -s, -s, s, -s, s, s, -s, s, -s, -1f, 0f, 0f)
        // Top (+Y)
        b.quadFace(-s, s, s, s, s, s, s, s, -s, -s, s, -s, 0f, 1f, 0f)
        // Bottom (-Y)
        b.quadFace(-s, -s, -s, s, -s, -s, s, -s, s, -s, -s, s, 0f, -1f, 0f)
        return b.build()
    }

    fun unitSphere(stacks: Int = 10, slices: Int = 14): GlMesh {
        val b = Builder()
        for (i in 0 until stacks) {
            val phi1 = (PI * i / stacks).toFloat()
            val phi2 = (PI * (i + 1) / stacks).toFloat()
            val y1 = cos(phi1); val r1 = sin(phi1)
            val y2 = cos(phi2); val r2 = sin(phi2)
            for (j in 0 until slices) {
                val th1 = (2.0 * PI * j / slices).toFloat()
                val th2 = (2.0 * PI * (j + 1) / slices).toFloat()
                val c1 = cos(th1); val s1 = sin(th1)
                val c2 = cos(th2); val s2 = sin(th2)
                val ax = r1 * c1; val az = r1 * s1
                val bx = r2 * c1; val bz = r2 * s1
                val cx = r2 * c2; val cz = r2 * s2
                val dx = r1 * c2; val dz = r1 * s2
                b.tri(ax, y1, az, ax, y1, az, bx, y2, bz, bx, y2, bz, cx, y2, cz, cx, y2, cz)
                b.tri(ax, y1, az, ax, y1, az, cx, y2, cz, cx, y2, cz, dx, y1, dz, dx, y1, dz)
            }
        }
        return b.build()
    }

    fun unitCylinder(sides: Int = 12): GlMesh {
        val b = Builder()
        val h = 0.5f
        for (i in 0 until sides) {
            val t1 = (2.0 * PI * i / sides).toFloat()
            val t2 = (2.0 * PI * (i + 1) / sides).toFloat()
            val c1 = cos(t1); val s1 = sin(t1)
            val c2 = cos(t2); val s2 = sin(t2)
            b.tri(c1, -h, s1, c1, 0f, s1, c2, -h, s2, c2, 0f, s2, c2, h, s2, c2, 0f, s2)
            b.tri(c1, -h, s1, c1, 0f, s1, c2, h, s2, c2, 0f, s2, c1, h, s1, c1, 0f, s1)
            // Top & bottom caps
            b.tri(0f, h, 0f, 0f, 1f, 0f, c1, h, s1, 0f, 1f, 0f, c2, h, s2, 0f, 1f, 0f)
            b.tri(0f, -h, 0f, 0f, -1f, 0f, c2, -h, s2, 0f, -1f, 0f, c1, -h, s1, 0f, -1f, 0f)
        }
        return b.build()
    }

    fun unitCone(sides: Int = 8): GlMesh {
        val b = Builder()
        val h = 0.5f
        for (i in 0 until sides) {
            val t1 = (2.0 * PI * i / sides).toFloat()
            val t2 = (2.0 * PI * (i + 1) / sides).toFloat()
            val c1 = cos(t1); val s1 = sin(t1)
            val c2 = cos(t2); val s2 = sin(t2)
            val nx = (c1 + c2) * 0.5f
            val nz = (s1 + s2) * 0.5f
            val nl = sqrt(nx * nx + 0.25f + nz * nz).coerceAtLeast(0.01f)
            b.tri(0f, h, 0f, nx / nl, 0.5f / nl, nz / nl, c1, -h, s1, nx / nl, 0.5f / nl, nz / nl, c2, -h, s2, nx / nl, 0.5f / nl, nz / nl)
            b.tri(0f, -h, 0f, 0f, -1f, 0f, c2, -h, s2, 0f, -1f, 0f, c1, -h, s1, 0f, -1f, 0f)
        }
        return b.build()
    }

    fun unitOctahedron(): GlMesh {
        val b = Builder()
        val pts = arrayOf(
            floatArrayOf(0f, 1f, 0f), floatArrayOf(0f, -1f, 0f),
            floatArrayOf(1f, 0f, 0f), floatArrayOf(-1f, 0f, 0f),
            floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 0f, -1f)
        )
        val faces = arrayOf(
            intArrayOf(0, 4, 2), intArrayOf(0, 2, 5), intArrayOf(0, 5, 3), intArrayOf(0, 3, 4),
            intArrayOf(1, 2, 4), intArrayOf(1, 5, 2), intArrayOf(1, 3, 5), intArrayOf(1, 4, 3)
        )
        for (f in faces) {
            val a = pts[f[0]]; val c = pts[f[1]]; val d = pts[f[2]]
            val ux = c[0] - a[0]; val uy = c[1] - a[1]; val uz = c[2] - a[2]
            val vx = d[0] - a[0]; val vy = d[1] - a[1]; val vz = d[2] - a[2]
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.01f)
            nx /= l; ny /= l; nz /= l
            b.tri(a[0], a[1], a[2], nx, ny, nz, c[0], c[1], c[2], nx, ny, nz, d[0], d[1], d[2], nx, ny, nz)
        }
        return b.build()
    }

    fun unitTorus(majorR: Float = 1f, minorR: Float = 0.14f, segs: Int = 24, sides: Int = 8): GlMesh {
        val b = Builder()
        for (i in 0 until segs) {
            val u1 = (2.0 * PI * i / segs).toFloat()
            val u2 = (2.0 * PI * (i + 1) / segs).toFloat()
            for (j in 0 until sides) {
                val v1 = (2.0 * PI * j / sides).toFloat()
                val v2 = (2.0 * PI * (j + 1) / sides).toFloat()
                val p1 = torusPt(majorR, minorR, u1, v1)
                val p2 = torusPt(majorR, minorR, u2, v1)
                val p3 = torusPt(majorR, minorR, u2, v2)
                val p4 = torusPt(majorR, minorR, u1, v2)
                b.tri(p1[0], p1[1], p1[2], p1[3], p1[4], p1[5], p2[0], p2[1], p2[2], p2[3], p2[4], p2[5], p3[0], p3[1], p3[2], p3[3], p3[4], p3[5])
                b.tri(p1[0], p1[1], p1[2], p1[3], p1[4], p1[5], p3[0], p3[1], p3[2], p3[3], p3[4], p3[5], p4[0], p4[1], p4[2], p4[3], p4[4], p4[5])
            }
        }
        return b.build()
    }

    private fun torusPt(R: Float, r: Float, u: Float, v: Float): FloatArray {
        val cu = cos(u); val su = sin(u)
        val cv = cos(v); val sv = sin(v)
        val nx = cv * cu; val ny = cv * su; val nz = sv
        return floatArrayOf((R + r * cv) * cu, (R + r * cv) * su, r * sv, nx, ny, nz)
    }
}
