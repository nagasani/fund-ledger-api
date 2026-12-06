package dev.fundledger;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DirectoryHttpTest extends HttpTestSupport {
    @ParameterizedTest
    @ValueSource(strings = {"funds", "investors"})
    void crudHasLocationsVersionChecksAndTenantScope(String collection) {
        String path = API + "/" + collection;
        var created = post(path, ALPHA, Map.of("name", "  Cedar  ")).expect(201);
        String item = path + "/" + created.id();
        assertThat(created.headers().firstValue("Location")).contains(item);
        assertThat(created.etag()).isEqualTo("\"1\"");
        assertThat(get(item, ALPHA).expect(200).body().path("name").asText()).isEqualTo("Cedar");
        get(item, BETA).expect(404);
        var change = Map.of("name", "Cedar II");
        request("PUT", item, ALPHA, change, null).expect(428);
        request("PUT", item, ALPHA, change, "W/\"1\"").expect(400);
        request("PUT", item, BETA, change, created.etag()).expect(404);
        var updated = request("PUT", item, ALPHA, change, created.etag()).expect(200);
        assertThat(updated.etag()).isEqualTo("\"2\"");
        request("PUT", item, ALPHA, change, created.etag()).expect(412);
        request("DELETE", item, ALPHA, null, created.etag()).expect(412);
        request("DELETE", item, BETA, null, updated.etag()).expect(404);
        request("DELETE", item, ALPHA, null, updated.etag()).expect(204);
        get(item, ALPHA).expect(404);
    }

    @Test
    void credentialsAndPaginationAreEnforced() {
        get(API + "/funds", null).expect(401);
        var refused = get(API + "/funds", "unknown").expect(401);
        assertThat(refused.headers().firstValue("Content-Type").orElseThrow()).contains("application/problem+json");
        get(API + "/funds?limit=0", ALPHA).expect(400);
        get(API + "/investors?limit=101", ALPHA).expect(400);
        get(API + "/transactions?offset=-1", ALPHA).expect(400);
        var fund = named("funds", BETA);
        assertThat(get(API + "/funds", BETA).expect(200).body().findValuesAsText("id")).contains(fund.id());
        assertThat(get(API + "/funds?limit=100", ALPHA).expect(200).body().findValuesAsText("id"))
                .doesNotContain(fund.id());
        post(API + "/funds", ALPHA, Map.of("name", "   ")).expect(400);
        post(API + "/investors", ALPHA, Map.of("name", "x".repeat(121))).expect(400);
    }

    @Test
    void healthAndApiContractAreAvailableOnFirstStart() {
        assertThat(get("/actuator/health", null).expect(200).body().path("status").asText()).isEqualTo("UP");
        var contract = get("/v3/api-docs", null).expect(200).body();
        assertThat(contract.at("/components/securitySchemes/clientKey/name").asText()).isEqualTo("X-API-Key");
        assertThat(contract.path("paths").has(API + "/transactions/{id}/history")).isTrue();
        assertThat(contract.path("paths").has(API + "/investors/{id}/report")).isTrue();
        assertThat(contract.path("paths").has(API + "/funds/{id}/report")).isTrue();
        var posting = contract.path("paths").path(API + "/transactions").path("post").path("responses");
        assertThat(posting.properties()).extracting(java.util.Map.Entry::getKey).contains("200", "201", "409", "401");
        var edit = contract.path("paths").path(API + "/funds/{id}").path("put").path("responses");
        assertThat(edit.properties()).extracting(java.util.Map.Entry::getKey).contains("200", "400", "401", "404", "412", "428");
        for (String collection : new String[]{"funds", "investors", "transactions"}) {
            var list = contract.path("paths").path(API + "/" + collection);
            var item = contract.path("paths").path(API + "/" + collection + "/{id}");
            assertThat(list.has("post") && list.has("get")).isTrue();
            assertThat(item.has("get") && item.has("put") && item.has("delete")).isTrue();
        }
    }
}
