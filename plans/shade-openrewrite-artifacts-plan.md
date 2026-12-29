# Implementation Plan: Shade OpenRewrite Artifacts into the Module

## 1. Goal

Package the classes from every resolved `org.openrewrite` artifact used by
`codebase-graph-builder` inside the module's own JAR, including
`org.openrewrite` artifacts reached transitively through other OpenRewrite
artifacts. Generate a consumer-facing POM with no `org.openrewrite`
dependencies, while retaining or promoting the non-OpenRewrite dependencies
needed at runtime and not already supplied by RefactorFirst.

This plan uses `maven-shade-plugin` for both archive assembly and dependency
reduction. Unlike the dependency-plugin alternative, it does not unpack
third-party classes directly into the compiler output directory; the shaded
module JAR is the deliverable containing those classes.

## 2. Current State

- `codebase-graph-builder/pom.xml` imports `rewrite-bom` and declares multiple
  OpenRewrite parser artifacts. The working tree may contain edits to this
  POM; preserve them when implementing this plan.
- There is a commented-out dependency-plugin sketch in the module POM, but no
  module-level shade execution or reduced-POM setup.
- The CLI already uses `maven-shade-plugin` and carries a
  `Multi-Release: true` manifest entry for Java 25 classes. The module shade
  configuration must independently preserve the MR-JAR contract.
- `maven-shade-plugin` resolves the project's complete dependency graph, so
  artifact selection must match the exact `org.openrewrite` group across both
  direct and transitive resolved dependencies.

## 3. Design

### 3.1 Shade every resolved OpenRewrite artifact

Add a module-level `maven-shade-plugin` execution bound to `package`. Configure
its artifact selection by exact group ID `org.openrewrite`, covering all
resolved direct and transitive artifacts in the effective compile/runtime
graph. Do not maintain a list of current artifact IDs: new OpenRewrite
artifacts introduced by the BOM or nested dependencies must be included
automatically.

Shade their classes into the `codebase-graph-builder` JAR. Avoid package
relocation unless a separate compatibility requirement demands it: relocation
can break reflection, service registration, serialized type names, and the
Java 25 factory's direct references. Use filters to exclude signature files
that are invalid after repackaging. Preserve the module's own classes, service
metadata needed by OpenRewrite, and `META-INF/versions/25/**`.

Use service-resource merging (for example, Shade's
`ServicesResourceTransformer`) where dependency service descriptors need
combining. Inspect duplicate classes/resources and fail or explicitly resolve
unexpected collisions; do not silently select arbitrary dependency contents.

### 3.2 Produce a reduced consumer-facing POM

Enable Shade's dependency-reduced POM generation and wire the generated POM
into install/deploy. Configure dependency promotion so that dependencies
needed by removed/shaded OpenRewrite artifacts are retained as external
dependencies where appropriate.

The generated POM must satisfy these rules:

1. No direct or transitive `org.openrewrite` artifact is exposed to consumers.
2. Every non-OpenRewrite dependency required by the embedded OpenRewrite
   classes and not already supplied by RefactorFirst is retained/promoted once.
3. Existing RefactorFirst dependencies are not duplicated, and their effective
   versions are not unintentionally changed.
4. Unrelated dependencies and project metadata are preserved.

Do not assume Shade's default reduced-POM behavior exactly matches these
rules. In the baseline phase, compare the effective dependency graph and
generated POM, then configure `promoteTransitiveDependencies`, scopes,
exclusions, and dependency management as required. If Shade cannot express
the required set difference without damaging the POM, add a narrowly scoped
POM verification/transformation step or stop and reassess the design rather
than publishing an incorrect POM.

### 3.3 Keep compile-time and multi-release behavior

Keep the module's OpenRewrite dependencies in its build model as needed for
compilation and tests; dependency reduction applies to the packaged
consumer-facing artifact, not to source compilation. Preserve:

- the module JAR's `Multi-Release: true` manifest entry;
- `META-INF/versions/25` classes from `codebase-graph-builder`;
- correct archive/service metadata after shading;
- the existing Java 17/21 compatibility and Java 25 parser behavior.

