package hu.blackbelt.judo.maven.plugin.mojos;

import hu.blackbelt.judo.maven.plugin.modules.GetLatestJudoVersionsArtifactVersion;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.plugin.BuildPluginManager;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.plugins.annotations.ResolutionScope;
import org.apache.maven.repository.RepositorySystem;
import org.apache.maven.wagon.Wagon;

import javax.inject.Inject;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.twdata.maven.mojoexecutor.MojoExecutor.*;

@Mojo(
        name = "create-judo-project",
        defaultPhase = LifecyclePhase.VALIDATE,
        requiresProject = false,
        requiresDependencyResolution = ResolutionScope.NONE
)
public class CreateEsmProjectMojo extends AbstractVersionUpdateMojo {

    public static final String JUDO_META_ESM_VERSION = "judo-meta-esm-version";
    public static final String JUDO_ESM_FULLSTACK_PROJECT_TEMPLATE_VERSION = "judo-esm-fullstack-project-template-version";

    @Inject
    public CreateEsmProjectMojo(
            RepositorySystem repositorySystem,
            org.eclipse.aether.RepositorySystem aetherRepositorySystem,
            BuildPluginManager buildPluginManager,
            Map<String, Wagon> wagonMap) {
        super(repositorySystem, aetherRepositorySystem, buildPluginManager, wagonMap);
    }

    @Parameter(name = "versionsGroupId", defaultValue = "hu.blackbelt.judo", property = "version-groupId")
    String versionsGroupId;

    @Parameter(name = "versionsArtifactId", defaultValue = "judo-versions", property = "version-artifactId")
    String versionsArtifactId;

    @Parameter(name = "versionsProperties", defaultValue = "./judo-version.properties", property = "version-properties", required = false)
    File versionsProperties;

    @Parameter(name = "modelName", property = "modelName", required = true)
    String modelName;

    @Parameter(name = "projectGroupId", property = "projectGroupId", required = true)
    String projectGroupId;


    @Parameter(name = "judoMetaEsmVersion", property = "judo-meta-esm-version", required = false)
    String judoMetaEsmVersion;

    @Parameter(name = "judoEsmFullstackProjectTemplateVersion", property = "judo-esm-fullstack-project-template-version", required = false)
    String judoEsmFullstackProjectTemplateVersion;

