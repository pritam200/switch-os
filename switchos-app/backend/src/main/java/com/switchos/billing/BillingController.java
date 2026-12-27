package com.switchos.billing;

import com.switchos.auth.SwitchosPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class BillingController {

    private final BillingService billing;
    private final AccessService access;

    public BillingController(BillingService billing, AccessService access) {
        this.billing = billing;
        this.access = access;
    }

    @GetMapping("/api/v1/billing")
    public AccessService.SubscriptionState state(@AuthenticationPrincipal SwitchosPrincipal me) {
        return access.state(me.userId());
    }

    public record SubscribeRequest(@Pattern(regexp = "monthly|annual") String plan) {
    }

    @PostMapping(path = "/api/v1/billing/subscribe", consumes = MediaType.APPLICATION_JSON_VALUE)
    public BillingService.Checkout subscribe(@AuthenticationPrincipal SwitchosPrincipal me, @Valid @RequestBody SubscribeRequest body) {
        return billing.subscribe(me.userId(), body.plan() == null ? "monthly" : body.plan());
    }

    @PostMapping(path = "/api/v1/billing/cancel", consumes = MediaType.APPLICATION_JSON_VALUE)
    public AccessService.SubscriptionState cancel(@AuthenticationPrincipal SwitchosPrincipal me,
                                                  @RequestBody(required = false) java.util.Map<String, Object> ignored) {
        return billing.cancel(me.userId(), false);
    }

    @PostMapping(path = "/api/v1/webhooks/razorpay", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.OK)
    public void webhook(@RequestBody byte[] body,
                        @RequestHeader(name = "X-Razorpay-Signature", required = false) String signature,
                        @RequestHeader(name = "X-Razorpay-Event-Id", required = false) String eventId) {
        billing.handleWebhook(body, signature, eventId);
    }
}
