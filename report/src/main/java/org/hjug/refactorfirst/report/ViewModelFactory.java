package org.hjug.refactorfirst.report;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.hjug.refactorfirst.report.model.CycleBreakdownRowDTO;
import org.hjug.refactorfirst.report.model.DisharmonyChartDTO;
import org.hjug.refactorfirst.report.model.DisharmonySectionDTO;
import org.hjug.refactorfirst.report.model.DisharmonyTableDTO;
import org.hjug.refactorfirst.report.model.DisharmonyTableRowDTO;
import org.hjug.refactorfirst.report.model.RefactorFirstReportDTO;

/**
 * Translates a {@link RefactorFirstReportDTO} into the nested view model the Mustache templates
 * render against — the Java-side mirror of the page repo's {@code prepareReportData} contract.
 */
public class ViewModelFactory {

    /** Builds the view model for the given report DTO. */
    public Map<String, Object> createViewModel(RefactorFirstReportDTO report) {
        String repoUrl =
                report.getProject() == null ? null : report.getProject().getRepoUrl();
        Map<String, Object> project = new LinkedHashMap<>();
        if (report.getProject() != null) {
            project.put("name", report.getProject().getName());
            project.put("version", report.getProject().getVersion());
            project.put("repoUrl", report.getProject().getRepoUrl());
            project.put("baseDir", report.getProject().getBaseDir());
            project.put("scanTimestamp", report.getProject().getScanTimestamp());
            project.put("hasAnyDisharmony", report.getProject().isHasAnyDisharmony());
            project.put("analysisFailed", report.getProject().isAnalysisFailed());
        }

        Map<String, Object> classMap = new LinkedHashMap<>();
        if (report.getClassMap() != null) {
            classMap.put("graphId", report.getClassMap().getGraphId());
            classMap.put("classCount", report.getClassMap().getClassCount());
            classMap.put("relationshipCount", report.getClassMap().getRelationshipCount());
            classMap.put("dotThreshold", report.getClassMap().getDotThreshold());
            classMap.put("dotThresholdExceeded", report.getClassMap().isDotThresholdExceeded());
            classMap.put("hasEdges", report.getClassMap().isHasEdges());
        }

        Map<String, Object> classRelationshipsToRemove = new LinkedHashMap<>();
        if (report.getClassRelationshipsToRemove() != null) {
            classRelationshipsToRemove.put(
                    "cycleCount", report.getClassRelationshipsToRemove().getCycleCount());
            classRelationshipsToRemove.put(
                    "relationshipsToRemoveCount",
                    report.getClassRelationshipsToRemove().getRelationshipsToRemoveCount());
            classRelationshipsToRemove.put(
                    "hasRelationships", report.getClassRelationshipsToRemove().isHasRelationships());
            List<Map<String, Object>> relationships = new ArrayList<>();
            if (report.getClassRelationshipsToRemove().getRelationships() != null) {
                for (org.hjug.refactorfirst.report.model.ClassRelationshipDTO relationship :
                        report.getClassRelationshipsToRemove().getRelationships()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("sourceClass", relationship.getSourceClass());
                    row.put("targetClass", relationship.getTargetClass());
                    row.put("sourceClassPath", relationship.getSourceClassPath());
                    row.put("sourceClassUrl", ReportModelBuilder.sourceUrl(repoUrl, relationship.getSourceClassPath()));
                    row.put("targetClassPath", relationship.getTargetClassPath());
                    row.put("targetClassUrl", ReportModelBuilder.sourceUrl(repoUrl, relationship.getTargetClassPath()));
                    row.put("simpleSourceClassName", relationship.getSimpleSourceClassName());
                    row.put("simpleTargetClassName", relationship.getSimpleTargetClassName());
                    row.put("sourceMarked", relationship.isSourceMarked());
                    row.put("targetMarked", relationship.isTargetMarked());
                    row.put("weight", relationship.getWeight());
                    row.put("priority", relationship.getPriority());
                    flag(row, relationship.getPriority());
                    row.put("cycleCount", relationship.getCycleCount());
                    row.put("effortRank", relationship.getEffortRank());
                    row.put("alsoRemovesPackageRelationship", relationship.isAlsoRemovesPackageRelationship());
                    row.put("packageCycleCount", relationship.getPackageCycleCount());
                    relationships.add(row);
                }
            }
            classRelationshipsToRemove.put("relationships", relationships);
        }

        Map<String, Object> packageMap = new LinkedHashMap<>();
        if (report.getPackageMap() != null) {
            packageMap.put("graphId", report.getPackageMap().getGraphId());
            packageMap.put("classCount", report.getPackageMap().getClassCount());
            packageMap.put("relationshipCount", report.getPackageMap().getRelationshipCount());
            packageMap.put("dotThreshold", report.getPackageMap().getDotThreshold());
            packageMap.put("dotThresholdExceeded", report.getPackageMap().isDotThresholdExceeded());
            packageMap.put("hasEdges", report.getPackageMap().isHasEdges());
        }

        Map<String, Object> packageRelationshipsToRemove = new LinkedHashMap<>();
        if (report.getPackageRelationshipsToRemove() != null) {
            packageRelationshipsToRemove.put(
                    "cycleCount", report.getPackageRelationshipsToRemove().getCycleCount());
            packageRelationshipsToRemove.put(
                    "relationshipsToRemoveCount",
                    report.getPackageRelationshipsToRemove().getRelationshipsToRemoveCount());
            packageRelationshipsToRemove.put(
                    "hasRelationships", report.getPackageRelationshipsToRemove().isHasRelationships());
            List<Map<String, Object>> relationships = new ArrayList<>();
            if (report.getPackageRelationshipsToRemove().getRelationships() != null) {
                for (org.hjug.refactorfirst.report.model.PackageRelationshipDTO relationship :
                        report.getPackageRelationshipsToRemove().getRelationships()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("sourcePackage", relationship.getSourcePackage());
                    row.put("targetPackage", relationship.getTargetPackage());
                    row.put("sourcePackagePath", relationship.getSourcePackagePath());
                    row.put(
                            "sourcePackageUrl",
                            ReportModelBuilder.sourceUrl(repoUrl, relationship.getSourcePackagePath()));
                    row.put("targetPackagePath", relationship.getTargetPackagePath());
                    row.put(
                            "targetPackageUrl",
                            ReportModelBuilder.sourceUrl(repoUrl, relationship.getTargetPackagePath()));
                    row.put("sourceMarked", relationship.isSourceMarked());
                    row.put("targetMarked", relationship.isTargetMarked());
                    row.put("weight", relationship.getWeight());
                    row.put("priority", relationship.getPriority());
                    flag(row, relationship.getPriority());
                    row.put("cycleCount", relationship.getCycleCount());
                    row.put("effortRank", relationship.getEffortRank());
                    List<Map<String, Object>> brokenClassRelationships = new ArrayList<>();
                    if (relationship.getClassRelationshipsToBreakPackage() != null) {
                        for (org.hjug.refactorfirst.report.model.ClassRelationshipDTO classRelationship :
                                relationship.getClassRelationshipsToBreakPackage()) {
                            Map<String, Object> brokenClassRelationship = new LinkedHashMap<>();
                            brokenClassRelationship.put("sourceClass", classRelationship.getSourceClass());
                            brokenClassRelationship.put("targetClass", classRelationship.getTargetClass());
                            brokenClassRelationship.put("sourceClassPath", classRelationship.getSourceClassPath());
                            brokenClassRelationship.put(
                                    "sourceClassUrl",
                                    ReportModelBuilder.sourceUrl(repoUrl, classRelationship.getSourceClassPath()));
                            brokenClassRelationship.put("targetClassPath", classRelationship.getTargetClassPath());
                            brokenClassRelationship.put(
                                    "targetClassUrl",
                                    ReportModelBuilder.sourceUrl(repoUrl, classRelationship.getTargetClassPath()));
                            brokenClassRelationship.put(
                                    "simpleSourceClassName", classRelationship.getSimpleSourceClassName());
                            brokenClassRelationship.put(
                                    "simpleTargetClassName", classRelationship.getSimpleTargetClassName());
                            brokenClassRelationship.put("sourceMarked", classRelationship.isSourceMarked());
                            brokenClassRelationship.put("targetMarked", classRelationship.isTargetMarked());
                            brokenClassRelationship.put("weight", classRelationship.getWeight());
                            brokenClassRelationships.add(brokenClassRelationship);
                        }
                    }
                    row.put("classRelationshipsToBreakPackage", brokenClassRelationships);
                    relationships.add(row);
                }
            }
            packageRelationshipsToRemove.put("relationships", relationships);
        }

        List<Map<String, Object>> disharmonies = new ArrayList<>();
        if (report.getDisharmonies() != null) {
            for (DisharmonySectionDTO section : report.getDisharmonies()) {
                Map<String, Object> disharmony = new LinkedHashMap<>();
                disharmony.put("type", section.getType());
                disharmony.put("anchorId", section.getAnchorId());
                disharmony.put("title", section.getTitle());
                disharmony.put("methodLevel", section.isMethodLevel());
                disharmony.put("problem", section.getProblem());
                disharmony.put("solution", section.getSolution());
                disharmony.put("maxPriority", section.getMaxPriority());
                // The kind's colour, shape and icon, drawn in front of its section heading.
                KindStyle style = KindStyle.of(section.getAnchorId(), section.isMethodLevel());
                disharmony.put("family", style.family());
                disharmony.put("shape", style.shape());
                disharmony.put("icon", style.icon());
                disharmony.put("hasShape", style.hasShape());
                disharmony.put("hasIcon", style.hasIcon());

                DisharmonyChartDTO chart = section.getChart();
                Map<String, Object> chartView = new LinkedHashMap<>();
                chartView.put("canvasId", chart != null ? chart.getCanvasId() : null);
                chartView.put("xaxisLabel", chart != null ? chart.getXAxisLabel() : null);
                chartView.put("yaxisLabel", chart != null ? chart.getYAxisLabel() : null);
                List<Map<String, Object>> bubbles = new ArrayList<>();
                if (chart != null && chart.getBubbles() != null) {
                    for (org.hjug.refactorfirst.report.model.ChartJsBubbleDTO bubble : chart.getBubbles()) {
                        Map<String, Object> bubbleView = new LinkedHashMap<>();
                        bubbleView.put("id", bubble.getId());
                        bubbleView.put("label", bubble.getLabel());
                        bubbleView.put("x", bubble.getX());
                        bubbleView.put("y", bubble.getY());
                        bubbleView.put("r", bubble.getR());
                        bubbleView.put("priority", bubble.getPriority());
                        bubbleView.put("effortRank", bubble.getEffortRank());
                        bubbleView.put("changePronenessRank", bubble.getChangePronenessRank());
                        bubbleView.put("color", bubble.getColor());
                        bubbleView.put("borderColor", bubble.getBorderColor());
                        bubbleView.put("path", bubble.getPath());
                        bubbleView.put("sourceUrl", ReportModelBuilder.sourceUrl(repoUrl, bubble.getPath()));
                        bubbles.add(bubbleView);
                    }
                }
                chartView.put("bubbles", bubbles);
                disharmony.put("chart", chartView);

                DisharmonyTableDTO table = section.getTable();
                Map<String, Object> tableView = new LinkedHashMap<>();
                tableView.put(
                        "headers",
                        table != null && table.getHeaders() != null ? table.getHeaders() : new ArrayList<>());
                List<Map<String, Object>> rows = new ArrayList<>();
                if (table != null && table.getRows() != null) {
                    // The flags on priority 1 to 3 and the colour on Commit Count are worked out here
                    // only, so refactor-first.json and the rf-data block never carry them.
                    List<String> headers = table.getHeaders() != null ? table.getHeaders() : List.of();
                    int priorityColumn = headers.indexOf("Priority");
                    int commitColumn = headers.indexOf("Commit Count");
                    // With fewer than three rows there is nothing to compare, so the counts stay plain.
                    int highestCount = table.getRows().size() < FEWEST_ROWS_TO_COMPARE
                            ? 0
                            : highestNumber(table.getRows(), commitColumn);
                    for (DisharmonyTableRowDTO row : table.getRows()) {
                        Map<String, Object> rowView = new LinkedHashMap<>();
                        List<Map<String, Object>> cells = new ArrayList<>();
                        if (row.getCells() != null) {
                            for (int column = 0; column < row.getCells().size(); column++) {
                                org.hjug.refactorfirst.report.model.DisharmonyTableCellDTO cell =
                                        row.getCells().get(column);
                                Map<String, Object> cellView = new LinkedHashMap<>();
                                cellView.put("content", cell.getContent());
                                cellView.put("align", cell.getAlign());
                                cellView.put("path", cell.getPath());
                                cellView.put("sourceUrl", ReportModelBuilder.sourceUrl(repoUrl, cell.getPath()));
                                if (column == priorityColumn) {
                                    flag(cellView, number(cell.getContent()));
                                }
                                if (column == commitColumn) {
                                    countColour(cellView, number(cell.getContent()), highestCount);
                                }
                                cells.add(cellView);
                            }
                        }
                        rowView.put("cells", cells);
                        rows.add(rowView);
                    }
                }
                tableView.put("rows", rows);
                disharmony.put("table", tableView);

                disharmony.put("solution", section.getSolution());
                disharmonies.add(disharmony);
            }
        }

        Map<String, Object> classCycles = new LinkedHashMap<>();
        if (report.getClassCycles() != null) {
            classCycles.put("hasCycles", report.getClassCycles().isHasCycles());
            List<Map<String, Object>> summary = new ArrayList<>();
            if (report.getClassCycles().getSummary() != null) {
                for (org.hjug.refactorfirst.report.model.CycleSummaryDTO cycleSummary :
                        report.getClassCycles().getSummary()) {
                    Map<String, Object> cycle = new LinkedHashMap<>();
                    cycle.put("cycleName", cycleSummary.getCycleName());
                    cycle.put("priority", cycleSummary.getPriority());
                    cycle.put("classCount", cycleSummary.getClassCount());
                    cycle.put("relationshipCount", cycleSummary.getRelationshipCount());
                    summary.add(cycle);
                }
            }
            classCycles.put("summary", summary);

            Map<String, Object> largestCycle = new LinkedHashMap<>();
            org.hjug.refactorfirst.report.model.LargestCycleDTO largestCycleDto =
                    report.getClassCycles().getLargestCycle();
            if (largestCycleDto != null) {
                largestCycle.put("hasCycleMap", largestCycleDto.isHasCycleMap());
                largestCycle.put("cycleName", largestCycleDto.getCycleName());
                largestCycle.put("cycleIdentifier", largestCycleDto.getCycleIdentifier());
                largestCycle.put("classCount", largestCycleDto.getClassCount());
                largestCycle.put("relationshipCount", largestCycleDto.getRelationshipCount());
                largestCycle.put("dotThresholdExceeded", largestCycleDto.isDotThresholdExceeded());
                List<Map<String, Object>> breakdown = new ArrayList<>();
                if (largestCycleDto.getBreakdown() != null) {
                    for (CycleBreakdownRowDTO row : largestCycleDto.getBreakdown()) {
                        Map<String, Object> rowView = new LinkedHashMap<>();
                        rowView.put("className", row.getClassName());
                        rowView.put("classPath", row.getClassPath());
                        rowView.put("classUrl", ReportModelBuilder.sourceUrl(repoUrl, row.getClassPath()));
                        rowView.put("marked", row.isMarked());
                        rowView.put("edgesHtml", row.getEdgesHtml());
                        breakdown.add(rowView);
                    }
                }
                largestCycle.put("breakdown", breakdown);
            }
            classCycles.put("largestCycle", largestCycle);
        }

        Map<String, Object> view = new LinkedHashMap<>();
        view.put("project", project);
        view.put("classMap", classMap);
        view.put("classRelationshipsToRemove", classRelationshipsToRemove);
        view.put("packageMap", packageMap);
        view.put("packageRelationshipsToRemove", packageRelationshipsToRemove);
        view.put("hasDisharmonies", report.isHasDisharmonies());
        view.put("disharmonies", disharmonies);
        view.put("classCycles", classCycles);
        // Set here only, never written to refactor-first.json: the template draws the index, the findings
        // summary, "What things mean" and the kind marks only when it is set, so a page the viewer draws
        // from the JSON leaves them out cleanly.
        view.put(
                "hasPageParts",
                report.getProject() != null && report.getProject().isHasAnyDisharmony());
        view.put("summary", summary(report));
        Map<String, Object> guide = new LinkedHashMap<>();
        guide.put("limits", ReportGuide.limitsView());
        view.put("guide", guide);
        return view;
    }

