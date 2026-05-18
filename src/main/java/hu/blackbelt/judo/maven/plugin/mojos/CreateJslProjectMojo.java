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
        name = "create-jsl-judo-karaf-project",
        defaultPhase = LifecyclePhase.VALIDATE,
        requiresProject = false,
        requiresDependencyResolution = ResolutionScope.NONE
)
public class CreateJslProjectMojo extends AbstractVersionUpdateMojo {

    public static final String JUDO_META_JSL_VERSION = "judo-meta-jsl-version";
    public static final String JUDO_JSL_FULLSTACK_KARAF_PROJECT_TEMPLATE_VERSION = "judo-jsl-fullstack-karaf-project-template-version";

    @Inject
    public CreateJslProjectMojo(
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


    @Parameter(name = "judoMetaJslVersion", property = "judo-meta-jsl-version", required = false)
    String judoMetaJslVersion;

    @Parameter(name = "judoJslFullstackProjectTemplateVersion", property = "judo-jsl-fullstack-karaf-project-template-version", required = false)
    String judoJslFullstackProjectTemplateVersion;

    public void execute() throws MojoExecutionException, MojoFailureException {
        init();

        // JNG-6395: canonicalize the user-supplied modelName to PascalCase once,
        // at the entry point. All downstream slots derive from this single form.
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
        if (judoMetaJslVersion != null && !judoMetaJslVersion.isBlank()) {
            overridedProperties.put(JUDO_META_JSL_VERSION, judoMetaJslVersion);
        }
        if (judoJslFullstackProjectTemplateVersion != null && !judoJslFullstackProjectTemplateVersion.isBlank()) {
            overridedProperties.put(JUDO_JSL_FULLSTACK_KARAF_PROJECT_TEMPLATE_VERSION, judoJslFullstackProjectTemplateVersion);
        }

        getLog().info(overridedProperties.toString());

        Properties properties = pluginHelper.updateVersionsProperties(versionsGroupId, versionsArtifactId, judoVersion,
                versionsProperties, overridedProperties);

        if (properties.containsKey(JUDO_META_JSL_VERSION) && properties.containsKey(JUDO_JSL_FULLSTACK_KARAF_PROJECT_TEMPLATE_VERSION)) {
            String jslVersion = properties.get(JUDO_META_JSL_VERSION).toString();
            String jslFullStackTemplateVersion = properties.get(JUDO_JSL_FULLSTACK_KARAF_PROJECT_TEMPLATE_VERSION).toString();

            executeMojo(
                    plugin(
                            groupId("hu.blackbelt.judo.meta"),
                            artifactId("judo-jsl-generator-maven-plugin"),
                            version(jslVersion)
                    ),
                    goal("create"),
                    configuration(
                            element(name("modelName"), modelName),
                            element(name("groupId"), projectGroupId),
                            element(name("srcModelTarget"), "${basedir}/target/classes/model"),
                            element(name("modelDirectory"), "${basedir}/src/main/model"),
                            element(name("destination"), "${basedir}"),
                            element("uris",
                                    element("uri", "mvn:hu.blackbelt.judo.template:judo-jsl-fullstack-karaf-project-template-common:"
                                            + jslFullStackTemplateVersion),
                                    element("uri", "mvn:hu.blackbelt.judo.template:judo-jsl-fullstack-karaf-project-template-root:"
                                            + jslFullStackTemplateVersion)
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
                            artifactId("judo-jsl-generator-maven-plugin"),
                            version(jslVersion)
                    ),
                    goal("generate"),
                    configuration(
                            element("uris",
                                    element("uri", "mvn:hu.blackbelt.judo.template:judo-jsl-fullstack-karaf-project-template-common:"
                                            + jslFullStackTemplateVersion),
                                    element("uri", "mvn:hu.blackbelt.judo.template:judo-jsl-fullstack-karaf-project-template-application:"
                                            + jslFullStackTemplateVersion)
                            ),
                            element(name("type"), "fullstack-project"),
                            element(name("sources"), "${basedir}/src/main/model"),
                            element(name("srcModelTarget"), "${basedir}/target/classes/model"),
                            element(name("destination"), "${basedir}/application"),
                            element(name("templateParameters"),
                                    element(name("groupId"), projectGroupId),
                                    element(name("projectPostfix"), "-application"),
                                    // JNG-6395: see CreateEsmProjectMojo for rationale.
                                    // modelName is already canonicalized PascalCase; .toLowerCase()
                                    // yields a stable jammed-lowercase form across input casings.
                                    element(name("artifactId"), modelName.toLowerCase()),
                                    element(name("version"), "1.0.0-SNAPSHOT")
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
