package com.example.domain.notifications

import androidx.annotation.Keep
import com.example.domain.model.AppNotification
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.exp
import kotlin.math.ln

/**
 * Behavioral engagement signal types with deliberate weighting.
 * A single accidental OPEN is intentionally weak and below the notification threshold.
 */
enum class InterestSignalType(val weight: Double) {
    OPEN(0.55),
    REPEAT_VIEW(1.35),
    RESONATE(2.2),
    SAVE(2.6),
    JOIN(3.0),
    CONTRIBUTE(3.8),
    RIPPLE(4.2)
}

enum class InterestStrength(val labelEn: String, val labelAr: String) {
    EMERGING("Emerging", "ناشئ"),
    TEMPORARY("Temporary interest", "اهتمام مؤقت"),
    REPEATED("Repeated interest", "اهتمام متكرر"),
    STRONG("Strong interest", "اهتمام راسخ");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
}

enum class NotificationCategory(
    val labelEn: String,
    val labelAr: String,
    val descEn: String,
    val descAr: String
) {
    MY_MOMENTS("My Moments", "لحظاتي", "Resonances, joins, and lifecycle updates on Moments you own", "التجاوبات والانضمام وتحديثات دورة حياة لحظاتك"),
    CONTRIBUTIONS("Contributions", "المساهمات", "New contributions added to your living Moments", "المساهمات الجديدة المضافة إلى لحظاتك"),
    RIPPLE_ACTIVITY("Ripple activity", "الآثار المتتابعة", "Direct Ripples and descendant branches from your Moments", "التفرّعات المباشرة واللاحقة من لحظاتك"),
    CONNECTIONS("Connections", "الروابط", "Connection requests and accepted invitations", "طلبات الروابط والدعوات المقبولة"),
    MESSAGES("Messages", "المحادثات", "Direct and group conversation updates", "تحديثات المحادثات الفردية والجماعية"),
    INTEREST_DISCOVERY("Interest discovery", "اكتشاف بحسب اهتماماتك", "Calm, infrequent highlights matched to sustained interests", "ترشيحات هادئة ومتباعدة وفق اهتماماتك المستمرة"),
    SYSTEM("System & consent", "النظام والموافقة", "Archive consent decisions and important privacy updates", "طلبات موافقة الأرشفة وتنبيهات الخصوصية الهامة");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
    fun desc(isArabic: Boolean): String = if (isArabic) descAr else descEn

    companion object {
        fun safeFrom(raw: String?): NotificationCategory =
            entries.firstOrNull { it.name == raw } ?: MY_MOMENTS

        fun fromNotificationKind(kind: String?): NotificationCategory = when (kind) {
            "CONTRIBUTED" -> CONTRIBUTIONS
            "REMIXED" -> RIPPLE_ACTIVITY
            "CONNECTION_REQUEST", "CONNECTION_ACCEPTED" -> CONNECTIONS
            "MESSAGE" -> MESSAGES
            "INTEREST_DISCOVERY" -> INTEREST_DISCOVERY
            "ARCHIVE_CONSENT" -> SYSTEM
            else -> MY_MOMENTS
        }
    }
}

enum class NotificationFrequency(val labelEn: String, val labelAr: String) {
    IMMEDIATE("Immediate", "فوري"),
    GROUPED("Grouped", "مجمّع"),
    DAILY_DIGEST("Daily digest", "ملخص يومي");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun safeFrom(raw: String?): NotificationFrequency =
            entries.firstOrNull { it.name == raw } ?: GROUPED
    }
}

enum class NotificationPriorityLevel(val labelEn: String, val labelAr: String) {
    QUIET("Quiet", "هادئ"),
    NORMAL("Normal", "عادي"),
    HIGH("Priority", "أولوية");

    fun label(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun safeFrom(raw: String?): NotificationPriorityLevel =
            entries.firstOrNull { it.name == raw } ?: NORMAL
    }
}

