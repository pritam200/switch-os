package com.switchos.content;

import com.switchos.content.ContentModel.Bundle;
import com.switchos.content.ContentModel.ProblemDef;
import com.switchos.content.ContentModel.ProblemsFile;
import com.switchos.content.ContentModel.ResourceDef;
import com.switchos.content.ContentModel.ResourcesFile;
import com.switchos.content.ContentModel.TopicsFile;
import com.switchos.content.ContentModel.Track;
import com.switchos.content.ContentModel.TrackFile;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.dataformat.yaml.YAMLMapper;

public final class ContentReader {

    private final YAMLMapper yaml = YAMLMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .build();

    public record Result(Bundle bundle, List<ContentIssue> issues) {
    }

    public Result read(Path root) {
        List<ContentIssue> issues = new ArrayList<>();
        List<Track> tracks = new ArrayList<>();
        Path tracksDir = root.resolve("tracks");
        if (!Files.isDirectory(tracksDir)) {
            issues.add(ContentIssue.error(root.toString(), "missing tracks/ folder"));
        } else {
            try (Stream<Path> dirs = Files.list(tracksDir)) {
                for (Path dir : dirs.filter(Files::isDirectory).sorted().toList()) {
                    TrackFile track = parse(dir.resolve("track.yaml"), TrackFile.class, root, issues);
                    TopicsFile topics = parse(dir.resolve("topics.yaml"), TopicsFile.class, root, issues);
                    if (track != null && topics != null) {
                        if (!dir.getFileName().toString().equals(track.slug())) {
                            issues.add(ContentIssue.error(rel(root, dir), "folder name must equal track slug '" + track.slug() + "'"));
                        }
                        tracks.add(new Track(track, topics.topics() == null ? List.of() : topics.topics(),
                                readAll(dir.resolve("checkpoints"), ContentModel.CheckpointDef.class, root, issues),
                                readAll(dir.resolve("questions"), ContentModel.QuestionBankDef.class, root, issues)));
                    }
                }
            } catch (IOException e) {
                issues.add(ContentIssue.error(rel(root, tracksDir), "cannot list: " + e.getMessage()));
            }
        }
        ResourcesFile resources = parse(root.resolve("shared/resources.yaml"), ResourcesFile.class, root, issues);
        ProblemsFile problems = parse(root.resolve("shared/problems.yaml"), ProblemsFile.class, root, issues);
        List<ResourceDef> resourceList = resources == null || resources.resources() == null ? List.of() : resources.resources();
        List<ProblemDef> problemList = problems == null || problems.problems() == null ? List.of() : problems.problems();
        List<ContentModel.SynonymDef> synonymList = List.of();
        if (Files.isRegularFile(root.resolve("shared/synonyms.yaml"))) {
            ContentModel.SynonymsFile syn = parse(root.resolve("shared/synonyms.yaml"), ContentModel.SynonymsFile.class, root, issues);
            synonymList = syn == null || syn.synonyms() == null ? List.of() : syn.synonyms();
        }
        List<ContentModel.CompanyDef> companies = readAll(root.resolve("companies"), ContentModel.CompanyDef.class, root, issues);
        List<ContentModel.ExperienceDef> experiences = List.of();
        if (Files.isRegularFile(root.resolve("shared/experiences.yaml"))) {
            ContentModel.ExperiencesFile exp = parse(root.resolve("shared/experiences.yaml"), ContentModel.ExperiencesFile.class, root, issues);
            experiences = exp == null || exp.experiences() == null ? List.of() : exp.experiences();
        }
        return new Result(new Bundle(tracks, resourceList, problemList, synonymList, companies, experiences), issues);
    }

    private <T> List<T> readAll(Path dir, Class<T> type, Path root, List<ContentIssue> issues) {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        List<T> out = new ArrayList<>();
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".yaml")).sorted().toList()) {
                T value = parse(f, type, root, issues);
                if (value != null) {
                    out.add(value);
                }
            }
        } catch (IOException e) {
            issues.add(ContentIssue.error(rel(root, dir), "cannot list: " + e.getMessage()));
        }
        return out;
    }

    private <T> T parse(Path file, Class<T> type, Path root, List<ContentIssue> issues) {
        if (!Files.isRegularFile(file)) {
            issues.add(ContentIssue.error(rel(root, file), "file is missing"));
            return null;
        }
        try {
            return yaml.readValue(file.toFile(), type);
        } catch (JacksonException e) {
            issues.add(ContentIssue.error(rel(root, file), e.getOriginalMessage()));
            return null;
        }
    }

    private static String rel(Path root, Path file) {
        return root.relativize(file).toString();
    }
}
