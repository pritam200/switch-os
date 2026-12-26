package com.switchos.extras;

import com.switchos.auth.SwitchosPrincipal;
import com.switchos.billing.AccessService;
import com.switchos.common.ApiProblem;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import com.switchos.extras.ResourceService.Mapping;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ExtrasController {

    private final ResourceService resources;
    private final SprintService sprints;
    private final AccessService access;

    public ExtrasController(ResourceService resources, SprintService sprints, AccessService access) {
        this.resources = resources;
        this.sprints = sprints;
        this.access = access;
    }

    public record PreviewRequest(@NotEmpty @Size(max = 60) List<@NotBlank @Size(max = 200) String> sections) {
    }

    @PostMapping(path = "/resources/preview", consumes = MediaType.APPLICATION_JSON_VALUE)
    public List<ResourceService.Suggestion> preview(@AuthenticationPrincipal SwitchosPrincipal me, @Valid @RequestBody PreviewRequest body) {
        access.requireAccess(me.userId());
        return resources.preview(me.userId(), body.sections());
    }

    public record ApplyRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 2000) @Pattern(regexp = "https?://\\S+") String url,
            @NotEmpty @Size(max = 60) List<@Valid @NotNull Mapping> sections) {
    }

    @PostMapping(path = "/resources", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResourceService.UserResource apply(@AuthenticationPrincipal SwitchosPrincipal me, @Valid @RequestBody ApplyRequest body) {
        access.requireAccess(me.userId());
        return resources.apply(me.userId(), body.title().trim(), body.url().trim(), body.sections());
    }

    @GetMapping("/resources")
    public List<ResourceService.UserResource> list(@AuthenticationPrincipal SwitchosPrincipal me) {
        return resources.list(me.userId());
    }

    @GetMapping("/companies")
    public List<SprintService.CompanyView> companies() {
        return sprints.companies();
    }

    public record SprintRequest(@NotBlank @Size(max = 64) String company, @NotNull Integer days) {
    }

    @PostMapping(path = "/sprints", consumes = MediaType.APPLICATION_JSON_VALUE)
    public SprintService.Sprint start(@AuthenticationPrincipal SwitchosPrincipal me, @Valid @RequestBody SprintRequest body) {
        access.requireAccess(me.userId());
        if (body.days() != 3 && body.days() != 7 && body.days() != 14) {
            throw ApiProblem.badRequest("Sprints are 3, 7 or 14 days");
        }
        return sprints.start(me.userId(), body.company(), body.days());
    }

    @GetMapping("/sprints/active")
    public SprintService.Sprint active(@AuthenticationPrincipal SwitchosPrincipal me) {
        return sprints.active(me.userId()).orElseThrow(() -> ApiProblem.notFound("Running sprint"));
    }

    @DeleteMapping("/sprints/active")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void end(@AuthenticationPrincipal SwitchosPrincipal me) {
        sprints.end(me.userId());
    }
}
