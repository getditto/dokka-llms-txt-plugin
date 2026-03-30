package org.jetbrains.dokka.llmstxt

import org.jetbrains.dokka.pages.RendererSpecificResourcePage
import org.jetbrains.dokka.pages.RenderingStrategy
import org.jetbrains.dokka.pages.RootPageNode
import org.jetbrains.dokka.plugability.DokkaContext
import org.jetbrains.dokka.plugability.configuration
import org.jetbrains.dokka.transformers.pages.PageTransformer

internal class LlmsTxtPageTransformer(
    private val context: DokkaContext
) : PageTransformer {

    override fun invoke(input: RootPageNode): RootPageNode {
        val config = configuration<LlmsTxtPlugin, LlmsTxtConfiguration>(context) ?: LlmsTxtConfiguration()

        if (!config.enabled) {
            return input
        }

        val contentBuilder = LlmsTxtContentBuilder(config)
        val pages = mutableListOf<RendererSpecificResourcePage>()

        pages.add(
            RendererSpecificResourcePage(
                name = "llms.txt",
                children = emptyList(),
                strategy = RenderingStrategy.DriLocationResolvableWrite { resolver ->
                    contentBuilder.buildLlmsTxt(input, resolver)
                }
            )
        )

        if (config.generateFullTxt) {
            pages.add(
                RendererSpecificResourcePage(
                    name = "llms-full.txt",
                    children = emptyList(),
                    strategy = RenderingStrategy.DriLocationResolvableWrite { resolver ->
                        contentBuilder.buildLlmsFullTxt(input, resolver)
                    }
                )
            )
        }

        return input.modified(children = input.children + pages)
    }
}