    /** A findings table needs at least this many rows before its Commit Counts are coloured. */
    static final int FEWEST_ROWS_TO_COMPARE = 3;

    /** Priority 1, 2 and 3 carry a flag in front of the number: red, orange, yellow. */
    static void flag(Map<String, Object> view, int priority) {
        if (priority >= 1 && priority <= 3) {
            view.put("hasFlag", true);
            view.put("flagLevel", String.valueOf(priority));
        }
    }

    /**
     * Commit Count in red when it is at least two thirds of the highest count in its table, orange
     * when at least one third; a table where no file has a commit colours nothing.
     */
    static void countColour(Map<String, Object> view, int count, int highestCount) {
        if (highestCount <= 0 || count <= 0) {
            return;
        }
        if (3L * count >= 2L * highestCount) {
            view.put("countFar", true);
        } else if (3L * count >= highestCount) {
            view.put("countNear", true);
        }
    }

    private static int highestNumber(List<DisharmonyTableRowDTO> rows, int column) {
        int highest = 0;
        if (column < 0) {
            return highest;
        }
        for (DisharmonyTableRowDTO row : rows) {
            if (row.getCells() != null && column < row.getCells().size()) {
                highest = Math.max(highest, number(row.getCells().get(column).getContent()));
            }
        }
        return highest;
    }

