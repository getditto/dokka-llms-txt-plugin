# llms-txt Dokka Plugin

A [Dokka](https://github.com/Kotlin/dokka) plugin that generates [`llms.txt`](https://llmstxt.org/) files from your Kotlin/Java API documentation. This gives LLMs a structured, markdown index of your library so they can quickly understand what your project offers.

## What it generates

**`llms.txt`** -- A concise index with links to your full documentation:

```markdown
# my-library

## Packages

- [com.example.mylib](com.example.mylib/index.html)

## Key Types

- [Calculator](com.example.mylib/-calculator/index.html): A simple calculator for basic arithmetic operations.
- [StringUtils](com.example.mylib/-string-utils/index.html): Utility functions for string manipulation.

## Optional

- [com.example.mylib.internal](com.example.mylib.internal/index.html)
```

**`llms-full.txt`** -- An expanded version with type and function listings inlined per package:

```markdown
# my-library

## Packages

### com.example.mylib

**Types**: Calculator, StringUtils
**Functions**: createDefault, configure
```

Both files are placed in your Dokka HTML output directory alongside `index.html`.

## Setup

### 1. Build and install locally

```bash
git clone <this-repo>
cd dokka-llms-txt-plugin
./gradlew publishToMavenLocal
```

This publishes `org.jetbrains.dokka:llms-txt-plugin:1.0.0` to your local Maven repository.

### 2. Add to your project

Make sure `mavenLocal()` is in your repositories (either in `settings.gradle.kts` or the module's `build.gradle.kts`):

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        mavenLocal()
        mavenCentral()
        // ...
    }
}
```

Then add the plugin dependency in the module you generate docs for:

```kotlin
// build.gradle.kts
plugins {
    id("org.jetbrains.dokka") version "2.0.0"
}

dependencies {
    dokkaPlugin("org.jetbrains.dokka:llms-txt-plugin:1.0.0")
}
```

### 3. Generate

```bash
./gradlew dokkaHtml
```

The `llms.txt` and `llms-full.txt` files will appear in your Dokka output directory (typically `build/dokka/html/<module-name>/`).

## Configuration

The plugin works with zero configuration. All options have sensible defaults:

| Option | Default | Description |
|--------|---------|-------------|
| `enabled` | `true` | Set to `false` to disable the plugin without removing it |
| `generateFullTxt` | `true` | Also generate `llms-full.txt` with expanded content |
| `maxDepth` | `2` | How deep to index: 1 = packages only, 2 = + classes, 3 = + members |
| `optionalPackagePatterns` | `["*.internal", "*.impl"]` | Glob patterns for packages listed under `## Optional` |
| `excludePackagePatterns` | `[]` | Glob patterns for packages to exclude entirely |

## How it works

The plugin registers a Dokka `PageTransformer` that:

1. Walks the documentation page tree after Dokka has processed all sources
2. Extracts module names, package names, class names, and KDoc descriptions
3. Partitions packages into main, optional, and excluded based on glob patterns
4. Generates markdown following the [llms.txt specification](https://llmstxt.org/)
5. Outputs the files via `RendererSpecificResourcePage`, so links resolve correctly for whatever output format Dokka uses

## Compatibility

- **Dokka**: 2.0.0+
- **Kotlin**: 1.9+
- **JDK**: 11+

## License

Apache 2.0
