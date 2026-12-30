package com.minhtu.mysisterapp.search

import com.minhtu.mysisterapp.model.FeatureItem
import java.text.Normalizer
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Lightweight searchable projection decoupled from Android UI/resource classes
 * so search ranking and normalization can be thoroughly unit-tested on the JVM.
 */
data class SearchableItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val keywords: List<String> = emptyList()
)

data class SearchMatch<T>(
    val item: T,
    val score: Double
)

/**
 * Vietnamese-aware fuzzy search engine:
 * 1. Strips Vietnamese diacritics (including đ/Đ -> d)
 * 2. Strips special characters (!@#$..., punctuation, symbols)
 * 3. Collapses repeated internal spaces and trims leading/trailing whitespace
 * 4. Scores exact, prefix, phrase, acronym, keyword, subtitle, and Damerau-Levenshtein
 *    fuzzy token matches using weights from [SearchConfig].
 */
object HomeFuzzySearchEngine {

    fun normalize(input: String, config: SearchConfig = DefaultSearchConfig.INSTANCE): String {
        if (input.isBlank()) return ""
        val lowered = input.lowercase(Locale.ROOT)
        val withoutDiacritics = Normalizer.normalize(lowered, Normalizer.Form.NFD)
            .replace(config.diacriticsPattern.toRegex(), "")
            .replace('đ', 'd')
        return withoutDiacritics
            .replace(config.specialCharsPattern.toRegex(), " ")
            .replace(config.multiSpacePattern.toRegex(), " ")
            .trim()
    }

    fun searchFeatures(
        items: List<FeatureItem>,
        rawQuery: String,
        config: SearchConfig = DefaultSearchConfig.INSTANCE
    ): List<FeatureItem> {
        val normalizedQuery = normalize(rawQuery, config)
        if (normalizedQuery.isEmpty()) return items
        return search(
            items = items,
            rawQuery = rawQuery,
            config = config
        ) { feature ->
            SearchableItem(
                id = feature.id,
                title = feature.title,
                subtitle = feature.subtitle,
                keywords = feature.keywords
            )
        }
    }

    fun search(
        items: List<SearchableItem>,
        rawQuery: String,
        config: SearchConfig = DefaultSearchConfig.INSTANCE
    ): List<SearchableItem> {
        return search(items = items, rawQuery = rawQuery, config = config) { it }
    }

    fun <T> searchRanked(
        items: List<T>,
        rawQuery: String,
        config: SearchConfig = DefaultSearchConfig.INSTANCE,
        selector: (T) -> SearchableItem
    ): List<SearchMatch<T>> {
        val normalizedQuery = normalize(rawQuery, config)
        if (normalizedQuery.isEmpty()) {
            return items.map { SearchMatch(it, 0.0) }
        }
        val queryTokens = normalizedQuery.split(' ').filter { it.isNotEmpty() }
        if (queryTokens.isEmpty()) {
            return items.map { SearchMatch(it, 0.0) }
        }

        val scored = ArrayList<Triple<Int, Int, SearchMatch<T>>>(items.size)
        items.forEachIndexed { index, rawItem ->
            val searchable = selector(rawItem)
            val normTitle = normalize(searchable.title, config)
            val score = scoreItem(
                searchable = searchable,
                normTitle = normTitle,
                normQuery = normalizedQuery,
                queryTokens = queryTokens,
                config = config
            )
            if (score >= config.minScoreThreshold) {
                scored.add(Triple(index, normTitle.length, SearchMatch(rawItem, score)))
            }
        }

        scored.sortWith(
            compareByDescending<Triple<Int, Int, SearchMatch<T>>> { it.third.score }
                .thenBy { it.second }
                .thenBy { it.first }
        )
        return scored.map { it.third }
    }

    fun <T> search(
        items: List<T>,
        rawQuery: String,
        config: SearchConfig = DefaultSearchConfig.INSTANCE,
        selector: (T) -> SearchableItem
    ): List<T> {
        val normalizedQuery = normalize(rawQuery, config)
        if (normalizedQuery.isEmpty()) return items
        return searchRanked(items, rawQuery, config, selector).map { it.item }
    }

