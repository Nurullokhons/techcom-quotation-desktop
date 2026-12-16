package tj.techcom.shared.pricing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import tj.techcom.shared.model.CatalogProduct
import tj.techcom.shared.model.QuotationLine

class PricingCalculatorTest {
    @Test
    fun selectsExistingCatalogPriceTypes() {
        val product = CatalogProduct(
            id = "tc-0001",
            model = "DS-TEST",
            dealerPriceUsd = "10.125",
            installerPriceUsd = "11.25",
            retailPriceUsd = "12.50"
        )
        assertEquals("10.125", PricingCalculator.priceFor(product, "Дилер"))
        assertEquals("11.25", PricingCalculator.priceFor(product, "Монтажник"))
        assertEquals("12.50", PricingCalculator.priceFor(product, "Розничный"))
    }

    @Test
    fun convertsUsdToSomoniAndRoundsHalfUp() {
        assertEquals("112.49", PricingCalculator.displayPrice("10.25", "TJS", "10.975"))
        assertEquals("10.25", PricingCalculator.displayPrice("10.25", "USD", "10.975"))
    }

    @Test
    fun acceptsCommaAndDotForEnteredPrice() {
        assertEquals("12.5", PricingCalculator.enteredPriceToUsd("12,5", "USD", "10"))
        assertEquals("1.25", PricingCalculator.enteredPriceToUsd("12,5", "TJS", "10"))
    }

    @Test
    fun doesNotStripIntegerZeroes() {
        assertEquals("100", PricingCalculator.enteredPriceToUsd("100", "USD", "10"))
        assertEquals("10", PricingCalculator.enteredPriceToUsd("10.00", "USD", "10"))
    }

    @Test
    fun sumsQuotationLinesWithoutFloatingPointArithmetic() {
        val lines = listOf(
            QuotationLine("1", "A", quantity = 3, priceUsd = "0.1"),
            QuotationLine("2", "B", quantity = 2, priceUsd = "0.2")
        )
        assertEquals("0.7", PricingCalculator.quotationTotalUsd(lines))
        assertEquals("7.00", PricingCalculator.quotationTotalDisplay(lines, "TJS", "10"))
    }

    @Test
    fun validatesExchangeRate() {
        assertTrue(PricingCalculator.isValidPositiveRate("10,5"))
        assertFalse(PricingCalculator.isValidPositiveRate("0"))
        assertFalse(PricingCalculator.isValidPositiveRate(""))
    }
}
