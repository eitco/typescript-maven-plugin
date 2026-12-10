File baseDirectory = new File("$basedir")

// the trust policy settings must be written to the generated workspace file
String workspace = new File(baseDirectory, "pnpm-workspace.yaml").text
assert workspace.contains("trustPolicy: no-downgrade") : "trustPolicy was not written"
assert workspace.contains("trustPolicyIgnoreAfter: 1440") : "trustPolicyIgnoreAfter was not written"
assert workspace.contains("trustPolicyExclude:") && workspace.contains("@eitco/*") : "trustPolicyExclude was not written"

// the installation must still succeed with the trust policy enabled
assert new File(baseDirectory, "node_modules/esbuild/package.json").isFile()
assert new File(baseDirectory, "node_modules/typescript/package.json").isFile()
