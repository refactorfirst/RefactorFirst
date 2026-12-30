package org.refactorfirst.mavenreport;

import java.io.File;
import org.apache.maven.project.MavenProject;

/**
 * The version a goal hands to the report: the one given with {@code -DprojectVersion}, or else the
 * pom.xml's. In a folder with no pom.xml Maven makes up a project with the version "1", which is not
 * the project's version, so there it hands on none.
 */
final class PomVersion {

    private PomVersion() {}

    /**
     * @param givenVersion the version given on the command line or in the plugin's configuration; may be null
     * @param project the project Maven built for this run
     * @return the version to show, or null when there is none
     */
    static String of(String givenVersion, MavenProject project) {
        if (givenVersion != null) {
            return givenVersion;
        }
        File pom = project.getFile();
        return pom != null && pom.isFile() ? project.getVersion() : null;
    }
}
