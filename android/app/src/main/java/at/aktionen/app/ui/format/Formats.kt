package at.aktionen.app.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Currency
import java.util.Locale

/**
 * Locale-aware formatting (CLAUDE.md: never format prices by hand). Pure
 * functions take a [Locale] so they can be unit tested.
 */
object Formats {
    private val EUR: Currency = Currency.getInstance("EUR")

    /** German → Austrian conventions ("€ 1,29"); English → UK style ("€1.29", "19 Dec"). */
    fun displayLocale(locale: Locale): Locale = when (locale.language) {
        "de" -> Locale.forLanguageTag("de-AT")
        "en" -> Locale.UK
        else -> locale
    }

    fun price(value: Double, locale: Locale): String =
        NumberFormat.getCurrencyInstance(locale).apply { currency = EUR }.format(value)

    /** 1.24 → "1," and "24": big euros and small cents (see PriceText). */
    fun priceParts(value: Double, locale: Locale): Pair<String, String> {
        val text = NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }.format(value)
        return text.dropLast(2) to text.takeLast(2)
    }

    /** -30 → "-30 %" (de-AT) / "-30%" (en). */
    fun percent(value: Int, locale: Locale): String =
        NumberFormat.getPercentInstance(locale).format(value / 100.0)

    /**
     * Canonical size → readable size: 0.33 l → "330 ml", 1.5 l → "1,5 l",
     * 0.5 kg → "500 g", 6 stk → [pieces] formatted with "6".
     */
    fun size(amount: Double, unit: String, locale: Locale, pieces: String): String {
        val nf = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 3 }
        return when (unit) {
            "l" -> if (amount < 1) "${nf.format(amount * 1000)} ml" else "${nf.format(amount)} l"
            "kg" -> if (amount < 1) "${nf.format(amount * 1000)} g" else "${nf.format(amount)} kg"
            "stk" -> pieces.format(nf.format(amount))
            else -> "${nf.format(amount)} $unit"
        }
    }

    /**
     * "Sa, 19.12." (de) / "Sat, 19 Dec" (en). [datePattern] comes from the
     * strings, because the date part differs per language.
     */
    fun shortDate(date: LocalDate, locale: Locale, datePattern: String): String {
        val weekday = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).removeSuffix(".")
        val day = DateTimeFormatter.ofPattern(datePattern, locale).format(date)
        return "$weekday, $day"
    }
}

/** The app's current display locale (follows the per-app language setting). */
@Composable
@ReadOnlyComposable
fun displayLocale(): Locale = Formats.displayLocale(LocalConfiguration.current.locales[0])

/** 8 → "08:00" (de) / "08:00" (en-GB), in the phone's time style. */
@Composable
@ReadOnlyComposable
fun hourText(hour: Int): String =
    java.time.format.DateTimeFormatter.ofLocalizedTime(java.time.format.FormatStyle.SHORT)
        .withLocale(displayLocale())
        .format(java.time.LocalTime.of(hour, 0))
