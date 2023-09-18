package hu.blackbelt.judo.maven.plugin.modules;

import hu.blackbelt.judo.maven.plugin.api.Log;
import lombok.Builder;
import lombok.NonNull;
import org.apache.maven.plugin.MojoExecutionException;

import static org.twdata.maven.mojoexecutor.MojoExecutor.*;

@Builder
public class GetLatestJudoVersionsArtifactVersion {

    @NonNull final Environment environment;
    @NonNull final Log log;

    @Builder.Default
    final String channel = "develop";

    public void execute() throws MojoExecutionException {
/*
        Dependency judoVersionsArtifact = new Dependency();
        judoVersionsArtifact.setArtifactId("judo-versions");
        judoVersionsArtifact.setGroupId("hu.blackbelt.judo");
 */
        /*
                                        <allowMajorUpdates>true</allowMajorUpdates>
                                <allowMinorUpdates>true</allowMinorUpdates>
                                <allowIncrementalUpdates>true</allowIncrementalUpdates>
                                <generateBackupPoms>false</generateBackupPoms>

                                <rulesUri>https://nexus.judo.technology/repository/judo-versions/version-ruleset-${judo-channel}.xml</rulesUri>
                                <includes>
                                    <include>hu.blackbelt.judo:judo-versions</include>
                                </includes>

         */

        executeMojo(
                environment.getMavenVersionsPlugin(),
                goal("set-properties"),
                configuration(
                        element("properties",
                                element("property",
                                        element("name", "judo-version"),
                                        element("dependencies",
                                                element("dependency",
                                                    element("groupId", "hu.blackbelt.judo"),
                                                    element("artifactId", "judo-versions")
                                                )
                                        )
                                )
                        )
                ),
                environment.getExecutionEnvironment()
        );
    }
}
