package org.refactorfirst.gradlereport;

import java.io.File;
import org.gradle.api.DefaultTask;
import org.gradle.api.tasks.TaskAction;
import org.refactorfirst.report.SimpleHtmlReport;

public class SimpleHtmlReportTask extends DefaultTask {

    @TaskAction
    public void generate() {
        RefactorFirstExtension ext = getProject().getExtensions().findByType(RefactorFirstExtension.class);
        if (ext == null) {
            ext = new RefactorFirstExtension();
        }

        final String projectName = ext.getProjectName() != null ? ext.getProjectName() : getProject().getName();
        final String projectVersion = ext.getProjectVersion() != null ? ext.getProjectVersion() : String.valueOf(getProject().getVersion());
        final File baseDir = getProject().getProjectDir();
        final File outputDir = ext.resolveOutputDir(baseDir);

        SimpleHtmlReport htmlReport = new SimpleHtmlReport();
        htmlReport.execute(
                ext.getBackEdgeAnalysisCount(),
                ext.isAnalyzeCycles(),
                ext.isShowDetails(),
                ext.isMinifyHtml(),
                ext.isExcludeTests(),
                ext.getTestSourceDirectory(),
                projectName,
                projectVersion,
                baseDir,
                RefactorFirstPlugin.relativizeToProject(baseDir, outputDir)
        );
    }
}
