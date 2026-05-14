package hu.blackbelt.judo.maven.plugin.mojos;

import hu.blackbelt.judo.maven.plugin.modules.GetLatestJudoVersionsArtifactVersion;
import hu.blackbelt.judo.maven.plugin.util.ModelNameNormalizer;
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

        // JNG-6395: canonicalize the user-supplied modelName to PascalCase once,
        // at the entry point. All downstream slots (ESM file path, model.name,
        // generator parameters, Maven artifactIds) derive from this single form.
        modelName = ModelNameNormalizer.toPascalCase(modelName);
        getLog().info("Canonical model name: " + modelName);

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
        Properties overridedProperties = new Properties();
        if (judoMetaEsmVersion != null && !judoMetaEsmVersion.isBlank()) {
            overridedProperties.put(JUDO_META_ESM_VERSION, judoMetaEsmVersion);
        }
        if (judoEsmFullstackProjectTemplateVersion != null && !judoEsmFullstackProjectTemplateVersion.isBlank()) {
            overridedProperties.put(JUDO_ESM_FULLSTACK_PROJECT_TEMPLATE_VERSION, judoEsmFullstackProjectTemplateVersion);
        }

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
                            element(name("modelName"), modelName),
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
                            element(name("esm"), "${basedir}/model/" + modelName + ".model"),
                            element(name("parameterDirectory"), "${basedir}"),
                            element(name("destination"), "${basedir}/application"),
                            element(name("templateParameters"),
                                    element(name("createdModelName"), modelName),
                                    element(name("groupId"), projectGroupId),
                                    element(name("projectPostfix"), "-application"),
                                    // JNG-6395: artifactId/modelArtifactId are accepted by the
                                    // generator plugin but the fullstack-project templates derive
                                    // their actual Maven coordinates from {{ lowerCase model.name }}.
                                    // Since modelName is now canonicalized to PascalCase upstream,
                                    // {{ lowerCase model.name }} yields a consistent lowercase form
                                    // (e.g. "newtestmodel") across all input casings. Passing
                                    // modelName.toLowerCase() here keeps the parameter sensible if
                                    // a downstream template ever starts consuming it.
                                    element(name("artifactId"), modelName.toLowerCase()),
                                    element(name("version"), "1.0.0-SNAPSHOT"),
                                    element(name("modelGroupId"), projectGroupId),
                                    element(name("modelArtifactId"), modelName.toLowerCase()),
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
}
