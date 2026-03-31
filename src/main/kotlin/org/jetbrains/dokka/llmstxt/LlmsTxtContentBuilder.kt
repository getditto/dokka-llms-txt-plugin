package org.jetbrains.dokka.llmstxt

import org.jetbrains.dokka.model.*
import org.jetbrains.dokka.model.doc.*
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
        sb.appendLine("# $moduleName — Comprehensive API Reference")

        if (!moduleDescription.isNullOrBlank()) {
            sb.appendLine()
            sb.appendLine("> $moduleDescription")
        }

        for (page in mainPages) {
            val pkg = (page as? WithDocumentables)?.documentables
                ?.filterIsInstance<DPackage>()?.firstOrNull() ?: continue

            sb.appendLine()
            sb.appendLine("## ${page.name}")

            val desc = pkg.descriptionText()
            if (!desc.isNullOrBlank()) {
                sb.appendLine()
                sb.appendLine(desc)
            }

            // Classlikes
            for (classlike in pkg.classlikes.filter { isPublic(it) }.sortedBy { it.name }) {
                appendClasslike(sb, classlike, headingDepth = 3)
            }

            // Top-level functions
            val topFunctions = pkg.functions.filter { isPublic(it) }
            if (topFunctions.isNotEmpty()) {
                sb.appendLine()
                sb.appendLine("### Top-level Functions")
                for (func in topFunctions.sortedBy { it.name }) {
                    appendFunction(sb, func)
                }
            }

            // Top-level properties
            val topProperties = pkg.properties.filter { isPublic(it) }
            if (topProperties.isNotEmpty()) {
                sb.appendLine()
                sb.appendLine("### Top-level Properties")
                for (prop in topProperties.sortedBy { it.name }) {
                    appendProperty(sb, prop)
                }
            }
        }

        return sb.toString()
    }

    // ── Full-text section builders ──────────────────────────────────────

    private fun appendClasslike(sb: StringBuilder, classlike: DClasslike, headingDepth: Int) {
        val name = classlike.name ?: return
        val heading = "#".repeat(headingDepth.coerceIn(1, 6))

        sb.appendLine()
        sb.appendLine("$heading $name")

        // Class declaration line
        val decl = renderClassDeclaration(classlike)
        if (decl.isNotBlank()) {
            sb.appendLine()
            sb.appendLine("`$decl`")
        }

        // Description (full markdown)
        val desc = documentationMarkdown(classlike)
        if (desc.isNotBlank()) {
            sb.appendLine()
            sb.appendLine(desc)
        }

        // Constructors
        if (classlike is DClass) {
            val publicCtors = classlike.constructors.filter { isPublic(it) }
            if (publicCtors.isNotEmpty()) {
                sb.appendLine()
                sb.appendLine("**Constructors:**")
                for (ctor in publicCtors) {
                    appendFunction(sb, ctor, constructorName = name)
                }
            }
        }

        // Enum entries
        if (classlike is DEnum && classlike.entries.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("**Entries:**")
            sb.appendLine()
            for (entry in classlike.entries) {
                val entryDesc = entry.descriptionText()
                if (!entryDesc.isNullOrBlank()) {
                    sb.appendLine("- `${entry.name}`: $entryDesc")
                } else {
                    sb.appendLine("- `${entry.name}`")
                }
            }
        }

        // Properties
        val scope = classlike as? WithScope
        val publicProps = scope?.properties?.filter { isPublic(it) }.orEmpty()
        if (publicProps.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("**Properties:**")
            for (prop in publicProps.sortedBy { it.name }) {
                appendProperty(sb, prop)
            }
        }

        // Functions (excluding constructors)
        val publicFuncs = scope?.functions
            ?.filter { isPublic(it) && it.name != "<init>" }
            .orEmpty()
        if (publicFuncs.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("**Functions:**")
            for (func in publicFuncs.sortedBy { it.name }) {
                appendFunction(sb, func)
            }
        }

        // Nested types
        val nestedTypes = scope?.classlikes?.filter { isPublic(it) }.orEmpty()
        for (nested in nestedTypes.sortedBy { it.name }) {
            appendClasslike(sb, nested, headingDepth + 1)
        }
    }

    private fun appendFunction(sb: StringBuilder, func: DFunction, constructorName: String? = null) {
        val sig = renderFunctionSignature(func, constructorName)
        sb.appendLine()
        sb.appendLine("`$sig`")

        val desc = func.descriptionText()
        if (!desc.isNullOrBlank()) {
            sb.appendLine(desc)
        }

        // @param docs
        val docNode = func.documentation.values.firstOrNull()
        val paramDocs = docNode?.children?.filterIsInstance<Param>().orEmpty()
        if (paramDocs.isNotEmpty()) {
            for (param in paramDocs) {
                val paramText = docTagToMarkdown(param.root).trim()
                if (paramText.isNotBlank()) {
                    sb.appendLine("- `${param.name}`: $paramText")
                }
            }
        }

        // @return doc
        val returnDoc = docNode?.children?.filterIsInstance<Return>()?.firstOrNull()
        if (returnDoc != null) {
            val returnText = docTagToMarkdown(returnDoc.root).trim()
            if (returnText.isNotBlank()) {
                sb.appendLine("- Returns: $returnText")
            }
        }

        // @throws docs
        val throwsDocs = docNode?.children?.filterIsInstance<Throws>().orEmpty()
        for (throwsDoc in throwsDocs) {
            val throwsText = docTagToMarkdown(throwsDoc.root).trim()
            if (throwsText.isNotBlank()) {
                sb.appendLine("- Throws `${throwsDoc.name}`: $throwsText")
            }
        }
    }

    private fun appendProperty(sb: StringBuilder, prop: DProperty) {
        val sig = renderPropertyDeclaration(prop)
        sb.appendLine()
        sb.appendLine("`$sig`")

        val desc = prop.descriptionText()
        if (!desc.isNullOrBlank()) {
            sb.appendLine(desc)
        }
    }

    // ── Signature rendering ─────────────────────────────────────────────

    private fun renderClassDeclaration(classlike: DClasslike): String = buildString {
        // modifier is on WithAbstraction, only DClass implements it
        val modifier = (classlike as? WithAbstraction)?.modifier?.values?.firstOrNull()
        when (modifier?.name) {
            "sealed" -> append("sealed ")
            "abstract" -> append("abstract ")
            "open" -> append("open ")
        }

        append(classlikeKind(classlike))
        append(" ")
        append(classlike.name ?: "?")

        // Generics
        val generics = when (classlike) {
            is DClass -> classlike.generics
            is DInterface -> classlike.generics
            else -> emptyList()
        }
        if (generics.isNotEmpty()) {
            append("<")
            append(generics.joinToString(", ") { renderTypeParameter(it) })
            append(">")
        }

        // Supertypes (filter out Any/Object/Enum)
        val rawSupertypes: List<TypeConstructorWithKind> = when (classlike) {
            is DClass -> classlike.supertypes.values.firstOrNull().orEmpty()
            is DInterface -> classlike.supertypes.values.firstOrNull().orEmpty()
            else -> emptyList()
        }
        val supertypes = rawSupertypes.filter { st ->
            val typeName = st.typeConstructor.dri.classNames
            typeName != null && typeName != "Any" && typeName != "Object" && typeName != "Enum"
        }
        if (supertypes.isNotEmpty()) {
            append(" : ")
            append(supertypes.joinToString(", ") { renderBound(it.typeConstructor) })
        }
    }

    private fun renderFunctionSignature(func: DFunction, constructorName: String? = null): String = buildString {
        val modifier = func.modifier.values.firstOrNull()
        when (modifier?.name) {
            "abstract" -> append("abstract ")
            "open" -> append("open ")
        }

        append("fun ")

        // Type parameters
        if (func.generics.isNotEmpty()) {
            append("<")
            append(func.generics.joinToString(", ") { renderTypeParameter(it) })
            append("> ")
        }

        // Extension receiver
        val receiver = func.receiver
        if (receiver != null) {
            append(renderBound(receiver.type))
            append(".")
        }

        // Name
        append(constructorName ?: func.name)

        // Parameters
        append("(")
        append(func.parameters.joinToString(", ") { param ->
            "${param.name ?: "_"}: ${renderBound(param.type)}"
        })
        append(")")

        // Return type (skip for constructors and Unit return)
        if (constructorName == null) {
            val returnType = renderBound(func.type)
            if (returnType != "Unit" && returnType.isNotBlank()) {
                append(": $returnType")
            }
        }
    }

    private fun renderPropertyDeclaration(prop: DProperty): String = buildString {
        val modifier = prop.modifier.values.firstOrNull()
        when (modifier?.name) {
            "abstract" -> append("abstract ")
            "open" -> append("open ")
        }

        // val or var
        append(if (prop.setter != null) "var " else "val ")

        // Generics
        if (prop.generics.isNotEmpty()) {
            append("<")
            append(prop.generics.joinToString(", ") { renderTypeParameter(it) })
            append("> ")
        }

        // Extension receiver
        val receiver = prop.receiver
        if (receiver != null) {
            append(renderBound(receiver.type))
            append(".")
        }

        append(prop.name)
        append(": ")
        append(renderBound(prop.type))
    }

    private fun renderTypeParameter(tp: DTypeParameter): String = buildString {
        append(tp.name)
        val bounds = tp.bounds.filter { bound ->
            !(bound is GenericTypeConstructor &&
                (bound.dri.classNames == "Any" || bound.dri.classNames == "Object"))
        }
        if (bounds.isNotEmpty()) {
            append(" : ")
            append(bounds.joinToString(" & ") { renderBound(it) })
        }
    }

    // ── Type rendering ──────────────────────────────────────────────────

    private fun renderBound(bound: Bound): String = when (bound) {
        is GenericTypeConstructor -> {
            val name = bound.dri.classNames?.substringAfterLast('.') ?: bound.dri.packageName ?: "?"
            if (bound.projections.isEmpty()) name
            else "$name<${bound.projections.joinToString(", ") { renderProjection(it) }}>"
        }
        is FunctionalTypeConstructor -> {
            val allProjections = bound.projections
            val params = allProjections.dropLast(1)
            val ret = allProjections.lastOrNull()?.let { renderProjection(it) } ?: "Unit"
            if (bound.isExtensionFunction && params.isNotEmpty()) {
                val receiver = renderProjection(params.first())
                val rest = params.drop(1).joinToString(", ") { renderProjection(it) }
                "$receiver.($rest) -> $ret"
            } else {
                "(${params.joinToString(", ") { renderProjection(it) }}) -> $ret"
            }
        }
        is TypeParameter -> bound.name
        is Nullable -> "${renderBound(bound.inner)}?"
        is DefinitelyNonNullable -> "${renderBound(bound.inner)} & Any"
        is TypeAliased -> renderBound(bound.typeAlias)
        is PrimitiveJavaType -> javaPrimitiveToKotlin(bound.name)
        is Void -> "Unit"
        is JavaObject -> "Any"
        is Dynamic -> "dynamic"
        is UnresolvedBound -> bound.name
        else -> "?"
    }

    private fun renderProjection(proj: Projection): String = when (proj) {
        is Bound -> renderBound(proj)
        is Star -> "*"
        is Covariance<*> -> "out ${renderBound(proj.inner)}"
        is Contravariance<*> -> "in ${renderBound(proj.inner)}"
        is Invariance<*> -> renderBound(proj.inner)
        else -> "?"
    }

    private fun javaPrimitiveToKotlin(name: String): String = when (name) {
        "int" -> "Int"
        "long" -> "Long"
        "short" -> "Short"
        "byte" -> "Byte"
        "float" -> "Float"
        "double" -> "Double"
        "boolean" -> "Boolean"
        "char" -> "Char"
        "void" -> "Unit"
        else -> name
    }

    // ── Documentation rendering ─────────────────────────────────────────

    private fun documentationMarkdown(documentable: Documentable): String {
        val docNode = documentable.documentation.values.firstOrNull() ?: return ""
        val desc = docNode.children.filterIsInstance<Description>().firstOrNull() ?: return ""
        return docTagToMarkdown(desc.root).trim()
    }

    // ── Visibility ──────────────────────────────────────────────────────

    private fun isPublic(documentable: Documentable): Boolean {
        if (documentable !is WithVisibility) return true
        val visibility = documentable.visibility.values.firstOrNull() ?: return true
        return visibility.name == "public" || visibility.name.isEmpty()
    }

    private fun classlikeKind(classlike: DClasslike): String = when (classlike) {
        is DClass -> "class"
        is DInterface -> "interface"
        is DEnum -> "enum class"
        is DObject -> "object"
        is DAnnotation -> "annotation class"
        else -> "class"
    }

    // ── Shared helpers (used by both llms.txt and llms-full.txt) ────────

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

        /**
         * Converts a Dokka [DocTag] tree into Markdown, preserving code blocks,
         * inline code, bold/italic, lists, and links.
         */
        internal fun docTagToMarkdown(tag: DocTag): String = buildString {
            when (tag) {
                is Text -> append(tag.body)
                is P -> {
                    val content = tag.children.joinToString("") { docTagToMarkdown(it) }.trim()
                    if (content.isNotBlank()) {
                        if (isNotEmpty() && !endsWith("\n\n")) append("\n\n")
                        append(content)
                    }
                }
                is Br -> append("\n")
                is B -> {
                    append("**"); tag.children.forEach { append(docTagToMarkdown(it)) }; append("**")
                }
                is Strong -> {
                    append("**"); tag.children.forEach { append(docTagToMarkdown(it)) }; append("**")
                }
                is I -> {
                    append("*"); tag.children.forEach { append(docTagToMarkdown(it)) }; append("*")
                }
                is Em -> {
                    append("*"); tag.children.forEach { append(docTagToMarkdown(it)) }; append("*")
                }
                is CodeInline -> {
                    append("`"); tag.children.forEach { append(docTagToMarkdown(it)) }; append("`")
                }
                is CodeBlock -> {
                    val lang = tag.params["lang"] ?: "kotlin"
                    if (isNotEmpty() && !endsWith("\n")) append("\n")
                    append("\n```$lang\n")
                    tag.children.forEach { append(docTagToMarkdown(it)) }
                    if (isNotEmpty() && !endsWith("\n")) append("\n")
                    append("```\n")
                }
                is A -> {
                    val href = tag.params["href"]
                    val text = tag.children.joinToString("") { docTagToMarkdown(it) }
                    if (href != null) append("[$text]($href)") else append(text)
                }
                is DocumentationLink -> {
                    tag.children.forEach { append(docTagToMarkdown(it)) }
                }
                is Ul -> {
                    if (isNotEmpty() && !endsWith("\n")) append("\n")
                    tag.children.forEach { child ->
                        if (child is Li) {
                            val text = child.children.joinToString("") { docTagToMarkdown(it) }.trim()
                            append("- $text\n")
                        }
                    }
                }
                is Ol -> {
                    if (isNotEmpty() && !endsWith("\n")) append("\n")
                    tag.children.filterIsInstance<Li>().forEachIndexed { i, child ->
                        val text = child.children.joinToString("") { docTagToMarkdown(it) }.trim()
                        append("${i + 1}. $text\n")
                    }
                }
                is Li -> {
                    append("- ")
                    tag.children.forEach { append(docTagToMarkdown(it)) }
                    if (!endsWith("\n")) append("\n")
                }
                is BlockQuote -> {
                    val text = tag.children.joinToString("") { docTagToMarkdown(it) }.trim()
                    text.lines().forEach { line -> append("> $line\n") }
                }
                is Pre -> {
                    if (isNotEmpty() && !endsWith("\n")) append("\n")
                    append("```\n")
                    tag.children.forEach { append(docTagToMarkdown(it)) }
                    if (!endsWith("\n")) append("\n")
                    append("```\n")
                }
                is CustomDocTag -> {
                    // MARKDOWN_FILE and other custom tags — render children
                    tag.children.forEach { append(docTagToMarkdown(it)) }
                }
                else -> {
                    // Fallback: render children with space separation
                    tag.children.forEachIndexed { index, child ->
                        if (index > 0 && isNotEmpty() && last() != ' ' && last() != '\n') {
                            append(' ')
                        }
                        append(docTagToMarkdown(child))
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
