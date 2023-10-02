package hu.blackbelt.judo.maven.plugin.modules;

/*-
 * #%L
 * judo-version-updater-maven-plugin
 * %%
 * Copyright (C) 2018 - 2023 BlackBelt Technology
 * %%
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 *
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the Eclipse
 * Public License, v. 2.0 are satisfied: GNU General Public License, version 2
 * with the GNU Classpath Exception which is
 * available at https://www.gnu.org/software/classpath/license.html.
 *
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 * #L%
 */

import com.google.common.base.Strings;
import hu.blackbelt.judo.maven.plugin.api.Log;
import lombok.Builder;
import lombok.NonNull;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.model.Dependency;
import org.apache.maven.model.Plugin;
import org.apache.maven.plugin.BuildPluginManager;
import org.apache.maven.plugin.MojoExecution;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.project.MavenProject;
import org.apache.maven.repository.RepositorySystem;
import org.apache.maven.wagon.Wagon;
import org.codehaus.mojo.versions.api.DefaultVersionsHelper;
import org.codehaus.mojo.versions.api.VersionsHelper;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.errors.GitAPIException;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.RepositoryBuilder;
import org.twdata.maven.mojoexecutor.MojoExecutor;

import java.io.File;
import java.io.IOException;
import java.util.Map;
import java.util.Set;

import static org.twdata.maven.mojoexecutor.MojoExecutor.*;

@Builder
public class Environment {

    public static final String MAVEN_VERSIONS_PLUGIN_VERSION = "2.16.0";

    @NonNull
    MavenProject project;

    @NonNull
    MavenSession mavenSession;

    @NonNull
    BuildPluginManager pluginManager;

    @NonNull
    Log log;

    @NonNull
    MojoExecution mojoExecution;

    @NonNull
    Set<String> ignoredVersions;

    @NonNull
    String updateChannel;

    String rulesUri;

    @NonNull
    org.apache.maven.plugin.logging.Log mavenLog;

    private VersionsHelper helper;

    RepositorySystem repositorySystem;
    org.eclipse.aether.RepositorySystem aetherRepositorySystem;
    Map<String, Wagon> wagonMap;
    String serverId;

    public VersionsHelper getHelper() throws MojoExecutionException {

        if (helper == null) {
            if (Strings.isNullOrEmpty(rulesUri)) {
                // TODO: Extternalize
                rulesUri =  "https://nexus.judo.technology/repository/judo-versions/version-ruleset-" + updateChannel + ".xml";
            }
            helper = new DefaultVersionsHelper.Builder()
                    .withRepositorySystem(repositorySystem)
                    .withAetherRepositorySystem(aetherRepositorySystem)
                    .withWagonMap(wagonMap)
                    .withServerId(serverId)
                    .withRulesUri(rulesUri)
//                    .withRuleSet(ruleSet)
                    .withIgnoredVersions(ignoredVersions)
                    .withLog(mavenLog)
                    .withMavenSession(mavenSession)
                    .withMojoExecution(mojoExecution)
                    .build();
        }
        return helper;
    }

    public Dependency judoVersionsPlugin() {
        return dependency(
                "hu.blackbelt.judo",
                "judo-versions",
                "LATEST"
        );
    }

    public Plugin getMavenVersionsPlugin() {
        return plugin(
                groupId("org.codehaus.mojo"),
                artifactId("versions-maven-plugin"),
                version(MAVEN_VERSIONS_PLUGIN_VERSION)); //, Arrays.asList(judoVersionsPlugin()));
    }


    public File getProjectRoot() {
        MavenProject project = mavenSession.getCurrentProject();
        while (project.hasParent()) {
            project = project.getParent();
        }
        return project.getFile().getParentFile();
    }


    public Git getProjectGitRepository() throws IOException, GitAPIException {
        File gitMarker = new File(getProjectRoot(), ".git");
        log.info("Checking git: " + getProjectRoot());
        if (gitMarker.exists()) {
            Repository repo =
                    new RepositoryBuilder().findGitDir(getProjectRoot())
                            .build();
            Git git = Git.open(repo.getDirectory());
            return git;
            /*
            Git git = Git.open(getProjectRoot());
            if (!git.status().call().isClean()) {
                log.info("GIT state is dirty");
                git.stashCreate().call();
            }
            return git; */
        } else {
            log.warn("No git version");
        }
        return null;
    }

    /*
    public List<Dependency> getPluginDependecies(){
        List<Dependency> ret = new ArrayList<Dependency>();
        List<Plugin> plugins = project.getBuild().getPlugins();
        for (Plugin plugin : plugins) {
            if (plugin.getArtifactId().equals("generator-runner-maven-plugin")) {
                List<Dependency> dependencies = plugin.getDependencies();
                for (Dependency dependency : dependencies) {
                    ret.add(dependency);
                }
            }
        }
        return ret;
    }
    */

    public MojoExecutor.ExecutionEnvironment getExecutionEnvironment() {
        return executionEnvironment(
                project,
                mavenSession,
                pluginManager
        );
    }

}
