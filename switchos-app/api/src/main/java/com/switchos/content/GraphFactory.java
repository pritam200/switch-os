package com.switchos.content;

import com.switchos.engine.EngineModel.Competency;
import com.switchos.engine.EngineModel.Synonym;
import com.switchos.engine.EngineModel.Topic;
import com.switchos.engine.EngineModel.TrackGraph;
import java.util.ArrayList;
import java.util.List;

public final class GraphFactory {

    private GraphFactory() {
    }

    public static TrackGraph fromContent(ContentModel.Track track) {
        List<Competency> competencies = track.track().competencies().stream()
                .map(c -> new Competency(c.slug(), c.name(), c.weight(), c.variantWeights()))
                .toList();
        List<Topic> topics = new ArrayList<>();
        int position = 0;
        for (ContentModel.TopicDef t : track.topics()) {
            topics.add(new Topic(t.slug(), t.title(), t.unit(), t.competency(), t.hours(), t.importance(), t.must(),
                    t.requiresOrEmpty(), position++));
        }
        return new TrackGraph(track.track().slug(), track.track().name(), competencies, topics);
    }

    public static List<Synonym> synonyms(List<ContentModel.SynonymDef> defs) {
        return defs.stream().map(s -> new Synonym(s.term(), s.topic(), s.competency(), s.weight())).toList();
    }
}
