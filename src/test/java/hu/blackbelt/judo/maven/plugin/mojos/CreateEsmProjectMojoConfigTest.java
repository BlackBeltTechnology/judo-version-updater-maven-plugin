package hu.blackbelt.judo.maven.plugin.mojos;

import org.codehaus.plexus.util.xml.Xpp3Dom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pins the parameter contract that {@link CreateEsmProjectMojo} builds for the two
 * downstream {@code judo-esm-generator-maven-plugin} invocations and for the
 * {@code judo-version.properties} overrides.
 *
 * <p>These tests guarantee that any future refactor cannot silently drop one of
 * the derived modelName variants (or wire the wrong form into a Java-identifier
 * slot) — the regression that originally caused JNG-6395.
 */
class CreateEsmProjectMojoConfigTest {

    private static final String GROUP_ID  = "hu.blackbelt.itest";
    private static final String TPL_VERSION = "1.0.0-SNAPSHOT";

    // ---- buildOverridedProperties() ---------------------------------------

    @Test
    void overridedProperties_containsAllSixDerivedKeys() {
        ModelNameDerivation.Derived n = ModelNameDerivation.of("My-Multi-Dash-Model");

        Properties p = CreateEsmProjectMojo.buildOverridedProperties(n, null, null);

        assertEquals("MyMultiDashModel",   p.get("modelNamePascal"));
        assertEquals("myMultiDashModel",   p.get("modelNameCamel"));
        assertEquals("my-multi-dash-model", p.get("modelNameKebab"));
        assertEquals("my_multi_dash_model", p.get("modelNameSnake"));
        assertEquals("my_multi_dash_model", p.get("javaPackageName"));
        assertEquals("My-Multi-Dash-Model", p.get("modelDisplayName"));
    }

    @Test
    void overridedProperties_omitsBlankVersionOverrides() {
        ModelNameDerivation.Derived n = ModelNameDerivation.of("Plain");

        assertFalse(CreateEsmProjectMojo.buildOverridedProperties(n, null,   null  ).containsKey(CreateEsmProjectMojo.JUDO_META_ESM_VERSION));
        assertFalse(CreateEsmProjectMojo.buildOverridedProperties(n, "",     ""    ).containsKey(CreateEsmProjectMojo.JUDO_META_ESM_VERSION));
        assertFalse(CreateEsmProjectMojo.buildOverridedProperties(n, "  ",   "  "  ).containsKey(CreateEsmProjectMojo.JUDO_ESM_FULLSTACK_PROJECT_TEMPLATE_VERSION));
    }

    @Test
    void overridedProperties_includesNonBlankVersionOverrides() {
        ModelNameDerivation.Derived n = ModelNameDerivation.of("Plain");

        Properties p = CreateEsmProjectMojo.buildOverridedProperties(n, "1.2.3-esm", "4.5.6-tpl");

        assertEquals("1.2.3-esm", p.get(CreateEsmProjectMojo.JUDO_META_ESM_VERSION));
        assertEquals("4.5.6-tpl", p.get(CreateEsmProjectMojo.JUDO_ESM_FULLSTACK_PROJECT_TEMPLATE_VERSION));
    }

    // ---- buildCreateConfiguration() ---------------------------------------

    @ParameterizedTest(name = "[{index}] modelName={0}")
    @ValueSource(strings = { "Test-Foo", "My-Multi-Dash-Model", "Northwind",
                             "test_foo", "testFoo", "TestFoo" })
    void createConfiguration_passesPascalAsModelName_andBothTemplateUris(String input) {
        ModelNameDerivation.Derived n = ModelNameDerivation.of(input);

        Xpp3Dom cfg = CreateEsmProjectMojo.buildCreateConfiguration(n, GROUP_ID, TPL_VERSION);

        // modelName must be Pascal so the XMI .model `name` attribute is a legal Java identifier.
        assertEquals(n.pascal(), childValue(cfg, "modelName"),
                "create-config modelName must be PascalCase, never the raw input");
        assertEquals(GROUP_ID,   childValue(cfg, "groupId"));

        Xpp3Dom uris = cfg.getChild("uris");
        assertNotNull(uris, "create-config must declare <uris>");
        assertEquals(2, uris.getChildren("uri").length,
                "create step pulls *-common and *-root templates only");
        assertUriPresent(uris, "judo-esm-fullstack-project-template-common");
        assertUriPresent(uris, "judo-esm-fullstack-project-template-root");
    }

    // ---- buildGenerateConfiguration() -------------------------------------

