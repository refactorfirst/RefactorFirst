package org.hjug.refactorfirst.report;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The project name and version a report shows.
 *
 * <p>A name that was given is kept. Without one (no pom.xml, or no name on the command line) the
 * name is the solution file in the analysed folder, or else that folder's name. Without a pom.xml
 * there is no version to show.
 */
public final class ProjectLabel {

    /** What Maven calls the project when a goal is run in a folder with no pom.xml. */
    static final String MAVEN_STUB_NAME = "Maven Stub Project (No POM)";

    /** The version Maven gives that stand-in project. */
    static final String MAVEN_STUB_VERSION = "1";

    private final String name;
    private final String version;

    private ProjectLabel(String name, String version) {
        this.name = name;
        this.version = version;
    }

    /**
     * @param givenName the name from the pom.xml or the command line; may be missing
     * @param givenVersion the version from the pom.xml or the command line; may be missing
     * @param baseDir the analysed folder; the folder the command was started in when null
     */
    public static ProjectLabel of(String givenName, String givenVersion, File baseDir) {
        boolean mavenStandIn = givenName != null && MAVEN_STUB_NAME.equals(givenName.trim());
        String name = isGiven(givenName) && !mavenStandIn ? givenName : nameFromFolder(baseDir);
        boolean noRealVersion = !isGiven(givenVersion) || (mavenStandIn && MAVEN_STUB_VERSION.equals(givenVersion));
        return new ProjectLabel(name, noRealVersion ? "" : givenVersion);
    }

    public String name() {
        return name;
    }

    public String version() {
        return version;
    }

    /** Blank, or a Maven placeholder nothing filled in, is the same as not given. */
    private static boolean isGiven(String value) {
        return value != null && !value.isBlank() && !value.contains("${");
    }

    private static String nameFromFolder(File baseDir) {
        Path folder = (baseDir != null ? baseDir.toPath() : Path.of(""))
                .toAbsolutePath()
                .normalize();
        return solutionName(folder)
                .orElseGet(() ->
                        folder.getFileName() != null ? folder.getFileName().toString() : folder.toString());
    }

    /** The solution the C# analysis picks: in the folder itself, the first by name. */
    private static Optional<String> solutionName(Path folder) {
        if (!Files.isDirectory(folder)) {
            return Optional.empty();
        }
        try (Stream<Path> top = Files.list(folder)) {
            return top.filter(Files::isRegularFile)
                    .filter(ProjectLabel::isSolution)
                    .sorted()
                    .findFirst()
                    .map(solution -> {
                        String file = solution.getFileName().toString();
                        return file.substring(0, file.lastIndexOf('.'));
                    });
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private static boolean isSolution(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.endsWith(".sln") || name.endsWith(".slnx");
    }
}
