package org.hjug.refactorfirst.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.hjug.refactorfirst.report.model.RefactorFirstReportDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Every kind of report shows the same project name. A folder with no Git history gets the short
 * message page, which is enough to see the name each report prints.
 */
class ProjectNameInReportsTest {

    /** With no pom.xml a goal passes Maven's stand-in name and no version (see PomVersion). */
    private static final String MAVEN_STUB = "Maven Stub Project (No POM)";

    @Test
    void htmlReport_noPom_showsTheSolutionNameAndNoVersion(@TempDir Path tempDir) throws Exception {
        File folder = dotnetFolder(tempDir);

        String html = new HtmlReport().renderInteractivePage(false, 50, true, false, "", MAVEN_STUB, null, folder);

        assertTrue(html.contains("<title>Refactor First Report for Acme.Shop </title>"), titleOf(html));
        assertFalse(html.contains("Maven Stub Project"));
    }

    @Test
    void simpleHtmlReport_noPom_showsTheSolutionNameAndNoVersion(@TempDir Path tempDir) throws Exception {
        File folder = dotnetFolder(tempDir);

        String html = new SimpleHtmlReport().renderSimpleReport(false, 50, true, false, "", MAVEN_STUB, null, folder);

        assertTrue(html.contains("<title>Refactor First Report for Acme.Shop </title>"), titleOf(html));
        assertFalse(html.contains("Maven Stub Project"));
    }

    @Test
    void htmlReport_commandLineWithoutAName_showsTheFolderName(@TempDir Path tempDir) throws Exception {
        File folder = Files.createDirectory(tempDir.resolve("acme-shop")).toFile();

        String html = new HtmlReport().renderInteractivePage(false, 50, true, false, "", null, null, folder);

        assertTrue(html.contains("<title>Refactor First Report for acme-shop </title>"), titleOf(html));
    }

    @Test
    void htmlReport_withPom_keepsThePomNameAndVersion(@TempDir Path tempDir) throws Exception {
        File folder = dotnetFolder(tempDir);

        String html = new HtmlReport().renderInteractivePage(false, 50, true, false, "", "My App", "2.0.1", folder);

        assertTrue(html.contains("<title>Refactor First Report for My App 2.0.1</title>"), titleOf(html));
    }

    @Test
    void simpleHtmlReport_withPom_keepsThePomNameAndVersion(@TempDir Path tempDir) throws Exception {
        File folder = dotnetFolder(tempDir);

        String html = new SimpleHtmlReport().renderSimpleReport(false, 50, true, false, "", "My App", "2.0.1", folder);

        assertTrue(html.contains("<title>Refactor First Report for My App 2.0.1</title>"), titleOf(html));
    }

    @Test
    void csvReport_noPom_usesTheAnalysedFolderForRowsAndFileName(@TempDir Path tempDir) throws Exception {
        File folder = dotnetFolder(tempDir);
        Path out = tempDir.resolve("out");

        new CsvReport().execute(false, MAVEN_STUB, null, out.toString(), folder);

        Path csv = onlyFileIn(out);
        assertTrue(csv.getFileName().toString().startsWith("RefFirst_PAcme.Shop_PV_PD"), csv.toString());
        String rows = Files.readString(csv);
        assertTrue(rows.contains("\"Acme.Shop\""), rows);
        assertFalse(rows.contains("Maven Stub Project"), rows);
        assertFalse(rows.contains("\"1\""), rows);
    }

    @Test
    void csvReport_withPom_keepsThePomNameAndVersion(@TempDir Path tempDir) throws Exception {
        File folder = dotnetFolder(tempDir);
        Path out = tempDir.resolve("out");

        new CsvReport().execute(false, "MyApp", "2.0.1", out.toString(), folder);

        Path csv = onlyFileIn(out);
        assertTrue(csv.getFileName().toString().startsWith("RefFirst_PMyApp_PV2.0.1_PD"), csv.toString());
        assertTrue(Files.readString(csv).contains("\"MyApp\",\"2.0.1\""));
    }

    @Test
    void reportData_noPom_carriesTheFolderName_soJsonAndHtmlAgree(@TempDir Path tempDir) throws Exception {
        File folder = javaGitFolder(tempDir, "acme-shop");

        RefactorFirstReportDTO viaBuilder =
                new ReportModelBuilder().build(false, 50, true, false, "src/test", MAVEN_STUB, null, folder);
        RefactorFirstReportDTO viaJson =
                new JsonGenerator().generateReportData(false, 50, true, false, "src/test", MAVEN_STUB, null, folder);

        assertEquals("acme-shop", viaBuilder.getProject().getName());
        assertEquals("", viaBuilder.getProject().getVersion());
        assertEquals("acme-shop", viaJson.getProject().getName());
        assertEquals("", viaJson.getProject().getVersion());
    }

    @Test
    void reportData_withPom_keepsThePomNameAndVersion(@TempDir Path tempDir) throws Exception {
        File folder = javaGitFolder(tempDir, "acme-shop");

        RefactorFirstReportDTO dto =
                new ReportModelBuilder().build(false, 50, true, false, "src/test", "My App", "2.0.1", folder);

        assertEquals("My App", dto.getProject().getName());
        assertEquals("2.0.1", dto.getProject().getVersion());
    }

    /** A folder as a .NET repository looks to the name rule: a solution file, no pom.xml, no Git. */
    private static File dotnetFolder(Path tempDir) throws Exception {
        Path folder = Files.createDirectory(tempDir.resolve("checkout-folder"));
        Files.createFile(folder.resolve("Acme.Shop.sln"));
        return folder.toFile();
    }

    private static File javaGitFolder(Path tempDir, String name) throws Exception {
        File folder = Files.createDirectory(tempDir.resolve(name)).toFile();
        File src = new File(folder, "src/main/java/com/example");
        assertTrue(src.mkdirs());
        Files.writeString(new File(src, "ClassA.java").toPath(), "package com.example;\n\npublic class ClassA {}\n");
        git(folder, "init");
        git(folder, "config", "user.email", "test@test.com");
        git(folder, "config", "user.name", "Test");
        git(folder, "add", ".");
        git(folder, "commit", "-m", "initial");
        return folder;
    }

    private static void git(File folder, String... args) throws Exception {
        List<String> command = Stream.concat(Stream.of("git"), Stream.of(args)).collect(Collectors.toList());
        assertEquals(
                0,
                new ProcessBuilder(command)
                        .directory(folder)
                        .redirectErrorStream(true)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                        .start()
                        .waitFor());
    }

    private static Path onlyFileIn(Path directory) throws Exception {
        try (Stream<Path> files = Files.list(directory)) {
            List<Path> found = files.collect(Collectors.toList());
            assertEquals(1, found.size(), found.toString());
            return found.get(0);
        }
    }

    private static String titleOf(String html) {
        int start = html.indexOf("<title>");
        int end = html.indexOf("</title>");
        return start < 0 || end < 0 ? "no title in page" : html.substring(start, end + 8);
    }
}
