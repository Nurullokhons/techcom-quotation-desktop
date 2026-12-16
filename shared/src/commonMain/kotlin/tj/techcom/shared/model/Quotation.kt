package tj.techcom.shared.model

/**
 * Stable domain model for quotations. Monetary line prices are stored in USD,
 * matching the existing Android application.
 */
data class QuotationLine(
    val id: String,
    val model: String,
    val unit: String = "шт.",
    val description: String = "",
    val imagePath: String? = null,
    val quantity: Double = 1.0,
    val priceUsd: String = ""
)

data class QuotationDraft(
    val quoteId: String = "",
    val clientOrganization: String = "",
    val clientContact: String = "",
    val clientPhone: String = "",
    val clientAddress: String = "",
    val currency: String = "USD",
    val priceType: String = "Монтажник",
    val exchangeRate: String = "",
    val taxIncluded: Boolean = false,
    val showHeader: Boolean = true,
    val lines: List<QuotationLine> = emptyList()
)
