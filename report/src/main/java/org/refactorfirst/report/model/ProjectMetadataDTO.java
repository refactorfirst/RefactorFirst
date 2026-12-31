package org.refactorfirst.report.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProjectMetadataDTO {
    private String name;
    private String version;
    private String refactorFirstVersion;
    private String repoUrl;

    @JsonIgnore
    private String baseDir;

    private String scanTimestamp;
    private boolean hasAnyDisharmony;
    private boolean analysisFailed;
}
