---
name: dsm-lint
description: Write Kotlin that passes Droid Sentence Miner's strict linters (detekt allRules + ktlint_official + Compose rules, Android Lint warningsAsErrors) on the first try, and edit legacy baselined code without resurfacing hundreds of findings. Use before writing or changing any Kotlin in app/, when detekt fails, or when asked to "make lint pass".
metadata:
  audience: developers
  project: droid-sentence-miner
---

# Lint-clean Kotlin for this repo

`./gradlew detekt detektDebug detektDebugUnitTest lintDebug testDebugUnitTest assembleDebug` is the
PR gate. Every detekt rule is on (`allRules = true`), warnings are errors, ktlint runs inside detekt
(its wrapper plugin, 140 columns). Old findings live in `app/detekt-baseline*.xml`; new code must be clean.

## The loop: CLI first, Gradle once at the end

**Always start with `tools/detekt.sh`, before fixing anything by hand.** It runs the detekt CLI
(same config, baseline and plugins as Gradle: ktlint wrapper + Compose rules, jars fetched from
Maven Central into `~/.cache/dsm-detekt`) on just the files you name, in ~10 s. This is what an
IDE plugin gives a human: format automatically, then fix the short list that is left.

```bash
tools/detekt.sh --fix --changed      # 1. auto-correct every changed/new .kt file, then list what is left
tools/detekt.sh --fix FILE.kt ...    #    same for chosen files
tools/detekt.sh --changed            # 2. after hand fixes: diagnose only (exit 1 while findings remain)
./gradlew detektDebug detektDebugUnitTest testDebugUnitTest --console=plain -q   # 3. type-resolved rules + tests (~1.5 min)
./gradlew lintDebug assembleDebug --console=plain -q                             # 4. Android Lint + build, once, before commit
```

- `--fix` never touches files with baselined findings (legacy code): reformatting them changes the
  baseline keys and resurfaces every old finding. The script says which files it skipped; fix
  those by hand, minimal diff.
- The CLI has no type resolution: NamedArguments, CouldBeSequence, UnnecessarySafeCall, Compose
  stability and similar rules only show in step 3. Fix those, then re-run only step 3.
- **Never `-PdetektAutoCorrect`** on the Gradle tasks: it reformats every file in the repo (130+
  legacy files) and you have to revert them all. The CLI does the same fixes on your files only.
- Never pipe Gradle through `sort -u`: it hides all output until the build ends. Use `-q` and
  `grep`, and don't add `--continue` unless you need every failure at once.
- The dev box has 13 GB RAM and Gradle's heap is 4 GB: one Gradle invocation at a time, and keep
  Lint out of the inner loop (it is the slowest task).

What autocorrect does not fix (and the table below covers): multi-line expression bodies
(the FunctionSignature/MultilineExpressionWrapping contradiction), TooManyFunctions,
complexity, magic numbers, documentation, Boolean naming, named arguments.

## How baselines resurface (read this before touching an old file)

Baseline IDs are `Rule:File.kt:<enclosing signature>$<element text>`, not line numbers. Editing
the text of a function, a `when`, a list literal or a class body changes that key, and **every**
baselined finding inside it comes back:

- adding one branch to `DebugApi`'s big `when` → ~90 findings (WhenEntryBracing,
  BlankLineBetweenWhenConditions). New debug endpoints go in `debug/DebugExtras.kt` instead.
- adding an entry to `RecommendedDictionaries.ALL` → MultilineExpressionWrapping on the list.
- adding a member to a class → NoEmptyFirstLineInClassBody, TooManyFunctions, ImportOrdering of
  the file.
- re-indenting a function body (e.g. `= withContext {` → `=\n    withContext {`) → every long
  line, unnamed argument and complexity finding inside it.

