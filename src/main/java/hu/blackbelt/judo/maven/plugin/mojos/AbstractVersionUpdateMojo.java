package hu.blackbelt.judo.maven.plugin.mojos;

import hu.blackbelt.judo.maven.plugin.api.Log;
import hu.blackbelt.judo.maven.plugin.api.MavenLog;
import hu.blackbelt.judo.maven.plugin.modules.Environment;
import org.apache.maven.execution.MavenSession;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugin.BuildPluginManager;
import org.apache.maven.plugin.MojoExecution;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.project.MavenProject;
import org.apache.maven.wagon.Wagon;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.artifact.Artifact;
import org.eclipse.aether.artifact.DefaultArtifact;
import org.eclipse.aether.repository.RemoteRepository;
import org.eclipse.aether.resolution.ArtifactRequest;
import org.eclipse.aether.resolution.ArtifactResolutionException;
import org.eclipse.aether.resolution.ArtifactResult;

import java.io.*;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public abstract class AbstractVersionUpdateMojo extends AbstractMojo {

    private final org.apache.maven.repository.RepositorySystem repositorySystem;
    private final org.eclipse.aether.RepositorySystem aetherRepositorySystem;
    private final BuildPluginManager pluginManager;
    private final Map<String, Wagon> wagonMap;

    @Parameter(defaultValue = "${project}", readonly = true)
    public MavenProject project;

    @Parameter(defaultValue = "${repositorySystemSession}", readonly = true, required = true)
    public RepositorySystemSession repoSession;

    @Parameter(defaultValue = "${project.remoteProjectRepositories}", readonly = true, required = true)
    public List<RemoteRepository> repositories;

    @Parameter(defaultValue = "${session}", readonly = true)
    protected MavenSession mavenSession;

    @Parameter(defaultValue = "${mojoExecution}", required = true, readonly = true)
    private MojoExecution mojoExecution;


    @Parameter(defaultValue = "${reactorProjects}", required = true, readonly = true)
    protected List<MavenProject> reactorProjects;

    @Parameter(name = "updateChannel", defaultValue = "develop", property = "judo-version-update-channel", required = false)
    String updateChannel;


    /**
     * Whether to allow the major version number to be changed.
     *
     */
    @Parameter(property = "allowMajorUpdates", defaultValue = "true")
    protected boolean allowMajorUpdates;

    /**
     * <p>Whether to allow the minor version number to be changed.</p>
     *
     * <p><b>Note: {@code false} also implies {@linkplain #allowMajorUpdates} {@code false}</b></p>
     *
     */
    @Parameter(property = "allowMinorUpdates", defaultValue = "true")
    protected boolean allowMinorUpdates;

    /**
     * <p>Whether to allow the incremental version number to be changed.</p>
     *
     * <p><b>Note: {@code false} also implies {@linkplain #allowMajorUpdates}
     * and {@linkplain #allowMinorUpdates} {@code false}</b></p>
     *
     */
    @Parameter(property = "allowIncrementalUpdates", defaultValue = "true")
    protected boolean allowIncrementalUpdates;

    /**
     * <p>Allows specifying ignored versions directly
     * for {@code -D} property usage.</p>
     *
     * <p>
     * Example: {@code "1\.0\.1,.+-M.,.*-SNAPSHOT"}
     * </p>
     *
     */
    @Parameter(property = "judo-version-ignore")
    protected Set<String> ignoredVersions;

    /**
     * URI of a ruleSet file containing the rules that control how to compare
     * version numbers. The URI could be either a Wagon URI or a classpath URI
     * (e.g. <code>classpath:///package/sub/package/rules.xml</code>).
     *
     */
    @Parameter(property = "judo-version-rules")
    private String rulesUri;


    /**
     * settings.xml's server id for the URL. This is used when wagon needs extra authentication information.
     *
     */
    @Parameter(property = "judo-version-rules-serverId", defaultValue = "serverId")
    private String serverId;

    protected Log log;
    protected Environment environment;


    public AbstractVersionUpdateMojo(
            org.apache.maven.repository.RepositorySystem repositorySystem,
            org.eclipse.aether.RepositorySystem aetherRepositorySystem,
            BuildPluginManager buildPluginManager,
            Map<String, Wagon> wagonMap) {
        this.repositorySystem = repositorySystem;
        this.aetherRepositorySystem = aetherRepositorySystem;
        this.pluginManager = buildPluginManager;
        this.wagonMap = wagonMap;

    }

    public void init() {

        log = new MavenLog(getLog());

        environment = Environment.builder()
                .project(project)
                .updateChannel(updateChannel)
                .mavenSession(mavenSession)
                .pluginManager(pluginManager)
                .serverId(serverId)
                .mojoExecution(mojoExecution)
                .aetherRepositorySystem(aetherRepositorySystem)
                .repositorySystem(repositorySystem)
                .wagonMap(wagonMap)
                .ignoredVersions(ignoredVersions)
                .rulesUri(rulesUri)
                .log(log)
                .mavenLog(getLog())
                .build();

    };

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

}
