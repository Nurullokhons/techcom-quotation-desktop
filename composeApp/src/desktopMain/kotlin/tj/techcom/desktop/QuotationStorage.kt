package tj.techcom.desktop

import org.json.JSONArray
import org.json.JSONObject
import tj.techcom.shared.model.QuotationDraft
import tj.techcom.shared.model.QuotationLine
import java.io.File
import java.util.UUID

data class StoredQuotation(
    val quoteId: String,
    val title: String,
    val updatedAt: Long,
    val json: String,
    val itemCount: Int
)

object QuotationStorage {
    private val root: File
        get() = File(System.getProperty("user.home"), ".kp-techcom")
    private val historyFile: File
        get() = File(root, "quotations.json")
    private val draftFile: File
        get() = File(root, "quotation-draft.json")

    fun saveDraft(draft: QuotationDraft) {
        root.mkdirs()
        writeAtomically(draftFile, draftToJson(draft).toString())
    }

    fun readDraft(): String? = runCatching {
        draftFile.takeIf { it.isFile }?.readText(Charsets.UTF_8)
    }.getOrNull()

    fun saveQuotation(draft: QuotationDraft): String {
        root.mkdirs()
        val quote = draftToJson(draft)
        val id = quote.optString("quoteId").ifBlank { UUID.randomUUID().toString() }
        quote.put("quoteId", id)
        val updatedAt = System.currentTimeMillis()
        quote.put("updatedAt", updatedAt)
        val organization = quote.optString("clientOrganization").ifBlank { "Без названия" }
        val contact = quote.optString("clientContact")
        quote.put("title", if (contact.isBlank()) organization else "$organization • $contact")

        val history = readHistoryJson().filterNot { it.optString("quoteId") == id }
        val result = JSONArray().put(quote)
        history.forEach { result.put(it) }
        writeAtomically(historyFile, result.toString())
        return quote.toString()
    }

    fun readHistory(): List<StoredQuotation> = readHistoryJson()
        .sortedByDescending { it.optLong("updatedAt") }
        .map { quote ->
            val id = quote.optString("quoteId")
            StoredQuotation(
                quoteId = id,
                title = quote.optString("title", "Коммерческое предложение"),
                updatedAt = quote.optLong("updatedAt"),
                json = quote.toString(),
                itemCount = quote.optJSONArray("lines")?.length() ?: 0
            )
        }

    fun deleteQuotation(quoteId: String) {
        val remaining = readHistoryJson().filterNot { it.optString("quoteId") == quoteId }
        val array = JSONArray()
        remaining.forEach { array.put(it) }
        root.mkdirs()
        writeAtomically(historyFile, array.toString())
    }

    fun duplicateQuotation(source: String): String {
        val copy = JSONObject(source)
        copy.put("quoteId", UUID.randomUUID().toString())
        copy.put("clientOrganization", "")
        copy.put("clientContact", "")
        copy.put("clientPhone", "")
        copy.put("clientAddress", "")
        copy.put("updatedAt", System.currentTimeMillis())
        copy.put("title", "Копия КП")
        return copy.toString()
    }

    fun draftFromJson(source: String, products: List<tj.techcom.shared.model.CatalogProduct>): QuotationDraft {
        val root = JSONObject(source)
        val jsonLines = root.optJSONArray("lines") ?: JSONArray()
        val lines = buildList {
            for (i in 0 until jsonLines.length()) {
                val item = jsonLines.getJSONObject(i)
                val id = item.optString("id")
                val product = products.firstOrNull { it.id == id }
                add(
                    QuotationLine(
                        id = id,
                        model = item.optString("model"),
                        unit = item.optString("unit", "шт."),
                        description = item.optString("description"),
                        imagePath = product?.imagePath ?: item.optString("imagePath").takeIf { it.isNotBlank() },
                        quantity = item.optDouble("quantity", 1.0).coerceAtLeast(0.0),
                        priceUsd = item.optString("price", item.optString("priceUsd"))
                    )
                )
            }
        }
        return QuotationDraft(
            quoteId = root.optString("quoteId"),
            clientOrganization = root.optString("clientOrganization"),
            clientContact = root.optString("clientContact"),
            clientPhone = root.optString("clientPhone"),
            clientAddress = root.optString("clientAddress"),
            currency = root.optString("currency", "USD").takeIf { it == "TJS" } ?: "USD",
            priceType = root.optString("priceType", "Монтажник"),
            exchangeRate = root.optString("exchangeRate"),
            taxIncluded = root.optBoolean("taxIncluded", false),
            showHeader = root.optBoolean("showHeader", true),
            lines = lines
        )
    }

    fun draftToJson(draft: QuotationDraft): JSONObject = JSONObject().apply {
        put("quoteId", draft.quoteId)
        put("clientOrganization", draft.clientOrganization)
        put("clientContact", draft.clientContact)
        put("clientPhone", draft.clientPhone)
        put("clientAddress", draft.clientAddress)
        put("currency", draft.currency)
        put("priceType", draft.priceType)
        put("exchangeRate", draft.exchangeRate)
        put("taxIncluded", draft.taxIncluded)
        put("showHeader", draft.showHeader)
        put("lines", JSONArray().apply {
            draft.lines.forEach { line ->
                put(JSONObject().apply {
                    put("id", line.id)
                    put("model", line.model)
                    put("unit", line.unit)
                    put("description", line.description)
                    line.imagePath?.let { put("imagePath", it) }
                    put("quantity", line.quantity)
                    put("price", line.priceUsd)
                })
            }
        })
    }

    private fun readHistoryJson(): List<JSONObject> = runCatching {
        val array = JSONArray(historyFile.takeIf { it.isFile }?.readText(Charsets.UTF_8) ?: "[]")
        (0 until array.length()).map { array.getJSONObject(it) }
    }.getOrDefault(emptyList())

    private fun writeAtomically(file: File, content: String) {
        val temporary = File(file.parentFile, file.name + ".tmp")
        temporary.writeText(content, Charsets.UTF_8)
        if (file.exists() && !file.delete()) error("Не удалось обновить ${file.name}")
        if (!temporary.renameTo(file)) {
            temporary.copyTo(file, overwrite = true)
            temporary.delete()
        }
    }
}
