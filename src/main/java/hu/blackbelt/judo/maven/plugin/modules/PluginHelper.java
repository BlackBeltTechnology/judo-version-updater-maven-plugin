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
import org.apache.maven.artifact.versioning.ArtifactVersion;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.BuildPluginManager;
import org.apache.maven.plugin.MojoExecution;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.project.MavenProject;
import org.apache.maven.repository.RepositorySystem;
import org.apache.maven.wagon.Wagon;
import org.codehaus.mojo.versions.api.DefaultVersionsHelper;
import org.codehaus.mojo.versions.api.VersionsHelper;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.artifact.Artifact;
import org.eclipse.aether.repository.RemoteRepository;
import org.eclipse.aether.resolution.ArtifactRequest;
import org.eclipse.aether.resolution.ArtifactResolutionException;
import org.eclipse.aether.resolution.ArtifactResult;

import java.io.*;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

@Builder
public class PluginHelper {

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

    @NonNull
    RepositorySystemSession repoSession;

    @NonNull
    List<RemoteRepository> repositories;

    private VersionsHelper helper;

    RepositorySystem repositorySystem;
    org.eclipse.aether.RepositorySystem aetherRepositorySystem;
    Map<String, Wagon> wagonMap;
    String serverId;

    public VersionsHelper getVersionHelper() throws MojoExecutionException {

        if (helper == null) {
            if (Strings.isNullOrEmpty(rulesUri)) {
                // TODO: Extternalize
                if (rulesUri == null || rulesUri.isBlank()) {
                    rulesUri =  "https://nexus.judo.technology/repository/judo-versions/version-ruleset-" + updateChannel + ".xml";
                }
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

    public Properties updateVersionsProperties(String groupId, String artifactId, ArtifactVersion judoVersion, File versionsProperties, Properties overridedProperties) throws MojoExecutionException {
        Properties properties = readVersionsProperties(versionsProperties);
        Properties merged = mergeWithArtifactProperties(properties, groupId, artifactId, judoVersion, versionsProperties);
        if (overridedProperties != null) {
            Enumeration enumeration = overridedProperties.keys();
            while (enumeration.hasMoreElements()) {
                String key = enumeration.nextElement().toString();
                merged.put(key, overridedProperties.getProperty(key));
            }
        }
        try {
            versionsProperties.getParentFile().mkdirs();
            merged.store(new FileOutputStream(versionsProperties), null);
        } catch (IOException e) {
            throw new MojoExecutionException("Could not store versions.properties: ", e);
        }

        return merged;
    }

    public Properties readVersionsProperties(File versionsProperties) throws MojoExecutionException {
        Properties originalProperties = new Properties();
        if (versionsProperties.exists()) {
            try {
                originalProperties.load(new FileInputStream(versionsProperties));
            } catch (IOException e) {
                throw new MojoExecutionException("Could not read: " + versionsProperties.getAbsolutePath(), e);
            }
        }
        return originalProperties;
    }

    public Properties mergeWithArtifactProperties(Properties originalProperties, String groupId, String artifactId, ArtifactVersion judoVersion, File versionsProperties) throws MojoExecutionException {
        org.eclipse.aether.artifact.DefaultArtifact defaultArtifact = new org.eclipse.aether.artifact.DefaultArtifact(
                groupId, artifactId, "jar", judoVersion.toString());

        Properties properties = new Properties(originalProperties);
        try {
            InputStream is = getStreamFromArchive(getArtifact(defaultArtifact), "versions.properties");
            Properties artifactVersionProperties = new Properties();
            artifactVersionProperties.load(is);

            Enumeration enumeration = artifactVersionProperties.keys();
            while (enumeration.hasMoreElements()) {
                String key = enumeration.nextElement().toString();
                properties.put(key, artifactVersionProperties.getProperty(key));
            }
        } catch (IOException e) {
            throw new MojoExecutionException("Could not get versions.properties: ", e);
        }
        return properties;
    }

    /**
     * Get the inputsream of file in ZIP/JAR
     * @param zipFile
     * @param fileNameInJar
     * @return
     * @throws IOException
     */
    public InputStream getStreamFromArchive(File zipFile, String fileNameInJar) throws IOException, MojoExecutionException {
        ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile));

        ZipEntry zipEntry = zis.getNextEntry();
        while (zipEntry != null){
            if (!zipEntry.isDirectory()) {
                String fileName = zipEntry.getName();
                if (fileName.equals(fileNameInJar)) {
                    // Test if file presented that case copy from source directory
                    return zis;
                }
            }
            zipEntry = zis.getNextEntry();
        }
        return null;
    }

    /**
     * Get the artifact file from the given url.
     * @param artifact
     * @return
     * @throws MojoExecutionException
     */
    public File getArtifact(Artifact artifact) throws MojoExecutionException {
        ArtifactRequest req = new ArtifactRequest().setRepositories(this.repositories).setArtifact(artifact);
        ArtifactResult resolutionResult;
        try {
            resolutionResult = aetherRepositorySystem.resolveArtifact(repoSession, req);

        } catch (ArtifactResolutionException e) {
            throw new MojoExecutionException("Artifact " + artifact.toString() + " could not be resolved.", e);
        }

        // The file should exists, but we never know.
        File file = resolutionResult.getArtifact().getFile();
        if (file == null || !file.exists()) {
            log.warn("Artifact " + artifact.toString() + " has no attached file. Its content will not be copied in the target model directory.");
        }
        return file;
    }



}
