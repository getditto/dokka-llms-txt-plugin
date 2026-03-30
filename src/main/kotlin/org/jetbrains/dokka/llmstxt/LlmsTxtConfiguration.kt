package org.jetbrains.dokka.llmstxt

import org.jetbrains.dokka.plugability.ConfigurableBlock

public data class LlmsTxtConfiguration(
    var enabled: Boolean = true,
    var generateFullTxt: Boolean = true,
    var maxDepth: Int = 2,
    var optionalPackagePatterns: List<String> = listOf("*.internal", "*.impl"),
    var excludePackagePatterns: List<String> = emptyList(),
) : ConfigurableBlock
