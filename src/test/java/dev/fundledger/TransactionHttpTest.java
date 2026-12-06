package dev.fundledger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import static dev.fundledger.ReportHttpTest.assertTotals;
import static org.assertj.core.api.Assertions.assertThat;

class TransactionHttpTest extends HttpTestSupport {
    private String fund;
    private String investor;

    @BeforeEach
    void parents() {
        fund = named("funds", ALPHA).id();
        investor = named("investors", ALPHA).id();
    }

    @Test
    void correctionsAndVoidsRetainHistoryAndNeverDoubleCount() {
        String reference = reference();
        var original = entry(reference, fund, investor, "CONTRIBUTION", "10.00", "2026-01-01");
        var first = postEntry(original).expect(201);
        String path = API + "/transactions/" + first.id();
        assertThat(first.headers().firstValue("Location")).contains(path);
        assertThat(get(path, ALPHA).expect(200).body()).isEqualTo(first.body());

        String secondFund = named("funds", ALPHA).id();
        var change = entry(reference, secondFund, investor, "MANAGEMENT_FEE", "1.25", "2026-02-01");
        var second = request("PUT", path, ALPHA, change, first.etag()).expect(200);
        assertThat(second.etag()).isEqualTo("\"2\"");
        assertTotals(get(API + "/funds/" + fund + "/report", ALPHA).expect(200).body(), 0, "0.00", "0.00", "0.00");
        assertTotals(get(API + "/investors/" + investor + "/report", ALPHA).expect(200).body(), 1, "0.00", "1.25", "-1.25");
        request("DELETE", path, ALPHA, null, first.etag()).expect(412);
        request("DELETE", path, ALPHA, null, second.etag()).expect(204);
        get(path, ALPHA).expect(404);
        assertThat(get(API + "/transactions?investorId=" + investor, ALPHA).expect(200).body().size()).isZero();
        assertTotals(get(API + "/funds/" + secondFund + "/report", ALPHA).expect(200).body(), 0, "0.00", "0.00", "0.00");
        var history = get(path + "/history", ALPHA).expect(200).body();
        assertThat(history.findValuesAsText("amount")).containsExactly("10.00", "1.25", "1.25");
        assertThat(history.findValuesAsText("version")).containsExactly("1", "2", "3");
        assertThat(history.get(2).path("voided").asBoolean()).isTrue();
        assertThat(get(path + "/history?offset=1&limit=1", ALPHA).expect(200).body().get(0)).isEqualTo(history.get(1));
        assertThat(postEntry(original).expect(200).body()).isEqualTo(first.body());
        get(path, ALPHA).expect(404);
        request("DELETE", API + "/funds/" + fund, ALPHA, null, "\"1\"").expect(409);
        request("DELETE", API + "/investors/" + investor, ALPHA, null, "\"1\"").expect(409);
    }

    @Test
    void aReferenceIsUniquePerClientAndImmutableAcrossRevisions() {
        String ref = reference();
        var body = entry(ref, fund, investor, "CONTRIBUTION", "10.0", "2026-01-01");
        var first = postEntry(body).expect(201);
        var sameValue = entry(ref, fund, investor, "CONTRIBUTION", "10.00", "2026-01-01");
        assertThat(postEntry(sameValue).expect(200).body()).isEqualTo(first.body());
        var otherAmount = entry(ref, fund, investor, "CONTRIBUTION", "11.00", "2026-01-01");
        postEntry(otherAmount).expect(409);
        var renamed = entry(reference(), fund, investor, "CONTRIBUTION", "10.00", "2026-01-01");
        request("PUT", API + "/transactions/" + first.id(), ALPHA, renamed, first.etag()).expect(409);
        var beta = entry(ref, named("funds", BETA).id(), named("investors", BETA).id(),
                "CONTRIBUTION", "10.00", "2026-01-01");
        var betaEntry = post(API + "/transactions", BETA, beta).expect(201);
        assertThat(betaEntry.id()).isNotEqualTo(first.id());
    }

    @Test
    void tenantForeignKeysAndFailedAmendmentsAreAtomic() {
        String ref = reference();
        var foreign = entry(ref, named("funds", BETA).id(), investor, "CONTRIBUTION", "4", "2026-03-01");
        postEntry(foreign).expect(404);
        var absent = entry(ref, fund, UUID.randomUUID().toString(), "CONTRIBUTION", "4.00", "2026-03-01");
        postEntry(absent).expect(404);
        var valid = entry(ref, fund, investor, "CONTRIBUTION", "4.00", "2026-03-01");
        var first = postEntry(valid).expect(201);
        String path = API + "/transactions/" + first.id();
        request("PUT", path, ALPHA, foreign, first.etag()).expect(404);
        assertThat(get(path, ALPHA).expect(200).etag()).isEqualTo(first.etag());
        assertThat(get(path + "/history", ALPHA).expect(200).body().size()).isEqualTo(1);
        get(path, BETA).expect(404);
        get(path + "/history", BETA).expect(404);
        request("PUT", path, BETA, valid, first.etag()).expect(404);
        request("DELETE", path, BETA, null, first.etag()).expect(404);
        assertThat(get(API + "/transactions?fundId=" + fund, BETA).expect(200).body().size()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1.00", "0.001", "10000000000000000.00", "abc"})
    void invalidAmountsAreRejectedBeforePosting(String amount) {
        postEntry(entry(reference(), fund, investor, "CONTRIBUTION", amount, "2026-01-01")).expect(400);
    }

    @Test
    void validationRejectsUnknownFieldsInvalidTypesAndImpossibleDates() {
        for (Object type : List.of("INTEREST", 0)) {
            var invalid = new HashMap<>(entry(reference(), fund, investor, "CONTRIBUTION", "0.01", "2026-01-01"));
            invalid.put("type", type);
            postEntry(invalid).expect(400);
        }
        postEntry(entry(reference(), fund, investor, "CONTRIBUTION", "0.01", "2026-02-31")).expect(400);
        var extra = new HashMap<>(entry(reference(), fund, investor, "CONTRIBUTION", "0.01", "2026-01-01"));
        extra.put("clientId", 2);
        postEntry(extra).expect(400);
        extra.remove("clientId");
        extra.remove("investorId");
        var invalid = postEntry(extra).expect(400);
        assertThat(invalid.body().path("errors").findValuesAsText("field")).contains("investorId");
    }
}
