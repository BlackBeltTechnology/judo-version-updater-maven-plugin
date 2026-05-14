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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Behavioural contract for {@link ModelNameNormalizer} (JNG-6395).
 *
 * <p>The normalizer is the single source of truth for converting a user-supplied
 * {@code -DmodelName=…} value into the canonical PascalCase identifier form used
 * by every downstream JUDO slot.
 *
 * <p>Key invariants (pinned by this suite):
 * <ul>
 *   <li>All "legal" input casings of the same concept (PascalCase, camelCase,
 *       snake_case, kebab-case, ALL_CAPS, mixed) MUST produce identical
 *       PascalCase output. The {@link #casingEquivalence} parametrized test pins this.</li>
 *   <li>{@code toPascalCase} is idempotent: {@code f(f(x)) == f(x)}.</li>
 *   <li>{@code toPascalCase} does NOT throw on any input. A dash in the user's
 *       input is silently consumed during tokenization, not rejected.</li>
 *   <li>{@code null} input returns {@code null}; empty string returns empty string.</li>
 * </ul>
 */
class ModelNameNormalizerTest {

    // ------------------------------------------------------------------
    // Canonical casing-equivalence set
    // Each row asserts: input -> PascalCase output
    // ------------------------------------------------------------------

    static Stream<Arguments> casingEquivalence() {
        return Stream.of(
                // Single-token, no separator -> all forms collapse to capitalized single token
                Arguments.of("Test",                  "Test"),
                Arguments.of("test",                  "Test"),
                Arguments.of("TEST",                  "Test"),

                // PascalCase passthrough
                Arguments.of("TestFoo",               "TestFoo"),
                Arguments.of("NewTestModel",          "NewTestModel"),

                // camelCase
                Arguments.of("testFoo",               "TestFoo"),
                Arguments.of("newTestModel",          "NewTestModel"),

                // snake_case
                Arguments.of("test_foo",              "TestFoo"),
                Arguments.of("new_test_model",        "NewTestModel"),
                Arguments.of("New_test_model",        "NewTestModel"),
                Arguments.of("TEST_FOO",              "TestFoo"),
                Arguments.of("NEW_TEST_MODEL",        "NewTestModel"),

                // kebab-case (NO exception — silent normalization)
                Arguments.of("test-foo",              "TestFoo"),
                Arguments.of("new-test-model",        "NewTestModel"),
                Arguments.of("TEST-FOO",              "TestFoo"),
                Arguments.of("Test-Foo",              "TestFoo"),

                // Mixed separators / casings
                Arguments.of("test_Foo",              "TestFoo"),
                Arguments.of("Test-foo_Bar",          "TestFooBar"),
                Arguments.of("my-multi-dash-model",   "MyMultiDashModel"),

                // Acronym handling: HTTPServer -> Http|Server
                Arguments.of("HTTPServer",            "HttpServer"),

                // Digit/letter boundary: v2Model -> v2 | Model
                Arguments.of("v2Model",               "V2Model")
        );
    }

    @ParameterizedTest(name = "[{index}] toPascalCase(\"{0}\") -> \"{1}\"")
    @MethodSource("casingEquivalence")
    @DisplayName("toPascalCase normalizes every legal input casing to the same PascalCase form")
    void toPascalCase_casingEquivalence(String input, String expected) {
        assertEquals(expected, ModelNameNormalizer.toPascalCase(input));
    }

    // ------------------------------------------------------------------
    // Edge cases: leading/trailing/consecutive/exotic separators
    // ------------------------------------------------------------------

    @ParameterizedTest
    @CsvSource({
            "'--A--B--',     'AB'",
            "'__a__b__',     'AB'",
            "'  a  b  ',     'AB'",
            "'a/b.c:d#e',    'ABCDE'",
            "'---test---',   'Test'"
    })
    @DisplayName("Empty/exotic separator runs are discarded; toPascalCase stays total")
    void toPascalCase_edgeSeparators(String input, String expected) {
        assertEquals(expected, ModelNameNormalizer.toPascalCase(input));
    }

    // ------------------------------------------------------------------
    // Idempotency: f(f(x)) == f(x)
    // ------------------------------------------------------------------

    @Test
    @DisplayName("toPascalCase is idempotent over its own output")
    void toPascalCase_idempotency() {
        for (String input : List.of(
                "Test-Foo", "TestFoo", "HTTPServer", "v2Model",
                "My-Multi-Dash-Model", "new-test-model", "NEW_TEST_MODEL",
                "newTestModel", "NewTestModel")) {
            String once = ModelNameNormalizer.toPascalCase(input);
            String twice = ModelNameNormalizer.toPascalCase(once);
            assertEquals(once, twice,
                    "toPascalCase not idempotent for input=" + input
                            + " (once=" + once + ", twice=" + twice + ")");
        }
    }

    // ------------------------------------------------------------------
    // Null / empty handling
    // ------------------------------------------------------------------

    @Test
    @DisplayName("null input returns null")
    void toPascalCase_nullInput() {
        assertNull(ModelNameNormalizer.toPascalCase(null));
    }

    @Test
    @DisplayName("empty input returns empty string")
    void toPascalCase_emptyInput() {
        assertEquals("", ModelNameNormalizer.toPascalCase(""));
    }

    // ------------------------------------------------------------------
    // No-exception guarantee for inputs that historically caused issues
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Dashed input does NOT throw — it is silently normalized")
    void toPascalCase_dashedInputDoesNotThrow() {
        // The whole point of JNG-6395: '-' is illegal in ESM model.name but legal at
        // the user-facing -DmodelName= entry point. The normalizer absorbs the dash
        // during tokenization and emits a clean PascalCase identifier.
        assertEquals("NewTestModel", ModelNameNormalizer.toPascalCase("new-test-model"));
        assertEquals("NewTestModel", ModelNameNormalizer.toPascalCase("New-Test-Model"));
        assertEquals("AB", ModelNameNormalizer.toPascalCase("-a-b-"));
    }

    // ==================================================================
    // toArtifactId contract
    // ==================================================================

    /**
     * Same input set as {@link #casingEquivalence}, but the expected output is
     * the lowercase-hyphenated artifactId form. Every legal input casing of the
     * same concept MUST produce byte-identical artifactIds (Maven-idiomatic).
     */
    static Stream<Arguments> casingEquivalenceArtifactId() {
        return Stream.of(
                // Single token
                Arguments.of("Test",                  "test"),
                Arguments.of("test",                  "test"),
                Arguments.of("TEST",                  "test"),

                // PascalCase / camelCase / snake / kebab / mixed all collapse
                Arguments.of("TestFoo",               "test-foo"),
                Arguments.of("testFoo",               "test-foo"),
                Arguments.of("test_foo",              "test-foo"),
                Arguments.of("TEST_FOO",              "test-foo"),
                Arguments.of("test-foo",              "test-foo"),
                Arguments.of("TEST-FOO",              "test-foo"),
                Arguments.of("Test-Foo",              "test-foo"),
                Arguments.of("test_Foo",              "test-foo"),

                // The headline user-facing example from the proposal
                Arguments.of("NewTestModel",          "new-test-model"),
                Arguments.of("newTestModel",          "new-test-model"),
                Arguments.of("new_test_model",        "new-test-model"),
                Arguments.of("New_test_model",        "new-test-model"),
                Arguments.of("NEW_TEST_MODEL",        "new-test-model"),
                Arguments.of("new-test-model",        "new-test-model"),
                Arguments.of("my-multi-dash-model",   "my-multi-dash-model"),

                // Acronym -> http-server (not httpserver, not h-t-t-p-server)
                Arguments.of("HTTPServer",            "http-server"),

                // Digit boundary
                Arguments.of("v2Model",               "v2-model")
        );
    }

    @ParameterizedTest(name = "[{index}] toArtifactId(\"{0}\") -> \"{1}\"")
    @MethodSource("casingEquivalenceArtifactId")
    @DisplayName("toArtifactId produces lowercase-hyphenated form identical for every input casing")
    void toArtifactId_casingEquivalence(String input, String expected) {
        assertEquals(expected, ModelNameNormalizer.toArtifactId(input));
    }

    @ParameterizedTest
    @CsvSource({
            "'--A--B--',     'a-b'",
            "'__a__b__',     'a-b'",
            "'  a  b  ',     'a-b'",
            "'a/b.c:d#e',    'a-b-c-d-e'",
            "'---test---',   'test'"
    })
    @DisplayName("toArtifactId handles edge separators identically to toPascalCase tokenization")
    void toArtifactId_edgeSeparators(String input, String expected) {
        assertEquals(expected, ModelNameNormalizer.toArtifactId(input));
    }

    @Test
    @DisplayName("toArtifactId is idempotent over its own output")
    void toArtifactId_idempotency() {
        for (String input : List.of(
                "Test-Foo", "TestFoo", "HTTPServer", "v2Model",
                "My-Multi-Dash-Model", "new-test-model", "NEW_TEST_MODEL",
                "newTestModel", "NewTestModel")) {
            String once = ModelNameNormalizer.toArtifactId(input);
            String twice = ModelNameNormalizer.toArtifactId(once);
            assertEquals(once, twice,
                    "toArtifactId not idempotent for input=" + input
                            + " (once=" + once + ", twice=" + twice + ")");
        }
    }

    @Test
    @DisplayName("toArtifactId: null input returns null")
    void toArtifactId_nullInput() {
        assertNull(ModelNameNormalizer.toArtifactId(null));
    }

    @Test
    @DisplayName("toArtifactId: empty input returns empty string")
    void toArtifactId_emptyInput() {
        assertEquals("", ModelNameNormalizer.toArtifactId(""));
    }

    // ==================================================================
    // Cross-helper invariant: both helpers operate on the same tokenization
    // ==================================================================

    @Test
    @DisplayName("toPascalCase and toArtifactId agree on token boundaries")
    void crossHelper_sameTokenization() {
        // For any input, lowercasing the PascalCase form's word boundaries with '-'
        // must equal toArtifactId. We verify this indirectly: both helpers, applied
        // to the four canonical casings of "new-test-model", must produce identical
        // outputs respectively.
        List<String> inputs = List.of(
                "NewTestModel", "newTestModel", "new_test_model", "new-test-model");
        for (String input : inputs) {
            assertEquals("NewTestModel",  ModelNameNormalizer.toPascalCase(input),
                    "toPascalCase divergence for " + input);
            assertEquals("new-test-model", ModelNameNormalizer.toArtifactId(input),
                    "toArtifactId divergence for " + input);
        }
    }
}
