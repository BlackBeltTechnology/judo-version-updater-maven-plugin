package hu.blackbelt.judo.maven.plugin.mojos;

import hu.blackbelt.judo.maven.plugin.modules.GetLatestJudoVersionsArtifactVersion;
import org.apache.maven.artifact.DefaultArtifact;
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
import org.eclipse.aether.artifact.Artifact;
import org.eclipse.aether.resolution.ArtifactRequest;
import org.eclipse.aether.resolution.ArtifactResolutionException;
import org.eclipse.aether.resolution.ArtifactResult;

import javax.inject.Inject;
import java.io.*;
import java.util.Enumeration;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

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
    @Parameter(name = "versionsProperties", defaultValue = "${project.basedir}/judo-version.properties", property = "judo-version.properties", required = false)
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
        org.eclipse.aether.artifact.DefaultArtifact defaultArtifact = new org.eclipse.aether.artifact.DefaultArtifact(
                "hu.blackbelt.judo", "judo-versions", "jar", judoVersion.toString());

        Properties originalProperties = new Properties();
        if (versionsProperties.exists()) {
            try {
                originalProperties.load(new FileInputStream(versionsProperties));
            } catch (IOException e) {
                throw new MojoExecutionException("Could not read: " + versionsProperties.getAbsolutePath(), e);
            }
        }

        try {
            InputStream is = getStreamFromArchive(getArtifact(defaultArtifact), "versions.properties");
            Properties artifactVersionProperties = new Properties();
            artifactVersionProperties.load(is);

            Enumeration enumeration = artifactVersionProperties.keys();
            while (enumeration.hasMoreElements()) {
                String key = enumeration.nextElement().toString();
                originalProperties.put(key, artifactVersionProperties.getProperty(key));
            }
            originalProperties.store(new FileOutputStream(versionsProperties), null);
        } catch (IOException e) {
            throw new MojoExecutionException("Could not get versions.properties: ", e);
        }
    }

}
