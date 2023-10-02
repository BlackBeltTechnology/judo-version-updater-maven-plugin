package hu.blackbelt.judo.maven.plugin.modules;

import com.google.common.collect.ImmutableSet;
import hu.blackbelt.judo.maven.plugin.api.Log;
import lombok.Builder;
import lombok.NonNull;
import org.apache.maven.artifact.Artifact;
import org.apache.maven.artifact.DefaultArtifact;
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.artifact.versioning.InvalidVersionSpecificationException;
import org.apache.maven.artifact.versioning.VersionRange;
import org.apache.maven.model.Dependency;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;
import org.codehaus.mojo.versions.api.*;
import org.codehaus.mojo.versions.ordering.InvalidSegmentException;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;

import static java.util.Optional.empty;
import static java.util.Optional.of;
import static org.codehaus.mojo.versions.api.Segment.*;
import static org.twdata.maven.mojoexecutor.MojoExecutor.*;

@Builder
public class GetLatestJudoVersionsArtifactVersion {

    @NonNull final Environment environment;
    @NonNull final Log log;

    @Builder.Default
    boolean allowMajorUpdates = true;

    @Builder.Default
    boolean allowMinorUpdates = true;

    @Builder.Default
    boolean allowIncrementalUpdates = true;

    @Builder.Default
    final String channel = "develop";

    @Builder.Default
    final String currentVersion = "0";


    public Optional<ArtifactVersion> getLatestJudoVersion() throws MojoExecutionException {
        Dependency dependency = new Dependency();
        dependency.setGroupId("hu.blackbelt.judo");
        dependency.setArtifactId("judo-versions");

        Optional<Segment> unchangedSegment = allowMajorUpdates && allowMinorUpdates && allowIncrementalUpdates
                ? empty()
                : allowMinorUpdates && allowIncrementalUpdates
                ? of(MAJOR)
                : allowIncrementalUpdates ? of(MINOR) : of(INCREMENTAL);


        Artifact artifact = environment.getHelper().createDependencyArtifact(dependency);
        Optional<ArtifactVersion> winner = Optional.empty();
        try {
            winner = environment.getHelper().lookupArtifactVersions(artifact, false)
                    .getNewestVersion("0", unchangedSegment, false, false);
        } catch (VersionRetrievalException | InvalidSegmentException e) {
            throw new MojoExecutionException("Could not retrieve version: ", e);
        }
        return  winner;
    }
}
