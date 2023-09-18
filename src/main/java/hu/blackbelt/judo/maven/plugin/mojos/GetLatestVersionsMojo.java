package hu.blackbelt.judo.maven.plugin.mojos;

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
import org.codehaus.mojo.versions.api.Property;
import org.codehaus.mojo.versions.api.VersionsHelper;

import javax.inject.Inject;
import java.io.File;
import java.util.Map;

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

        /*
        GetLatestJudoVersionsArtifactVersion.builder()
                .log(log)
                .channel(updateChannel)
                .environment(environment)
                .build()
                .execute();
         */

        /*
        <plugin>
            <groupId>org.codehaus.mojo</groupId>
            <artifactId>versions-maven-plugin</artifactId>
            <version>2.15.0</version>
            <executions>
                <execution>
                    <id>update-version-properties</id>
                    <phase>validate</phase>
                    <goals>
                        <goal>update-properties</goal>
                    </goals>
                    <configuration>
                        <properties>
                            <property>
                                <name>judo-version</name>
                                <dependencies>
                                    <dependency>
                                        <groupId>hu.blackbelt.judo</groupId>
                                        <artifactId>judo-versions</artifactId>
                                    </dependency>
                                </dependencies>
                            </property>
                        </properties>
                    </configuration>
                </execution>
            </executions>

            <configuration>
                <allowMajorUpdates>true</allowMajorUpdates>
                <allowMinorUpdates>true</allowMinorUpdates>
                <allowIncrementalUpdates>true</allowIncrementalUpdates>
                <generateBackupPoms>false</generateBackupPoms>

                <rulesUri>https://nexus.judo.technology/repository/judo-versions/version-ruleset-${judo-channel}.xml</rulesUri>
                <includes>
                    <include>hu.blackbelt.judo:judo-versions</include>
                </includes>
            </configuration>
        </plugin>
         */

        /*
        getHelper()
                        .getVersionPropertiesMap(VersionsHelper.VersionPropertiesMapRequest.builder()
                                .withMavenProject(getProject())
                                .withPropertyDefinitions(properties)
                                .withIncludeProperties(includeProperties)
                                .withExcludeProperties(excludeProperties)
                                .withAutoLinkItems(autoLinkItems)
                                .withIncludeParent(includeParent)
                                .build()));
         */

        Dependency dependency = new Dependency();
        dependency.setGroupId("hu.blackbelt.judo");
        dependency.setArtifactId("judo-versions");

        Property property = new Property();
        property.setName("judo-version");
        property.setDependencies(new Dependency[]{ dependency });

        environment.getHelper()
                .getVersionPropertiesMap(VersionsHelper.VersionPropertiesMapRequest.builder()
                        .withMavenProject(project)
                        .withPropertyDefinitions(new Property[]{ property })
                        .build());

        getLog().info("Judo versions artifact version: " + System.getProperty("judo-version"));
    }
}
