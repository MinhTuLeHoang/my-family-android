package com.minhtu.mysisterapp.search

/**
 * Centralized configuration for Home fuzzy search normalization, scoring weights,
 * and typo tolerance thresholds. Adjust values here without touching engine logic.
 */
data class SearchConfig(
    // Whole-phrase match scores (higher = stronger ranking priority)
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

object DefaultSearchConfig {
    val INSTANCE: SearchConfig = SearchConfig()
}
