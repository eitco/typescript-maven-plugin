# Agent Instructions

Project instructions for AI coding agents. This file is shared between agents:

* `.claude/CLAUDE.md` (Claude Code) links to this file
* `.junie/AGENTS.md` (JetBrains Junie) links to this file
* `AGENTS.md` in the project root (OpenAI Codex) links to this file

Project specific skills are located in `.ai/skills` (linked as `.claude/skills`, `.junie/skills` and `.agents/skills`).

## Project

This is a multi-module Maven build with the root pom `de.eitco.cicd:typescript-maven-plugin-parent`:

* `maven-plugin/` (`de.eitco.cicd:typescript-maven-plugin`, packaging `maven-plugin`) contains the plugin, its unit
  tests, integration tests (`maven-plugin/src/it`) and site.
* `skills/` (`de.eitco.cicd:typescript-maven-plugin-skills`, packaging `skill`) contains the agent skills in
  `skills/src/main/skills`, built with the agent-skills-maven-plugin.

The plugin is a Maven plugin that provides a build lifecycle for transpiling and packaging TypeScript code. It builds on the frontend-maven-plugin and is meant for
builds where Java and TypeScript sources must produce components of the same version. It generates basic npm
files (`package.json`, `tsconfig.json`) and supports npm and pnpm.

## Build and test

* Build with Maven: `mvn verify` (the project uses the `eitco-oss-parent` POM).
* Integration tests live in `maven-plugin/src/it` and run with maven-invoker-plugin. Each directory is one scenario with a
  `verify.groovy` script.
* CI builds on Linux, Windows and macOS (`.github/workflows`).

## Conventions

* Maven conventions take precedence over npm conventions.
* Changes to plugin goals or parameters must be reflected in the site docs and the README.
