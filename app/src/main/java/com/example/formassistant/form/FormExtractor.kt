package com.example.formassistant.form

import com.example.formassistant.llm.GenerationResult
import com.example.formassistant.llm.InferenceStats
import com.example.formassistant.llm.LocalLlm
import org.json.JSONObject

/** Formdaki alanlar. Bulunamayan alanlar boş string olur. */
data class PersonForm(
    val name: String = "",
    val surname: String = "",
    val address: String = "",
    val phone: String = "",
    val email: String = "",
)

/** Çıkarım sonucu: doldurulmuş form ve bu çıkarımın ölçümleri. */
data class Extraction(val form: PersonForm, val stats: InferenceStats)

object FormExtractor {

    private val SYSTEM_PROMPT = """
        Sen bir form doldurma asistanısın. Kullanıcının yazdığı metinden kişisel bilgileri çıkar.
        Yanıtını yalnızca geçerli bir JSON nesnesi olarak ver; başka hiçbir metin, açıklama veya markdown ekleme.
        Anahtarlar: "name", "surname", "address", "phone", "email".
        Metinde bir bilgi yoksa değerini "" yap. Bilgi uydurma; değerleri metinde geçtiği gibi kopyala.
    """.trimIndent()

    /** Metinden formu çıkarır. Model çıktısı kaynak metinle doğrulanır. */
    suspend fun extract(llm: LocalLlm, sourceText: String): Extraction {
        val result: GenerationResult = llm.generate(SYSTEM_PROMPT, sourceText)
        return Extraction(form = parse(result.text, sourceText), stats = result.stats)
    }

    /**
     * Model çıktısını ayrıştırır. Bir alan yalnızca kaynak metinde gerçekten geçiyorsa kabul edilir;
     * model bir değeri uydurduysa o alan boş bırakılır.
     */
    internal fun parse(raw: String, sourceText: String): PersonForm {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        require(start >= 0 && end > start) { "Model geçerli bir JSON döndürmedi: $raw" }

        val json = JSONObject(raw.substring(start, end + 1))
        val normalizedSource = normalize(sourceText)

        fun field(key: String): String {
            val value = json.optString(key, "").trim()
            return if (value.isNotEmpty() && normalizedSource.contains(normalize(value))) value else ""
        }

        return PersonForm(
            name = field("name"),
            surname = field("surname"),
            address = field("address"),
            phone = field("phone"),
            email = field("email"),
        )
    }

    private fun normalize(text: String): String =
        text.lowercase().replace(Regex("\\s+"), " ").trim()
}