@Keep
@IgnoreExtraProperties
data class InterestSignalRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val topic: String = "",
    val weightedScore: Double = 0.0,
    val eventCount: Long = 0L,
    val lastSignalType: String = InterestSignalType.OPEN.name,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationCategoryPref(
    val pushEnabled: Boolean = true,
    val inAppEnabled: Boolean = true,
    val frequency: String = NotificationFrequency.GROUPED.name,
    val priority: String = NotificationPriorityLevel.NORMAL.name
) {
    val frequencyEnum: NotificationFrequency get() = NotificationFrequency.safeFrom(frequency)
    val priorityEnum: NotificationPriorityLevel get() = NotificationPriorityLevel.safeFrom(priority)
}

@Keep
@IgnoreExtraProperties
data class NotificationPreferences(
    @DocumentId val id: String = "",
    val userId: String = "",
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Long = 22L,
    val quietEndHour: Long = 8L,
    val groupingEnabled: Boolean = true,
    val digestHour: Long = 20L,
    val maxDailyInterestPushes: Long = 2L,
    val myMoments: NotificationCategoryPref = NotificationCategoryPref(pushEnabled = false, frequency = NotificationFrequency.GROUPED.name, priority = NotificationPriorityLevel.QUIET.name),
    val contributions: NotificationCategoryPref = NotificationCategoryPref(pushEnabled = true, frequency = NotificationFrequency.GROUPED.name),
    val rippleActivity: NotificationCategoryPref = NotificationCategoryPref(pushEnabled = true, frequency = NotificationFrequency.GROUPED.name),
    val connections: NotificationCategoryPref = NotificationCategoryPref(pushEnabled = true, frequency = NotificationFrequency.IMMEDIATE.name),
    val messages: NotificationCategoryPref = NotificationCategoryPref(pushEnabled = true, frequency = NotificationFrequency.IMMEDIATE.name, priority = NotificationPriorityLevel.HIGH.name),
    val interestDiscovery: NotificationCategoryPref = NotificationCategoryPref(pushEnabled = false, inAppEnabled = true, frequency = NotificationFrequency.DAILY_DIGEST.name, priority = NotificationPriorityLevel.QUIET.name),
    val system: NotificationCategoryPref = NotificationCategoryPref(pushEnabled = true, inAppEnabled = true, frequency = NotificationFrequency.IMMEDIATE.name, priority = NotificationPriorityLevel.HIGH.name),
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun forCategory(category: NotificationCategory): NotificationCategoryPref = when (category) {
        NotificationCategory.MY_MOMENTS -> myMoments
        NotificationCategory.CONTRIBUTIONS -> contributions
        NotificationCategory.RIPPLE_ACTIVITY -> rippleActivity
        NotificationCategory.CONNECTIONS -> connections
        NotificationCategory.MESSAGES -> messages
        NotificationCategory.INTEREST_DISCOVERY -> interestDiscovery
        NotificationCategory.SYSTEM -> system
    }

    fun withCategory(category: NotificationCategory, pref: NotificationCategoryPref): NotificationPreferences =
        when (category) {
            NotificationCategory.MY_MOMENTS -> copy(myMoments = pref)
            NotificationCategory.CONTRIBUTIONS -> copy(contributions = pref)
            NotificationCategory.RIPPLE_ACTIVITY -> copy(rippleActivity = pref)
            NotificationCategory.CONNECTIONS -> copy(connections = pref)
            NotificationCategory.MESSAGES -> copy(messages = pref)
            NotificationCategory.INTEREST_DISCOVERY -> copy(interestDiscovery = pref)
            NotificationCategory.SYSTEM -> copy(system = pref)
        }
}

data class NotificationGroup(
    val groupKey: String,
    val category: NotificationCategory,
    val representative: AppNotification,
    val items: List<AppNotification>,
    val unreadCount: Int
)

data class NotificationEligibilityResult(
    val allowInApp: Boolean,
    val allowPush: Boolean,
    val deferredForDigest: Boolean,
    val reason: String
)

