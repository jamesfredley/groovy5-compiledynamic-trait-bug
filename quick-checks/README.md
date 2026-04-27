# Groovy 5 claim audit for apache/grails-core PR #15557

This directory contains a series of standalone Groovy-only checks that probe
each Groovy 5 workaround claim in [apache/grails-core PR #15557](https://github.com/apache/grails-core/pull/15557).
Each check is the smallest faithful test for the failure mode the PR's commit
message or inline comment describes.

## How to run

Default: Groovy 5.0.6-SNAPSHOT, indy=true, Java 21.

```bash
./gradlew run -PcheckClass=<CheckName>
./gradlew run -PcheckClass=<CheckName> -PgroovyVersion=4.0.31
./gradlew run -PcheckClass=<CheckName> -PgroovyVersion=5.0.5
./gradlew run -PcheckClass=<CheckName> -Pindy=false
```

Use `--rerun-tasks` to force re-execution after switching versions/flags.

## Findings

| # | Check class | PR claim | Reproduced? | Verdict |
|---|---|---|---|---|
| 1 | `BytecodeCheck` | `@CompileStatic` `x instanceof Y` compiles to `checkcast` instead of `instanceof`, throwing `ClassCastException` for the false case (a6e9881ad5) | **NO** | Diagnosis is **wrong**. `javap` shows Groovy 5 emits `instanceof` bytecode correctly on 5.0.5 and 5.0.6-SNAPSHOT. The workaround "fixed" 21 GORM tests for some other reason. |
| 2 | `ConfigObjectCheck` | ConfigObject iteration triggers dynamic property creation that recurses infinitely under Groovy 5 (NavigableMap inline comment, edb40f2628) | **NO** | Identical behaviour on Groovy 4.0.31 and Groovy 5.0.6-SNAPSHOT for keySet iteration, deep recursive iteration, deep convert to LinkedHashMap, and merge of two ConfigObjects. No StackOverflowError, no infinite recursion, no behaviour difference observed. |
| 3 | `Slf4jCheck` | `@Slf4j` + `LogASTTransformation` triggers `VariableScopeVisitor` NPE during canonicalisation under Groovy 5 (LoggingTransformer.java inline comment, 4a2715973e) | **NO** | All three forms (`@Slf4j` + `@CompileStatic`, dynamic, with closure body) compile and run cleanly on Groovy 5.0.6-SNAPSHOT. No NPE. |
| 4 | `InterfaceDefaultsCheck` | Interface compiled with `$getCallSiteArray()` causes `IncompatibleClassChangeError` at runtime, only when consumer is compiled with `-PgrailsIndy=false` (b8ee60d460) | **YES** | Reproduces exactly under Groovy 5.0.6-SNAPSHOT + indy=false: `IncompatibleClassChangeError: Method 'CallSite[] IConfig.$getCallSiteArray()' must be InterfaceMethodref constant`. Same code on Groovy 4.0.31 + indy=false runs cleanly. Real regression. |
| 5 | `TraitStaticFieldsCheck` | `@CompileStatic` trait with static fields generates invalid bytecode for the `Trait$Helper` static setters under indy=false (GROOVY-11907 incomplete, 0804a4fc73) | **YES** | Reproduces exactly under Groovy 5.0.6-SNAPSHOT + indy=false: `VerifyError: get long/double overflows locals` on first instance method invocation. Same code on Groovy 4.0.31 + indy=false runs cleanly. Real regression. |
| 6 | (parent project, root reproducer) | `@Delegate` field on a trait silently returns null under Groovy 5 (a0ee062e89, original commit message) | **NO (and yes for a different reason)** | The `@Delegate`-on-trait specific claim does not reproduce - the field is non-null on Groovy 5. The actual underlying bug is that under `@CompileStatic`, calling `render(Map<String,Object>)` against a multi-overload interface reference silently no-ops. See the parent project's README. |

## Recommendation for the PR

The three "**NO**" rows (instanceof, ConfigObject, @Slf4j) are workarounds applied
based on diagnoses that this audit cannot reproduce. They may still be needed
for some other reason (the related Grails tests do fail without them, but the
mechanism is not what the commit message claims).

The two "**YES**" rows (interface defaults + indy=false, @CompileStatic trait
static fields + indy=false) are confirmed real regressions and the workarounds
are justified.

Row 6 is corrected in the parent project's README and in PR #15557 itself.

## Source layout

```
src/main/groovy/
├── BytecodeCheck.groovy          # @CompileStatic instanceof bytecode
├── ConfigObjectCheck.groovy      # ConfigSlurper / ConfigObject behaviour
├── Slf4jCheck.groovy             # @Slf4j + @CompileStatic
├── InterfaceDefaultsCheck.groovy # interface default methods + indy=false
└── TraitStaticFieldsCheck.groovy # @CompileStatic trait static fields + indy=false
```

## Versions tracked from the Grails PR

| Component | Version |
|---|---|
| Java | 21 |
| Gradle | 9.4.1 |
| Groovy | 5.0.6-SNAPSHOT (default), override with `-PgroovyVersion=...` |
| indy | `true` (default), `false` via `-Pindy=false` |

## License

Apache License 2.0.