    public void execute() throws MojoExecutionException, MojoFailureException {
        init();

        ArtifactVersion judoVersion = GetLatestJudoVersionsArtifactVersion.builder()
                    .log(log)
                    .channel(updateChannel)
                    .pluginHelper(pluginHelper)
                    .allowIncrementalUpdates(allowIncrementalUpdates)
                    .allowMajorUpdates(allowMajorUpdates)
                    .allowMinorUpdates(allowMinorUpdates)
                    .build()
                    .getLatestJudoVersion().orElseThrow(() -> new MojoFailureException("Could not get JUDO version"));

        getLog().info("Resolved judo version: " + judoVersion.toString());
        // Parse the human-supplied modelName (which may be kebab/snake/camel/Pascal cased)
        // into normalized forms for each downstream slot type.
        List<String> tokens = splitNameTokens(modelName);
        String modelNamePascal = tokens.stream().map(CreateEsmProjectMojo::firstUpper).collect(Collectors.joining());
        String modelNameCamel = toCamel(tokens);
        String modelNameKebab = tokens.stream().map(String::toLowerCase).collect(Collectors.joining("-"));
        String modelNameSnake = tokens.stream().map(String::toLowerCase).collect(Collectors.joining("_"));
        // javaPackageName is what gets dropped into Java package fragments / OSGi symbolic names
        // (must not contain '-'). We use snake_case for readability.
        String javaPackageName = modelNameSnake;
        String modelDisplayName = modelName;

        getLog().info("Derived model names: pascal=" + modelNamePascal + " camel=" + modelNameCamel
                + " kebab=" + modelNameKebab + " snake=" + modelNameSnake);

        Properties overridedProperties = new Properties();
        if (judoMetaEsmVersion != null && !judoMetaEsmVersion.isBlank()) {
            overridedProperties.put(JUDO_META_ESM_VERSION, judoMetaEsmVersion);
        }
        if (judoEsmFullstackProjectTemplateVersion != null && !judoEsmFullstackProjectTemplateVersion.isBlank()) {
            overridedProperties.put(JUDO_ESM_FULLSTACK_PROJECT_TEMPLATE_VERSION, judoEsmFullstackProjectTemplateVersion);
        }
        // Expose derived names through judo-version.properties so that both the `create`
        // and `generate` invocations of judo-esm-generator-maven-plugin pick them up
        // (via the propertiesFiles precedence). Keys are camelCased by EsmGenerator.generalizeName.
        overridedProperties.put("modelNamePascal", modelNamePascal);
        overridedProperties.put("modelNameCamel", modelNameCamel);
        overridedProperties.put("modelNameKebab", modelNameKebab);
        overridedProperties.put("modelNameSnake", modelNameSnake);
        overridedProperties.put("javaPackageName", javaPackageName);
        overridedProperties.put("modelDisplayName", modelDisplayName);

        Properties properties = pluginHelper.updateVersionsProperties(versionsGroupId, versionsArtifactId, judoVersion,
                versionsProperties, overridedProperties);

        if (properties.containsKey(JUDO_META_ESM_VERSION) && properties.containsKey(JUDO_ESM_FULLSTACK_PROJECT_TEMPLATE_VERSION)) {
            String esmVersion = properties.get(JUDO_META_ESM_VERSION).toString();
            String esmFullStackTemplateVersion = properties.get(JUDO_ESM_FULLSTACK_PROJECT_TEMPLATE_VERSION).toString();

            executeMojo(
                    plugin(
                            groupId("hu.blackbelt.judo.meta"),
                            artifactId("judo-esm-generator-maven-plugin"),
                            version(esmVersion)
                    ),
                    goal("create"),
                    configuration(
                            // Use PascalCase as the canonical model name so the .model XMI
                            // `name` attribute is Java-identifier safe (no dashes/spaces).
                            element(name("modelName"), modelNamePascal),
                            element(name("groupId"), projectGroupId),
                            element("uris",
                                    element("uri", "mvn:hu.blackbelt.judo.template:judo-esm-fullstack-project-template-common:"
                                            + esmFullStackTemplateVersion),
                                    element("uri", "mvn:hu.blackbelt.judo.template:judo-esm-fullstack-project-template-root:"
                                            + esmFullStackTemplateVersion)
                            )
                    ),
                    executionEnvironment(
                            project,
                            mavenSession,
                            pluginManager
                    )
            );

            executeMojo(
                    plugin(
                            groupId("hu.blackbelt.judo.meta"),
                            artifactId("judo-esm-generator-maven-plugin"),
                            version(esmVersion)
                    ),
                    goal("generate"),
                    configuration(
                            element("uris",
                                    element("uri", "mvn:hu.blackbelt.judo.template:judo-esm-fullstack-project-template-common:"
                                            + esmFullStackTemplateVersion),
                                    element("uri", "mvn:hu.blackbelt.judo.template:judo-esm-fullstack-project-template-application:"
                                            + esmFullStackTemplateVersion)
                            ),
                            element(name("type"), "fullstack-project"),
                            element(name("esm"), "${basedir}/model/" + modelNamePascal + ".model"),
                            element(name("parameterDirectory"), "${basedir}"),
                            element(name("destination"), "${basedir}/application"),
                            element(name("templateParameters"),
                                    element(name("createdModelName"), modelNamePascal),
                                    element(name("modelName"), modelNamePascal),
                                    element(name("modelNamePascal"), modelNamePascal),
                                    element(name("modelNameCamel"), modelNameCamel),
                                    element(name("modelNameKebab"), modelNameKebab),
                                    element(name("modelNameSnake"), modelNameSnake),
                                    element(name("javaPackageName"), javaPackageName),
                                    element(name("modelDisplayName"), modelDisplayName),
                                    element(name("groupId"), projectGroupId),
                                    element(name("projectPostfix"), "-application"),
                                    element(name("artifactId"), modelNameKebab),
                                    element(name("version"), "1.0.0-SNAPSHOT"),
                                    element(name("modelGroupId"), projectGroupId),
                                    element(name("modelArtifactId"), modelNameKebab),
                                    element(name("modelVersion"), "1.0.0-SNAPSHOT")
                            )
                    ),
                    executionEnvironment(
                            project,
                            mavenSession,
                            pluginManager
                    )
            );
        }
    }

    /**
     * Splits a name written in any of kebab-case, snake_case, camelCase or PascalCase
     * into its constituent lowercase tokens (e.g. "My-Multi-Dash-Model" or
     * "myMultiDashModel" both yield ["my", "multi", "dash", "model"]).
     */
    static List<String> splitNameTokens(String input) {
        List<String> tokens = new ArrayList<>();
        if (input == null || input.isEmpty()) {
            return tokens;
        }
        // First split on explicit separators.
        String[] separated = input.split("[\\-_\\s.]+");
        Pattern camelBoundary = Pattern.compile(
                "(?<=[a-z0-9])(?=[A-Z])|(?<=[A-Z])(?=[A-Z][a-z])");
        for (String chunk : separated) {
            if (chunk.isEmpty()) {
                continue;
            }
            for (String piece : camelBoundary.split(chunk)) {
                if (!piece.isEmpty()) {
                    tokens.add(piece.toLowerCase());
                }
            }
        }
        return tokens;
    }

    static String firstUpper(String s) {
        if (s == null || s.isEmpty()) return s;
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
