package tj.techcom.shared.model

/**
 * Platform-independent representation of one item from the existing catalog.json.
 * Field names intentionally follow the current Android catalog schema.
 */
data class CatalogProduct(
    val id: String,
    val model: String,
    val searchName: String = "",
    val description: String = "",
    val unit: String = "шт",
    val dealerPriceUsd: String? = null,
    val installerPriceUsd: String? = null,
    val retailPriceUsd: String? = null,
    val category: String = "",
    val subcategory: String = "",
    val subsubcategory: String = "",
    val imagePath: String? = null
)
