package io.github.vishalrajpurohit98.ashvattha

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

enum class Provider(val label: String, val base: String, val keyPage: String, val note: String, val listWithoutKey: Boolean = false) {
    GROQ("Groq", "https://api.groq.com/openai/v1", "https://console.groq.com/keys", "Groq’s free plan has a limit for each model, per minute and per day."),
    OPENROUTER("OpenRouter", "https://openrouter.ai/api/v1", "https://openrouter.ai/settings/keys", "Only models priced at zero are listed. You can fetch the list without a key, but chatting needs one.", true),
    GEMINI("Google Gemini", "https://generativelanguage.googleapis.com/v1beta", "https://aistudio.google.com/apikey", "Google’s list does not say which models are free. Flash models are the usual free choice."),
    MISTRAL("Mistral", "https://api.mistral.ai/v1", "https://console.mistral.ai/api-keys", "On the free plan, Mistral may use what you send to train its models."),
    CEREBRAS("Cerebras", "https://api.cerebras.ai/v1", "https://cloud.cerebras.ai", "The free plan has daily limits. Check them in your Cerebras account."),
    CUSTOM("Other", "", "", "For any service with an OpenAI-style https address.", true),
}

@Immutable data class Model(val id: String, val name: String, val created: Long = 0)
@Immutable data class AiSettings(
    val provider: Provider = Provider.GROQ, val keys: Map<Provider, String> = emptyMap(), val models: Map<Provider, String> = emptyMap(),
    val lists: Map<Provider, List<Model>> = emptyMap(), val fetched: Map<Provider, Long> = emptyMap(), val address: String = "",
) {
    val key get() = keys[provider].orEmpty()
    val model get() = models[provider].orEmpty()
    val list get() = lists[provider].orEmpty()
    val base get() = if (provider == Provider.CUSTOM) address.trim().trimEnd('/') else provider.base
    /** How messages name the provider. */
    val who get() = if (provider == Provider.CUSTOM) "this service" else provider.label
    val ready get() = model.isNotEmpty() && base.isNotEmpty() && (key.isNotEmpty() || provider == Provider.CUSTOM)
}

/** Encrypts the API keys with a key that never leaves the phone's secure storage. */
private object Vault {
    private const val NAME = "ashvattha-ai"
    private fun secret(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(NAME, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(NAME, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    fun lock(text: String): String? = try {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, secret()) }
        Base64.encodeToString(c.iv + c.doFinal(text.toByteArray()), Base64.NO_WRAP)
    } catch (e: GeneralSecurityException) { null } catch (e: IOException) { null }
    fun open(text: String): String? = try {
        val b = Base64.decode(text, Base64.NO_WRAP)
        String(Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, b, 0, 12)) }.doFinal(b, 12, b.size - 12))
    } catch (e: GeneralSecurityException) { null } catch (e: IOException) { null } catch (e: IllegalArgumentException) { null }
}

class AiStore(dir: File) {
    private val file = File(dir, "ai.json")
    fun load(): AiSettings = try {
        val o = JSONObject(file.readText())
        fun <T> each(k: String, f: (JSONObject, String) -> T?) = o.optJSONObject(k)?.let { m -> Provider.entries.mapNotNull { p -> if (m.has(p.name)) f(m, p.name)?.let { p to it } else null }.toMap() }.orEmpty()
        AiSettings(
            Provider.entries.find { it.name == o.optString("provider") } ?: Provider.GROQ, each("keys") { m, k -> Vault.open(m.getString(k)) },
            each("models") { m, k -> m.getString(k) },
            each("lists") { m, k -> m.getJSONArray(k).objects().map { Model(it.getString("id"), it.getString("name"), it.optLong("t")) } },
            each("fetched") { m, k -> m.getLong(k) }, o.optString("address"),
        )
    } catch (e: IOException) { AiSettings() } catch (e: JSONException) { AiSettings() }

    fun save(s: AiSettings) {
        fun <T> all(m: Map<Provider, T>, f: (T) -> Any?) = JSONObject().apply { m.forEach { (p, v) -> f(v)?.let { put(p.name, it) } } }
        val o = JSONObject().put("provider", s.provider.name).put("address", s.address)
            .put("keys", all(s.keys.filterValues { it.isNotEmpty() }) { Vault.lock(it) }).put("models", all(s.models) { it }).put("fetched", all(s.fetched) { it })
            .put("lists", all(s.lists) { l -> JSONArray(l.map { JSONObject().put("id", it.id).put("name", it.name).put("t", it.created) }) })
        try { file.writeText(o.toString()) } catch (e: IOException) { /* the settings still work until the app closes */ }
    }
}

class AiError(message: String) : Exception(message)

/** Talks to the provider the reader picked, and to nobody else. */
/** The [brief] tells the model what the reader is looking at. */
class Subject(val id: String, val title: String, val brief: String, val fact: Boolean)

