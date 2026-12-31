package org.refactorfirst.report;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

final class RefactorFirstVersion {

    private static final String VERSION = loadVersion();

    private RefactorFirstVersion() {}

    static String get() {
        return VERSION;
    }

    private static String loadVersion() {
        Properties properties = new Properties();
        try (InputStream input = RefactorFirstVersion.class.getResourceAsStream("/refactor-first-version.properties")) {
            if (input == null) {
                throw new IllegalStateException("RefactorFirst version metadata resource is missing");
            }
            properties.load(input);
        } catch (IOException e) {
            throw new IllegalStateException("Could not load RefactorFirst version metadata", e);
        }

        String version = properties.getProperty("version");
        if (version == null || version.isBlank() || version.equals("${project.version}")) {
            throw new IllegalStateException("RefactorFirst version metadata is not configured");
        }
        return version;
    }
}