    /** A cell's whole number, or 0 when it holds none. */
    private static int number(String content) {
        if (content == null || !content.matches("\\d{1,9}")) {
            return 0;
        }
        return Integer.parseInt(content);
    }

    /**
     * The "Findings summary": how many classes and packages were analysed, and one entry per kind of
     * problem that has a finding, cycles first, then the findings sections in the report's order. Worked out
     * from the report DTO alone; nothing here is written into the JSON outputs.
     */
    static Map<String, Object> summary(RefactorFirstReportDTO report) {
        int classCount = report.getClassMap() == null ? 0 : report.getClassMap().getClassCount();
        int packageCount =
                report.getPackageMap() == null ? 0 : report.getPackageMap().getClassCount();
        List<Map<String, Object>> kinds = new ArrayList<>();

        if (report.getClassCycles() != null
                && report.getClassCycles().isHasCycles()
                && report.getClassCycles().getSummary() != null
                && !report.getClassCycles().getSummary().isEmpty()) {
            kinds.add(kind(
                    "CYCLES",
                    "Class cycles",
                    "Class Cycles",
                    false,
                    counted(report.getClassCycles().getSummary().size(), "cycle")));
        }
        if (report.getPackageRelationshipsToRemove() != null
                && report.getPackageRelationshipsToRemove().isHasRelationships()
                && report.getPackageRelationshipsToRemove().getCycleCount() > 0) {
            kinds.add(kind(
                    "PACKAGEEDGES",
                    "Package cycles",
                    "Package Relationship Removal Priority",
                    false,
                    counted(report.getPackageRelationshipsToRemove().getCycleCount(), "cycle")));
        }
        if (report.getDisharmonies() != null) {
            for (DisharmonySectionDTO section : report.getDisharmonies()) {
                int findings = section.getTable() == null || section.getTable().getRows() == null
                        ? 0
                        : section.getTable().getRows().size();
                if (findings == 0) {
                    continue;
                }
                String countText = section.isMethodLevel()
                        ? counted(findings, "method")
                        : findings + " of " + classCount + " classes";
                kinds.add(kind(
                        section.getAnchorId(),
                        section.getType(),
                        section.getTitle(),
                        section.isMethodLevel(),
                        countText));
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("classCount", classCount);
        summary.put("packageCount", packageCount);
        summary.put("hasKinds", !kinds.isEmpty());
        summary.put("kinds", kinds);
        return summary;
    }

    /** One kind: its tag, its count, and the heading of the section its tag goes to. */
    private static Map<String, Object> kind(
            String anchorId, String name, String target, boolean methodLevel, String countText) {
        KindStyle style = KindStyle.of(anchorId, methodLevel);
        Map<String, Object> kind = new LinkedHashMap<>();
        kind.put("anchorId", anchorId);
        kind.put("name", name);
        kind.put("family", style.family());
        kind.put("shape", style.shape());
        kind.put("icon", style.icon());
        kind.put("hasShape", style.hasShape());
        kind.put("hasIcon", style.hasIcon());
        kind.put("countText", countText);
        kind.put("target", target);
        return kind;
    }

    /** "1 cycle", "8 cycles". */
    private static String counted(int count, String noun) {
        return count + " " + noun + (count == 1 ? "" : "s");
    }
}
