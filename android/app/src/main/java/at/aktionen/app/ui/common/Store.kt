package at.aktionen.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import at.aktionen.app.R
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.ui.format.Formats
import at.aktionen.app.ui.format.displayLocale

/** Store names are brand names: the same in every language. */
fun storeName(store: StoreId): String = when (store) {
    StoreId.BILLA -> "BILLA"
    StoreId.SPAR -> "SPAR"
    StoreId.PENNY -> "PENNY"
}

/** Colors close to each chain's own, so the store is recognised at a glance. */
internal fun storeColors(store: StoreId): Pair<Color, Color> = when (store) {
    StoreId.BILLA -> Color(0xFFFFE500) to Color.Black
    StoreId.SPAR -> Color(0xFF00843D) to Color.White
    StoreId.PENNY -> Color(0xFFCD1414) to Color.White
}

@Composable
fun StoreBadge(store: StoreId, modifier: Modifier = Modifier) {
    val (bg, fg) = storeColors(store)
    Text(
        storeName(store),
        color = fg,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.ExtraBold,
        modifier = modifier
            .background(bg, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** "1,5 l", "330 ml", "6 Stk." or null if the size is unknown. */
@Composable
fun sizeText(p: Product): String? {
    val amount = p.quantity ?: return null
    val unit = p.unit ?: return null
    return Formats.size(amount, unit, displayLocale(), stringResource(R.string.unit_pieces))
}
