package org.refactorfirst.mavenreport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * The project name and version can be given on the command line of every goal that prints them.
 * Maven builds the plugin descriptor from the goals' parameters, so the descriptor is what is read.
 */
class ProjectNameParameterTest {

    @Test
    void everyGoalTakesProjectNameFromTheCommandLine_andDefaultsToThePom() throws Exception {
        List<String> settings = settingsNamed("projectName");

        assertEquals(5, settings.size(), settings.toString());
        for (String setting : settings) {
            assertTrue(setting.contains("default-value=\"${project.name}\""), setting);
            assertTrue(setting.endsWith(">${projectName}</projectName>"), setting);
        }
    }

    @Test
    void everyGoalTakesProjectVersionFromTheCommandLine_withNoDefault() throws Exception {
        List<String> settings = settingsNamed("projectVersion");

        assertEquals(5, settings.size(), settings.toString());
        for (String setting : settings) {
            // no default: the goal takes the pom.xml's version itself, and only when there is a pom.xml
            assertFalse(setting.contains("default-value"), setting);
            assertTrue(setting.endsWith(">${projectVersion}</projectVersion>"), setting);
        }
    }

    private static List<String> settingsNamed(String name) throws Exception {
        String descriptor;
        try (InputStream in = ProjectNameParameterTest.class.getResourceAsStream("/META-INF/maven/plugin.xml")) {
            assertNotNull(in, "plugin.xml is written by the build before the tests run");
            descriptor = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        Matcher matcher =
                Pattern.compile("<" + name + " implementation=[^\\n]*").matcher(descriptor);
        List<String> found = new ArrayList<>();
        while (matcher.find()) {
            found.add(matcher.group().trim());
        }
        return found;
    }
}
