# groovy5-compiledynamic-trait-bug

Minimal Groovy-only reproducer extracted from
[apache/grails-core#15557](https://github.com/apache/grails-core/pull/15557)
(the Grails 8 / Groovy 5 / Spring Boot 4 migration PR).

## TL;DR

Under Groovy 5 / Groovy 6 with `@CompileStatic`, calling an overloaded
`render(Map)` on an interface-typed reference silently no-ops. No exception,
no warning, no log - the method just is not entered. The same code works
fine on Groovy 4.

It is **not** about traits, **not** about `@Delegate`, and **not** about
`@CompileDynamic`. It is about how Groovy 5/6's static compiler resolves the
`render(Map<String,Object>)` overload through an interface reference at the
call site.

| Groovy version | Cases A, B, C (`render(Map)` paths) | Case D (typed positional) |
|---|---|---|
| 4.0.31 | PASS | PASS |
| 5.0.5, 5.0.6-SNAPSHOT | **silent no-op** | PASS |
| 6.0.0-SNAPSHOT | **silent no-op** (same shape, same outcome) | PASS |

The same project surfaces the bug for both Grails PRs:

- [apache/grails-core#15557](https://github.com/apache/grails-core/pull/15557) (Groovy 5)
- [apache/grails-core#15558](https://github.com/apache/grails-core/pull/15558) (Groovy 6 canary)

## Background: the path from misdiagnosis to actual root cause

### What the original Grails commit message said

The first Grails commit
[`a0ee062e89`](https://github.com/apache/grails-core/commit/a0ee062e89)
("convert `GrailsApplicationCommand` from trait to abstract class") described
the failure as:

> "`@Delegate` field on a trait silently returns null because Groovy 5's
> `DelegateASTTransformation` emits direct field-access instead of
> trait-helper-method access"

Paul King ([@paulk-asert](https://github.com/paulk-asert)) correctly pointed
out he could not reproduce that exact claim with a faithful trait + `@Delegate`
sample on either Groovy 4.0.27 or Groovy 5.0.5
([comment](https://github.com/apache/grails-core/pull/15557#issuecomment-4326453660))
and asked for help producing a reproducer that actually fails. The bytecode
he inspected (`getfield` on the trait-copied field) is in fact what Groovy
emits on both versions and the field is correctly initialised on both.

He was right. The trait + `@Delegate` field is **not** what is broken.

### What the second Grails commit message said

The follow-up commit
[`0270152be9`](https://github.com/apache/grails-core/commit/0270152be9)
("Resolve `render(Map)` statically in `TemplateRendererImpl` for Groovy 5")
revised the diagnosis:

> The `render(Map)` impl method was annotated `@CompileDynamic`, so its body
> [...] was left to Groovy's MOP. Under Groovy 5's invokedynamic runtime,
> that dynamic dispatch picks up the wrong callsite through the `@Delegate`
> chain and silently no-ops.

That is closer but still misses the mark - this reproducer shows the silent
no-op happens with **no `@CompileDynamic` anywhere**, with the impl body
fully statically typed.

### What is actually happening (this reproducer's evidence)

Run on Groovy 5.0.6-SNAPSHOT, four call sites are tested back-to-back, all
pointing at the same `TemplateRendererImpl` instance which is **not** null:

| # | Call site (from `@CompileStatic` class) | Groovy 4.0.31 | Groovy 5.0.6-SNAPSHOT |
|---|------------------------------------------|---------------|------------------------|
| A | `render(template: ..., destination: ..., model: ..., overwrite: ...)` via `@Delegate` forwarder | PASS | **silent no-op** |
| B | `templateRenderer.render(template: ..., destination: ..., model: ..., overwrite: ...)` directly on the interface-typed field | PASS | **silent no-op** |
| C | `render([template: ..., destination: ..., ...] as Map<String, Object>)` explicit Map literal via `@Delegate` forwarder | PASS | **silent no-op** |
| D | `render(File, File, Map, boolean)` typed overload via `@Delegate` forwarder | PASS | PASS |

The only call shape that survives Groovy 5 is the typed overload (D). All
three forms that resolve to `render(Map<String,Object>)` silently no-op,
**including the call made directly on the field with no `@Delegate` involved**
(B). So the `@Delegate` AST transform is not the trigger. The trait is not
the trigger. `@CompileDynamic` is not the trigger. The trigger is whatever
happens when Groovy 5's `@CompileStatic` resolves
`render(Map<String,Object>)` against the multi-overload `TemplateRenderer`
interface.

## Moving parts

- `TemplateRenderer` - interface with two overloads: `render(Map<String,Object>)`
  and `render(File, File, Map, boolean)`, plus two helper methods.
- `TemplateRendererImpl` - `@CompileStatic` impl with statically-typed bodies
  for both overloads.
- `BaseCommand` - trait with `@Delegate TemplateRenderer templateRenderer`.
  Kept as a trait to mirror the original Grails shape, but the failure
  reproduces equally with an abstract class.
- `GenerateCommand` - `@CompileStatic` class implementing the trait. Runs
  the four call sites A/B/C/D back to back.
- `Main` - driver. Exits 0 only if all four destination files were written.

## Layout

```
src/main/groovy/
├── BaseCommand.groovy           # trait with @Delegate TemplateRenderer
├── GenerateCommand.groovy       # @CompileStatic class with cases A/B/C/D
├── Main.groovy                  # driver - exit 0 on all-PASS, 1 otherwise
├── TemplateRenderer.groovy      # interface, 2 render overloads + 2 helpers
└── TemplateRendererImpl.groovy  # @CompileStatic impl, both bodies static
```

## Run

Defaults to Groovy 5.0.6-SNAPSHOT (Apache snapshots repo) on Java 21:

```bash
./gradlew run
```

To pin a specific version:

```bash
./gradlew run -PgroovyVersion=4.0.31
./gradlew run -PgroovyVersion=4.0.32-SNAPSHOT
./gradlew run -PgroovyVersion=5.0.5
./gradlew run -PgroovyVersion=5.0.6-SNAPSHOT
```

Use `--rerun-tasks` to force re-execution after switching versions.

## Expected output

### Groovy 4.0.31 - all four cases PASS

```
Groovy runtime: 4.0.31
Java runtime:   21.0.11

[GenerateCommand.handle()] templateRenderer = TemplateRendererImpl@...

[A] named-arg via @Delegate forwarder: render(template:..., destination:...)
  [TemplateRendererImpl.render(File,File,Map,boolean)] ENTERED
  [TemplateRendererImpl.render(File,File,Map,boolean)] WROTE .../A.groovy
[A] file exists? true

[B] named-arg directly on field: templateRenderer.render(template:..., destination:...)
  [TemplateRendererImpl.render(File,File,Map,boolean)] ENTERED
  [TemplateRendererImpl.render(File,File,Map,boolean)] WROTE .../B.groovy
[B] file exists? true

[C] explicit Map literal via @Delegate forwarder: render([template:..., destination:...])
  [TemplateRendererImpl.render(File,File,Map,boolean)] ENTERED
  [TemplateRendererImpl.render(File,File,Map,boolean)] WROTE .../C.groovy
[C] file exists? true

[D] typed overload via @Delegate forwarder: render(File,File,Map,boolean)
  [TemplateRendererImpl.render(File,File,Map,boolean)] ENTERED
  [TemplateRendererImpl.render(File,File,Map,boolean)] WROTE .../D.groovy
[D] file exists? true

==== summary ====
  [A] PASS .../A.groovy
  [B] PASS .../B.groovy
  [C] PASS .../C.groovy
  [D] PASS .../D.groovy
```

### Groovy 5.0.6-SNAPSHOT - A, B, C silently no-op; D passes

```
Groovy runtime: 5.0.6-SNAPSHOT
Java runtime:   21.0.11

[GenerateCommand.handle()] templateRenderer = TemplateRendererImpl@...

[A] named-arg via @Delegate forwarder: render(template:..., destination:...)
[A] file exists? false
[B] named-arg directly on field: templateRenderer.render(template:..., destination:...)
[B] file exists? false
[C] explicit Map literal via @Delegate forwarder: render([template:..., destination:...])
[C] file exists? false
[D] typed overload via @Delegate forwarder: render(File,File,Map,boolean)
  [TemplateRendererImpl.render(File,File,Map,boolean)] ENTERED
  [TemplateRendererImpl.render(File,File,Map,boolean)] WROTE .../D.groovy
[D] file exists? true

==== summary ====
  [A] FAIL .../A.groovy
  [B] FAIL .../B.groovy
  [C] FAIL .../C.groovy
  [D] PASS .../D.groovy
```

Note: the field is **not** null (it prints as `TemplateRendererImpl@...`).
Cases A, B, C all enter the call site but **never reach
`TemplateRendererImpl.render(Map)` or `TemplateRendererImpl.render(File,File,Map,boolean)`**
under Groovy 5. There is no exception, no warning, and no log entry.

## What is *not* the trigger (verified locally)

Each of the following can be removed independently and the silent no-op
on Groovy 5 still reproduces:

- `@CompileDynamic` on the interface method (removed)
- `@CompileDynamic` on the impl method (removed)
- `trait BaseCommand` -> swapping to `abstract class BaseCommand` does not fix it
- `@Delegate` on the trait/class field -> Case B calls the field directly
  with the same failure
- The intermediate `@Delegate` forwarder method on `GenerateCommand` ->
  Case B bypasses it

What does still fix it:

- Calling `render(File, File, Map, boolean)` with explicit positional
  arguments (Case D)

That matches the two Grails workarounds already merged in PR #15557:

1. [`a0ee062e89`](https://github.com/apache/grails-core/commit/a0ee062e89) -
   trait -> abstract class on `GrailsApplicationCommand`. By itself this is
   *not* sufficient (this reproducer shows abstract class still fails on
   Groovy 5), but it is harmless and was kept.
2. [`0270152be9`](https://github.com/apache/grails-core/commit/0270152be9) -
   make `TemplateRendererImpl.render(Map)` body explicitly call
   `render(Resource, File, Map, boolean)` (the typed overload) at the *one*
   place inside Grails that previously routed through the `Map` form. This
   is what actually keeps grails-scaffolding green on Groovy 5: every call
   site that used to land on `render(Map)` is now rewritten to land on the
   typed overload (Case D shape) instead.

## Versions tracked from the Grails PR

| Component   | Version              |
|-------------|----------------------|
| Java        | 21                   |
| Gradle      | 9.4.1                |
| Groovy      | 5.0.6-SNAPSHOT (default) - override with `-PgroovyVersion=...` |

## License

Apache License 2.0.
