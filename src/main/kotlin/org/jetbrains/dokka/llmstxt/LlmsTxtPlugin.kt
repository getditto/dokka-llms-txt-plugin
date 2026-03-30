package org.jetbrains.dokka.llmstxt

import org.jetbrains.dokka.CoreExtensions
import org.jetbrains.dokka.plugability.DokkaPlugin
import org.jetbrains.dokka.plugability.DokkaPluginApiPreview
import org.jetbrains.dokka.plugability.PluginApiPreviewAcknowledgement

public class LlmsTxtPlugin : DokkaPlugin() {

    internal val llmsTxtPageTransformer by extending {
        CoreExtensions.pageTransformer providing ::LlmsTxtPageTransformer
    }

    @OptIn(DokkaPluginApiPreview::class)
    override fun pluginApiPreviewAcknowledgement(): PluginApiPreviewAcknowledgement =
        PluginApiPreviewAcknowledgement
}