So: **change as little legacy text as possible**, put new logic in new functions/files
(`CardTemplates.kt`, `DebugExtras.kt`, `GermanScanner.kt`), and fix what still resurfaces. Never
run Gradle's `-PdetektAutoCorrect`: it reformats *every* file, which resurfaces thousands of
baselined findings (tried: 515 → 1121; on 2026-11-27 an interrupted run left 130 legacy files
reformatted). `tools/detekt.sh --fix` formats only the files you name and skips baselined ones.

When a legacy function you touched resurfaces a finding that needs a rewrite to fix
(MultilineExpressionWrapping on an old expression body, CyclomaticComplexMethod, LongMethod),
suppress it on that function with the reason:

```kotlin
@Suppress(
    "MultilineExpressionWrapping", // Legacy expression body; ktlint's wrapping rules disagree on these (dsm-lint skill).
    "CyclomaticComplexMethod", // Legacy; one branch per card content.
)
suspend fun buildCard(...): AnkiCard = withContext(Dispatchers.Default) { ... }
```

## The contradiction: multi-line single-expression bodies

Measured with a probe file (detekt 2, this config). For a function whose body is ONE multi-line
expression (`when`, `buildString {}`, `x.map { … }`, `withContext {}`):

| Shape | Result |
| --- | --- |
| `fun f(): T = when (x) {` … | MultilineExpressionWrapping |
| `fun f(): T =` ⏎ `    when (x) {` … | FunctionSignature ("first line fits on same line") |
| `fun f(): T {` ⏎ `    return when …` | FunctionExpressionBody |
| `fun f(): T {` ⏎ `    val r = when …` ⏎ `    return r` | **passes** |
| `@Suppress("FunctionSignature")` + `=` ⏎ `    when (x) {` | **passes** |

Exception: when signature + first line would exceed 140 columns, `=` ⏎ `    expr` passes
unsuppressed. Single-line bodies: always `fun f(): T = expr` (a block with only `return expr` is
flagged by ExpressionBodySyntax/FunctionExpressionBody).

## Rules that bite new code (and what to write instead)