Inspect whether the OpenRewrite dependencies themselves contain
multi-release entries. If so, verify the Shade version retains their
versioned paths and that the resulting manifest advertises the multi-release
archive.

## 4. Implementation Phases

### Phase 1 — Baseline and resolved artifact inventory

- Capture the effective POM and compile/runtime `dependency:tree` for
  `codebase-graph-builder`, including verbose conflict information.
- Recursively enumerate every OpenRewrite artifact and the non-OpenRewrite
  dependencies below it.
- Compare those external dependencies with RefactorFirst's already-published
  runtime dependency set.
- Confirm exactly which generated POM is installed/deployed today and how
  Shade's reduced POM participates in that lifecycle.
- Record representative class paths, service descriptors, MR-JAR entries,
  and class collisions before changing packaging.

### Phase 2 — Red tests / packaging contract

Add focused integration checks that fail before the shade configuration:

- the packaged JAR contains classes from every direct OpenRewrite artifact
  and a nested transitive OpenRewrite artifact;
- all recursively resolved OpenRewrite artifacts are included, based on the
  Maven dependency graph and JAR contents;
- no `org.openrewrite` dependency appears in the installed consumer-facing
  POM or its resolved dependency graph;
- non-OpenRewrite runtime dependencies needed by embedded classes and not
  already supplied by RefactorFirst are present exactly once at the expected
  effective versions/scopes;
- service descriptors and relevant resources remain usable;
- `Multi-Release: true` and Java 25 versioned classes remain in the artifact;
- a consumer resolves and runs against the installed module without
  OpenRewrite artifacts on its dependency graph;
- unrelated dependencies and Java 17/21/25 behavior remain unchanged.

Use Given-When-Then test names/structure consistent with repository test
conventions. Test the generated reduced POM and the actual installed POM, not
only the plugin's intermediate output.

### Phase 3 — Configure shading and POM reduction

- Add and pin the Shade plugin version following the repository's Maven
  plugin-version conventions.
- Configure exact-group artifact selection for `org.openrewrite`, service
  resource handling, signature exclusions, dependency reduction, dependency
  promotion, and the MR-JAR manifest.
- Keep compile/test dependencies available in the module build model while
  ensuring the installed/deployed POM is the reduced consumer-facing POM.
- Resolve any dependency version mediation using existing root/module
  dependency-management conventions rather than hard-coding conflicting
  versions in generated output.

### Phase 4 — Verify package, install, and downstream behavior

Run module tests and packaging/integration checks, then `mvn
spotless:check` and the relevant reactor build. Inspect the shaded JAR, Shade
reduced POM, installed POM, and downstream consumer dependency tree. Confirm
that package contents include the recursive OpenRewrite class set and that
consumers do not resolve OpenRewrite artifacts but still resolve every
required external runtime dependency.

## 5. Risks and Mitigations

- **Reduced-POM dependency promotion may not match the needed set exactly.**
  Verify it against a recursively computed dependency graph and a downstream
  consumer; do not rely on a successful package alone.
- **Shade collisions and merged metadata.** Detect duplicate classes and
  review services/resources. Apply only explicit transformers and exclusions.
- **MR-JAR breakage.** Preserve versioned paths and the manifest; test the
  packaged JAR on the supported runtime matrix.
- **Binary/API coupling.** Check for exposed OpenRewrite types in public
  signatures, reflection, and service loading. Embedding classes does not make
  incompatible public APIs or classloader assumptions disappear.
- **Duplicate OpenRewrite classes in downstream applications.** The library
  embeds OpenRewrite classes under their original names. Verify the supported
  consumer topology and document the classpath ownership expectation; avoid
  relocation unless compatibility analysis and tests support it.
- **Reproducibility.** Keep artifact selection group-based and recursive, and
  test after BOM updates so newly nested OpenRewrite artifacts cannot be
  omitted.

## 6. Completion Criteria

The installed/deployed module JAR includes all classes from every resolved
OpenRewrite artifact, including recursively nested OpenRewrite dependencies.
Its consumer-facing POM and downstream dependency graph contain no
`org.openrewrite` artifacts and do contain all missing non-OpenRewrite
runtime dependencies. Service metadata, the Java 25 multi-release behavior,
and unrelated RefactorFirst dependency resolution remain valid.