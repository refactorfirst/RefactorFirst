package org.refactorfirst.mavenreport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.maven.model.Model;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Maven gives the project it makes up for a folder with no pom.xml the version "1". That is not the
 * project's version, so a goal hands the report a version only when there is a pom.xml or one was given.
 */
class PomVersionTest {

    @Test
    void noPom_andNoVersionGiven_handsOnNoVersion(@TempDir Path folder) {
        assertNull(PomVersion.of(null, standIn(folder)));
    }

    @Test
    void noPom_aGivenVersionIsKept_evenWhenItIsOne(@TempDir Path folder) {
        assertEquals("1", PomVersion.of("1", standIn(folder)));
        assertEquals("2026.12", PomVersion.of("2026.12", standIn(folder)));
    }

    @Test
    void noPomFileAtAll_handsOnOnlyAGivenVersion() {
        MavenProject noFile = new MavenProject(new Model());
        noFile.getModel().setVersion("1");

        assertNull(PomVersion.of(null, noFile));
        assertEquals("1", PomVersion.of("1", noFile));
    }

    @Test
    void aPom_handsOnItsVersion(@TempDir Path folder) throws Exception {
        assertEquals("2.3", PomVersion.of(null, withPom(folder, "2.3")));
    }

    @Test
    void aPom_aGivenVersionWins(@TempDir Path folder) throws Exception {
        assertEquals("9", PomVersion.of("9", withPom(folder, "2.3")));
    }

    /** As Maven makes it for a folder with no pom.xml: version "1" and no pom file. */
    private static MavenProject standIn(Path folder) {
        Model model = new Model();
        model.setName("Maven Stub Project (No POM)");
        model.setVersion("1");
        MavenProject project = new MavenProject(model);
        project.setFile(folder.resolve("pom.xml").toFile());
        return project;
    }

    private static MavenProject withPom(Path folder, String version) throws Exception {
        File pom = Files.writeString(folder.resolve("pom.xml"), "<project/>").toFile();
        Model model = new Model();
        model.setName("Shop");
        model.setVersion(version);
        MavenProject project = new MavenProject(model);
        project.setFile(pom);
        return project;
    }
}
