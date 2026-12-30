package org.refactorfirst.mavenreport;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.maven.model.Model;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.refactorfirst.report.ProjectLabel;

/**
 * The name and version a report shows when a goal runs, for every mix of a pom.xml or none, a name typed
 * or not and a version typed or not. Each row does what the five goals do: the typed name or Maven's
 * {@code ${project.name}}, the version through {@link PomVersion}, then {@link ProjectLabel}.
 */
class ProjectNameAndVersionShownTest {

    private static final String FOLDER = "shop-app";

    @ParameterizedTest(name = "pom.xml {0} (version {1}), name typed {2}, version typed {3} -> {4} {5}")
    @CsvSource(
            nullValues = "-",
            value = {
                // no pom.xml: Maven makes up "Maven Stub Project (No POM)", version "1"
                "no,  -,   -,     -,       shop-app, ''",
                "no,  -,   -,     1,       shop-app, 1",
                "no,  -,   -,     2026.12, shop-app, 2026.12",
                "no,  -,   North, -,       North,    ''",
                "no,  -,   North, 1,       North,    1",
                "no,  -,   North, 2026.12, North,    2026.12",
                // a pom.xml named Shop
                "yes, 2.3, -,     -,       Shop,     2.3",
                "yes, 1,   -,     -,       Shop,     1",
                "yes, 2.3, North, -,       North,    2.3",
                "yes, 2.3, -,     9,       Shop,     9",
                "yes, 2.3, North, 9,       North,    9",
                "yes, 1,   -,     1,       Shop,     1",
            })
    void theReportShowsTheTypedValuesFirst_thenThePom_thenTheFolder(
            String pom,
            String pomVersion,
            String typedName,
            String typedVersion,
            String expectedName,
            String expectedVersion,
            @TempDir Path tempDir)
            throws Exception {
        // Given
        Path folder = Files.createDirectory(tempDir.resolve(FOLDER));
        MavenProject project = "yes".equals(pom) ? withPom(folder, pomVersion) : standIn(folder);

        // When
        ProjectLabel shown = shown(project, typedName, typedVersion);

        // Then
        assertEquals(expectedName, shown.name(), "name");
        assertEquals(expectedVersion, shown.version(), "version");
    }

    /** What every goal hands the report. */
    private static ProjectLabel shown(MavenProject project, String typedName, String typedVersion) {
        String projectName = typedName != null ? typedName : project.getName();
        return ProjectLabel.of(projectName, PomVersion.of(typedVersion, project), project.getBasedir());
    }

    /** As Maven makes it for a folder with no pom.xml: the stand-in name, version "1", no pom file. */
    private static MavenProject standIn(Path folder) {
        Model model = new Model();
        model.setName("Maven Stub Project (No POM)");
        model.setVersion("1");
        MavenProject project = new MavenProject(model);
        project.setFile(folder.resolve("pom.xml").toFile());
        return project;
    }

    private static MavenProject withPom(Path folder, String version) throws Exception {
        Model model = new Model();
        model.setName("Shop");
        model.setVersion(version);
        MavenProject project = new MavenProject(model);
        project.setFile(
                Files.writeString(folder.resolve("pom.xml"), "<project/>").toFile());
        return project;
    }
}
