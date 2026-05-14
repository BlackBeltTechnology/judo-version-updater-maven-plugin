package hu.blackbelt.judo.maven.plugin.util;

/*-
 * #%L
 * JUDO Version Updater Maven Plugin
 * %%
 * Copyright (C) 2018 - 2023 BlackBelt Technology
 * %%
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 * #L%
 */

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Canonicalizes a user-supplied {@code -DmodelName=…} value into the two
 * downstream identifier shapes used by the JUDO project-scaffolding Mojos
 * ({@code CreateEsmProjectMojo}, {@code CreateJslProjectMojo}). See JNG-6395.
 *
 * <p>Two public helpers, both pure / total / idempotent, share one tokenizer:
 *
 * <ul>
 *   <li>{@link #toPascalCase(String)} &mdash; {@code "new-test-model"} &rarr;
 *       {@code "NewTestModel"}. Used for {@code model.name}, the ESM file path,
 *       and every JUDO-identifier slot.</li>
 *   <li>{@link #toArtifactId(String)} &mdash; {@code "NewTestModel"} &rarr;
 *       {@code "new-test-model"}. Used for Maven {@code artifactId} /
 *       {@code modelArtifactId}. Maven-idiomatic, readable, independent of
 *       input casing.</li>
 * </ul>
 *
 * <p>Neither method throws on any input. A dash in the user's input is silently
 * consumed during tokenization &mdash; that is the whole point of JNG-6395:
 * accept whatever the user types, emit the canonical form.
 */
public final class ModelNameNormalizer {

    private ModelNameNormalizer() {
        // utility
    }

    /**
     * Returns the canonical PascalCase form of {@code input}.
     *
     * <p>{@code null} returns {@code null}; empty string returns empty string.
     * For any non-empty input, the result is non-empty and contains only
     * letters and digits.
     */
    public static String toPascalCase(String input) {
        if (input == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (String token : tokenize(input)) {
            sb.append(Character.toUpperCase(token.charAt(0)));
            if (token.length() > 1) {
                sb.append(token, 1, token.length());
            }
        }
        return sb.toString();
    }

    /**
     * Returns the lowercase-hyphenated form of {@code input}, suitable for a
     * Maven {@code artifactId}.
     *
     * <p>{@code null} returns {@code null}; empty string returns empty string.
     */
    public static String toArtifactId(String input) {
        if (input == null) {
            return null;
        }
        return String.join("-", tokenize(input));
    }

    /**
     * Splits {@code input} into lowercased word tokens. Rules, applied in order:
     * <ol>
     *   <li>Split on any run of {@code [-_./:#\s]}. Empty fragments are discarded.</li>
     *   <li>For each fragment, further split on camelCase / acronym / digit boundaries:
     *     <ul>
     *       <li>{@code (?<=[a-z0-9])(?=[A-Z])} &mdash; matches {@code aB} and {@code 2B}
     *           (so {@code v2Model} &rarr; {@code v2|Model}).</li>
     *       <li>{@code (?<=[A-Z])(?=[A-Z][a-z])} &mdash; matches the end of an acronym
     *           (so {@code HTTPServer} &rarr; {@code HTTP|Server}).</li>
     *     </ul>
     *   </li>
     *   <li>Lowercase each resulting token.</li>
     *   <li>Discard empty tokens.</li>
     * </ol>
     */
    private static List<String> tokenize(String input) {
        if (input == null || input.isEmpty()) {
            return Collections.emptyList();
        }
        String[] fragments = input.split("[\\-_./:#\\s]+");
        List<String> tokens = new ArrayList<>(fragments.length);
        for (String fragment : fragments) {
            if (fragment.isEmpty()) continue;
            String[] subTokens = fragment.split(
                    "(?<=[a-z0-9])(?=[A-Z])" +
                    "|(?<=[A-Z])(?=[A-Z][a-z])");
            for (String sub : subTokens) {
                if (!sub.isEmpty()) {
                    tokens.add(sub.toLowerCase());
                }
            }
        }
        return tokens;
    }
}
