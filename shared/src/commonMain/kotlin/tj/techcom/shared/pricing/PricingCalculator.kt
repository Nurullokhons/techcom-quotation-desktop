package tj.techcom.shared.pricing

import com.ionspin.kotlin.bignum.decimal.BigDecimal
import com.ionspin.kotlin.bignum.decimal.DecimalMode
import com.ionspin.kotlin.bignum.decimal.RoundingMode
import tj.techcom.shared.model.CatalogProduct
import tj.techcom.shared.model.QuotationLine

/**
 * Shared price rules copied from the Android implementation.
 * Inputs are decimal strings; comma and dot are both accepted from the UI.
 */
object PricingCalculator {
    private val zero = BigDecimal.fromInt(0)
    private val halfUp = RoundingMode.ROUND_HALF_AWAY_FROM_ZERO

    private fun decimal(value: String?): BigDecimal? =
        value?.trim()?.replace(',', '.')?.takeIf { it.isNotEmpty() }?.let {
            runCatching { BigDecimal.parseString(it) }.getOrNull()
        }

    /**
     * Android displays monetary values with exactly two fractional digits.
     * BigNum may normalize trailing zeroes, so restore the requested scale
     * explicitly after rounding.
     */
    private fun rounded(value: BigDecimal, scale: Long): String {
        val roundedValue = value.roundToDigitPositionAfterDecimalPoint(scale, halfUp).toStringExpanded()
        if (scale <= 0L) return roundedValue.substringBefore('.')

        val parts = roundedValue.split('.', limit = 2)
        val fraction = (parts.getOrElse(1) { "" } + "0".repeat(scale.toInt())).take(scale.toInt())
        return "${parts[0]}.$fraction"
    }

    private fun withoutTrailingFractionZeroes(value: String): String =
        if (value.contains('.')) value.trimEnd('0').trimEnd('.') else value

    fun priceFor(product: CatalogProduct, priceType: String): String = when (priceType) {
        "Дилер" -> product.dealerPriceUsd.orEmpty()
        "Розничный" -> product.retailPriceUsd.orEmpty()
        else -> product.installerPriceUsd.orEmpty()
    }

    fun displayPrice(priceUsd: String, currency: String, exchangeRate: String): String {
        val amount = decimal(priceUsd) ?: zero
        val displayed = if (currency == "TJS") {
            amount.multiply(decimal(exchangeRate) ?: zero)
        } else amount
        return rounded(displayed, 2)
    }

    fun enteredPriceToUsd(value: String, currency: String, exchangeRate: String): String {
        val amount = decimal(value) ?: zero
        val usd = if (currency == "TJS") {
            val rate = decimal(exchangeRate) ?: zero
            if (rate <= zero) zero
            else amount.divide(rate, DecimalMode(20, halfUp))
                .roundToDigitPositionAfterDecimalPoint(6, halfUp)
        } else amount
        return withoutTrailingFractionZeroes(usd.toStringExpanded()).ifBlank { "0" }
    }

    fun lineTotalUsd(priceUsd: String, quantity: Double): String {
        val price = decimal(priceUsd) ?: zero
        val safeQuantity = quantity.coerceAtLeast(0.0)
        val quantityDecimal = BigDecimal.parseString(safeQuantity.toString())
        return price.multiply(quantityDecimal).toStringExpanded()
    }

    fun quotationTotalUsd(lines: List<QuotationLine>): String =
        lines.fold(zero) { total, line ->
            total.add(
                (decimal(line.priceUsd) ?: zero)
                    .multiply(BigDecimal.parseString(line.quantity.coerceAtLeast(0.0).toString()))
            )
        }.toStringExpanded()

    fun quotationTotalDisplay(lines: List<QuotationLine>, currency: String, exchangeRate: String): String {
        val totalUsd = decimal(quotationTotalUsd(lines)) ?: zero
        val total = if (currency == "TJS") {
            totalUsd.multiply(decimal(exchangeRate) ?: zero)
        } else totalUsd
        return rounded(total, 2)
    }

    fun isValidPositiveRate(value: String): Boolean =
        (decimal(value) ?: zero) > zero
}
