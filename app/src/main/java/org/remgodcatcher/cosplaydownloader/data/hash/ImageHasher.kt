package org.remgodcatcher.cosplaydownloader.data.hash

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri

object ImageHasher {

    private const val DCT_N = 32

    private val dctCos: Array<FloatArray> by lazy { buildDCT() }

    private fun buildDCT(): Array<FloatArray> {
        val N = DCT_N
        val C = Array(N) { FloatArray(N) }
        for (k in 0 until N) {
            val a = if (k == 0) kotlin.math.sqrt(1.0 / N) else kotlin.math.sqrt(2.0 / N)
            for (n in 0 until N) {
                C[k][n] = (a * kotlin.math.cos(kotlin.math.PI * k * (2 * n + 1) / (2 * N))).toFloat()
            }
        }
        return C
    }

    fun phash(path: String): String? {
        val bitmap = BitmapFactory.decodeFile(path) ?: return null
        return phash(bitmap)
    }

    fun phash(context: Context, uri: Uri): String? {
        val stream = context.contentResolver.openInputStream(uri) ?: return null
        val bitmap = BitmapFactory.decodeStream(stream)
        stream.close()
        return bitmap?.let { phash(it) }
    }

    fun phash(bitmap: Bitmap): String {
        val size = DCT_N
        val resized = Bitmap.createScaledBitmap(bitmap, size, size, true)
        val pixels = FloatArray(size * size)
        val intPixels = IntArray(size * size)
        resized.getPixels(intPixels, 0, size, 0, 0, size, size)

        for (i in intPixels.indices) {
            val pixel = intPixels[i]
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            pixels[i] = (0.299f * r + 0.587f * g + 0.114f * b)
        }

        val pix2D = Array(size) { i ->
            FloatArray(size) { j -> pixels[i * size + j] }
        }

        val dct = matrixMultiply(dctCos, matrixMultiply(pix2D, transpose(dctCos)))
        val top = Array(8) { i -> FloatArray(8) { j -> dct[i][j] } }
        val values = top.flatMap { it.toList() }.sorted()
        val median = values[values.size / 2]

        var hash = 0L
        for (i in 0 until 8) {
            for (j in 0 until 8) {
                hash = (hash shl 1) or (if (top[i][j] > median) 1 else 0)
            }
        }
        return hash.toULong().toString(16).padStart(16, '0')
    }

    private fun matrixMultiply(A: Array<FloatArray>, B: Array<FloatArray>): Array<FloatArray> {
        val n = A.size
        val m = B[0].size
        val k = B.size
        val result = Array(n) { FloatArray(m) }
        for (i in 0 until n) {
            for (j in 0 until m) {
                var sum = 0f
                for (l in 0 until k) {
                    sum += A[i][l] * B[l][j]
                }
                result[i][j] = sum
            }
        }
        return result
    }

    private fun transpose(matrix: Array<FloatArray>): Array<FloatArray> {
        val n = matrix.size
        val m = matrix[0].size
        return Array(m) { j -> FloatArray(n) { i -> matrix[i][j] } }
    }
}
