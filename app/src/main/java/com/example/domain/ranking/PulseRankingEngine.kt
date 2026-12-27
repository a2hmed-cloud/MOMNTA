package com.example.domain.ranking

import com.example.domain.model.Moment
import com.example.domain.model.MomentLifecycle
import com.example.domain.model.PulseChannel

data class RankedMoment(
    val moment: Moment,
    val score: Double,
    val explanationEn: String,
    val explanationAr: String
) {
    fun explanation(isArabic: Boolean): String = if (isArabic) explanationAr else explanationEn
}

/**
 * Explainable, non-manipulative Pulse discovery ranker.
 * Optimizes for relevance, freshness, meaningful participation, and diversity —
 * never controversy, clickbait, or raw time spent.
 */
object PulseRankingEngine {
    fun rank(
        moments: List<Moment>,
        userInterests: List<String>,
        channel: PulseChannel,
        currentUserId: String,
        blockedIds: Set<String> = emptySet(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<RankedMoment> {
        val interestTokens = userInterests.map { it.lowercase() }.toSet()

        val eligible = moments.filter { it.ownerId !in blockedIds }

        val scored = eligible.map { moment ->
            val tagsLower = moment.tags.map { it.lowercase() }
            val textBlob = "${moment.title} ${moment.description} ${moment.purpose}".lowercase()
            val matchingInterests = userInterests.filter { interest ->
                val token = interest.lowercase()
                tagsLower.any { it.contains(token) || token.contains(it) } || textBlob.contains(token)
            }

            val ageHours = ((nowMillis - (moment.createdAt?.toDate()?.time ?: nowMillis)) / 3_600_000.0)
                .coerceAtLeast(0.0)
            val freshnessScore = (1.0 / (1.0 + ageHours / 48.0)).coerceIn(0.1, 1.0)

            val participationDepth = (
                (moment.contributionCount * 2.0 + moment.remixCount * 3.0) /
                    (moment.participantCount.coerceAtLeast(1L) + 3.0)
                ).coerceIn(0.0, 2.0)

            val evolvingBonus = if (moment.lifecycleEnum == MomentLifecycle.EVOLVING) 0.45 else 0.0
            val rippleBonus = if (moment.isRemix) 0.3 else 0.0

            val (score, reasonEn, reasonAr) = when (channel) {
                PulseChannel.FOR_YOU -> {
                    val interestBoost = matchingInterests.size * 0.9
                    val selfPenalty = if (moment.ownerId == currentUserId) -0.15 else 0.0
                    val total = 1.0 + interestBoost + freshnessScore + participationDepth + evolvingBonus + rippleBonus + selfPenalty
                    val en = when {
                        matchingInterests.isNotEmpty() -> "Matches ${matchingInterests.take(2).joinToString(", ")} with active participation"
                        moment.isRemix -> "A Ripple continuation carrying an earlier Moment forward"
                        moment.lifecycleEnum == MomentLifecycle.EVOLVING -> "Actively evolving through contributor voices"
                        else -> "Fresh Moment open for meaningful entry"
                    }
                    val ar = when {
                        matchingInterests.isNotEmpty() -> "يتقاطع مع اهتماماتك (${matchingInterests.take(2).joinToString("، ")})"
                        moment.isRemix -> "أثر متتابع يطوّر لحظة سابقة إلى تجربة جديدة"
                        moment.lifecycleEnum == MomentLifecycle.EVOLVING -> "لحظة تتطور بنشاط عبر مساهمات المشاركين"
                        else -> "لحظة حديثة مفتوحة لمساهمتك"
                    }
                    Triple(total, en, ar)
                }

                PulseChannel.AROUND_INTERESTS -> {
                    val total = matchingInterests.size * 2.2 + freshnessScore * 0.5 + participationDepth * 0.5
                    val en = if (matchingInterests.isNotEmpty()) {
                        "Connected to ${matchingInterests.joinToString(", ")}"
                    } else {
                        "Adjacent topic from ${moment.momentTypeEnum.labelEn}"
                    }
                    val ar = if (matchingInterests.isNotEmpty()) {
                        "مرتبطة باهتماماتك: ${matchingInterests.joinToString("، ")}"
                    } else {
                        "موضوع قريب ضمن نوع ${moment.momentTypeEnum.labelAr}"
                    }
                    Triple(total, en, ar)
                }

                PulseChannel.UNEXPECTED -> {
                    val novelty = if (matchingInterests.isEmpty() && interestTokens.isNotEmpty()) 1.8 else 0.6
                    val total = novelty + rippleBonus * 1.4 + participationDepth * 0.7 + freshnessScore * 0.6
                    val en = if (matchingInterests.isEmpty()) {
                        "Outside your usual topics — a fresh perspective"
                    } else {
                        "A thoughtful counterpoint in ${moment.momentTypeEnum.labelEn}"
                    }
                    val ar = if (matchingInterests.isEmpty()) {
                        "خارج اهتماماتك المعتادة — منظور جديد"
                    } else {
                        "زاوية مغايرة ضمن ${moment.momentTypeEnum.labelAr}"
                    }
                    Triple(total, en, ar)
                }
            }

            RankedMoment(moment, score, reasonEn, reasonAr)
        }

        // Light diversity pass: avoid clustering > 2 consecutive Moments of the exact same type
        val sorted = scored.sortedByDescending { it.score }.toMutableList()
        val result = mutableListOf<RankedMoment>()
        while (sorted.isNotEmpty()) {
            val lastTwoSame = result.size >= 2 &&
                result[result.size - 1].moment.type == result[result.size - 2].moment.type
            val nextIdx = if (lastTwoSame) {
                val blockedType = result.last().moment.type
                sorted.indexOfFirst { it.moment.type != blockedType }.takeIf { it >= 0 } ?: 0
            } else 0
            result.add(sorted.removeAt(nextIdx))
        }
        return result
    }
}