    /**
     * Optimal String Alignment / Damerau-Levenshtein distance treating
     * insertion, deletion, substitution, and adjacent transposition as cost 1.
     */
    fun damerauLevenshteinDistance(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        val lenA = a.length
        val lenB = b.length
        val dp = Array(lenA + 1) { IntArray(lenB + 1) }

        for (i in 0..lenA) dp[i][0] = i
        for (j in 0..lenB) dp[0][j] = j

        for (i in 1..lenA) {
            for (j in 1..lenB) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                var best = min(
                    min(dp[i - 1][j] + 1, dp[i][j - 1] + 1),
                    dp[i - 1][j - 1] + cost
                )
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    best = min(best, dp[i - 2][j - 2] + 1)
                }
                dp[i][j] = best
            }
        }
        return dp[lenA][lenB]
    }

    private fun scoreItem(
        searchable: SearchableItem,
        normTitle: String,
        normQuery: String,
        queryTokens: List<String>,
        config: SearchConfig
    ): Double {
        val normSubtitle = normalize(searchable.subtitle, config)
        val normKeywords = searchable.keywords
            .map { normalize(it, config) }
            .filter { it.isNotEmpty() }

        val titleTokens = splitTokens(normTitle)
        val subtitleTokens = splitTokens(normSubtitle)
        val keywordTokens = normKeywords.flatMap { splitTokens(it) }

        var totalScore = 0.0

        // 1. Whole-phrase scoring (prioritizes title > keywords > subtitle)
        when {
            normTitle == normQuery -> totalScore += config.titleExactMatchScore
            normTitle.startsWith(normQuery) -> totalScore += config.titlePrefixMatchScore
            normTitle.contains(normQuery) -> totalScore += config.titlePhraseContainsScore
        }

        val bestKeywordPhraseScore = normKeywords.maxOfOrNull { kw ->
            when {
                kw == normQuery -> config.keywordExactMatchScore
                queryTokens.size == 1 && normQuery.length >= 4 && kw.replace(" ", "") == normQuery ->
                    config.keywordCompactedExactScore
                kw.startsWith(normQuery) -> config.keywordPrefixMatchScore
                kw.contains(normQuery) -> config.keywordPhraseContainsScore
                else -> 0.0
            }
        } ?: 0.0
        totalScore += bestKeywordPhraseScore

        if (queryTokens.size == 1 && normQuery.length >= 4 && normTitle.replace(" ", "") == normQuery) {
            totalScore += config.titleCompactedExactScore
        }

        if (normSubtitle.contains(normQuery)) {
            totalScore += config.subtitlePhraseContainsScore
        }

        // Acronym bonus (e.g., "ctn" -> "Chia tiền nhóm")
        if (config.enableAcronymMatch &&
            queryTokens.size == 1 &&
            normQuery.length >= config.minAcronymLength &&
            titleTokens.size >= normQuery.length
        ) {
            val acronym = buildString(titleTokens.size) {
                titleTokens.forEach { append(it[0]) }
            }
            if (acronym == normQuery || acronym.startsWith(normQuery)) {
                totalScore += config.titleAcronymMatchScore
            }
        }

        // 2. Per-token matching (handles multi-word, out-of-order, and fuzzy typos)
        var matchedTokenCount = 0
        var matchedInTitleCount = 0
        val matchedDistinctTitleTokens = mutableSetOf<Int>()

        for (qt in queryTokens) {
            val (titleScore, titleIdx) = bestTokenScoreWithIndex(
                queryToken = qt,
                targetTokens = titleTokens,
                exactScore = config.titleTokenExactScore,
                prefixScore = config.titleTokenPrefixScore,
                containsScore = config.titleTokenContainsScore,
                fuzzyScore = config.titleTokenFuzzyScore,
                config = config
            )
            val keywordScore = bestTokenScore(
                queryToken = qt,
                targetTokens = keywordTokens,
                exactScore = config.keywordTokenExactScore,
                prefixScore = config.keywordTokenPrefixScore,
                containsScore = config.keywordTokenContainsScore,
                fuzzyScore = config.keywordTokenFuzzyScore,
                config = config
            )
            val subtitleScore = bestTokenScore(
                queryToken = qt,
                targetTokens = subtitleTokens,
                exactScore = config.subtitleTokenExactScore,
                prefixScore = config.subtitleTokenPrefixScore,
                containsScore = config.subtitleTokenContainsScore,
                fuzzyScore = config.subtitleTokenFuzzyScore,
                config = config
            )

            val bestForToken = max(titleScore, max(keywordScore, subtitleScore))
            if (bestForToken > 0.0) {
                matchedTokenCount++
                totalScore += bestForToken
                if (titleScore > 0.0 && titleIdx >= 0 && matchedDistinctTitleTokens.add(titleIdx)) {
                    matchedInTitleCount++
                }
            }
        }

        val coverage = matchedTokenCount.toDouble() / queryTokens.size
        if (coverage < config.minTokenCoverageRatio) {
            // Allow strong whole-phrase / compacted / acronym hits even if token split differs
            if (totalScore < config.keywordCompactedExactScore &&
                totalScore < config.titleAcronymMatchScore
            ) {
                return 0.0
            }
        }

        if (matchedTokenCount == queryTokens.size) {
            totalScore += config.allTokensMatchedBonus
        }
        if (matchedInTitleCount == queryTokens.size) {
            totalScore += config.allTokensInTitleBonus
        }

        return totalScore
    }

    private fun bestTokenScore(
        queryToken: String,
        targetTokens: List<String>,
        exactScore: Double,
        prefixScore: Double,
        containsScore: Double,
        fuzzyScore: Double,
        config: SearchConfig
    ): Double = bestTokenScoreWithIndex(
        queryToken, targetTokens, exactScore, prefixScore, containsScore, fuzzyScore, config
    ).first

    private fun bestTokenScoreWithIndex(
        queryToken: String,
        targetTokens: List<String>,
        exactScore: Double,
        prefixScore: Double,
        containsScore: Double,
        fuzzyScore: Double,
        config: SearchConfig
    ): Pair<Double, Int> {
        if (targetTokens.isEmpty()) return 0.0 to -1
        var best = 0.0
        var bestIdx = -1
        for (idx in targetTokens.indices) {
            val target = targetTokens[idx]
            val candidate = when {
                target == queryToken -> exactScore
                target.startsWith(queryToken) -> prefixScore
                queryToken.length >= config.minContainsTokenLength && target.contains(queryToken) -> containsScore
                else -> computeFuzzyScore(queryToken, target, fuzzyScore, config)
            }
            if (candidate > best) {
                best = candidate
                bestIdx = idx
            }
            if (best >= exactScore) return best to bestIdx
        }
        return best to bestIdx
    }

    private fun computeFuzzyScore(
        queryToken: String,
        targetToken: String,
        baseScore: Double,
        config: SearchConfig
    ): Double {
        if (queryToken.length < config.minLengthForFuzzy || targetToken.length < config.minLengthForFuzzy) {
            return 0.0
        }
        val maxLen = max(queryToken.length, targetToken.length)
        val maxAllowedDistance = if (maxLen <= config.shortTokenMaxLength) {
            config.maxEditDistanceShort
        } else {
            config.maxEditDistanceLong
        }
        if (kotlin.math.abs(queryToken.length - targetToken.length) > maxAllowedDistance) {
            return 0.0
        }
        val distance = damerauLevenshteinDistance(queryToken, targetToken)
        if (distance > maxAllowedDistance) return 0.0
        val similarity = 1.0 - (distance.toDouble() / maxLen)
        if (similarity < config.minSimilarityRatio) return 0.0
        return baseScore * similarity
    }

    private fun splitTokens(normalizedText: String): List<String> {
        if (normalizedText.isEmpty()) return emptyList()
        return normalizedText.split(' ').filter { it.isNotEmpty() }
    }
}
