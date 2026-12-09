---
name: typescript-maven-plugin
description: >-
  Explains how to use and configure the typescript-maven-plugin
  (de.eitco.cicd:typescript-maven-plugin) in a project, the counterpart to the
  author skill maven-plugin-authoring. Use when TypeScript is compiled via Maven,
  the plugin is added to a pom.xml, the npm packaging or its build lifecycle is
  used, npm or tgz dependencies are declared, compileOptions/tsconfig.json are
  set (including the additionalOptions escape hatch), the node/npm version or
  npm registry is configured, source directories or goals/parameters are chosen,
  or a TypeScript build error is investigated. Covers activation (packaging=npm,
  extensions=true), the npm lifecycle phase-to-goal mapping, all goals,
  dependency types, compilerOptions and tsconfig generation, and the configuration
  parameters with property names and defaults.
---

# Using the typescript-maven-plugin

The `typescript-maven-plugin` (`de.eitco.cicd:typescript-maven-plugin`) provides a
complete Maven build lifecycle for **transpiling TypeScript and packaging/deploying
it as an npm package**. It builds on the
[`frontend-maven-plugin`](https://github.com/eirslett/frontend-maven-plugin)
(installs node/npm, invokes `npm`/`tsc`), but **follows Maven conventions more
strongly than npm conventions**: it generates the required files (`package.json`,
`tsconfig.json`, `tsconfig.spec.json`) itself from the plugin configuration. It is
intended for builds in which Java and TypeScript sources produce components of the
same version.

This skill describes **using/configuring** the plugin. For **building/extending**
the plugin, see [[maven-plugin-authoring]].

> Complete, generated goal and parameter reference:
> <https://eitco.github.io/typescript-maven-plugin/plugin-info.html>

---

## 1. Activation

Two steps: add the plugin with **`<extensions>true</extensions>`** and set the
project packaging to **`npm`**.

```xml
<project ...>
    <groupId>your.group.id</groupId>
    <artifactId>your-artifact-id</artifactId>
    <version>0.0.1-SNAPSHOT</version>
    <packaging>npm</packaging>          <!-- activates the npm lifecycle -->

    <build>
        <plugins>
            <plugin>
                <groupId>de.eitco.cicd</groupId>
                <artifactId>typescript-maven-plugin</artifactId>
                <version>...</version>
                <extensions>true</extensions>   <!-- REQUIRED: loads lifecycle mapping + tgz ArtifactHandler -->
            </plugin>
        </plugins>
    </build>
</project>
```

`<extensions>true</extensions>` is mandatory – only then does Maven know the
packaging `npm` and the artifact type `tgz`.

---

## 2. The `npm` build lifecycle

With packaging `npm`, the standard phases are bound as follows (source:
`META-INF/plexus/components.xml`):

| Phase | Goal(s) | Effect |
|-------|---------|--------|
| `initialize` | `typescript:generate-project` | Generates `package.json`, `tsconfig.json`, `tsconfig.spec.json` and a second, slim `package.json` in the distribution directory (`target/dist`). |
| `generate-sources` | `typescript:install-node-and-package-manager`, `typescript:npm-install` | Installs node and the package manager (npm or pnpm) by delegating to the `install-node-and-npm` / `install-node-and-pnpm` goal of the frontend-maven-plugin, then runs `npm install` (dependencies only – **not** like `mvn install`). |
| `compile` | `typescript:compile` | `npm run compile` → invokes `tsc`; compiles `src/main/ts` and `target/generated-sources/main/ts`. |
| `package` | `typescript:package` | `npm pack`; attaches the `.tgz`, `package.json` and the lock file (`package-lock.json` for npm, `pnpm-lock.yaml` for pnpm) as project artifacts. |
| `install` | `maven-install-plugin:install` | Installs the attached artifacts into the local Maven repository. |
| `deploy` | `typescript:deploy`, `maven-deploy-plugin:deploy` | `npm publish` to the npm registry, then deploys the artifacts to the Maven remote repository. |

The resulting artifact has the type/extension **`tgz`** and is not placed on the
Java classpath.

---

## 3. Goals overview

| Goal | Class | Default phase | Purpose |
|------|-------|---------------|---------|
| `generate-project` | `GenerateNpmProjectMojo` | `initialize` | Generate `package.json` + tsconfig files. |
| `install-node-and-package-manager` | `InstallNodeAndPackageManagerMojo` | `generate-sources` | Installs node and npm/pnpm by delegating to the frontend-maven-plugin (see section 7). |
| `npm-install` | `InstallNpmMojo` | `generate-resources` | `npm install` (optionally `--force`, `--legacy-peer-deps`). |
| `compile` | `NpmCompileMojo` | `compile` | `npm run compile` (`tsc`). |
| `package` | `NpmPackageMojo` | `package` | `npm pack` + attach artifacts. |
| `deploy` | `NpmDeployMojo` | `install`\* | `npm publish` (or `pnpm publish`), authenticated with the credentials of the `publishServerId` server from `settings.xml`. |
| `diff-package` | `DiffPackageMojo` | `generate-sources`\* | Advanced: see below. |

\* The `defaultPhase` values come from the Mojo annotations. In the `npm` lifecycle
mapping (section 2), `deploy` is bound to the `deploy` phase; `diff-package` is
**not** part of the mapping and is invoked manually.

### `diff-package` (advanced)
Compares the target configuration derived from the POM with the current
`package.json` in the project root and writes **only the difference** into the file given by
`defaultValues`. This allows manual changes made to `package.json` to be carried
back into a default file that future runs take into account.

---

## 4. Dependencies

There are two ways to declare npm package dependencies.

### 4a. npm dependencies (normal case)
Via the plugin configuration – for third-party packages:

```xml
<configuration>
    <dependencies>
        <dependency>
            <name>@types/node</name>
            <version>18.11.9</version>
            <type>DEV</type>
        </dependency>
    </dependencies>
</configuration>
```

`type` is one of:

| Type | In the delivered artifact? | Meaning |
|------|----------------------------|---------|
| `DEV` | no | Needed only at compile time (e.g. `@types/*`). |
| `BUNDLED` | yes | Included in the delivered package. |
| `PEER` | no (reference only) | Appears as a `peerDependency` in the delivered `package.json`. |

`typescript` itself is automatically added as a `DEV` dependency in the version
configured via `typeScriptVersion`.

**`defaultDependencies` vs. `dependencies`:** `defaultDependencies` is meant for
defaults set in a shared parent POM – individual projects can add their own entries
via `dependencies` without overriding the defaults.

### 4b. Maven dependencies of type `tgz`
Only for packages that were **built with this plugin itself** (a `.tgz` with its
associated `.package` artifact in the Maven repository). Typical case: multi-module /
reactor builds in which npm modules depend on each other.

```xml
<dependencies>
    <dependency>
        <groupId>[group-id]</groupId>
        <artifactId>[artifact-id]</artifactId>
        <version>[version]</version>
        <type>tgz</type>
    </dependency>
</dependencies>
```

When generating `package.json`, the plugin scans (including transitively) for `tgz`
dependencies and adds them pointing to the **resolved local file** (local repository
or `target/` in the reactor), so that npm can build locally. The delivered
`package.json`, however, gets a peer dependency `>=<version>` instead. Such dependencies are always treated
as **peer**.

---

## 5. Compiler options / `tsconfig.json`

`compileOptions` maps the `compilerOptions` of `tsconfig.json` **1:1** (see
`CompilerOptions.java`). Every TypeScript compiler flag is an element of the same
name. Real-world example (from `src/it/simple`):

```xml
<configuration>
    <typeScriptVersion>5.7.3</typeScriptVersion>
    <compileOptions>
        <declaration>true</declaration>
        <module>commonjs</module>
        <esModuleInterop>true</esModuleInterop>
        <target>es5</target>
        <moduleResolution>node</moduleResolution>
        <sourceMap>true</sourceMap>
        <experimentalDecorators>true</experimentalDecorators>
        <noUncheckedSideEffectImports>true</noUncheckedSideEffectImports>
        <lib>
            <lib>es2017</lib>
            <lib>dom</lib>
            <lib>dom.iterable</lib>
        </lib>
    </compileOptions>
</configuration>
```

- List options (e.g. `lib`, `types`, `rootDirs`, `typeRoots`) use repeated elements
  (`<lib><lib>…</lib></lib>`).
- `paths` is a **list of key-value pairs** (`<path>` with `<key>` and `<paths>`),
  **not** a map. Reason: the key (e.g. `@app/*`, `*`, `~/*`) contains characters that
  are invalid in XML element names; as the text value of `<key>` it can be chosen
  freely. The generated `tsconfig.json` still shows the usual object form
  `"paths": { "@app/*": ["src/app/*"] }`.

  ```xml
  <compileOptions>
      <baseUrl>.</baseUrl>
      <paths>
          <path>
              <key>@app/*</key>
              <paths>
                  <path>src/app/*</path>
              </paths>
          </path>
      </paths>
  </compileOptions>
  ```
- **`testCompileOptions`** generates `tsconfig.spec.json`; it **inherits** from
  `tsconfig.json` and only overrides the options given.
- **`angularCompilerOptions`** is written as an `angularCompilerOptions` block into
  `tsconfig.json` (for Angular projects).

### `include`/`exclude` and the NON_EMPTY pitfall
The `include`/`exclude` of the generated tsconfig files do **not** come from
`compileOptions` but from separate parameters (see the table in section 6):

| Parameter | Ends up in | tsconfig field |
|-----------|------------|----------------|
| `sources` | `tsconfig.json` | `include` |
| `sourceExcludes` | `tsconfig.json` | `exclude` |
| `testSources` | `tsconfig.spec.json` | `include` |
| `testSourceExcludes` | `tsconfig.spec.json` | `exclude` |

> **Pitfall:** `TsConfig` **and** `CompilerOptions` are annotated with
> `@JsonInclude(NON_EMPTY)` – **empty arrays are omitted** (no `"exclude": []`, no
> `"types": []`). Because `tsconfig.spec.json` extends `tsconfig.json` via `extends`,
> and TypeScript **inherits** `exclude` (it is only overridden when the child sets its
> own), an empty `testSourceExcludes` causes the spec config to inherit the base's
> `exclude`. If the base sets e.g. `sourceExcludes` = `src/**/*.spec.ts` (to keep
> specs out of the build), the spec config then excludes its own test files. Remedy:
> set `testSourceExcludes` to a **non-empty** value (e.g. `node_modules`) to override
> the inherited `exclude`. A literal `"types": []` (app build without ambient
> `@types`) cannot be generated for the same reason.

### Using the generated tsconfig files directly in Angular
Because the plugin generates `tsconfig.json` (build) and `tsconfig.spec.json` (test)
entirely from the POM, `angular.json` can point directly at them
(`architect.build.options.tsConfig` = `tsconfig.json`,
`architect.test.options.tsConfig` = `tsconfig.spec.json`) – checked-in
`tsconfig.app.json`/`tsconfig.test.json` files are then unnecessary. `include`/
`exclude`/`types` are controlled via `sources`/`sourceExcludes`/`testSources`/
`testSourceExcludes`/`testCompileOptions`.

### `additionalOptions` – escape hatch for (future) options
For compiler options that do **not** (yet) have a dedicated field. A map of
String→String; the string values are parsed into the real JSON type during
serialization (`"true"` → boolean, `"42"` → number, `"[\"es2020\"]"` → array):

```xml
<compileOptions>
    <additionalOptions>
        <someFutureFlag>true</someFutureFlag>
        <someNumericFlag>42</someNumericFlag>
    </additionalOptions>
</compileOptions>
```

> **Do not** use this for options that already have a dedicated field – otherwise the
> key would be written twice into `tsconfig.json`.

---

## 6. Other parameters

All parameters are set in the `<configuration>` block; many can be overridden via
`-D<property>`.

| Parameter | Property | Default | Meaning |
|-----------|----------|---------|---------|
| `projectName` | `typescript.project.name` | `${project.artifactId}` | Package name (npm `name`). |
| `projectVersion` | `typescript.project.version` | `${project.version}` | Package version. |
| `typeScriptVersion` | `typescript.version` | `4.6.2` | Version of the `typescript` DEV dependency. |
| `sources` | – | `src/main/ts/**.ts`, `target/generated-sources/main/ts/**.ts` | Sources to compile → `include` of `tsconfig.json`. |
| `sourceExcludes` | – | empty | → `exclude` of `tsconfig.json` (empty ⇒ omitted). |
| `testSources` | – | `src/test/ts/**.ts`, `target/generated-sources/test/ts/**.ts` | Test sources → `include` of `tsconfig.spec.json`. |
| `testSourceExcludes` | – | empty | → `exclude` of `tsconfig.spec.json`; empty ⇒ omitted ⇒ `exclude` is inherited from `tsconfig.json` (see the NON_EMPTY pitfall in section 5). |
| `distributionDirectory` | – | `${project.build.directory}/dist` | Output/packaging directory. |
| `typescriptEntryPoint` | – | `import` | Entry-point file (without suffix). |
| `defaultValues` | `typescript.default.package.json` | – | `package.json` file merged with the generated configuration (basis for `diff-package`). |
| `keywords` | – | empty | `keywords` in `package.json`. |
| `additionalScripts` | – | empty | Additional `scripts` in `package.json` (runnable via frontend-maven-plugin). |
| `schematics` | – | – | `schematics` entry in `package.json`. |
| `snapshotVersionSuffix` | `typescript.snapshot.version.suffix` | – | Suffix appended only to `-SNAPSHOT` versions. |
| `npmRegistryURL` | `npmRegistryURL` | empty (= registry.npmjs.org) | Registry for loading dependencies (`--registry=…` passed to all npm calls). |
| `publishRegistryURL` | `typescript.publish.registry.url` | empty (= `npmRegistryURL`) | Registry for publishing. |
| `tag` | `typescript.tag` | `latest` | npm dist-tag used when publishing. |
| `packageManager` | `typescript.package.manager` | `NPM` | `NPM` or `PNPM`; selects npm or pnpm for install, pack and publish. |
| `publishServerId` | `typescript.publish.server.id` | – | Id of a `settings.xml` server whose credentials authenticate `npm publish`; used by the `deploy` goal only. |
| `allowBuilds` | – | empty | pnpm only: packages allowed to run build scripts; written to the generated pnpm workspace file. |
| `minimumReleaseAge` | `typescript.pnpm.minimumReleaseAge` | – | pnpm only: minimum release age of dependencies, written to the generated pnpm workspace file; must not be negative. |
| `minimumReleaseAgeExclude` | – | empty | pnpm only: packages excluded from `minimumReleaseAge`. |
| `skip` | `ts.skip` | `false` | Skip all plugin goals. |
| `verbose` | `typescript.verbose` | `false` | `--verbose` for npm calls. |
| `force` | `typescript.install.force` | `false` | `--force` for `npm install`. |
| `legacyPeerDeps` | `typescript.install.legacyPeerDeps` | `false` | `--legacy-peer-deps` for `npm install`. |

---

## 7. node/npm version & registry

The node and npm versions are configured on the `frontend-maven-plugin`. The
`install-node-and-package-manager` goal reads that plugin's configuration from the
`build/plugins` or `pluginManagement` section of the POM:

```xml
<build>
    <pluginManagement>
        <plugins>
            <plugin>
                <groupId>com.github.eirslett</groupId>
                <artifactId>frontend-maven-plugin</artifactId>
                <configuration>
                    <nodeVersion>v21.6.2</nodeVersion>
                    <npmVersion>10.2.4</npmVersion>
                </configuration>
            </plugin>
        </plugins>
    </pluginManagement>
</build>
```

A different registry can be set via `npmRegistryURL` (see the parameter table); the
plugin passes it to the npm/pnpm runner. For pnpm, set `packageManager` to `PNPM`
and configure `pnpmVersion` on the frontend-maven-plugin instead of `npmVersion`.
