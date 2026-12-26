package com.switchos.progress;

import com.switchos.auth.SwitchosPrincipal;
import com.switchos.billing.AccessService;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ProgressController {

    private final ProgressService progress;
    private final CheckpointService checkpoints;
    private final AccessService access;

    public ProgressController(ProgressService progress, CheckpointService checkpoints, AccessService access) {
        this.progress = progress;
        this.checkpoints = checkpoints;
        this.access = access;
    }

    @GetMapping("/today")
    public ProgressService.Today today(@AuthenticationPrincipal SwitchosPrincipal me) {
        return progress.today(me.userId());
    }

    @GetMapping("/upcoming")
    public List<ProgressService.TaskView> upcoming(@AuthenticationPrincipal SwitchosPrincipal me) {
        return progress.upcoming(me.userId(), 7);
    }

    @GetMapping("/stats")
    public ProgressService.Stats stats(@AuthenticationPrincipal SwitchosPrincipal me) {
        return progress.stats(me.userId());
    }

    @PostMapping(path = "/tasks/{id}/complete", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ProgressService.Stats complete(@AuthenticationPrincipal SwitchosPrincipal me, @PathVariable long id,
                                          @RequestBody(required = false) Map<String, Object> ignored) {
        access.requireAccess(me.userId());
        return progress.complete(me.userId(), id);
    }

    @PostMapping(path = "/tasks/{id}/undo", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ProgressService.Stats undo(@AuthenticationPrincipal SwitchosPrincipal me, @PathVariable long id,
                                      @RequestBody(required = false) Map<String, Object> ignored) {
        access.requireAccess(me.userId());
        return progress.undo(me.userId(), id);
    }

    @PostMapping(path = "/tasks/{id}/skip", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void skip(@AuthenticationPrincipal SwitchosPrincipal me, @PathVariable long id,
                     @RequestBody(required = false) Map<String, Object> ignored) {
        access.requireAccess(me.userId());
        progress.skip(me.userId(), id);
    }

    @GetMapping("/checkpoints/{topic}")
    public List<CheckpointService.PublicQuestion> checkpoint(@AuthenticationPrincipal SwitchosPrincipal me, @PathVariable String topic) {
        access.requireAccess(me.userId());
        return checkpoints.questions(me.userId(), topic);
    }

    public record AttemptRequest(List<Integer> answers) {
    }

    @PostMapping(path = "/checkpoints/{topic}/attempts", consumes = MediaType.APPLICATION_JSON_VALUE)
    public CheckpointService.Attempt attempt(@AuthenticationPrincipal SwitchosPrincipal me, @PathVariable String topic,
                                             @RequestBody AttemptRequest body) {
        access.requireAccess(me.userId());
        return checkpoints.attempt(me.userId(), topic, body.answers());
    }
}
