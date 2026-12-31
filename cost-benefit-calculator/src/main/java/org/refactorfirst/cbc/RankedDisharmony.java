package org.refactorfirst.cbc;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import lombok.Data;
import org.jgrapht.graph.DefaultWeightedEdge;
import org.refactorfirst.git.ScmLogInfo;
import org.refactorfirst.graphbuilder.metrics.DisharmonyMetric;
import org.refactorfirst.metrics.CBOClass;
import org.refactorfirst.metrics.DisharmonyInstance;
import org.refactorfirst.metrics.GodClass;

@Data
public class RankedDisharmony {

    private Instant firstCommitTime;
    private Instant mostRecentCommitTime;
    private Integer commitCount;

    private String path;
    private String fileName;
    private final String className;
    private final Integer effortRank;
    private Integer changePronenessRank;
    private Integer rawPriority;
    private Integer priority = 0;

    private Integer wmc;
    private Integer wmcRank;
    private Integer atfd;
    private Integer atfdRank;
    private Float tcc;
    private Integer tccRank;

    private String disharmonyType;
    private String methodSignature;
    private String description;
    private String duplicationPartners;
    private List<DisharmonyMetric> rankedMetrics;

    private DefaultWeightedEdge edge;
    private Integer cycleCount;
    private int sourceNodeShouldBeRemoved;
    private int targetNodeShouldBeRemoved;
    private String edgeTargetClass;
    private Integer packageCycleCount;
    private boolean packageRelationshipShouldBeRemoved;

    public RankedDisharmony(GodClass godClass, ScmLogInfo scmLogInfo) {
        path = scmLogInfo.getPath();
        // from https://stackoverflow.com/questions/1011287/get-file-name-from-a-file-location-in-java
        fileName = Path.of(path).getFileName().toString();
        className = godClass.getClassName();
        changePronenessRank = scmLogInfo.getChangePronenessRank();
        effortRank = godClass.getOverallRank();
        rawPriority = changePronenessRank - effortRank;

        wmc = godClass.getWmc();
        wmcRank = godClass.getWmcRank();
        atfd = godClass.getAtfd();
        atfdRank = godClass.getAtfdRank();
        tcc = godClass.getTcc();
        tccRank = godClass.getTccRank();

        firstCommitTime = Instant.ofEpochSecond(scmLogInfo.getEarliestCommit());
        mostRecentCommitTime = Instant.ofEpochSecond(scmLogInfo.getMostRecentCommit());
        commitCount = scmLogInfo.getCommitCount();
    }

    public RankedDisharmony(CBOClass cboClass, ScmLogInfo scmLogInfo) {
        path = scmLogInfo.getPath();
        // from https://stackoverflow.com/questions/1011287/get-file-name-from-a-file-location-in-java
        fileName = Path.of(path).getFileName().toString();
        className = cboClass.getClassName();
        changePronenessRank = scmLogInfo.getChangePronenessRank();
        effortRank = cboClass.getCouplingCount();
        rawPriority = changePronenessRank - effortRank;

        firstCommitTime = Instant.ofEpochSecond(scmLogInfo.getEarliestCommit());
        mostRecentCommitTime = Instant.ofEpochSecond(scmLogInfo.getMostRecentCommit());
        commitCount = scmLogInfo.getCommitCount();
    }

    public RankedDisharmony(DisharmonyInstance instance, ScmLogInfo scmLogInfo) {
        path = scmLogInfo.getPath();
        fileName = Path.of(path).getFileName().toString();
        className = instance.getClassName();
        changePronenessRank = scmLogInfo.getChangePronenessRank();
        effortRank = instance.getOverallRank();
        rawPriority = changePronenessRank - effortRank;

        disharmonyType = instance.getDisharmonyType();
        methodSignature = instance.getMethodSignature();
        description = instance.getDescription();
        duplicationPartners = instance.getDuplicationPartners();
        rankedMetrics = instance.getMetrics();

        firstCommitTime = Instant.ofEpochSecond(scmLogInfo.getEarliestCommit());
        mostRecentCommitTime = Instant.ofEpochSecond(scmLogInfo.getMostRecentCommit());
        commitCount = scmLogInfo.getCommitCount();
    }

    // TODO: Move to a separate class?
    public RankedDisharmony(
            String edgeSource,
            DefaultWeightedEdge edge,
            int cycleCount,
            int weight,
            boolean sourceNodeShouldBeRemoved,
            boolean targetNodeShouldBeRemoved,
            int packageCycleCount,
            boolean packageRelationshipShouldBeRemoved) {

        className = edgeSource;
        this.edge = edge;
        this.cycleCount = cycleCount;
        this.packageCycleCount = packageCycleCount;
        this.packageRelationshipShouldBeRemoved = packageRelationshipShouldBeRemoved;
        effortRank = weight;
        this.sourceNodeShouldBeRemoved = sourceNodeShouldBeRemoved ? 1 : 0;
        this.targetNodeShouldBeRemoved = targetNodeShouldBeRemoved ? 1 : 0;
    }
}
