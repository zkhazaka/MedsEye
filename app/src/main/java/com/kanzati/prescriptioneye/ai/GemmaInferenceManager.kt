package com.kanzati.prescriptioneye.ai

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "GemmaInferenceManager"

/**
 * Core on-device AI engine for MedsEye.
 *
 * Uses **LiteRT-LM** (`com.google.ai.edge.litertlm`), the recommended
 * successor to the deprecated MediaPipe LLM Inference API.
 *
 * Responsibilities:
 *  1. Load the Gemma 4 `.litertlm` model from the app's assets directory.
 *  2. Identify a drug brand name from a photo of its packaging (multimodal).
 *  3. Generate a patient-friendly Arabic explanation for the identified drug.
 *  4. Answer follow-up questions about the drug in Lebanese Arabic dialect.
 *
 * Thread safety: [engine] is created once under a lock and then read-only.
 * Conversations are created per-call, not shared across coroutines.
 */
@Singleton
class GemmaInferenceManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val MODEL_ASSET_NAME = "gemma4_multimodal.litertlm"

    // Lazily initialised on the first inference call; released in [release].
    @Volatile private var engine: Engine? = null
    private val engineLock = Any()

    // ── System Prompts ────────────────────────────────────────────────────

    /**
     * Vision pass prompt.
     * Gemma is instructed to emit a strict JSON payload that maps directly
     * to [ExtractedPrescription].  Lower temperature (0.2) keeps the output
     * deterministic so the JSON parser rarely fails.
     */
    // ── Prompts ───────────────────────────────────────────────────────────

    private val DRUG_ID_PROMPT = """
        You are a medical assistant. Look at this image of a drug box or packaging.
        Read the brand name of the drug exactly as printed on the packaging.

        Respond with ONLY a valid JSON object — no other text:
        {
          "drug_name": "<exact brand name as printed>"
        }

        If you cannot read the drug name clearly, use an empty string.
    """.trimIndent()

    private fun buildDrugExplanationPrompt(drugName: String) = """
        أنت مساعد طبي ودود. اشرح للمريض الكبير بالسن بالعامية اللبنانية:
        اسم الدواء: $drugName

        أجب بثلاثة أجزاء فقط، كل جزء في سطر منفصل:
        1. لماذا يُستخدم هذا الدواء؟ (جملة واحدة بسيطة)
        2. كيف يُؤخذ هذا الدواء؟ (الجرعة المعتادة والتوقيت بجملة واحدة)
        3. تنبيه مهم واحد يجب أن يعرفه المريض

        استخدم العامية اللبنانية فقط، بدون مصطلحات طبية معقدة.
    """.trimIndent()

    // ── Public API ────────────────────────────────────────────────────────

    /**
     * Generates a patient-friendly Lebanese-dialect explanation for a drug name.
     * Text-only pass — no image needed.
     *
     * @param drugName The brand name to explain (English or Arabic).
     * @return Three-part explanation string (usage, how to take, important warning).
     */
    suspend fun explainDrug(drugName: String): String =
        withContext(Dispatchers.IO) {
            val eng = getOrCreateEngine()
            runTextPass(eng, buildDrugExplanationPrompt(drugName))
        }

    /**
     * Drug packaging scan: extracts the brand name from a drug box photo.
     *
     * @return The drug name string as read from the packaging, or blank if unreadable.
     */
    suspend fun identifyDrugFromImage(bitmap: Bitmap): String =
        withContext(Dispatchers.IO) {
            val eng = getOrCreateEngine()
            val jpegBytes = bitmap.toJpegBytes()

            val multimodalContent = Contents.of(
                Content.ImageBytes(jpegBytes),
                Content.Text(DRUG_ID_PROMPT)
            )

            val conversationConfig = ConversationConfig(
                samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.1)
            )

            val conversation = eng.createConversation(conversationConfig)
            val rawJson = try {
                conversation.sendMessage(multimodalContent).toString()
            } finally {
                conversation.close()
            }

            Log.d(TAG, "Drug ID raw output: $rawJson")

            // Parse {"drug_name": "..."} — reuse the lenient Json parser inline
            val nameRegex = Regex(""""drug_name"\s*:\s*"([^"]*)"""")
            nameRegex.find(rawJson)?.groupValues?.getOrNull(1)?.trim() ?: ""
        }

    /**
     * Answers a follow-up question about a drug in Lebanese Arabic dialect.
     * Text-only pass — uses the drug's full context as grounding.
     *
     * @param question  The user's question in any language.
     * @param drugContext  A pre-built string summarising the drug name, usage, and registry info.
     */
    suspend fun askAboutDrug(question: String, drugContext: String): String =
        withContext(Dispatchers.IO) {
            val eng = getOrCreateEngine()
            val prompt = """
                أنت مساعد طبي ودود. لديك معلومات الدواء التالية:

                $drugContext

                أجب على سؤال المريض بالعامية اللبنانية، بإجابة قصيرة وواضحة من ١ إلى ٣ جمل بدون مصطلحات طبية معقدة.
                إذا السؤال خارج نطاق هذا الدواء، قل ذلك بلطف.

                سؤال المريض: $question
            """.trimIndent()
            runTextPass(eng, prompt)
        }

    /**
     * Releases the [Engine] and frees GPU/NPU resources.
     * Call from [androidx.lifecycle.ViewModel.onCleared].
     */
    fun release() {
        synchronized(engineLock) {
            engine?.close()
            engine = null
        }
        Log.d(TAG, "Engine released")
    }

    // ── Private helpers ───────────────────────────────────────────────────

    /**
     * Lazily initialises the [Engine] from the model file.
     * Thread-safe: only one Engine is ever created.
     *
     * [Engine.initialize] is a blocking call (~5-30 s on first run).
     * It is safe here because we dispatch on [Dispatchers.IO].
     */
    private fun getOrCreateEngine(): Engine {
        engine?.let { return it }
        return synchronized(engineLock) {
            engine ?: run {
                val modelPath = ensureModelInFilesDir()
                Log.d(TAG, "Initialising LiteRT-LM Engine from $modelPath")

                val config = EngineConfig(
                    modelPath = modelPath,
                    // Force CPU for both the text decoder and the vision encoder.
                    // Leaving visionBackend unset (null) causes a native SIGSEGV
                    // when sendMessage() triggers the vision encoder for the first time.
                    backend = Backend.CPU(),
                    visionBackend = Backend.CPU()
                )

                Engine(config).also { eng ->
                    eng.initialize()   // blocking – must be on IO dispatcher
                    engine = eng
                    Log.d(TAG, "LiteRT-LM Engine ready")
                }
            }
        }
    }

    /**
     * Copies the model asset to internal storage on first run.
     * LiteRT-LM requires a file path (mmap-based loading); assets:// URIs
     * are not supported directly.
     */
    private fun ensureModelInFilesDir(): String {
        val dest = context.getFileStreamPath(MODEL_ASSET_NAME)
        if (!dest.exists()) {
            Log.d(TAG, "Copying model asset → ${dest.absolutePath}")
            context.assets.open(MODEL_ASSET_NAME).use { src ->
                dest.outputStream().use { dst -> src.copyTo(dst) }
            }
            Log.d(TAG, "Model copy complete (${dest.length() / 1_048_576} MB)")
        }
        return dest.absolutePath
    }

    /**
     * Text-only pass: sends a prompt and returns the model's response.
     * Higher temperature (0.8) produces more natural-sounding dialect text.
     */
    private fun runTextPass(eng: Engine, prompt: String): String {
        val conversationConfig = ConversationConfig(
            samplerConfig = SamplerConfig(topK = 64, topP = 0.95, temperature = 0.8)
        )

        val conversation = eng.createConversation(conversationConfig)
        return try {
            val response = conversation.sendMessage(Contents.of(Content.Text(prompt)))
            response.toString()
        } catch (e: Exception) {
            Log.w(TAG, "Summary pass failed, using fallback", e)
            "خذ دواءك حسب ما كتب الدكتور. إذا عندك سؤال، استشر الصيدلاني."
        } finally {
            conversation.close()
        }
    }

    // ── Bitmap extensions ─────────────────────────────────────────────────

    /**
     * Converts a [Bitmap] to a JPEG byte array at 90 % quality.
     * Used to feed the image into [Content.ImageBytes].
     */
    private fun Bitmap.toJpegBytes(): ByteArray {
        val stream = ByteArrayOutputStream()
        compress(Bitmap.CompressFormat.JPEG, 90, stream)
        return stream.toByteArray()
    }

}

/**
 * Typed exception for all LiteRT-LM inference failures.
 *
 * [userMessageArabic] is safe to display directly in the UI.
 * [technicalReason] is for logs / crash reporters only.
 */
class GemmaInferenceException(
    val userMessageArabic: String,
    val technicalReason: String
) : Exception("$userMessageArabic | $technicalReason")
