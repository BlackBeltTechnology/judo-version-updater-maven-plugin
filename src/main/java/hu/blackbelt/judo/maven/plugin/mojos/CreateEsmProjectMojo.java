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

import org.codehaus.plexus.util.xml.Xpp3Dom;

import javax.inject.Inject;
import java.io.File;
import java.util.Map;
import java.util.Properties;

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
        // into normalized forms for each downstream slot type. See ModelNameDerivation.
        ModelNameDerivation.Derived n = ModelNameDerivation.of(modelName);

        getLog().info("Derived model names: pascal=" + n.pascal() + " camel=" + n.camel()
                + " kebab=" + n.kebab() + " snake=" + n.snake());

        Properties overridedProperties = buildOverridedProperties(
                n, judoMetaEsmVersion, judoEsmFullstackProjectTemplateVersion);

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
                    buildCreateConfiguration(n, projectGroupId, esmFullStackTemplateVersion),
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
                    buildGenerateConfiguration(n, projectGroupId, esmFullStackTemplateVersion),
                    executionEnvironment(
                            project,
                            mavenSession,
                            pluginManager
                    )
            );
        }
    }

    /**
     * Build the merged property set that gets written into {@code judo-version.properties}.
     * Exposed package-private so unit tests can pin the contract without spinning up Maven.
     * Optional {@code judoMetaEsmVersion} / {@code judoEsmFullstackProjectTemplateVersion}
     * overrides are only included when non-blank.
     */
    static Properties buildOverridedProperties(ModelNameDerivation.Derived n,
                                               String judoMetaEsmVersion,
                                               String judoEsmFullstackProjectTemplateVersion) {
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
        overridedProperties.put("modelNamePascal", n.pascal());
        overridedProperties.put("modelNameCamel", n.camel());
        overridedProperties.put("modelNameKebab", n.kebab());
        overridedProperties.put("modelNameSnake", n.snake());
        overridedProperties.put("javaPackageName", n.javaPackageName());
        overridedProperties.put("modelDisplayName", n.displayName());
        return overridedProperties;
    }

    /**
     * Configuration tree for the {@code judo-esm-generator-maven-plugin:create} invocation.
     * Uses PascalCase as the canonical model name so the {@code .model} XMI {@code name}
     * attribute is always a legal Java identifier.
     */
    static Xpp3Dom buildCreateConfiguration(ModelNameDerivation.Derived n,
                                            String projectGroupId,
                                            String esmFullStackTemplateVersion) {
        return configuration(
                element(name("modelName"), n.pascal()),
                element(name("groupId"), projectGroupId),
                element("uris",
                        element("uri", "mvn:hu.blackbelt.judo.template:judo-esm-fullstack-project-template-common:"
                                + esmFullStackTemplateVersion),
                        element("uri", "mvn:hu.blackbelt.judo.template:judo-esm-fullstack-project-template-root:"
                                + esmFullStackTemplateVersion)
                )
        );
    }

    /**
     * Configuration tree for the {@code judo-esm-generator-maven-plugin:generate} invocation.
     * The full set of derived modelName variants is passed via {@code <templateParameters>},
     * the Maven {@code artifactId} / {@code modelArtifactId} are the kebab form, and the
     * {@code esm} path uses the Pascal form for the {@code .model} filename.
     */
    static Xpp3Dom buildGenerateConfiguration(ModelNameDerivation.Derived n,
                                              String projectGroupId,
                                              String esmFullStackTemplateVersion) {
        return configuration(
                element("uris",
                        element("uri", "mvn:hu.blackbelt.judo.template:judo-esm-fullstack-project-template-common:"
                                + esmFullStackTemplateVersion),
                        element("uri", "mvn:hu.blackbelt.judo.template:judo-esm-fullstack-project-template-application:"
                                + esmFullStackTemplateVersion)
                ),
                element(name("type"), "fullstack-project"),
                element(name("esm"), "${basedir}/model/" + n.pascal() + ".model"),
                element(name("parameterDirectory"), "${basedir}"),
                element(name("destination"), "${basedir}/application"),
                element(name("templateParameters"),
                        element(name("createdModelName"), n.pascal()),
                        element(name("modelName"), n.pascal()),
                        element(name("modelNamePascal"), n.pascal()),
                        element(name("modelNameCamel"), n.camel()),
                        element(name("modelNameKebab"), n.kebab()),
                        element(name("modelNameSnake"), n.snake()),
                        element(name("javaPackageName"), n.javaPackageName()),
                        element(name("modelDisplayName"), n.displayName()),
                        element(name("groupId"), projectGroupId),
                        element(name("projectPostfix"), "-application"),
                        element(name("artifactId"), n.kebab()),
                        element(name("version"), "1.0.0-SNAPSHOT"),
                        element(name("modelGroupId"), projectGroupId),
                        element(name("modelArtifactId"), n.kebab()),
                        element(name("modelVersion"), "1.0.0-SNAPSHOT")
                )
        );
    }

}