/**
 * Pure Kotlin intelligence engine for:
 * - Time-decayed behavioral interest signals (never triggered by a single accidental tap).
 * - Calm notification eligibility (quiet hours, cooldowns, deduplication, daily caps).
 * - Notification grouping to prevent interruption floods.
 *
 * NOTE: Intentionally NOT used for Pulse feed ranking (personalized Pulse ranking remains deferred).
 */
object NotificationIntelligenceEngine {

    const val HALF_LIFE_DAYS = 14.0
    private const val DAY_MS = 24.0 * 60.0 * 60.0 * 1000.0
    const val DEFAULT_COOLDOWN_MS = 30L * 60L * 1000L // 30 minutes per dedup group
    const val INTEREST_COOLDOWN_MS = 12L * 60L * 60L * 1000L // 12 hours between interest nudges

    fun decayedScore(
        previousScore: Double,
        previousUpdatedMs: Long,
        nowMs: Long
    ): Double {
        if (previousScore <= 0.0 || previousUpdatedMs <= 0L || nowMs <= previousUpdatedMs) {
            return previousScore.coerceAtLeast(0.0)
        }
        val elapsedDays = (nowMs - previousUpdatedMs) / DAY_MS
        val decayFactor = exp(-ln(2.0) * (elapsedDays / HALF_LIFE_DAYS))
        return (previousScore * decayFactor).coerceAtLeast(0.0)
    }

    fun applySignal(
        previousScore: Double,
        previousCount: Long,
        previousUpdatedMs: Long,
        signal: InterestSignalType,
        nowMs: Long
    ): Pair<Double, Long> {
        val base = decayedScore(previousScore, previousUpdatedMs, nowMs)
        return (base + signal.weight) to (previousCount + 1L)
    }

    fun classifyInterest(decayedScore: Double, eventCount: Long): InterestStrength = when {
        eventCount >= 5L && decayedScore >= 10.0 -> InterestStrength.STRONG
        eventCount >= 3L && decayedScore >= 5.0 -> InterestStrength.REPEATED
        eventCount >= 2L && decayedScore >= 2.2 -> InterestStrength.TEMPORARY
        else -> InterestStrength.EMERGING
    }

    fun isEligibleForInterestNotification(decayedScore: Double, eventCount: Long): Boolean {
        val strength = classifyInterest(decayedScore, eventCount)
        return strength == InterestStrength.REPEATED || strength == InterestStrength.STRONG
    }

    fun buildInterestReason(topic: String, strength: InterestStrength, isArabic: Boolean): String {
        val clean = topic.ifBlank { if (isArabic) "هذا الموضوع" else "this topic" }
        return if (isArabic) {
            when (strength) {
                InterestStrength.STRONG -> "لأنك تشارك باستمرار في لحظات $clean"
                InterestStrength.REPEATED -> "لأنك عدت مراراً إلى لحظات $clean"
                else -> "نشاط هادئ مرتبط بـ $clean"
            }
        } else {
            when (strength) {
                InterestStrength.STRONG -> "Because you consistently engage with $clean Moments"
                InterestStrength.REPEATED -> "Because you repeatedly return to $clean Moments"
                else -> "A quiet update related to $clean"
            }
        }
    }

    fun isInQuietHours(hourOfDay: Int, prefs: NotificationPreferences): Boolean {
        if (!prefs.quietHoursEnabled) return false
        val h = hourOfDay.coerceIn(0, 23)
        val start = prefs.quietStartHour.toInt().coerceIn(0, 23)
        val end = prefs.quietEndHour.toInt().coerceIn(0, 23)
        return if (start == end) {
            false
        } else if (start < end) {
            h in start until end
        } else {
            // Overnight window e.g. 22:00 -> 08:00
            h >= start || h < end
        }
    }

