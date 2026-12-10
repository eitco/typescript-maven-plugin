package de.eitco.cicd.typescript.maven.plugin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PackageManagerTest {

    @Test
    void installGoals() {

        assertEquals("install-node-and-npm", PackageManager.NPM.installGoal());
        assertEquals("install-node-and-pnpm", PackageManager.PNPM.installGoal());
    }

    @Test
    void lockFiles() {

        assertEquals("package-lock.json", PackageManager.NPM.lockFileName());
        assertEquals("package-lock", PackageManager.NPM.lockFileArtifactType());
        assertEquals("pnpm-lock.yaml", PackageManager.PNPM.lockFileName());
        assertEquals("pnpm-lock", PackageManager.PNPM.lockFileArtifactType());
    }

    @Test
    void npmInstallArguments() {

        assertEquals("install ", PackageManager.NPM.installArguments(false, false));
        assertEquals("install --force --legacy-peer-deps ", PackageManager.NPM.installArguments(true, true));
    }

    @Test
    void pnpmInstallDropsLegacyPeerDeps() {

        assertEquals("install ", PackageManager.PNPM.installArguments(false, true));
        assertEquals("install --force ", PackageManager.PNPM.installArguments(true, true));
    }

    @Test
    void pnpmPublishSkipsGitChecks() {

        assertEquals("publish ", PackageManager.NPM.publishArguments());
        assertEquals("publish --no-git-checks ", PackageManager.PNPM.publishArguments());
    }

    @Test
    void npmPassesRegistryToScripts() {

        assertEquals("https://nexus.example.com/npm/", PackageManager.NPM.registryFor("run compile ", "https://nexus.example.com/npm/"));
    }

    @Test
    void pnpmDoesNotPassRegistryToScripts() {

        // pnpm forwards options given after the script name to the script, where tsc rejects --registry
        assertNull(PackageManager.PNPM.registryFor("run compile ", "https://nexus.example.com/npm/"));
    }

    @Test
    void pnpmDoesNotPassRegistryToPack() {

        // pnpm pack rejects the --registry option
        assertNull(PackageManager.PNPM.registryFor("pack ", "https://nexus.example.com/npm/"));
    }

    @Test
    void pnpmPassesRegistryToInstallAndPublish() {

        assertEquals("https://nexus.example.com/npm/", PackageManager.PNPM.registryFor("install ", "https://nexus.example.com/npm/"));
        assertEquals("https://nexus.example.com/npm/", PackageManager.PNPM.registryFor("publish --no-git-checks ", "https://nexus.example.com/npm/"));
    }

}
