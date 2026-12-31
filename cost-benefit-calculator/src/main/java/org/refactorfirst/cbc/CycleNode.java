package org.refactorfirst.cbc;

import java.time.Instant;
import lombok.Data;
import org.refactorfirst.git.ScmLogInfo;
import org.refactorfirst.metrics.Disharmony;

@Data
public class CycleNode implements Disharmony {

    private final String className;
    private String fileRepoPath;
    private Integer changePronenessRank;

    private Instant firstCommitTime;
    private Instant mostRecentCommitTime;
    private Integer commitCount;

    public CycleNode(String className, String fileRepoPath) {
        this.className = className;
        this.fileRepoPath = fileRepoPath.replace("\\", "/");
    }

    public String getPackageName() {
        return className.substring(0, className.lastIndexOf('.'));
    }

    public void setScmLogInfo(ScmLogInfo scmLogInfo) {
        firstCommitTime = Instant.ofEpochSecond(scmLogInfo.getEarliestCommit());
        mostRecentCommitTime = Instant.ofEpochSecond(scmLogInfo.getMostRecentCommit());
        commitCount = scmLogInfo.getCommitCount();
    }
}
