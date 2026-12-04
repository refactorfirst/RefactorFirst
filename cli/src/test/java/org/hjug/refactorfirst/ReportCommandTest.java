package org.hjug.refactorfirst;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ReportCommandTest {

    @Test
    void call_returnsFailureWhenOutputPathContainsSymlink(@TempDir Path tempDir) throws Exception {
        Path target = Files.createDirectory(tempDir.resolve("target"));
        Path link = tempDir.resolve("link");
        try {
            Files.createSymbolicLink(link, target);
        } catch (UnsupportedOperationException e) {
            assumeTrue(false, "Symbolic links not supported on this platform");
        }

        ReportCommand command = new ReportCommand();
        setField(command, "baseDir", tempDir.toFile());
        setField(command, "outputDirectory", "link/reports");
        setField(command, "reportType", ReportType.CSV);

        assertEquals(1, command.call());
    }

    @Test
    void call_returnsFailureWhenOutputPathTraversesOutsideBase(@TempDir Path tempDir) throws Exception {
        Path baseDirectory = Files.createDirectory(tempDir.resolve("project"));
        ReportCommand command = new ReportCommand();
        setField(command, "baseDir", baseDirectory.toFile());
        setField(command, "outputDirectory", "../escape");
        setField(command, "reportType", ReportType.CSV);

        assertEquals(1, command.call());
        assertFalse(Files.exists(tempDir.resolve("escape")));
    }

    @Test
    void noPom_noNameGiven_usesTheSolutionName(@TempDir Path tempDir) throws Exception {
        Files.createFile(tempDir.resolve("Acme.Shop.sln"));

        String html = runHtmlReport(tempDir, null, null);

        assertTrue(html.contains("<title>Refactor First Report for Acme.Shop </title>"), titleOf(html));
        assertFalse(html.contains("my-project"));
        assertFalse(html.contains("0.0.0"));
    }

    @Test
    void noPom_noSolution_noNameGiven_usesTheFolderName(@TempDir Path tempDir) throws Exception {
        Path folder = Files.createDirectory(tempDir.resolve("acme-shop"));

        String html = runHtmlReport(folder, null, null);

        assertTrue(html.contains("<title>Refactor First Report for acme-shop </title>"), titleOf(html));
    }

    @Test
    void pomPresent_noNameGiven_usesThePomNameAndVersion(@TempDir Path tempDir) throws Exception {
        Files.createFile(tempDir.resolve("Acme.Shop.sln"));
        writePom(tempDir, "<name>Pom Named</name>");

        String html = runHtmlReport(tempDir, null, null);

        assertTrue(html.contains("<title>Refactor First Report for Pom Named 3.1.4</title>"), titleOf(html));
    }

    @Test
    void pomWithoutAName_usesTheArtifactId_asMavenDoes(@TempDir Path tempDir) throws Exception {
        writePom(tempDir, "");

        String html = runHtmlReport(tempDir, null, null);

        assertTrue(html.contains("<title>Refactor First Report for pom-artifact 3.1.4</title>"), titleOf(html));
    }

    @Test
    void nameAndVersionGiven_winOverPomAndSolution(@TempDir Path tempDir) throws Exception {
        Files.createFile(tempDir.resolve("Acme.Shop.sln"));
        writePom(tempDir, "<name>Pom Named</name>");

        String html = runHtmlReport(tempDir, "North", "9");

        assertTrue(html.contains("<title>Refactor First Report for North 9</title>"), titleOf(html));
    }

    @Test
    void simpleHtmlAndCsv_noPom_showTheSameSolutionName(@TempDir Path tempDir) throws Exception {
        Files.createFile(tempDir.resolve("Acme.Shop.sln"));

        ReportCommand simple = commandFor(tempDir, ReportType.SIMPLE_HTML);
        assertEquals(0, simple.call());
        ReportCommand csv = commandFor(tempDir, ReportType.CSV);
        assertEquals(0, csv.call());

        String page = Files.readString(tempDir.resolve("reports/refactor-first-report.html"));
        assertTrue(page.contains("<title>Refactor First Report for Acme.Shop </title>"), titleOf(page));
        try (java.util.stream.Stream<Path> files = Files.list(tempDir.resolve("reports"))) {
            Path csvFile =
                    files.filter(f -> f.toString().endsWith(".csv")).findFirst().orElseThrow();
            assertTrue(csvFile.getFileName().toString().startsWith("RefFirst_PAcme.Shop_PV_PD"), csvFile.toString());
            assertTrue(Files.readString(csvFile).contains("\"Acme.Shop\""));
        }
    }

    /** Runs the HTML report on a folder with no Git history, which gives the short message page. */
    private static String runHtmlReport(Path folder, String name, String version) throws Exception {
        ReportCommand command = commandFor(folder, ReportType.HTML);
        setField(command, "projectName", name);
        setField(command, "projectVersion", version);

        assertEquals(0, command.call());

        return Files.readString(folder.resolve("reports/refactor-first-report.html"));
    }

    private static ReportCommand commandFor(Path folder, ReportType type) throws Exception {
        ReportCommand command = new ReportCommand();
        setField(command, "baseDir", folder.toFile());
        setField(command, "outputDirectory", "reports");
        setField(command, "reportType", type);
        return command;
    }

    private static void writePom(Path folder, String nameElement) throws Exception {
        Files.writeString(
                folder.resolve("pom.xml"),
                "<project><modelVersion>4.0.0</modelVersion><groupId>g</groupId>"
                        + "<artifactId>pom-artifact</artifactId><version>3.1.4</version>"
                        + nameElement
                        + "</project>");
    }

    private static String titleOf(String html) {
        int start = html.indexOf("<title>");
        int end = html.indexOf("</title>");
        return start < 0 || end < 0 ? "no title in page" : html.substring(start, end + 8);
    }

    private static void setField(ReportCommand command, String name, Object value) throws ReflectiveOperationException {
        Field field = ReportCommand.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(command, value);
    }
}