    @ParameterizedTest(name = "[{index}] modelName={0}")
    @ValueSource(strings = { "Test-Foo", "My-Multi-Dash-Model", "Northwind",
                             "test_foo", "testFoo", "TestFoo", "v2Model", "HTTPServer" })
    void generateConfiguration_passesAllSixDerivedFormsInTemplateParameters(String input) {
        ModelNameDerivation.Derived n = ModelNameDerivation.of(input);

        Xpp3Dom cfg = CreateEsmProjectMojo.buildGenerateConfiguration(n, GROUP_ID, TPL_VERSION);

        // The .model XMI filename must use the Pascal form.
        assertEquals("${basedir}/model/" + n.pascal() + ".model", childValue(cfg, "esm"));
        assertEquals("fullstack-project",     childValue(cfg, "type"));
        assertEquals("${basedir}",            childValue(cfg, "parameterDirectory"));
        assertEquals("${basedir}/application", childValue(cfg, "destination"));

        Xpp3Dom uris = cfg.getChild("uris");
        assertNotNull(uris, "generate-config must declare <uris>");
        assertEquals(2, uris.getChildren("uri").length,
                "generate step pulls *-common and *-application templates");
        assertUriPresent(uris, "judo-esm-fullstack-project-template-common");
        assertUriPresent(uris, "judo-esm-fullstack-project-template-application");

        Xpp3Dom tp = cfg.getChild("templateParameters");
        assertNotNull(tp, "generate-config must declare <templateParameters>");
        Map<String, String> params = childrenAsMap(tp);

        // Six derived modelName forms — the contract.
        assertEquals(n.pascal(),          params.get("modelName"),
                "generate-config modelName must be PascalCase");
        assertEquals(n.pascal(),          params.get("createdModelName"));
        assertEquals(n.pascal(),          params.get("modelNamePascal"));
        assertEquals(n.camel(),           params.get("modelNameCamel"));
        assertEquals(n.kebab(),           params.get("modelNameKebab"));
        assertEquals(n.snake(),           params.get("modelNameSnake"));
        assertEquals(n.javaPackageName(), params.get("javaPackageName"));
        assertEquals(n.displayName(),     params.get("modelDisplayName"));

        // Maven coordinates use the kebab form so dashed names produce kebab-case artifactIds.
        assertEquals(n.kebab(),  params.get("artifactId"),
                "generate-config artifactId must be kebab-case");
        assertEquals(n.kebab(),  params.get("modelArtifactId"),
                "generate-config modelArtifactId must be kebab-case");
        assertEquals(GROUP_ID,   params.get("groupId"));
        assertEquals(GROUP_ID,   params.get("modelGroupId"));
        assertEquals("-application", params.get("projectPostfix"));
    }

    @Test
    void generateConfiguration_kebabIsNotPascalLowercased_forDashedNames() {
        // Guards against the regression where {{lowerCase model.name}} accidentally
        // collapsed "My-Multi-Dash-Model" → "mymultidashmodel" instead of using kebab.
        ModelNameDerivation.Derived n = ModelNameDerivation.of("My-Multi-Dash-Model");
        Xpp3Dom cfg = CreateEsmProjectMojo.buildGenerateConfiguration(n, GROUP_ID, TPL_VERSION);
        Map<String, String> params = childrenAsMap(cfg.getChild("templateParameters"));

        assertEquals("my-multi-dash-model", params.get("artifactId"),
                "artifactId must preserve dashes; lowerCase(Pascal) would lose them");
        assertNotEquals(n.pascal().toLowerCase(), params.get("artifactId"),
                "artifactId must come from kebab derivation, not pascal.toLowerCase()");
    }

    @Test
    void generateConfiguration_javaPackageNameContainsNoDash_forDashedNames() {
        // Guards the SDK compile failure: Java packages cannot contain '-'.
        ModelNameDerivation.Derived n = ModelNameDerivation.of("My-Multi-Dash-Model");
        Xpp3Dom cfg = CreateEsmProjectMojo.buildGenerateConfiguration(n, GROUP_ID, TPL_VERSION);
        Map<String, String> params = childrenAsMap(cfg.getChild("templateParameters"));

        assertFalse(params.get("javaPackageName").contains("-"),
                "javaPackageName must never contain '-' (would break javac)");
        assertFalse(params.get("modelNameSnake").contains("-"),
                "modelNameSnake must never contain '-'");
    }

    // ---- helpers ----------------------------------------------------------

    private static String childValue(Xpp3Dom parent, String childName) {
        Xpp3Dom c = parent.getChild(childName);
        return c == null ? null : c.getValue();
    }

    private static Map<String, String> childrenAsMap(Xpp3Dom parent) {
        Map<String, String> m = new HashMap<>();
        for (Xpp3Dom c : parent.getChildren()) {
            m.put(c.getName(), c.getValue());
        }
        return m;
    }

    private static void assertUriPresent(Xpp3Dom urisElement, String artifactIdFragment) {
        for (Xpp3Dom u : urisElement.getChildren("uri")) {
            if (u.getValue() != null && u.getValue().contains(":" + artifactIdFragment + ":")) {
                return;
            }
        }
        fail("Expected <uri> referencing " + artifactIdFragment + " not found in: " + urisElement);
    }
}