object Ai {
    private val NOT_CHAT = Regex("whisper|tts|speech|orpheus|guard|embed|moderation|transcri|ocr|image|imagen|veo|lyria|aqa|live|audio|robotics|computer-use|rerank", RegexOption.IGNORE_CASE)

    private fun open(s: AiSettings, path: String): HttpURLConnection {
        val url = try { URL(s.base + path) } catch (e: IOException) { throw AiError("The address is not valid. It should start with https://.") }
        return ((url.openConnection() as? HttpURLConnection) ?: throw AiError("The address is not valid. It should start with https://.")).apply {
            connectTimeout = 20_000; readTimeout = 90_000
            if (s.key.isNotEmpty()) if (s.provider == Provider.GEMINI) setRequestProperty("x-goog-api-key", s.key) else setRequestProperty("Authorization", "Bearer ${s.key}")
        }
    }

    private fun failure(s: AiSettings, code: Int, body: String): AiError {
        val o = try { if (body.trimStart().startsWith("[")) JSONArray(body).optJSONObject(0) else JSONObject(body) } catch (e: JSONException) { null }
        val m = (o?.optJSONObject("error")?.optString("message") ?: o?.optString("message") ?: "").take(220)
        val n = s.who
        return AiError(when {
            code == 401 || code == 403 || m.contains("api key", true) -> "$n did not accept this key. Check it in Settings."
            code == 429 -> "You have reached $n’s limit for this model. Wait a little, or choose another model in Settings."
            code == 404 || (code < 500 && m.contains("model", true)) -> "This model is not available now. Fetch the latest models in Settings and choose another. $m"
            else -> "$n returned an error ($code). $m"
        }.trim().replaceFirstChar { it.uppercase() })
    }
    private fun unreachable(s: AiSettings) = AiError("Could not reach ${s.who}. Check your internet connection.")

