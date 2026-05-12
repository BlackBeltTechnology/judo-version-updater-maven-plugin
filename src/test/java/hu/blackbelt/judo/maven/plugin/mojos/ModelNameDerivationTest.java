package hu.blackbelt.judo.maven.plugin.mojos;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link ModelNameDerivation}, the single source of truth for
 * normalizing user-supplied modelName values (kebab / snake / camel / Pascal
 * and mixtures) into Java-identifier-safe derived forms.
 *
 * These tests run against the production code path used by
 * {@link CreateEsmProjectMojo#execute()}, so a regression here means a
 * regression downstream.
 */
class ModelNameDerivationTest {

    // --- splitNameTokens ---------------------------------------------------

    @ParameterizedTest(name = "[{index}] {0} -> {1}")
    @CsvSource({
            "Test-Foo,            test|foo",
            "test_foo,            test|foo",
            "testFoo,             test|foo",
            "TestFoo,             test|foo",
            "My-Multi-Dash-Model, my|multi|dash|model",
            "my_multi_dash_model, my|multi|dash|model",
            "myMultiDashModel,    my|multi|dash|model",
            "MyMultiDashModel,    my|multi|dash|model",
            // Mixed separators
            "Test_Foo-Bar,        test|foo|bar",
            "test foo.bar,        test|foo|bar",
            // Acronyms: "HTTPServer" -> "HTTP", "Server"
            "HTTPServer,          http|server",
            "XMLHttpRequest,      xml|http|request",
            // Single tokens / numbers
            "Model,               model",
            "model,               model",
            "v2Model,             v2|model",
            // Consecutive / leading / trailing separators are absorbed
            "--my--foo--,         my|foo",
            "__my__foo__,         my|foo"
    })
    void splitNameTokens_handlesAllInputCasings(String input, String expectedJoined) {
        List<String> tokens = ModelNameDerivation.splitNameTokens(input);
        assertEquals(expectedJoined, String.join("|", tokens),
                "tokenization mismatch for input: " + input);
    }

    @Test
    void splitNameTokens_nullOrEmpty_returnsEmpty() {
        assertTrue(ModelNameDerivation.splitNameTokens(null).isEmpty());
        assertTrue(ModelNameDerivation.splitNameTokens("").isEmpty());
    }

    // --- firstUpper --------------------------------------------------------

    @Test
    void firstUpper_capitalizesFirstCharOnly() {
        assertEquals("Foo", ModelNameDerivation.firstUpper("foo"));
        assertEquals("FooBar", ModelNameDerivation.firstUpper("fooBar"));
        assertEquals("F", ModelNameDerivation.firstUpper("f"));
        assertEquals("", ModelNameDerivation.firstUpper(""));
        assertNull(ModelNameDerivation.firstUpper(null));
    }

    // --- toCamel -----------------------------------------------------------

    @Test
    void toCamel_lowerCasesFirstTokenUpperCasesRest() {
        assertEquals("myMultiDashModel",
                ModelNameDerivation.toCamel(List.of("my", "multi", "dash", "model")));
        assertEquals("model", ModelNameDerivation.toCamel(List.of("model")));
        assertEquals("", ModelNameDerivation.toCamel(List.of()));
    }

    // --- of(): the full record returned to the mojo ------------------------

    @Test
    void of_populatesAllSixFields() {
        ModelNameDerivation.Derived d = ModelNameDerivation.of("My-Multi-Dash-Model");
        assertEquals("My-Multi-Dash-Model", d.displayName(), "displayName preserves raw input");
        assertEquals("MyMultiDashModel", d.pascal());
        assertEquals("myMultiDashModel", d.camel());
        assertEquals("my-multi-dash-model", d.kebab());
        assertEquals("my_multi_dash_model", d.snake());
        assertEquals(d.snake(), d.javaPackageName(), "javaPackageName aliases snake");
    }

    @Test
    void of_displayName_keepsOriginalForEachCasing() {
        assertEquals("Test-Foo",  ModelNameDerivation.of("Test-Foo").displayName());
        assertEquals("test_foo",  ModelNameDerivation.of("test_foo").displayName());
        assertEquals("testFoo",   ModelNameDerivation.of("testFoo").displayName());
        assertEquals("TestFoo",   ModelNameDerivation.of("TestFoo").displayName());
    }

    /**
     * Every input form of "Test-Foo" / "TestFoo" / "testFoo" / "test_foo"
     * must produce exactly the same Pascal / Camel / Kebab / Snake derivation.
     * displayName is excluded — by design it preserves the raw input.
     */
    @ParameterizedTest(name = "[{index}] inputs={0}")
    @MethodSource("casingEquivalenceClasses")
    void derivedForms_areStableAcrossInputCasings(
            List<String> equivalentInputs,
            String expectedPascal, String expectedCamel,
            String expectedKebab, String expectedSnake) {
        for (String input : equivalentInputs) {
            ModelNameDerivation.Derived d = ModelNameDerivation.of(input);
            assertEquals(expectedPascal, d.pascal(), "pascal for: " + input);
            assertEquals(expectedCamel,  d.camel(),  "camel for: "  + input);
            assertEquals(expectedKebab,  d.kebab(),  "kebab for: "  + input);
            assertEquals(expectedSnake,  d.snake(),  "snake for: "  + input);
            assertEquals(expectedSnake,  d.javaPackageName(),
                    "javaPackageName for: " + input);
        }
    }

    static Stream<Arguments> casingEquivalenceClasses() {
        return Stream.of(
                Arguments.of(
                        List.of("Test-Foo", "test_foo", "testFoo", "TestFoo", "test-foo"),
                        "TestFoo", "testFoo", "test-foo", "test_foo"),
                Arguments.of(
                        List.of("My-Multi-Dash-Model", "my_multi_dash_model",
                                "myMultiDashModel", "MyMultiDashModel"),
                        "MyMultiDashModel", "myMultiDashModel",
                        "my-multi-dash-model", "my_multi_dash_model"),
                Arguments.of(
                        List.of("Order", "order", "ORDER"),
                        "Order", "order", "order", "order")
        );
    }
}
