package dev.fundledger;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ClientHttpTest extends HttpTestSupport {
    @Test
    void onboardingIssuesAnIsolatedKeyAndNeverReturnsItOnRead() {
        var registration = post(API + "/clients", null, Map.of("name", "  Orchard Capital  ")).expect(201);
        assertThat(registration.headers().firstValue("Cache-Control")).contains("no-store");
        assertThat(registration.headers().firstValue("Location")).contains(API + "/clients/me");
        var key = registration.body().path("apiKey").textValue();
        var profile = get(API + "/clients/me", key).expect(200).body();
        assertThat(profile.path("id").asLong()).isEqualTo(registration.body().path("id").asLong());
        assertThat(profile.path("name").asText()).isEqualTo("Orchard Capital");
        assertThat(profile.has("apiKey")).isFalse();
        assertThat(profile.has("apiKeyHash")).isFalse();
        get(API + "/clients/me", null).expect(401);
        var fund = named("funds", key);
        assertThat(get(API + "/funds", key).expect(200).body().findValuesAsText("id")).containsExactly(fund.id());
        get(API + "/funds/" + fund.id(), ALPHA).expect(404);
        post(API + "/clients", null, Map.of("name", "")).expect(400);
    }
}
