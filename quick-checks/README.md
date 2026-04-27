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

## Audit results

Each check was run against Groovy 4.0.31, 5.0.5, and 5.0.6-SNAPSHOT, with both
indy=true and indy=false where the original claim mentioned indy. For each
"NO" verdict I also reverted the workaround in the actual grails-core branch
and ran the related tests to confirm whether the workaround is still needed.

| Check | Original PR claim | Reproduces? | Verified PR action |
|---|---|---|---|
| `BytecodeCheck` | `@CompileStatic` `x instanceof Y` compiles to `checkcast Y` | **NO** (bytecode shows `instanceof`) | See `SmartCastCheck` for the actual bug |
| `SmartCastCheck` | (refined claim) `@CompileStatic` incorrect smart-cast in else branch of `if (cond && !(x instanceof Y))` | **YES** | PersistentEntityCodec workaround **restored** with corrected diagnosis. Hibernate `instanceof InnerClassNode` workaround was unnecessary -> removed. BSON `resolvePropertyType` walker was unnecessary -> removed. |
| `ConfigObjectCheck` | ConfigObject iteration triggers infinite recursion under Groovy 5 | **NO** (identical 4 vs 5) | The StackOverflowError in ConfigMapSpec is real but the merge entry point is not the culprit. Root cause is `[]` operator in `resolveConfigMapValue` mutating the ConfigObject by creating empty entries on missing-key reads (`spring`, `config`, `activate`, `on-profile`), which then re-feed the merge iteration and recurse back into the same Spring-profile probe. **NavigableMap.merge / convertConfigObjectToMap shim removed**. **GroovyConfigPropertySourceLoader.toRegularMap shim removed**. Replaced with a one-line `containsKey + get` change in `resolveConfigMapValue` plus a small `readWithoutCreating` helper for the 4 direct reads in the same method. |
| `Slf4jCheck` | `@Slf4j` + `LogASTTransformation` triggers `VariableScopeVisitor` NPE | **NO** (compiles cleanly) | LoggingTransformer.java change was just a comment update - the actual code (manual SLF4J field injection) has been there since Grails 2.0. **Comment restored to its pre-Groovy-5 wording.** |
| `InterfaceDefaultsCheck` | Interface with default methods + `$getCallSiteArray()` -> `IncompatibleClassChangeError` under indy=false | **YES** | ContainerGebConfiguration interface->trait conversion **kept**. Real Groovy 5 regression. |
| `TraitStaticFieldsCheck` | `@CompileStatic` trait + static fields -> `Trait$Helper` invalid bytecode under indy=false | **YES** | ContainerSupport `@CompileDynamic` workaround **kept**. Real Groovy 5 regression and a true GROOVY-11907 follow-up. |
| (parent project) | `@Delegate` field on a trait silently returns null under Groovy 5 | **NO (and yes for a different reason)** | `@Delegate`-on-trait specific claim does not reproduce. Actual underlying bug is at the call site: under `@CompileStatic`, calling `render(Map<String,Object>)` against a multi-overload interface reference silently no-ops. Trait -> abstract class conversion (a0ee062e89) **reverted**. Typed positional `templateRenderer.render(Resource, File, Map, boolean)` shape in `GenerateControllerCommand` **kept** (the only call shape that survives Groovy 5 in the reproducer). |

There is also a separate Groovy 5 VariableScopeVisitor NPE that surfaces during canonicalisation of certain Grails AST transformation outputs (e.g.
`DataServiceRoutingProductDataService` in `grails-datamapping-tck`). It does
not reproduce in `Slf4jCheck` because the simple `@Slf4j` use case does not
trigger it. The four try/catch guards in `GrailsASTUtils`, `AstUtils`,
`AbstractMethodDecoratingTransformation`, and the related ClosureExpression
non-null-VariableScope guard **are kept** - reverting any of them locally
breaks `:grails-datamapping-tck:compileGroovy` with
`BUG! exception in phase 'canonicalization' ... unexpected NullPointerException`.
This is upstream-fileable as a separate Groovy 5 issue but is not what
`@Slf4j` does.

## Net effect on PR #15557

Workaround inventory before the audit -> after:

- `GrailsApplicationCommand` trait -> abstract class conversion: **removed**
- `BsonPersistentEntityCodec.resolvePropertyType` hierarchy walker: **removed**
- `HibernateEntityTransformation` `instanceof InnerClassNode` swap: **removed**
- `PersistentEntityCodec` ManyToMany swap: **kept** (smart-cast bug, real)
- `NavigableMap.convertConfigObjectToMap` deep/lazy shim: **removed**, replaced with one-line targeted fix in `resolveConfigMapValue`
- `GroovyConfigPropertySourceLoader.toRegularMap` shim: **removed**
- `LoggingTransformer` "Groovy 5 manual injection" comment: **restored** to the pre-Groovy-5 wording (the code was always like that)
- VariableScopeVisitor try/catch guards (4 sites) and ClosureExpression non-null-scope guard: **kept** (real Groovy 5 NPE in canonicalisation)
- `ContainerGebConfiguration` interface -> trait: **kept** (real indy=false regression)
- `ContainerSupport` `@CompileDynamic`: **kept** (real GROOVY-11907 follow-up)
- All other "Groovy 5" comments updated to reflect what the audit actually verified

The remaining workarounds are the minimal acceptable set for Groovy 5.0.6-SNAPSHOT.
Each one has either:

- A standalone reproducer in this repo, or
- A specific failing-without-the-workaround test in grails-core, with the
  exact test name and failure mode captured in the inline code comment.

## Source layout

```
src/main/groovy/
├── BytecodeCheck.groovy          # @CompileStatic instanceof bytecode (NOT REPRODUCED)
├── SmartCastCheck.groovy         # @CompileStatic incorrect smart-cast in else of `&& !(x instanceof Y)` (REPRODUCED)
├── ConfigObjectCheck.groovy      # ConfigSlurper / ConfigObject behaviour (claim NOT REPRODUCED, real recursion has different root cause)
├── Slf4jCheck.groovy             # @Slf4j + @CompileStatic (NOT REPRODUCED)
├── InterfaceDefaultsCheck.groovy # interface default methods + indy=false (REPRODUCED)
└── TraitStaticFieldsCheck.groovy # @CompileStatic trait static fields + indy=false (REPRODUCED)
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
