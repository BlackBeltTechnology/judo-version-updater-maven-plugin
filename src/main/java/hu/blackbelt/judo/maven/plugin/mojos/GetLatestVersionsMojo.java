package hu.blackbelt.judo.maven.plugin.mojos;

import hu.blackbelt.judo.maven.plugin.modules.GetLatestJudoVersionsArtifactVersion;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.InvalidVersionSpecificationException;
import org.apache.maven.artifact.versioning.VersionRange;
import org.apache.maven.model.Dependency;
import org.apache.maven.plugin.BuildPluginManager;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.MojoFailureException;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.plugins.annotations.ResolutionScope;
import org.apache.maven.repository.RepositorySystem;
import org.apache.maven.wagon.Wagon;
import org.codehaus.mojo.versions.api.*;
import org.codehaus.mojo.versions.ordering.InvalidSegmentException;

import javax.inject.Inject;
import java.io.File;
import java.util.Map;
import java.util.Optional;

import static java.util.Optional.empty;
import static java.util.Optional.of;
import static org.codehaus.mojo.versions.api.Segment.*;

@Mojo(
        name = "update-judo-versions",
        defaultPhase = LifecyclePhase.VALIDATE,
        requiresDependencyResolution = ResolutionScope.COMPILE_PLUS_RUNTIME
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
    @Parameter(name = "versionsProperties", defaultValue = "${project.basedir}/judo-version.properties", property = "judo-version-properties", required = false)
    File versionsProperties;

    public void execute() throws MojoExecutionException, MojoFailureException {
        init();

        ArtifactVersion judoVersion = GetLatestJudoVersionsArtifactVersion.builder()
                    .log(log)
                    .channel(updateChannel)
                    .environment(environment)
                    .allowIncrementalUpdates(allowIncrementalUpdates)
                    .allowMajorUpdates(allowMajorUpdates)
                    .allowMinorUpdates(allowMinorUpdates)
                    .build()
                    .getLatestJudoVersion().orElseThrow(() -> new MojoFailureException("Could not get JUDO version"));

        getLog().info("Resolved judo version: " + judoVersion.toString());
    }
}
