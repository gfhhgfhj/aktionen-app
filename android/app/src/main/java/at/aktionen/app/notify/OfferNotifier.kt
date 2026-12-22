package at.aktionen.app.notify

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import at.aktionen.app.MainActivity
import at.aktionen.app.R
import at.aktionen.app.data.db.SeenOffer
import at.aktionen.app.data.db.SeenOfferDao
import at.aktionen.app.data.settings.AppSettings
import at.aktionen.app.ui.common.storeName
import at.aktionen.app.ui.deals.DealCard
import at.aktionen.app.ui.deals.displayName
import at.aktionen.app.ui.format.Formats
import java.time.LocalDate
import java.util.Locale

/**
 * Posts "in Aktion" notifications, once per offer (product + price, see
 * SeenOffer). One new offer: one notification with the details. Several:
 * one summary ("3 Produkte deiner Liste sind in Aktion").
 */
class OfferNotifier(context: Context, private val settings: AppSettings, private val seen: SeenOfferDao) {
    private val appContext = context.applicationContext

    /** Offers not notified before, or on again after a break. */
    private suspend fun newOffers(deals: List<DealCard>, now: Long): List<DealCard> =
        deals.filter { isNewOffer(seen.lastSeen(it.product.id, it.product.price), now) }

    suspend fun notifyNew(deals: List<DealCard>) {
        seen.deleteOlderThan(System.currentTimeMillis() - SEEN_KEEP_MS)
        if (!canPost(appContext)) return // nothing is marked seen, so it comes once allowed
        val now = System.currentTimeMillis()
        if (!settings.seenOffersMoveOn) {
            // Versions before 1.4.0 never moved the date on; don't announce everything again.
            seen.touchAll(now)
            settings.seenOffersMoveOn = true
        }
        val fresh = newOffers(deals, now)
        val known = deals - fresh.toSet()
        known.forEach { seen.save(it.toSeen(now)) }
        if (fresh.isEmpty()) return

        val ctx = localizedContext(appContext, settings)
        ensureChannel(ctx)
        val notification = if (fresh.size == 1) single(ctx, fresh[0]) else summary(ctx, fresh)
        post(notification)
        fresh.forEach { seen.save(it.toSeen(now)) }
    }

    private fun DealCard.toSeen(now: Long) = SeenOffer(product.id, product.price, validUntil?.toString(), now)

    @SuppressLint("MissingPermission") // checked in canPost
    private fun post(notification: android.app.Notification) {
        NotificationManagerCompat.from(appContext).notify(NOTIFICATION_ID, notification)
    }

    /** [itemId]: the list item to open on tap (one offer); null opens the offers. */
    private fun builder(ctx: Context, itemId: Long? = null): NotificationCompat.Builder {
        val intent = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (itemId != null) intent.putExtra(MainActivity.EXTRA_ITEM_ID, itemId)
        val pending = PendingIntent.getActivity(
            ctx, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
    }

    private fun single(ctx: Context, deal: DealCard): android.app.Notification {
        val details = details(ctx, deal)
        return builder(ctx, deal.forItemIds.firstOrNull())
            .setContentTitle(headline(ctx, deal))
            .setContentText(details)
            .setStyle(NotificationCompat.BigTextStyle().bigText(details))
            .build()
    }

    private fun summary(ctx: Context, deals: List<DealCard>): android.app.Notification {
        val title = ctx.resources.getQuantityString(R.plurals.notif_summary_title, deals.size, deals.size)
        val lines = deals.map { headline(ctx, it) }
        val style = NotificationCompat.InboxStyle().setBigContentTitle(title)
        lines.take(MAX_LINES).forEach(style::addLine)
        return builder(ctx)
            .setContentTitle(title)
            .setContentText(lines.joinToString(", "))
            .setNumber(deals.size)
            .setStyle(style)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "offers"
        private const val NOTIFICATION_ID = 1
        private const val MAX_LINES = 6
        private const val SEEN_KEEP_MS = 60L * 24 * 60 * 60 * 1000

        /** Longer than a few failed fetches, shorter than the week between two flyers. */
        private const val BREAK_MS = 4L * 24 * 60 * 60 * 1000

        fun isNewOffer(lastSeen: Long?, now: Long): Boolean = lastSeen == null || now - lastSeen > BREAK_MS

        fun canPost(context: Context): Boolean {
            val permitted = Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            return permitted && NotificationManagerCompat.from(context).areNotificationsEnabled()
        }

        /** Creates the channel (name in the current language). Safe to call often. */
        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < 26) return
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = context.getString(R.string.notif_channel_desc) }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        /**
         * Android 13+ gives the app context the per-app language itself.
         * Older versions only know it once an activity runs, so use our copy.
         */
        fun localizedContext(context: Context, settings: AppSettings): Context {
            if (Build.VERSION.SDK_INT >= 33) return context
            val tag = settings.languageTag ?: return context
            val config = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
            return context.createConfigurationContext(config)
        }

        private fun locale(ctx: Context): Locale = Formats.displayLocale(ctx.resources.configuration.locales[0])

        /** "Coca-Cola Zero -30 % bei BILLA" / "Coca-Cola Zero in Aktion bei BILLA". */
        fun headline(ctx: Context, deal: DealCard): String {
            val name = displayName(deal.product)
            val store = storeName(deal.product.store)
            val pct = deal.discountPercent
            deal.startsOn?.let { start ->
                // Upcoming flyer offer: "Ab Do, 17.12.: Coca Cola Zero -50 % bei SPAR"
                val day = Formats.shortDate(start, locale(ctx), ctx.getString(R.string.date_pattern_short))
                return if (pct != null) {
                    ctx.getString(R.string.notif_upcoming_pct, day, name, Formats.percent(-pct, locale(ctx)), store)
                } else {
                    ctx.getString(R.string.notif_upcoming, day, name, store)
                }
            }
            return if (pct != null) {
                ctx.getString(R.string.notif_offer_pct, name, Formats.percent(-pct, locale(ctx)), store)
            } else {
                ctx.getString(R.string.notif_offer, name, store)
            }
        }

        /** "€ 1,39 statt € 1,99, ab 2 Packungen, bis Sa, 19.12." */
        fun details(ctx: Context, deal: DealCard): String {
            val p = deal.product
            val locale = locale(ctx)
            val price = buildString {
                append(Formats.price(p.price, locale))
                p.regularPrice?.let { append(' ').append(ctx.getString(R.string.deal_instead_of, Formats.price(it, locale))) }
            }
            val until = deal.validUntil
                ?.let { ctx.getString(R.string.deal_until, Formats.shortDate(it, locale, ctx.getString(R.string.date_pattern_short))) }
            return listOfNotNull(price, deal.condition, until).joinToString(", ")
        }
    }
}
