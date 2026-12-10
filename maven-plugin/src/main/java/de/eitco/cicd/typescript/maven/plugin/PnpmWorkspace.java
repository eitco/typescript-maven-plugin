/*
 * Copyright (c) 2026 EITCO GmbH
 * All rights reserved.
 *
 * Created on 27.10.2026
 *
 */
package de.eitco.cicd.typescript.maven.plugin;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import com.fasterxml.jackson.annotation.JsonValue;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.dataformat.yaml.YAMLGenerator;
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The settings written to {@code pnpm-workspace.yaml}. Since pnpm 11 these settings are only read from this file.
 * The build allow list is written twice: as {@code allowBuilds}, which is read by pnpm 11 (and later versions of
 * pnpm 10), and as {@code onlyBuiltDependencies}, which is read by pnpm 10 and ignored by pnpm 11.
 * <p>
 * Only the keys listed in {@link #MANAGED_KEYS} are managed - any other setting of an existing file is kept.
 */
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JsonPropertyOrder({
        "allowBuilds", "onlyBuiltDependencies", "minimumReleaseAge", "minimumReleaseAgeExclude",
        "trustPolicy", "trustPolicyExclude", "trustPolicyIgnoreAfter"
})
public class PnpmWorkspace {

    public static final String FILE_NAME = "pnpm-workspace.yaml";

    public static final List<String> MANAGED_KEYS = List.of(
            "allowBuilds", "onlyBuiltDependencies", "minimumReleaseAge", "minimumReleaseAgeExclude",
            "trustPolicy", "trustPolicyExclude", "trustPolicyIgnoreAfter"
    );

    private static final YAMLMapper MAPPER = YAMLMapper.builder()
            .disable(YAMLGenerator.Feature.WRITE_DOC_START_MARKER)
            .enable(YAMLGenerator.Feature.MINIMIZE_QUOTES)
            .build();

    private final Map<String, Boolean> allowBuilds = new LinkedHashMap<>();
    private final List<String> onlyBuiltDependencies;
    private final Integer minimumReleaseAge;
    private final List<String> minimumReleaseAgeExclude;
    private final TrustPolicy trustPolicy;
    private final List<String> trustPolicyExclude;
    private final Integer trustPolicyIgnoreAfter;

    /**
     * The value of {@code trustPolicy}. {@link #OFF} is written explicitly so that it overrides pnpm's default.
     */
    public enum TrustPolicy {

        NO_DOWNGRADE("no-downgrade"),
        OFF("off");

        private final String value;

        TrustPolicy(String value) {
            this.value = value;
        }

        @JsonValue
        public String getValue() {
            return value;
        }

        /**
         * Parses the value as written in {@code pnpm-workspace.yaml}, e.g. {@code no-downgrade}.
         *
         * @return the matching constant, or {@code null} if the value is {@code null}
         * @throws IllegalArgumentException if the value is unknown
         */
        public static TrustPolicy fromValue(String value) {

            if (value == null) {

                return null;
            }

            for (TrustPolicy policy : values()) {

                if (policy.value.equals(value)) {

                    return policy;
                }
            }

            throw new IllegalArgumentException("trustPolicy must be one of no-downgrade, off, but is " + value);
        }
    }

    public PnpmWorkspace(List<String> allowBuilds, Integer minimumReleaseAge, List<String> minimumReleaseAgeExclude) {

        this(allowBuilds, minimumReleaseAge, minimumReleaseAgeExclude, null, null, null);
    }

    public PnpmWorkspace(List<String> allowBuilds, Integer minimumReleaseAge, List<String> minimumReleaseAgeExclude,
                         TrustPolicy trustPolicy, List<String> trustPolicyExclude, Integer trustPolicyIgnoreAfter) {

        if (minimumReleaseAge != null && minimumReleaseAge < 0) {

            throw new IllegalArgumentException("minimumReleaseAge must not be negative, but is " + minimumReleaseAge);
        }

        if (trustPolicyIgnoreAfter != null && trustPolicyIgnoreAfter < 0) {

            throw new IllegalArgumentException("trustPolicyIgnoreAfter must not be negative, but is " + trustPolicyIgnoreAfter);
        }

        this.onlyBuiltDependencies = allowBuilds == null ? List.of() : List.copyOf(allowBuilds);
        this.onlyBuiltDependencies.forEach(it -> this.allowBuilds.put(it, true));
        this.minimumReleaseAge = minimumReleaseAge;
        this.minimumReleaseAgeExclude = minimumReleaseAgeExclude == null ? List.of() : List.copyOf(minimumReleaseAgeExclude);
        this.trustPolicy = trustPolicy;
        this.trustPolicyExclude = trustPolicyExclude == null ? List.of() : List.copyOf(trustPolicyExclude);
        this.trustPolicyIgnoreAfter = trustPolicyIgnoreAfter;
    }

    public Map<String, Boolean> getAllowBuilds() {
        return allowBuilds;
    }

    public List<String> getOnlyBuiltDependencies() {
        return onlyBuiltDependencies;
    }

    public Integer getMinimumReleaseAge() {
        return minimumReleaseAge;
    }

    public List<String> getMinimumReleaseAgeExclude() {
        return minimumReleaseAgeExclude;
    }

    public TrustPolicy getTrustPolicy() {
        return trustPolicy;
    }

    public List<String> getTrustPolicyExclude() {
        return trustPolicyExclude;
    }

    public Integer getTrustPolicyIgnoreAfter() {
        return trustPolicyIgnoreAfter;
    }

    @JsonIgnore
    public boolean isEmpty() {
        return onlyBuiltDependencies.isEmpty() && minimumReleaseAge == null && minimumReleaseAgeExclude.isEmpty()
                && trustPolicy == null && trustPolicyExclude.isEmpty() && trustPolicyIgnoreAfter == null;
    }

    public String toYaml() throws IOException {
        return MAPPER.writeValueAsString(this);
    }

    /**
     * Writes these settings to the given file. If the file exists, its managed keys are replaced and every other
     * setting is kept. If there is neither a setting nor an existing file, no file is created.
     */
    public void write(File file) throws IOException {

        if (!file.isFile()) {

            if (!isEmpty()) {

                MAPPER.writeValue(file, this);
            }

            return;
        }

        JsonNode content = file.length() == 0 ? MAPPER.createObjectNode() : MAPPER.readTree(file);

        if (!(content instanceof ObjectNode)) {

            throw new IOException(file + " does not contain a mapping of settings");
        }

        ObjectNode existing = (ObjectNode) content;

        existing.remove(MANAGED_KEYS);
        existing.setAll((ObjectNode) MAPPER.valueToTree(this));

        MAPPER.writeValue(file, existing);
    }
}