    fun evaluateEligibility(
        category: NotificationCategory,
        prefs: NotificationPreferences,
        hourOfDay: Int,
        nowMs: Long,
        lastSameGroupMs: Long?,
        sentInterestPushesToday: Int,
        alreadyExistsWithDedupKey: Boolean,
        interestStrength: InterestStrength? = null
    ): NotificationEligibilityResult {
        if (alreadyExistsWithDedupKey) {
            return NotificationEligibilityResult(false, false, false, "Deduplicated")
        }

        val catPref = prefs.forCategory(category)
        if (!catPref.inAppEnabled && !catPref.pushEnabled) {
            return NotificationEligibilityResult(false, false, false, "Category disabled by user")
        }

        if (category == NotificationCategory.INTEREST_DISCOVERY) {
            val strongEnough = interestStrength == InterestStrength.REPEATED ||
                interestStrength == InterestStrength.STRONG
            if (!strongEnough) {
                return NotificationEligibilityResult(false, false, false, "Below interest confidence threshold")
            }
            if (lastSameGroupMs != null && (nowMs - lastSameGroupMs) < INTEREST_COOLDOWN_MS) {
                return NotificationEligibilityResult(false, false, false, "Interest cooldown active")
            }
        } else if (category != NotificationCategory.SYSTEM && category != NotificationCategory.MESSAGES) {
            if (lastSameGroupMs != null && (nowMs - lastSameGroupMs) < DEFAULT_COOLDOWN_MS) {
                return NotificationEligibilityResult(catPref.inAppEnabled, false, false, "Cooldown suppressed repeat push")
            }
        }

        val quietNow = isInQuietHours(hourOfDay, prefs) && category != NotificationCategory.SYSTEM
        val digestMode = catPref.frequencyEnum == NotificationFrequency.DAILY_DIGEST
        val interestCapReached = category == NotificationCategory.INTEREST_DISCOVERY &&
            sentInterestPushesToday >= prefs.maxDailyInterestPushes.toInt().coerceAtLeast(0)

        val allowPush = catPref.pushEnabled && !quietNow && !digestMode && !interestCapReached
        val reason = when {
            !catPref.pushEnabled -> "In-app only"
            quietNow -> "Held for quiet hours"
            digestMode -> "Scheduled for daily digest"
            interestCapReached -> "Daily calm limit reached"
            else -> "Eligible"
        }

        return NotificationEligibilityResult(
            allowInApp = catPref.inAppEnabled,
            allowPush = allowPush,
            deferredForDigest = digestMode || quietNow,
            reason = reason
        )
    }

    fun groupNotifications(
        notifications: List<AppNotification>,
        groupingEnabled: Boolean
    ): List<NotificationGroup> {
        if (!groupingEnabled) {
            return notifications.map { n ->
                NotificationGroup(
                    groupKey = n.id,
                    category = NotificationCategory.safeFrom(
                        n.category.ifBlank { NotificationCategory.fromNotificationKind(n.kind).name }
                    ),
                    representative = n,
                    items = listOf(n),
                    unreadCount = if (!n.read) 1 else 0
                )
            }
        }

        val grouped = LinkedHashMap<String, MutableList<AppNotification>>()
        notifications.forEach { n ->
            val resolvedCat = n.category.ifBlank { NotificationCategory.fromNotificationKind(n.kind).name }
            val key = n.groupKey.ifBlank {
                if (n.targetId.isNotBlank() && n.kind != "ARCHIVE_CONSENT" && n.kind != "CONNECTION_REQUEST") {
                    "${resolvedCat}_${n.targetId}"
                } else {
                    n.id
                }
            }
            grouped.getOrPut(key) { mutableListOf() }.add(n)
        }

        return grouped.map { (key, list) ->
            val sorted = list.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            val rep = sorted.first()
            val cat = NotificationCategory.safeFrom(
                rep.category.ifBlank { NotificationCategory.fromNotificationKind(rep.kind).name }
            )
            NotificationGroup(
                groupKey = key,
                category = cat,
                representative = rep,
                items = sorted,
                unreadCount = sorted.count { !it.read }
            )
        }.sortedByDescending { it.representative.createdAt?.toDate()?.time ?: 0L }
    }
}
