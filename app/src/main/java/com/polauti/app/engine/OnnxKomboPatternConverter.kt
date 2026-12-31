package com.polauti.app.engine

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.nio.FloatBuffer

class OnnxKomboPatternConverter(
    private val modelFileProvider: (modelName: String) -> File,
    private val maxWorkSide: Int = 384,
) : PatternConverter, Closeable {

    private val initMutex = Mutex()
    private val ortEnv: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }

    @Volatile
    private var pidiSession: OrtSession? = null

    @Volatile
    private var lineartSession: OrtSession? = null

    private suspend fun ensureSessions() {
        if (pidiSession != null && lineartSession != null) return
        initMutex.withLock {
            if (pidiSession == null) {
                pidiSession = createSession(modelFileProvider("pidi.onnx"))
            }
            if (lineartSession == null) {
                lineartSession = createSession(modelFileProvider("lineart_int8.onnx"))
            }
        }
    }

    private fun createSession(modelFile: File): OrtSession {
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(4)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            // XNNPACK is bundled on Android; desktop JVM test runtime may skip it.
            runCatching { addXnnpack(emptyMap()) }
        }
        return ortEnv.createSession(modelFile.absolutePath, opts)
    }

    override suspend fun extractInkMap(croppedImage: RawImage): InkMap = withContext(Dispatchers.Default) {
        ensureSessions()
        val pidi = checkNotNull(pidiSession)
        val lineart = checkNotNull(lineartSession)

        val workImg = ImageScaling.resizeAreaMaxSide(croppedImage, maxWorkSide)
        val workW = workImg.width
        val workH = workImg.height

        // Pass 1: PiDiNet cloth-eraser gate and strong border boost
        val pidiInput = ImageScaling.toPaddedNchw(workImg, normalizeImageNet = true)
        val pidiProb = runSingleChannelModel(
            session = pidi,
            padded = pidiInput,
            outputName = pidi.outputNames.last(),
            cropW = workW,
            cropH = workH,
        )
        val dilated = MorphologyAndBlur.dilateEllipse17x17(pidiProb, workW, workH)
        val zone = MorphologyAndBlur.gaussianBlur19x19Sigma5(dilated, workW, workH)

        val workCount = workW * workH
        val weightWork = FloatArray(workCount)
        for (i in 0 until workCount) {
            val gate = ((zone[i] - 0.06f) / 0.16f).coerceIn(0f, 1f)
            val borderBoost = 1.0f + 0.45f * ((pidiProb[i] - 0.25f) / 0.50f).coerceIn(0f, 1f)
            weightWork[i] = gate * borderBoost
        }

        // Pass 2: Pastel boost + bilateral smoothing + Lineart INT8
        val pastelBoosted = CielabClahe.enhancePastel(workImg, clipLimit = 2.0f, chromaBoost = 1.25f)
        val smoothed = BilateralFilter.filter7x7(pastelBoosted, sigmaColor = 35f, sigmaSpace = 35f)
        val laInput = ImageScaling.toPaddedNchw(smoothed, normalizeImageNet = false)
        val whiteBg = runSingleChannelModel(
            session = lineart,
            padded = laInput,
            outputName = "output",
            cropW = workW,
            cropH = workH,
        )
        val laInkWork = FloatArray(workCount) { i ->
            1.0f - whiteBg[i].coerceIn(0f, 1f)
        }

        val origW = croppedImage.width
        val origH = croppedImage.height
        val laUp = ImageScaling.resizeBicubicFloat(laInkWork, workW, workH, origW, origH)
        val weightUp = ImageScaling.resizeBicubicFloat(weightWork, workW, workH, origW, origH)

        val origCount = origW * origH
        val inkU8 = ByteArray(origCount)
        for (i in 0 until origCount) {
            val fused = (laUp[i] * weightUp[i]).coerceIn(0f, 1f)
            inkU8[i] = (fused * 255f + 0.5f).toInt().coerceIn(0, 255).toByte()
        }
        InkMap(origW, origH, inkU8)
    }

    override fun renderLines(inkMap: InkMap, thickness: Int): RawImage {
        return ThicknessRenderer.render(inkMap, thickness)
    }

    private fun runSingleChannelModel(
        session: OrtSession,
        padded: PaddedRgb,
        outputName: String,
        cropW: Int,
        cropH: Int,
    ): FloatArray {
        val inputName = session.inputNames.first()
        val shape = longArrayOf(1L, 3L, padded.height.toLong(), padded.width.toLong())
        val buffer = FloatBuffer.wrap(padded.nchw)
        val tensor = OnnxTensor.createTensor(ortEnv, buffer, shape)
        tensor.use { inputTensor ->
            session.run(mapOf(inputName to inputTensor), setOf(outputName)).use { results ->
                val outTensor = results.get(0) as OnnxTensor
                val fb = outTensor.floatBuffer
                val pW = padded.width
                val cropped = FloatArray(cropW * cropH)
                for (y in 0 until cropH) {
                    val srcRow = y * pW
                    val dstRow = y * cropW
                    for (x in 0 until cropW) {
                        cropped[dstRow + x] = fb.get(srcRow + x).coerceIn(0f, 1f)
                    }
                }
                return cropped
            }
        }
    }

    override fun close() {
        pidiSession?.close()
        pidiSession = null
        lineartSession?.close()
        lineartSession = null
    }
}
