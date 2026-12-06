package dev.fundledger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:fundledger-tests;DB_CLOSE_ON_EXIT=FALSE",
        "spring.datasource.username=sa", "spring.datasource.password=",
        "ledger.keys.alpha=demo-alpha", "ledger.keys.beta=demo-beta"
})
abstract class HttpTestSupport {
    static final String ALPHA = "demo-alpha";
    static final String BETA = "demo-beta";
    static final String API = "/api/v1";
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    @LocalServerPort int port;
    @Autowired ObjectMapper json;

    record Reply(int status, JsonNode body, HttpHeaders headers) {
        Reply expect(int expected) {
            assertThat(status).as("HTTP response: %s", body).isEqualTo(expected);
            return this;
        }
        String id() { return body.path("id").asText(); }
        String etag() { return headers.firstValue("ETag").orElseThrow(); }
    }

    Reply request(String method, String path, String key, Object body, String etag) {
        try {
            var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                    .timeout(Duration.ofSeconds(15));
            if (key != null) builder.header("X-API-Key", key);
            if (etag != null) builder.header("If-Match", etag);
            if (body != null) builder.header("Content-Type", "application/json");
            var payload = body == null ? HttpRequest.BodyPublishers.noBody()
                    : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body));
            var response = HTTP.send(builder.method(method, payload).build(), HttpResponse.BodyHandlers.ofString());
            var result = response.body().isBlank() ? json.nullNode() : json.readTree(response.body());
            return new Reply(response.statusCode(), result, response.headers());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AssertionError("HTTP request interrupted", ex);
        } catch (IOException ex) {
            throw new AssertionError("HTTP call failed", ex);
        }
    }

    Reply get(String path, String key) { return request("GET", path, key, null, null); }
    Reply post(String path, String key, Object body) { return request("POST", path, key, body, null); }

    Reply named(String collection, String key) {
        return post(API + "/" + collection, key, Map.of("name", "Example " + UUID.randomUUID())).expect(201);
    }

    Map<String, Object> entry(String ref, String fund, String investor, String type, String amount, String date) {
        return Map.of("externalReference", ref, "fundId", fund, "investorId", investor, "type", type,
                "amount", amount, "transactionDate", date);
    }

    String reference() { return "order-" + UUID.randomUUID(); }

    Reply postEntry(Map<String, Object> entry) { return post(API + "/transactions", ALPHA, entry); }
}
