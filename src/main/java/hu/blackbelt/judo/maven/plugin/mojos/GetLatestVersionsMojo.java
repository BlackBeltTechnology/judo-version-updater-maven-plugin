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
import java.io.*;
import java.util.Enumeration;
import java.util.Map;
import java.util.Properties;

@Mojo(
        name = "update-judo-versions",
        defaultPhase = LifecyclePhase.VALIDATE,
        requiresProject = false,
        requiresDependencyResolution = ResolutionScope.NONE
)
public class GetLatestVersionsMojo extends AbstractVersionUpdateMojo {

    @Inject
    public GetLatestVersionsMojo(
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

        pluginHelper.updateVersionsProperties(versionsGroupId, versionsArtifactId, judoVersion, versionsProperties, null);
    }

}