| Finding | Write |
| --- | --- |
| UnnamedParameterUse / NamedArguments | name arguments whenever a call has 2+ params of the same type or >3 args: `joinRows(previous = a, next = b)`, `minOf(a = x, b = y)`, `text.substring(startIndex = i, endIndex = j)`, `replace(oldChar = 'a', newChar = 'b')`, kotest `checkAll(genA = …, genB = …, genC = …)` |
| BooleanPropertyNaming | `val isX` / `hasX` / `areX` for every Boolean, locals too (`isMidWord`, `isOrdered`); interface flags too (`hasIpaReading`) |
| UndocumentedPublic* | KDoc on every public class/property/function/enum entry; data class properties via `@property` tags in the class KDoc; companion objects need one |
| DocumentationOverPrivateFunction/Property | private members get `//` comments, never `/** */` |
| StringShouldBeRawString | regexes/strings with `\` or `\"` → raw strings: `Regex("""\s+""")`, `"""<div class="x">"""` |
| MultilineRawStringIndentation / StringTemplateIndent | avoid multi-line raw strings in tests; build text with `listOf(...).joinToString("\n")` |
| FunctionLiteral ("newline after arrow") | a lambda on a long line must be multi-line: `x.map { v ->` ⏎ `    body` ⏎ `}`; extract a `val` when it gets deep |
| MultilineExpressionWrapping on `val x = call(` multi-line | `val x =` ⏎ `    call(` (… indented +4) |
| ArgumentListWrapping / MaxLineLength | one argument per line once a call doesn't fit; extract locals rather than wrap 5 levels |
| ClassSignature | a data class that fits on one line must be on one line |
| ClassOrdering | properties first, then functions — also inside companion objects and interfaces (`fun` defaults after `val`s) |
| ReturnCount (max 2) | compute a value and return once (`val isDue = …; return if (isDue) … else …`) |
| CyclomaticComplexMethod (14) / CognitiveComplexMethod (15) | split into small private functions (see `GermanScanner.candidateLengths` → `wordEnd`, `nextWordStart`) |
| TooManyFunctions (11 per class/object/interface/file, overrides count) | move helpers into an `internal object` in another file (`GermanLanguage` delegates to `GermanScanner`/`GermanDeinflector`); `@Suppress` with a reason for interfaces/bridges that are big by design |
| MagicNumber | `private const val` for every number but 0/1/-1 in main code (indices included) |
| InjectDispatcher | take `io: CoroutineDispatcher = Dispatchers.IO` as a parameter |
| NestedScopeFunctions (max 1) | no `?.let { … ?.let { } }`; use a local `val` |
| ReplaceSafeCallChainWithRun | `x?.run { split(',').filter { … }.toSet() }` instead of `x?.a()?.b()` on non-null results |
| DestructuringDeclarationWithTooManyEntries (max 3) | index into the list instead |
| BracesOnWhenStatements / WhenEntryBracing | in a `when` statement where any branch has braces, all have braces and a blank line between branches |
| OptionalUnit | an empty branch is `{ // comment }`, not `Unit` |
| ImportOrdering | lexicographic, `java`/`javax`/`kotlin` last, no blank lines; no fully qualified names in code (UnnecessaryFullyQualifiedName) |
| Composable names | nothing: PascalCase `@Composable` functions pass, don't add `@Suppress("FunctionName")` (ktlint's rule is off, detekt's `FunctionNaming` checks the rest) |
| FunctionSignature on a `@Composable` line under 140 columns | ktlint counts `@Composable ` too: one parameter per line (`--fix` does it). A comment beside an annotation silences the rule, which hid ~40 of these |
| `ComposableLambdaParameterNaming` | custom secondary slots must not be `@Composable () -> Unit` unless named `content`; pass data/vectors (`iconVector: ImageVector? = null`) instead |
| `LabeledExpression` | avoid labeled `return@SideEffect` or `break@loop`; use normal `if (x != null) { ... }` checks |
| Android Lint `UseKtx` | use `bitmap.scale(w, h)` (`androidx.core.graphics.scale`) instead of `Bitmap.createScaledBitmap`, `uri.toFile()`, and `getSystemService<T>()` |
| ComposeUnstableCollections | no `List` params on composables: wrap in an `@Immutable data class` (see `ChangelogNotes`) — kotlinx-collections-immutable isn't a dependency |
| Compose mutable params | don't pass `MutableStateFlow`/`MutableState`; pass the owner (`AppContainer`) or a read-only `StateFlow` + callback |

Shapes from the video player (2026-11-28):

| Finding | Write |
| --- | --- |
| Lint `LogConditional` on `Log.i`/`Log.d` | `Log.w` for things worth logging in release, or guard with `BuildConfig.DEBUG` |
| Lint `UsableSpace` | `StorageManager.getAllocatableBytes` |
| Lint `SyntheticAccessor` (private top-level fun / companion val used from a nested class or object) | make it `internal` |
| detekt `MissingUseCall` on `MediaMetadataRetriever` | it is `AutoCloseable` only from API 29: `try/finally { release() }` + `@Suppress` with that reason (minSdk 26) |
| `NamedArguments` on Compose `Text`/`Icon` with > 3 args | name the first one: `Text(text = …)`, `Icon(imageVector = …)` |
| Regex with `}` | escape it (`\}`): Android's ICU regex throws on a bare `}` the host JVM accepts, so unit tests pass and the device crashes |

More shapes that bit the AI feature (2026-11-20, ~300 findings on first run):

| Finding | Write |
| --- | --- |
| `ComposableLambdaParameterNaming` (**Android Lint**, not detekt) | a composable with one `@Composable () -> Unit` param must call it `content` |
| "emitting content from one source at top level" | a composable that emits several siblings wraps them in one `Column`/`Row` |
| "nests content emitters more deeply than the threshold" | extract the inner `Row { Icon; Column { Text… } }` into a private composable |
| "has a modifier parameter but it doesn't have a default value" / "doesn't have a modifier parameter" | public composables take `modifier: Modifier = Modifier`; private ones may skip it |
| "Lambda parameters … referenced directly inside of restarting effects" | `val save by rememberUpdatedState(onSave)` and call `save()` inside `LaunchedEffect` |
| `DocumentationOverPrivateFunction` on a private composable | `//` comment, not `/** */` — also on private top-level funs in legacy files |
| `BooleanPropertyNaming` on **enum constructor params** | `enum class Kind(val isRetryable: Boolean, val hasSettingsFix: Boolean)` |
| `FunctionNameMinLength` (3) | `AiFailure.from(…)`, not `of(…)` |
| `--fix` leaves "Unexpected indentation" on a call nested as a named argument (`media = X(`…) or a reflowed `?.` chain | the CLI's wrapping and indentation fixes fight each other there: move the inner call / chain into a local `val` on one line (frequency work, 2026-12-12) |
| A data class property named `field` with a custom getter on another property (`get() = field.isNotEmpty()`) | `field` in a getter is the backing-field keyword ("Property must be initialized"): name the property something else |
| `ElseCaseInsteadOfExhaustiveWhen` on `when (json: JsonElement?)` | list the rest: `is JsonArray, null -> …` |
| `OutdatedDocumentation` | a class KDoc with `@property` tags must also `@param` its plain constructor params |
| `InstanceOfCheckForException` | separate `catch (e: AiException)` / `catch (e: IOException)` blocks, not `e is X` inside one |
| `NullableToStringCall` | `"${e.message.orEmpty()}"` in templates and logs |
| `LabeledExpression` (`return@runBlocking`) | build the response in a `val`, fill it in an `if`, return it last |
| `ReplaceSafeCallChainWithRun` / `ChainMethodContinuation` on `a?.b?.c().d()` | split into locals: `val msg = err?.message.orEmpty()` then `msg.substringAfter(…)` |
| `CascadingCallWrapping` vs `ChainMethodContinuation` on `}.toList()` after a multi-line lambda | they contradict: assign the chain to a `val`, call `.toList()` on the next statement |
| `TooManyFunctions` on an object (11) | inline one-line helpers (`(x as? JsonPrimitive)?.booleanOrNull`) or split the object (`AiWire` / `AiStream`) |
| `NestedScopeFunctions` with `x?.let { … y?.let(run) }` | `val shown = x; if (shown != null) …` and `if (config != null) run(config)` |

Autocorrect sometimes produces shapes another rule rejects (an expression body re-indented at the
wrong depth, `}.orEmpty()` after a wrapped `?.let`): the CLI's second pass lists them; fix by hand
with the table above (usually: block body with a local `val`). Shell gotcha: in zsh a variable like
`ADB="adb -s X"` or a list of files in `$F` is not word-split; use a function or `$(cat list)`.

Tests: same rules (names in backticks are allowed). Expression bodies with `runTest { checkAll(...) }`
hit the contradiction above — use block bodies: `fun \`name\`() { runTest { … } }`.

## Version-staleness checks are off

`GradleDependency`, `AndroidGradlePluginVersion` and `NewerVersionAvailable` ("a newer version of X
is available") are disabled in `app/build.gradle.kts`: their answer changes with the date and the
machine, and CI broke on 2026-11-20 when Gradle 8.14.8 was published. Update dependencies as a task
of its own, not because Lint noticed a release.

## Checklist before running the gate

1. New logic in new files where possible; legacy diffs minimal (no re-indent, no import churn).
2. Every Boolean `is/has`, every same-type call named, every public thing documented.
3. Lines ≤ 140; lambdas on long lines multi-line; no multi-line single-expression bodies without
   the suppression or a local `val`.
4. `tools/detekt.sh --fix --changed` first, hand-fix the rest, then step 3 and step 4 of the loop
   once each. For legacy resurfacing, prefer reverting the legacy edit to a smaller one over fixing
   its whole body.
