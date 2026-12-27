package com.switchos.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.switchos.content.ContentReader;
import com.switchos.content.GraphFactory;
import com.switchos.engine.EngineModel.PlanResult;
import com.switchos.engine.EngineModel.PlannedTopic;
import com.switchos.engine.EngineModel.Profile;
import com.switchos.engine.EngineModel.Status;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class JavaBackendPersonaTest {

    static final Path CONTENT = Path.of(System.getProperty("switchos.content.dir", "../../switchos-content"));
    static final LocalDate START = LocalDate.of(2027, 1, 4);
    static EngineModel.TrackGraph graph;
    static List<EngineModel.Synonym> synonyms;

    @BeforeAll
    static void load() {
        assumeTrue(Files.isDirectory(CONTENT.resolve("tracks/java-backend")), "switchos-content not checked out");
        var bundle = new ContentReader().read(CONTENT).bundle();
        graph = GraphFactory.fromContent(bundle.tracks().stream().filter(t -> t.track().slug().equals("java-backend")).findFirst().orElseThrow());
        synonyms = GraphFactory.synonyms(bundle.synonyms());
    }

    @Test
    void experiencedJavaEngineerFourMonthsFifteenHours() {
        var rohan = new Profile(5, "product", "product", 15, START, START.plusWeeks(17),
                Map.of("dsa", 2, "hld", 1, "lld", 3, "java-spring", 4, "behavioural", 3, "project", 3, "revision", 2),
                Set.of(), "Senior Java engineer: Spring Boot, Kafka, microservices, Redis, Kubernetes, system design.");
        PlanResult r = RoadmapEngine.build(graph, rohan, synonyms, 1);
        print("Java 5y", r);

        assertThat(r.feasibility().status()).isIn(Status.GREEN, Status.AMBER);
        assertThat(r.topics().getFirst().unit()).isEqualTo("Core Java");
        assertThat(r.topics().subList(0, 10)).extracting(PlannedTopic::competency).contains("dsa").doesNotContain("hld");
        assertThat(hours(r, "java-collections-internals")).isLessThan(5.0);
        assertThat(reason(r, "msg-kafka-internals")).contains("job description asks for kafka");
        assertThat(r.jdMatched()).contains("kafka", "redis", "spring boot", "microservices", "system design");
        assertThat(r.readinessPercent()).isBetween(20, 70);
    }

    @Test
    void fresherWithLittleTimeGetsRedPlanAndOptions() {
        var fresher = new Profile(0, null, "service", 8, START, START.plusWeeks(12), Map.of(), Set.of(), null);
        PlanResult r = RoadmapEngine.build(graph, fresher, synonyms, 1);
        print("Fresher", r);
        assertThat(r.feasibility().status()).isEqualTo(Status.RED);
        assertThat(r.feasibility().options()).hasSize(3);
        assertThat(r.cutIndex()).isLessThan(r.topics().size());
    }

    @Test
    void newAccountFollowsCurriculumWithDsaAlongsideAndDesignLate() {
        var newbie = new Profile(3, null, "product", 10, START, START.plusWeeks(24), Map.of(), Set.of(), null);
        PlanResult r = RoadmapEngine.build(graph, newbie, synonyms, 1);
        print("New account", r);
        List<PlannedTopic> kept = r.topics().subList(0, r.cutIndex());
        assertThat(kept.getFirst().unit()).isEqualTo("Core Java");
        int firstHld = indexOfUnit(kept, "High-level design");
        int firstLld = indexOfUnit(kept, "Low-level design");
        assertThat(firstHld).isGreaterThan(indexOfUnit(kept, "Spring")).isGreaterThan(indexOfUnit(kept, "Databases"));
        assertThat(firstHld).isGreaterThan(kept.size() / 2);
        assertThat(firstLld).isGreaterThan(indexOfUnit(kept, "Spring"));
        assertThat(indexOfUnit(kept, "DSA patterns")).isLessThan(kept.size() / 5);
        assertThat(indexOfUnit(kept, "Behavioural")).isGreaterThan(firstHld);
    }

    @Test
    void companyTypeChangesStudyTimeAndTheReasonOnlySaysSoWhenItDoes() {
        PlanResult product = forCompany("product");
        PlanResult service = forCompany("service");
        PlanResult startup = forCompany("startup");
        assertThat(competencyHours(product, "dsa")).isGreaterThan(competencyHours(service, "dsa"));
        assertThat(competencyHours(service, "java-spring")).isGreaterThan(competencyHours(product, "java-spring"));
        assertThat(competencyHours(startup, "hld")).isGreaterThan(competencyHours(service, "hld"));

        PlanResult neutral = forCompany(null);
        for (PlanResult r : List.of(product, service, startup)) {
            assertThat(r.feasibility().mustHours()).isCloseTo(neutral.feasibility().mustHours(), org.assertj.core.data.Percentage.withPercentage(3));
        }
        for (PlannedTopic t : product.topics()) {
            assertThat(t.reason().contains("extra time for product companies")).as(t.slug())
                    .isEqualTo(!t.cut() && t.hours() > hours(neutral, t.slug()));
        }
    }

    static PlanResult forCompany(String type) {
        var p = new Profile(3, null, type, 40, START, START.plusWeeks(24), Map.of(), Set.of(), null);
        return RoadmapEngine.build(graph, p, synonyms, 1);
    }

    static double competencyHours(PlanResult r, String competency) {
        return r.topics().stream().filter(t -> t.competency().equals(competency)).mapToDouble(PlannedTopic::hours).sum();
    }

    static int indexOfUnit(List<PlannedTopic> topics, String unit) {
        for (int i = 0; i < topics.size(); i++) {
            if (unit.equals(topics.get(i).unit())) {
                return i;
            }
        }
        return Integer.MAX_VALUE;
    }

    static double hours(PlanResult r, String slug) {
        return r.topics().stream().filter(t -> t.slug().equals(slug)).findFirst().orElseThrow().hours();
    }

    static String reason(PlanResult r, String slug) {
        return r.topics().stream().filter(t -> t.slug().equals(slug)).findFirst().orElseThrow().reason();
    }

    static void print(String who, PlanResult r) {
        System.out.printf("%s: %s must=%.1f planned=%.1f available=%.1f readiness=%d%% cut=%d/%d first=%s%n", who,
                r.feasibility().status(), r.feasibility().mustHours(), r.feasibility().plannedHours(), r.feasibility().availableHours(),
                r.readinessPercent(), r.topics().size() - r.cutIndex(), r.topics().size(),
                r.topics().subList(0, 6).stream().map(PlannedTopic::slug).toList());
    }
}
