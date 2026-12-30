package org.refactorfirst.mavenreport;

import java.io.File;
import org.apache.maven.plugin.AbstractMojo;
import org.apache.maven.plugins.annotations.LifecyclePhase;
import org.apache.maven.plugins.annotations.Mojo;
import org.apache.maven.plugins.annotations.Parameter;
import org.apache.maven.plugins.annotations.ResolutionScope;
import org.apache.maven.project.MavenProject;
import org.refactorfirst.report.CsvReport;

@Mojo(
        name = "csvreport",
        defaultPhase = LifecyclePhase.SITE,
        requiresDependencyResolution = ResolutionScope.RUNTIME,
        requiresProject = false,
        threadSafe = true,
        inheritByDefault = false)
public class RefactorFirstMavenCsvReport extends AbstractMojo {

    @Parameter(property = "showDetails")
    private boolean showDetails;

    @Parameter(property = "projectName", defaultValue = "${project.name}")
    private String projectName;

    /** Given on the command line; without it the goal takes the pom.xml's version (see {@link PomVersion}). */
    @Parameter(property = "projectVersion")
    private String projectVersion;

    @Parameter(readonly = true, defaultValue = "${project}")
    private MavenProject project;

    @Parameter(property = "project.build.directory")
    protected File outputDirectory;

    @Override
    public void execute() {
        CsvReport csvReport = new CsvReport();
        csvReport.execute(
                showDetails,
                projectName,
                PomVersion.of(projectVersion, project),
                MavenReportOutputDirectory.resolve(project, outputDirectory),
                project.getBasedir());
    }
}
