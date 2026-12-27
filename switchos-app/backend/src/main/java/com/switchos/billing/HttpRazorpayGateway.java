package com.switchos.billing;

import com.switchos.common.ApiProblem;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class HttpRazorpayGateway implements RazorpayGateway {

    private static final Logger log = LoggerFactory.getLogger(HttpRazorpayGateway.class);
    private static final URI SUBSCRIPTIONS = URI.create("https://api.razorpay.com/v1/subscriptions");

    private final RazorpayProperties props;
    private final JsonMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    HttpRazorpayGateway(RazorpayProperties props, JsonMapper json) {
        this.props = props;
        this.json = json;
    }

    @Override
    public CreatedSubscription createSubscription(String planId, int totalCount, UUID userId) {
        String body = json.writeValueAsString(Map.of(
                "plan_id", planId,
                "total_count", totalCount,
                "customer_notify", 1,
                "notes", Map.of("user_id", userId.toString())));
        String auth = Base64.getEncoder().encodeToString((props.keyId() + ":" + props.keySecret()).getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(SUBSCRIPTIONS)
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Basic " + auth)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                log.warn("Razorpay subscription create failed with status {}", response.statusCode());
                throw new ApiProblem(HttpStatus.BAD_GATEWAY, "Payment provider is unavailable, try again shortly");
            }
            JsonNode node = json.readTree(response.body());
            return new CreatedSubscription(node.path("id").asString(), node.path("short_url").asString(null));
        } catch (java.io.IOException e) {
            log.warn("Razorpay subscription create failed: {}", e.getClass().getSimpleName());
            throw new ApiProblem(HttpStatus.BAD_GATEWAY, "Payment provider is unavailable, try again shortly");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiProblem(HttpStatus.SERVICE_UNAVAILABLE, "Interrupted");
        }
    }

    @Override
    public void cancelSubscription(String subscriptionId, boolean atCycleEnd) {
        if (subscriptionId == null || !subscriptionId.matches("sub_[A-Za-z0-9]+")) {
            throw ApiProblem.badRequest("No subscription to cancel");
        }
        String auth = Base64.getEncoder().encodeToString((props.keyId() + ":" + props.keySecret()).getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create(SUBSCRIPTIONS + "/" + subscriptionId + "/cancel"))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Basic " + auth)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(Map.of("cancel_at_cycle_end", atCycleEnd ? 1 : 0))))
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() / 100 != 2) {
                log.warn("Razorpay subscription cancel failed with status {}", response.statusCode());
                throw new ApiProblem(HttpStatus.BAD_GATEWAY, "Couldn't reach the payment provider to cancel. Try again shortly");
            }
        } catch (java.io.IOException e) {
            log.warn("Razorpay subscription cancel failed: {}", e.getClass().getSimpleName());
            throw new ApiProblem(HttpStatus.BAD_GATEWAY, "Couldn't reach the payment provider to cancel. Try again shortly");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiProblem(HttpStatus.SERVICE_UNAVAILABLE, "Interrupted");
        }
    }
}
