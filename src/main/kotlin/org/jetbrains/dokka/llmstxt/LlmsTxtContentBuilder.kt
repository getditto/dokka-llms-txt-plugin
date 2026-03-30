package org.jetbrains.dokka.llmstxt

import org.jetbrains.dokka.model.*
import org.jetbrains.dokka.model.doc.Description
import org.jetbrains.dokka.model.doc.DocTag
import org.jetbrains.dokka.model.doc.Text
import org.jetbrains.dokka.pages.*

internal class LlmsTxtContentBuilder(
    private val configuration: LlmsTxtConfiguration,
) {

    fun buildLlmsTxt(root: RootPageNode, resolver: DriResolver): String {
        val modulePage = root as? ModulePageNode ?: return ""
        val module = (modulePage as? WithDocumentables)?.documentables?.filterIsInstance<DModule>()?.firstOrNull()

        val moduleName = modulePage.name
        val moduleDescription = module?.descriptionText()

        val allPackagePages = root.withDescendants()
            .filterIsInstance<PackagePageNode>()
            .toList()

        val (optionalPages, mainPages) = partitionPackages(allPackagePages)

        val sb = StringBuilder()
        sb.appendLine("# $moduleName")

        if (!moduleDescription.isNullOrBlank()) {
            sb.appendLine()
            sb.appendLine("> $moduleDescription")
        }

        if (mainPages.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("## Packages")
            sb.appendLine()
            for (page in mainPages) {
                val url = resolvePageUrl(page, resolver)
                val desc = packageDescriptionText(page)
                sb.appendLine(formatEntry(page.name, url, desc))
            }
        }

        if (configuration.maxDepth >= 2) {
            val keyTypes = collectKeyTypes(root, mainPages, resolver)
            if (keyTypes.isNotEmpty()) {
                sb.appendLine()
                sb.appendLine("## Key Types")
                sb.appendLine()
                for (entry in keyTypes) {
                    sb.appendLine(entry)
                }
            }
        }

        if (optionalPages.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("## Optional")
            sb.appendLine()
            for (page in optionalPages) {
                val url = resolvePageUrl(page, resolver)
                val desc = packageDescriptionText(page)
                sb.appendLine(formatEntry(page.name, url, desc))
            }
        }

        return sb.toString()
    }

    @Suppress("UNUSED_PARAMETER")
    fun buildLlmsFullTxt(root: RootPageNode, resolver: DriResolver): String {
        val modulePage = root as? ModulePageNode ?: return ""
        val module = (modulePage as? WithDocumentables)?.documentables?.filterIsInstance<DModule>()?.firstOrNull()

        val moduleName = modulePage.name
        val moduleDescription = module?.descriptionText()

        val allPackagePages = root.withDescendants()
            .filterIsInstance<PackagePageNode>()
            .toList()

        val (_, mainPages) = partitionPackages(allPackagePages)

        val sb = StringBuilder()
        sb.appendLine("# $moduleName")

        if (!moduleDescription.isNullOrBlank()) {
            sb.appendLine()
            sb.appendLine("> $moduleDescription")
        }

        if (mainPages.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("## Packages")

            for (page in mainPages) {
                sb.appendLine()
                sb.appendLine("### ${page.name}")

                val desc = packageDescriptionText(page)
                if (!desc.isNullOrBlank()) {
                    sb.appendLine()
                    sb.appendLine(desc)
                }

                val packageDocumentables = (page as? WithDocumentables)?.documentables
                    ?.filterIsInstance<DPackage>()?.firstOrNull()

                if (packageDocumentables != null) {
                    val classNames = packageDocumentables.classlikes.mapNotNull { it.name }
                    if (classNames.isNotEmpty()) {
                        sb.appendLine()
                        sb.appendLine("**Types**: ${classNames.joinToString(", ")}")
                    }

                    val functionNames = packageDocumentables.functions.mapNotNull { it.name }
                    if (functionNames.isNotEmpty()) {
                        sb.appendLine()
                        sb.appendLine("**Functions**: ${functionNames.joinToString(", ")}")
                    }

                    if (configuration.maxDepth >= 3) {
                        for (classlike in packageDocumentables.classlikes) {
                            val className = classlike.name ?: continue
                            val classDesc = classlike.descriptionText()
                            val memberNames = (classlike as? WithScope)?.let { scope ->
                                scope.functions.mapNotNull { it.name } + scope.properties.mapNotNull { it.name }
                            }.orEmpty()

                            sb.appendLine()
                            sb.appendLine("#### $className")
                            if (!classDesc.isNullOrBlank()) {
                                sb.appendLine()
                                sb.appendLine(classDesc)
                            }
                            if (memberNames.isNotEmpty()) {
                                sb.appendLine()
                                sb.appendLine("**Members**: ${memberNames.joinToString(", ")}")
                            }
                        }
                    }
                }
            }
        }

        return sb.toString()
    }

    private fun partitionPackages(
        pages: List<PackagePageNode>
    ): Pair<List<PackagePageNode>, List<PackagePageNode>> {
        val optional = mutableListOf<PackagePageNode>()
        val main = mutableListOf<PackagePageNode>()

        for (page in pages) {
            val packageName = page.name
            when {
                matchesAnyPattern(packageName, configuration.excludePackagePatterns) -> { /* skip */ }
                matchesAnyPattern(packageName, configuration.optionalPackagePatterns) -> optional.add(page)
                else -> main.add(page)
            }
        }
        return optional to main
    }

    private fun collectKeyTypes(
        root: RootPageNode,
        mainPackagePages: List<PackagePageNode>,
        resolver: DriResolver
    ): List<String> {
        val mainPackageNames = mainPackagePages.map { it.name }.toSet()
        return root.withDescendants()
            .filterIsInstance<ClasslikePageNode>()
            .filter { classPage ->
                val parentPackage = findParentPackage(root, classPage)
                parentPackage != null && parentPackage.name in mainPackageNames
            }
            .map { classPage ->
                val url = resolvePageUrl(classPage, resolver)
                val desc = classlikeDescriptionText(classPage)
                formatEntry(classPage.name, url, desc)
            }
            .toList()
    }

    private fun findParentPackage(root: RootPageNode, target: PageNode): PackagePageNode? {
        val parentMap = root.parentMap
        var current: PageNode? = target
        while (current != null) {
            if (current is PackagePageNode) return current
            current = parentMap[current]
        }
        return null
    }

    private fun resolvePageUrl(page: ContentPage, resolver: DriResolver): String? {
        val dri = page.dri.firstOrNull() ?: return null
        return resolver(dri, page.sourceSets())
    }

    private fun formatEntry(name: String, url: String?, description: String?): String {
        val link = if (url != null) "[$name]($url)" else name
        return if (!description.isNullOrBlank()) {
            "- $link: $description"
        } else {
            "- $link"
        }
    }

    private fun packageDescriptionText(page: PackagePageNode): String? {
        val pkg = (page as? WithDocumentables)?.documentables?.filterIsInstance<DPackage>()?.firstOrNull()
        return pkg?.descriptionText()
    }

    private fun classlikeDescriptionText(page: ClasslikePageNode): String? {
        val classlike = (page as? WithDocumentables)?.documentables?.filterIsInstance<DClasslike>()?.firstOrNull()
        return classlike?.descriptionText()
    }

    private fun ContentPage.sourceSets(): Set<org.jetbrains.dokka.model.DisplaySourceSet> =
        this.content.sourceSets

    companion object {
        internal fun Documentable.descriptionText(): String? {
            val descriptionTag = documentation.values.firstOrNull()
                ?.children
                ?.filterIsInstance<Description>()
                ?.firstOrNull()
                ?: return null
            return flattenDocTagToText(descriptionTag.root).trim().takeIf { it.isNotBlank() }
        }

        internal fun flattenDocTagToText(tag: DocTag): String {
            return buildString {
                when (tag) {
                    is Text -> append(tag.body)
                    else -> tag.children.forEachIndexed { index, child ->
                        if (index > 0 && isNotEmpty() && last() != ' ' && last() != '\n') {
                            append(' ')
                        }
                        append(flattenDocTagToText(child))
                    }
                }
            }
        }

        internal fun matchesAnyPattern(name: String, patterns: List<String>): Boolean {
            return patterns.any { pattern -> matchesGlob(name, pattern) }
        }

        private fun matchesGlob(name: String, pattern: String): Boolean {
            val regex = pattern
                .replace(".", "\\.")
                .replace("*", ".*")
            return Regex("^$regex$").matches(name)
        }
    }
}
