package com.minhtu.myfamily.search

import android.content.Context
import com.minhtu.myfamily.config.JsoncUtils
import org.json.JSONObject

/**
 * Schema for `app/src/main/assets/config/search_config.jsonc`.
 * Actual tuning values live in the JSONC config file, not in source code.
 */
data class SearchConfig(
    // Whole-phrase match scores
    val titleExactMatchScore: Double = 100.0,
    val titlePrefixMatchScore: Double = 85.0,
    val titleCompactedExactScore: Double = 80.0,
    val titlePhraseContainsScore: Double = 70.0,
    val titleAcronymMatchScore: Double = 55.0,
    val keywordExactMatchScore: Double = 62.0,
    val keywordCompactedExactScore: Double = 55.0,
    val keywordPrefixMatchScore: Double = 52.0,
    val keywordPhraseContainsScore: Double = 42.0,
    val subtitlePhraseContainsScore: Double = 52.0,

    // Per-token match scores
    val titleTokenExactScore: Double = 32.0,
    val titleTokenPrefixScore: Double = 24.0,
    val titleTokenContainsScore: Double = 14.0,
    val titleTokenFuzzyScore: Double = 12.0,

    val keywordTokenExactScore: Double = 20.0,
    val keywordTokenPrefixScore: Double = 14.0,
    val keywordTokenContainsScore: Double = 8.0,
    val keywordTokenFuzzyScore: Double = 7.0,

    val subtitleTokenExactScore: Double = 12.0,
    val subtitleTokenPrefixScore: Double = 8.0,
    val subtitleTokenContainsScore: Double = 5.0,
    val subtitleTokenFuzzyScore: Double = 4.0,

    // Completion bonuses
    val allTokensMatchedBonus: Double = 30.0,
    val allTokensInTitleBonus: Double = 25.0,

    // Filtering & fuzzy thresholds
    val minTokenCoverageRatio: Double = 0.5,
    val minContainsTokenLength: Int = 2,
    val minLengthForFuzzy: Int = 3,
    val maxEditDistanceShort: Int = 1,
    val shortTokenMaxLength: Int = 5,
    val maxEditDistanceLong: Int = 2,
    val minSimilarityRatio: Double = 0.55,
    val enableAcronymMatch: Boolean = true,
    val minAcronymLength: Int = 2,
    val minScoreThreshold: Double = 1.0,

    // Normalization regex patterns
    val diacriticsPattern: String = "\\p{Mn}+",
    val specialCharsPattern: String = "[^a-z0-9\\s]",
    val multiSpacePattern: String = "\\s+"
)

object SearchConfigLoader {
    const val DEFAULT_ASSET_PATH = "config/search_config.jsonc"

    fun fromAssets(context: Context, assetPath: String = DEFAULT_ASSET_PATH): SearchConfig {
        val json = context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
        return fromJson(json)
    }

    fun fromJson(jsonString: String): SearchConfig {
        val root = JSONObject(JsoncUtils.stripComments(jsonString))
        val weights = root.optJSONObject("weights") ?: JSONObject()
        val thresholds = root.optJSONObject("thresholds") ?: JSONObject()
        val normalization = root.optJSONObject("normalization") ?: JSONObject()
        val d = SearchConfig()

        return SearchConfig(
            titleExactMatchScore = weights.optDouble("titleExactMatchScore", d.titleExactMatchScore),
            titlePrefixMatchScore = weights.optDouble("titlePrefixMatchScore", d.titlePrefixMatchScore),
            titleCompactedExactScore = weights.optDouble("titleCompactedExactScore", d.titleCompactedExactScore),
            titlePhraseContainsScore = weights.optDouble("titlePhraseContainsScore", d.titlePhraseContainsScore),
            titleAcronymMatchScore = weights.optDouble("titleAcronymMatchScore", d.titleAcronymMatchScore),
            keywordExactMatchScore = weights.optDouble("keywordExactMatchScore", d.keywordExactMatchScore),
            keywordCompactedExactScore = weights.optDouble("keywordCompactedExactScore", d.keywordCompactedExactScore),
            keywordPrefixMatchScore = weights.optDouble("keywordPrefixMatchScore", d.keywordPrefixMatchScore),
            keywordPhraseContainsScore = weights.optDouble("keywordPhraseContainsScore", d.keywordPhraseContainsScore),
            subtitlePhraseContainsScore = weights.optDouble("subtitlePhraseContainsScore", d.subtitlePhraseContainsScore),
            titleTokenExactScore = weights.optDouble("titleTokenExactScore", d.titleTokenExactScore),
            titleTokenPrefixScore = weights.optDouble("titleTokenPrefixScore", d.titleTokenPrefixScore),
            titleTokenContainsScore = weights.optDouble("titleTokenContainsScore", d.titleTokenContainsScore),
            titleTokenFuzzyScore = weights.optDouble("titleTokenFuzzyScore", d.titleTokenFuzzyScore),
            keywordTokenExactScore = weights.optDouble("keywordTokenExactScore", d.keywordTokenExactScore),
            keywordTokenPrefixScore = weights.optDouble("keywordTokenPrefixScore", d.keywordTokenPrefixScore),
            keywordTokenContainsScore = weights.optDouble("keywordTokenContainsScore", d.keywordTokenContainsScore),
            keywordTokenFuzzyScore = weights.optDouble("keywordTokenFuzzyScore", d.keywordTokenFuzzyScore),
            subtitleTokenExactScore = weights.optDouble("subtitleTokenExactScore", d.subtitleTokenExactScore),
            subtitleTokenPrefixScore = weights.optDouble("subtitleTokenPrefixScore", d.subtitleTokenPrefixScore),
            subtitleTokenContainsScore = weights.optDouble("subtitleTokenContainsScore", d.subtitleTokenContainsScore),
            subtitleTokenFuzzyScore = weights.optDouble("subtitleTokenFuzzyScore", d.subtitleTokenFuzzyScore),
            allTokensMatchedBonus = weights.optDouble("allTokensMatchedBonus", d.allTokensMatchedBonus),
            allTokensInTitleBonus = weights.optDouble("allTokensInTitleBonus", d.allTokensInTitleBonus),
            minTokenCoverageRatio = thresholds.optDouble("minTokenCoverageRatio", d.minTokenCoverageRatio),
            minContainsTokenLength = thresholds.optInt("minContainsTokenLength", d.minContainsTokenLength),
            minLengthForFuzzy = thresholds.optInt("minLengthForFuzzy", d.minLengthForFuzzy),
            maxEditDistanceShort = thresholds.optInt("maxEditDistanceShort", d.maxEditDistanceShort),
            shortTokenMaxLength = thresholds.optInt("shortTokenMaxLength", d.shortTokenMaxLength),
            maxEditDistanceLong = thresholds.optInt("maxEditDistanceLong", d.maxEditDistanceLong),
            minSimilarityRatio = thresholds.optDouble("minSimilarityRatio", d.minSimilarityRatio),
            enableAcronymMatch = thresholds.optBoolean("enableAcronymMatch", d.enableAcronymMatch),
            minAcronymLength = thresholds.optInt("minAcronymLength", d.minAcronymLength),
            minScoreThreshold = thresholds.optDouble("minScoreThreshold", d.minScoreThreshold),
            diacriticsPattern = normalization.optString("diacriticsPattern", d.diacriticsPattern),
            specialCharsPattern = normalization.optString("specialCharsPattern", d.specialCharsPattern),
            multiSpacePattern = normalization.optString("multiSpacePattern", d.multiSpacePattern)
        )
    }
}

object DefaultSearchConfig {
    val INSTANCE: SearchConfig = SearchConfig()
}
