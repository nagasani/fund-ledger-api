package dev.fundledger;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReportHttpTest extends HttpTestSupport {
    @Test
    void reconcilesAllFiveTypesAcrossTwoFundsAndTwoInvestors() {
        var cedar = named("funds", ALPHA).id();
        var lake = named("funds", ALPHA).id();
        var alex = named("investors", ALPHA).id();
        var jo = named("investors", ALPHA).id();
        postEntry(entry(reference(), cedar, alex, "CONTRIBUTION", "1000.10", "2026-01-01")).expect(201);
        postEntry(entry(reference(), cedar, jo, "INTEREST_INCOME", "0.20", "2026-01-31")).expect(201);
        postEntry(entry(reference(), cedar, alex, "DISTRIBUTION", "100.00", "2026-01-31")).expect(201);
        postEntry(entry(reference(), cedar, jo, "GENERAL_EXPENSE", "5.05", "2026-01-15")).expect(201);
        postEntry(entry(reference(), cedar, alex, "MANAGEMENT_FEE", "10.00", "2026-01-15")).expect(201);
        postEntry(entry(reference(), cedar, alex, "CONTRIBUTION", "500.00", "2026-02-01")).expect(201);
        postEntry(entry(reference(), lake, alex, "CONTRIBUTION", "20.00", "2026-01-05")).expect(201);

        String dates = "from=2026-01-01&to=2026-01-31";
        var fund = get(API + "/funds/" + cedar + "/report?" + dates, ALPHA).expect(200).body();
        assertTotals(fund, 5, "1000.30", "115.05", "885.25");
        assertThat(fund.path("byType").size()).isEqualTo(5);
        assertThat(fund.path("byType").findValuesAsText("direction"))
                .containsExactly("CREDIT", "CREDIT", "DEBIT", "DEBIT", "DEBIT");
        assertThat(fund.path("byType").findValuesAsText("amount"))
                .containsExactly("1000.10", "0.20", "100.00", "5.05", "10.00");
        var investor = get(API + "/investors/" + alex + "/report?" + dates, ALPHA).expect(200).body();
        assertTotals(investor, 4, "1020.10", "110.00", "910.10");
        var rows = get(API + "/transactions?fundId=" + cedar + "&investorId=" + alex + "&" + dates + "&limit=1&offset=1",
                ALPHA).expect(200).body();
        assertThat(rows.size()).isEqualTo(1);
        assertThat(rows.get(0).path("type").asText()).isEqualTo("MANAGEMENT_FEE");
        var day = get(API + "/funds/" + cedar + "/report?from=2026-01-31&to=2026-01-31", ALPHA).expect(200).body();
        assertTotals(day, 2, "0.20", "100.00", "-99.80");
    }

    @Test
    void emptyActivityHasZeroesAndBoundsAreValidated() {
        var id = named("investors", ALPHA).id();
        String report = API + "/investors/" + id + "/report";
        var empty = get(report, ALPHA).expect(200).body();
        assertTotals(empty, 0, "0.00", "0.00", "0.00");
        assertThat(empty.path("byType").size()).isEqualTo(5);
        get(report + "?from=2026-01-02&to=2026-01-01", ALPHA).expect(400);
        get(report + "?to=yesterday", ALPHA).expect(400);
        get(report, BETA).expect(404);
    }

    @Test
    void aggregateCanExceedTheMaximumIndividualPostingWithoutLosingACent() {
        var fund = named("funds", ALPHA).id();
        var investor = named("investors", ALPHA).id();
        for (int i = 0; i < 2; i++) {
            postEntry(entry(reference(), fund, investor, "CONTRIBUTION", "9999999999999999.99", "2026-01-01"))
                    .expect(201);
        }
        assertTotals(get(API + "/funds/" + fund + "/report", ALPHA).expect(200).body(),
                2, "19999999999999999.98", "0.00", "19999999999999999.98");
    }

    static void assertTotals(JsonNode report, int count, String credits, String debits, String net) {
        assertThat(report.path("currency").asText()).isEqualTo("USD");
        assertThat(report.path("transactionCount").asInt()).isEqualTo(count);
        assertThat(report.path("credits").textValue()).isEqualTo(credits);
        assertThat(report.path("debits").textValue()).isEqualTo(debits);
        assertThat(report.path("netCashFlow").textValue()).isEqualTo(net);
    }
}
