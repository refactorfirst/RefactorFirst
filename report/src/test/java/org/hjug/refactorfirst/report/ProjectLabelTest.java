package org.hjug.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The name and version a report shows, for every way the tool can be started. */
class ProjectLabelTest {

    private static final String MAVEN_STUB = "Maven Stub Project (No POM)";

    @Test
    void pomNameAndVersionAreKept(@TempDir Path tempDir) throws Exception {
        Files.createFile(tempDir.resolve("Other.sln"));

        ProjectLabel label = ProjectLabel.of("My App", "2.0.1", tempDir.toFile());

        assertEquals("My App", label.name());
        assertEquals("2.0.1", label.version());
    }

    @Test
    void noPom_usesTheSolutionName(@TempDir Path tempDir) throws Exception {
        Files.createFile(tempDir.resolve("Acme.Shop.sln"));

        assertEquals(
                "Acme.Shop", ProjectLabel.of(MAVEN_STUB, "1", tempDir.toFile()).name());
    }

    @Test
    void noPom_usesTheNewSolutionFormatName(@TempDir Path tempDir) throws Exception {
        Files.createFile(tempDir.resolve("Acme.slnx"));

        assertEquals("Acme", ProjectLabel.of(MAVEN_STUB, "1", tempDir.toFile()).name());
    }

    @Test
    void noPom_severalSolutions_usesTheFirstByName(@TempDir Path tempDir) throws Exception {
        Files.createFile(tempDir.resolve("Zeta.sln"));
        Files.createFile(tempDir.resolve("Alpha.sln"));

        assertEquals("Alpha", ProjectLabel.of(MAVEN_STUB, "1", tempDir.toFile()).name());
    }

    @Test
    void noPom_noSolution_usesTheAnalysedFolderName(@TempDir Path tempDir) throws Exception {
        Path folder = Files.createDirectory(tempDir.resolve("acme-shop"));

        assertEquals(
                "acme-shop", ProjectLabel.of(MAVEN_STUB, "1", folder.toFile()).name());
    }

    @Test
    void noPom_solutionInASubfolderIsNotUsed(@TempDir Path tempDir) throws Exception {
        Path folder = Files.createDirectory(tempDir.resolve("acme-shop"));
        Files.createFile(Files.createDirectory(folder.resolve("server")).resolve("Server.sln"));

        assertEquals(
                "acme-shop", ProjectLabel.of(MAVEN_STUB, "1", folder.toFile()).name());
    }

    @Test
    void folderGivenAsDot_usesItsRealName(@TempDir Path tempDir) throws Exception {
        Path folder = Files.createDirectory(tempDir.resolve("acme-shop"));

        assertEquals(
                "acme-shop",
                ProjectLabel.of(MAVEN_STUB, "1", new File(folder.toFile(), ".")).name());
    }

    @Test
    void noFolderGiven_usesTheFolderTheCommandWasStartedIn() {
        String startedIn = Path.of("").toAbsolutePath().getFileName().toString();

        assertEquals(startedIn, ProjectLabel.of(MAVEN_STUB, "1", null).name());
    }

    @Test
    void commandLineWithoutAName_usesTheSolutionName(@TempDir Path tempDir) throws Exception {
        Files.createFile(tempDir.resolve("Acme.sln"));

        assertEquals("Acme", ProjectLabel.of(null, null, tempDir.toFile()).name());
        assertEquals("Acme", ProjectLabel.of("  ", "", tempDir.toFile()).name());
    }

    @Test
    void unresolvedMavenPlaceholderCountsAsNoName(@TempDir Path tempDir) throws Exception {
        Files.createFile(tempDir.resolve("Acme.sln"));

        ProjectLabel label = ProjectLabel.of("${project.name}", "${project.version}", tempDir.toFile());

        assertEquals("Acme", label.name());
        assertEquals("", label.version());
    }

    @Test
    void noPom_showsNoVersion(@TempDir Path tempDir) {
        // with no pom.xml the Maven goals pass the stand-in name and no version (PomVersion)
        assertEquals("", ProjectLabel.of(MAVEN_STUB, null, tempDir.toFile()).version());
        assertEquals("", ProjectLabel.of(null, null, tempDir.toFile()).version());
        assertEquals("", ProjectLabel.of(null, " ", tempDir.toFile()).version());
    }

    @Test
    void noPom_aGivenVersionIsKept(@TempDir Path tempDir) {
        assertEquals(
                "2026.12",
                ProjectLabel.of(MAVEN_STUB, "2026.12", tempDir.toFile()).version());
        assertEquals("7", ProjectLabel.of(null, "7", tempDir.toFile()).version());
        // a version that arrives was given, so even "1" is kept
        assertEquals("1", ProjectLabel.of(MAVEN_STUB, "1", tempDir.toFile()).version());
    }

    @Test
    void aGivenNameWinsOverTheSolution_andShowsNoVersionUnlessOneIsGiven(@TempDir Path tempDir) throws Exception {
        Files.createFile(tempDir.resolve("Acme.sln"));

        // With no pom.xml the Maven goals hand on no version (PomVersion), so a given name comes alone
        ProjectLabel label = ProjectLabel.of("North", null, tempDir.toFile());

        assertEquals("North", label.name());
        assertEquals("", label.version());
        // a version that was given is kept, even "1"
        assertEquals("1", ProjectLabel.of("North", "1", tempDir.toFile()).version());
    }

    @Test
    void askingTwiceGivesTheSameAnswer(@TempDir Path tempDir) throws Exception {
        Files.createFile(tempDir.resolve("Acme.sln"));
        ProjectLabel first = ProjectLabel.of(MAVEN_STUB, null, tempDir.toFile());

        ProjectLabel second = ProjectLabel.of(first.name(), first.version(), tempDir.toFile());

        assertEquals("Acme", second.name());
        assertEquals("", second.version());
    }
}
