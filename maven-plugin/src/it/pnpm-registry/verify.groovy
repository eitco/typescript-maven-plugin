
File baseDirectory = new File("$basedir")
String buildLog = new File(baseDirectory, "build.log").text

// the registry is handed to pnpm for installing, but must not be appended to the script run
assert buildLog.contains("pnpm run compile") : buildLog
assert !buildLog.contains("pnpm run compile --registry") : buildLog
assert !buildLog.contains("TS5023") : buildLog

assert new File(baseDirectory, "pnpm-lock.yaml").isFile()
assert new File(baseDirectory, "target/dist").listFiles().findAll { it.name.endsWith(".tgz") }.size() == 1
