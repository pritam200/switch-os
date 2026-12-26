package com.switchos.content;

import static org.assertj.core.api.Assertions.assertThat;

import com.switchos.content.ContentModel.Bundle;
import com.switchos.content.ContentModel.CompetencyDef;
import com.switchos.content.ContentModel.LearnDef;
import com.switchos.content.ContentModel.PracticeDef;
import com.switchos.content.ContentModel.ProblemDef;
import com.switchos.content.ContentModel.ResourceDef;
import com.switchos.content.ContentModel.TopicDef;
import com.switchos.content.ContentModel.Track;
import com.switchos.content.ContentModel.TrackFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ContentValidatorTest {

    private final ContentValidator validator = new ContentValidator();

    @Test
    void fixtureIsValid() {
        var read = new ContentReader().read(Path.of("src/test/resources/content-fixture"));
        assertThat(read.issues()).isEmpty();
        var issues = validator.validate(read.bundle());
        assertThat(errors(issues)).isEmpty();
        assertThat(issues).anyMatch(i -> i.message().contains("no primary Learn resource"));
    }

    @Test
    void detectsPrerequisiteCycle() {
        var a = topic("a", List.of("c"));
        var b = topic("b", List.of("a"));
        var c = topic("c", List.of("b"));
        var issues = validator.validate(bundle("early_access", List.of(a, b, c), List.of(), List.of()));
        assertThat(errors(issues)).anyMatch(i -> i.message().startsWith("prerequisite cycle"));
    }

    @Test
    void detectsMissingPrerequisiteAndUnknownCompetency() {
        var t = new TopicDef("a", "A", "U", "nope", 2.0, 3, true, List.of("ghost"), null, null);
        var issues = validator.validate(bundle("early_access", List.of(t), List.of(), List.of()));
        assertThat(errors(issues)).anyMatch(i -> i.message().contains("prerequisite 'ghost'"));
        assertThat(errors(issues)).anyMatch(i -> i.message().contains("competency 'nope'"));
    }

    @Test
    void completeTrackNeedsFreeVerifiedPrimaryResource() {
        var paid = new ResourceDef("book", "A book", "https://example.com/book", "Pub", "book", "en", false, 500, null, null, true);
        var t = new TopicDef("a", "A", "U", "dsa", 2.0, 3, true, List.of(), new LearnDef("book", null), null);
        var asDraft = validator.validate(bundle("early_access", List.of(t), List.of(paid), List.of()));
        assertThat(errors(asDraft)).isEmpty();
        var asComplete = validator.validate(bundle("complete", List.of(t), List.of(paid), List.of()));
        assertThat(errors(asComplete)).anyMatch(i -> i.message().contains("must be free"));
    }

    @Test
    void rejectsBadResourcesAndProblems() {
        var video = new ResourceDef("vid", "Video", "http://example.com", "YT", "video", "en", true, null, null, null, false);
        var problem = new ProblemDef("leetcode", "1", "Two Sum", null, "trivial", false, false);
        var t = new TopicDef("a", "A", "U", "dsa", 2.0, 3, true, List.of(), null, new PracticeDef(List.of("leetcode:1", "leetcode:99"), null));
        var issues = validator.validate(bundle("early_access", List.of(t), List.of(video), List.of(problem)));
        assertThat(errors(issues)).anyMatch(i -> i.message().contains("https://"));
        assertThat(errors(issues)).anyMatch(i -> i.message().contains("recorded_year"));
        assertThat(errors(issues)).anyMatch(i -> i.message().contains("platform, id, title and url"));
        assertThat(errors(issues)).anyMatch(i -> i.message().contains("difficulty"));
        assertThat(errors(issues)).anyMatch(i -> i.message().contains("'leetcode:99'"));
    }

    @Test
    void weightsMustAddUpTo100() {
        var track = new TrackFile("t", "T", "draft", List.of(), List.of(new CompetencyDef("dsa", "DSA", 70.0, null, null)));
        var issues = validator.validate(new Bundle(List.of(new Track(track, List.of())), List.of(), List.of()));
        assertThat(errors(issues)).anyMatch(i -> i.message().contains("add up to 70.0"));
    }

    @Test
    void readerRejectsCopiedProblemText(@TempDir Path dir) throws IOException {
        copyFixture(dir);
        Files.writeString(dir.resolve("shared/problems.yaml"), """
                problems:
                  - platform: leetcode
                    id: "1"
                    title: Two Sum
                    url: https://leetcode.com/problems/two-sum/
                    statement: Given an array of integers...
                """);
        var read = new ContentReader().read(dir);
        assertThat(read.issues()).anyMatch(i -> i.where().equals("shared/problems.yaml") && i.message().contains("statement"));
    }

    private static TopicDef topic(String slug, List<String> requires) {
        return new TopicDef(slug, slug.toUpperCase(), "U", "dsa", 2.0, 3, true, requires, null, null);
    }

    private static Bundle bundle(String status, List<TopicDef> topics, List<ResourceDef> resources, List<ProblemDef> problems) {
        var track = new TrackFile("t", "T", status, List.of(), List.of(new CompetencyDef("dsa", "DSA", 100.0, null, null)));
        return new Bundle(List.of(new Track(track, topics)), resources, problems);
    }

    private static List<ContentIssue> errors(List<ContentIssue> issues) {
        return issues.stream().filter(i -> i.level() == ContentIssue.Level.ERROR).toList();
    }

    private static void copyFixture(Path dir) throws IOException {
        Path src = Path.of("src/test/resources/content-fixture");
        try (var files = Files.walk(src)) {
            for (Path p : files.toList()) {
                Path target = dir.resolve(src.relativize(p).toString());
                if (Files.isDirectory(p)) {
                    Files.createDirectories(target);
                } else {
                    Files.copy(p, target);
                }
            }
        }
    }
}