    suspend fun models(s: AiSettings): List<Model> = withContext(Dispatchers.IO) {
        if (s.base.isEmpty()) throw AiError("Enter the address of the service first.")
        if (s.key.isEmpty() && !s.provider.listWithoutKey) throw AiError("Paste your key first.")
        val gemini = s.provider == Provider.GEMINI
        val c = open(s, "/models" + if (gemini) "?pageSize=1000" else "")
        val body = try {
            val code = c.responseCode
            val text = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code >= 400) throw failure(s, code, text)
            text
        } catch (e: IOException) { throw unreachable(s) } finally { c.disconnect() }
        val l = try { parseModels(s.provider, body) } catch (e: JSONException) { throw AiError("${s.who} sent a list that the app can’t read.") }
        l.ifEmpty { throw AiError("No chat models came back for this key.") }
    }

    fun parseModels(p: Provider, body: String): List<Model> {
        val all = if (body.trimStart().startsWith("[")) JSONArray(body).objects() else JSONObject(body).let { it.optJSONArray("data") ?: it.optJSONArray("models") }?.objects().orEmpty()
        val l = if (p == Provider.GEMINI) all.filter { m -> m.optJSONArray("supportedGenerationMethods")?.strings()?.contains("generateContent") == true }
            .map { Model(it.getString("name").removePrefix("models/"), it.optString("displayName").ifEmpty { it.getString("name") }) }
            .filter { it.id.contains("gemini") || it.id.contains("gemma") }.sortedByDescending { Regex("\\d+(\\.\\d+)?").find(it.id)?.value?.toDoubleOrNull() ?: 0.0 }
        else all.filter { m ->
            m.optBoolean("active", true) && m.optJSONObject("capabilities")?.optBoolean("completion_chat", true) != false &&
                (p != Provider.OPENROUTER || (m.optJSONObject("pricing").let { it != null && it.optDouble("prompt") == 0.0 && it.optDouble("completion") == 0.0 } &&
                    (m.optJSONObject("architecture")?.optJSONArray("output_modalities")?.strings() ?: listOf("text")) == listOf("text")))
        }.map { Model(it.getString("id"), it.optString("name").ifEmpty { it.getString("id") }.removeSuffix(" (free)"), it.optLong("created")) }.sortedByDescending { it.created }
        return l.filterNot { NOT_CHAT.containsMatchIn(it.id) }.distinctBy { it.id }
    }

    /** A sensible first choice, which the reader can change. */
    fun pick(p: Provider, l: List<Model>): String = (l.find { it.id == "openrouter/free" }
        ?: (if (p == Provider.GEMINI) l.find { "flash" in it.id && "preview" !in it.id && "exp" !in it.id } else l.find { Regex("gpt-oss-120b|llama|qwen|mistral-(small|medium)-latest").containsMatchIn(it.id) })
        ?: l.first()).id

    /** What a chat is about: a card or a fact. */
    fun about(c: Card) = Subject(c.id, c.title, brief(c), false)
    fun about(f: Fact, topic: String) = Subject(f.id, f.question, """You are a careful, friendly teacher of science and general knowledge inside a learning app that also teaches philosophy. The reader is looking at this fact.
Topic: $topic
Fact: ${f.question}
More: ${f.answer}${if (f.why.isEmpty()) "" else "\nExplanation: ${f.why}\nWhat it means for you: ${f.use}"}
Source: ${f.source.ifEmpty { "none. It was written from general knowledge and has not been checked" }}
How to answer: reply in the language and script of the reader's question. Use plain words and stay under 180 words unless asked for more. If the fact is too simple, disputed, out of date or wrong, say so clearly at the start and give the better version. Never invent a study, a number or a source; if you are not sure, say so. For a health, legal or money question about the reader's own life, give general information and suggest a professional. If the reader seems to be in distress or in danger, respond with care first and encourage them to reach someone they trust or local emergency help.""", true)

    fun brief(c: Card) = """You are a warm, careful teacher of Indian and world philosophy inside a learning app. The reader is looking at this card.
Title: ${c.title}
Source: ${c.ref}
Original: ${c.original}
Transliteration: ${c.translit}
Meaning: ${c.meaning}
Explanation: ${c.why}
Going deeper: ${c.depth.deeper.replace("\n\n", " ")}
Views: ${c.views.joinToString(" | ") { "${it.first}: ${it.second}" }}
Modern situation: ${c.now}
Practice: ${c.practice}
Story: ${c.story.title} (${c.story.from}). ${c.story.text}
How to answer: reply in the language and script of the reader's question. Use plain words and stay under 180 words unless asked for more. Say when something is one school's reading and not settled, and treat every tradition with respect. Never invent a verse, a quotation or a reference; if you are not sure, say so. If the reader seems to be in distress or in danger, respond with care first and encourage them to reach someone they trust or local emergency help."""

    /** Emits the whole answer so far, each time more of it arrives. */
    fun answer(s: AiSettings, about: Subject, hinglish: Boolean, chat: List<Msg>): Flow<String> = flow {
        val gemini = s.provider == Provider.GEMINI
        val brief = about.brief + if (hinglish) "\nThis reader reads Hinglish: Hindi written in English letters. Answer in simple, natural Hinglish unless the question is in another language." else ""
        val msgs = chat.takeLast(11).dropWhile { !it.user }
        // Gemma models take no separate instruction, so it goes in front of the first question.
        val noSystem = gemini && "gemma" in s.model
        fun text(i: Int, m: Msg) = if (i == 0 && noSystem) brief + "\n\nReader: " + m.text else m.text
        val body = if (gemini) JSONObject().put("contents", JSONArray(msgs.mapIndexed { i, m -> JSONObject().put("role", if (m.user) "user" else "model").put("parts", JSONArray().put(JSONObject().put("text", text(i, m)))) }))
            .apply { if (!noSystem) put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", brief)))) }
        else JSONObject().put("model", s.model).put("stream", true).put("messages", JSONArray().put(JSONObject().put("role", "system").put("content", brief))
            .apply { msgs.forEach { put(JSONObject().put("role", if (it.user) "user" else "assistant").put("content", it.text)) } })
        val c = open(s, if (gemini) "/models/${URLEncoder.encode(s.model, "UTF-8")}:streamGenerateContent?alt=sse" else "/chat/completions")
        val stop = currentCoroutineContext().job.invokeOnCompletion { c.disconnect() }
        try {
            c.requestMethod = "POST"; c.doOutput = true; c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            if (c.responseCode >= 400) throw failure(s, c.responseCode, c.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty())
            val out = StringBuilder()
            c.inputStream.bufferedReader().use { r ->
                while (true) {
                    val line = r.readLine() ?: break
                    val t = piece(line, gemini) ?: continue
                    out.append(t); emit(clean(out.toString()))
                }
            }
            if (clean(out.toString()).isEmpty()) throw AiError("The model sent an empty answer. Try again or choose another model.")
        } catch (e: IOException) {
            if (!currentCoroutineContext().job.isActive) throw CancellationException()
            throw unreachable(s)
        } finally { stop.dispose(); c.disconnect() }
    }.flowOn(Dispatchers.IO)

    /** The text in one line of the stream, or null if it holds none. */
    fun piece(line: String, gemini: Boolean): String? {
        if (!line.startsWith("data:")) return null
        val o = try { JSONObject(line.drop(5).trim()) } catch (e: JSONException) { return null }
        o.optJSONObject("error")?.let { throw AiError(it.optString("message", "The model stopped with an error.").take(220)) }
        return (if (gemini) o.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")?.objects()?.filterNot { it.optBoolean("thought") }?.joinToString("") { it.optString("text") }
        else o.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("delta")?.let { if (it.isNull("content")) null else it.optString("content") })?.takeIf { it.isNotEmpty() }
    }
    /** Some models show their reasoning in think tags. The reader does not need it. */
    fun clean(t: String) = t.replace(Regex("<think>[\\s\\S]*?(</think>|$)"), "").trimStart()
}
