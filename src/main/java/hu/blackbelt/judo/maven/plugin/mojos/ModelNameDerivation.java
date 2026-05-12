package hu.blackbelt.judo.maven.plugin.mojos;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Normalizes a human-supplied modelName (kebab-case, snake_case, camelCase,
 * PascalCase, or any mixture with dashes / underscores / dots / whitespace)
 * into the set of derived forms used by downstream templates.
 *
 * Single source of truth: {@link CreateEsmProjectMojo} delegates here, and
 * unit tests assert against the same {@link Derived} record this class
 * returns. Add new forms (e.g. SCREAMING_SNAKE) here, not inline at call
 * sites.
 */
final class ModelNameDerivation {

    private static final Pattern CAMEL_BOUNDARY = Pattern.compile(
            "(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])");

    private ModelNameDerivation() {
    }

    /**
     * All derived forms of a single input modelName.
     *
     * @param displayName     the original raw input (kept verbatim for
     *                        human-facing strings)
     * @param pascal          PascalCase   — Java class names, OSGi symbolic
     *                                       name root, XMI .model {@code name}
     * @param camel           camelCase    — Java fields / identifiers
     * @param kebab           kebab-case   — Maven artifactId, Karaf feature id
     * @param snake           snake_case   — Java package fragments
     * @param javaPackageName alias for {@link #snake}, named so templates
     *                        emitting Java package fragments read clearly
     */
    record Derived(
            String displayName,
            String pascal,
            String camel,
            String kebab,
            String snake,
            String javaPackageName
    ) {
    }

    static Derived of(String modelName) {
        List<String> tokens = splitNameTokens(modelName);
        String pascal = tokens.stream().map(ModelNameDerivation::firstUpper).collect(Collectors.joining());
        String camel = toCamel(tokens);
        String kebab = tokens.stream().map(String::toLowerCase).collect(Collectors.joining("-"));
        String snake = tokens.stream().map(String::toLowerCase).collect(Collectors.joining("_"));
        return new Derived(modelName, pascal, camel, kebab, snake, snake);
    }

    /**
     * Splits a name written in any of kebab-case, snake_case, camelCase or
     * PascalCase into its constituent lowercase tokens. Examples:
     * <pre>
     *   "My-Multi-Dash-Model" -> [my, multi, dash, model]
     *   "myMultiDashModel"    -> [my, multi, dash, model]
     *   "HTTPServer"          -> [http, server]
     * </pre>
     */
    static List<String> splitNameTokens(String input) {
        List<String> tokens = new ArrayList<>();
        if (input == null || input.isEmpty()) {
            return tokens;
        }
        for (String chunk : input.split("[\\-_\\s.]+")) {
            if (chunk.isEmpty()) {
                continue;
            }
            for (String piece : CAMEL_BOUNDARY.split(chunk)) {
                if (!piece.isEmpty()) {
                    tokens.add(piece.toLowerCase());
                }
            }
        }
        return tokens;
    }

    static String firstUpper(String s) {
        if (s == null || s.isEmpty()) {
            return s;
        }
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    static String toCamel(List<String> tokens) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < tokens.size(); i++) {
            sb.append(i == 0 ? tokens.get(i) : firstUpper(tokens.get(i)));
        }
        return sb.toString();
    }
}
