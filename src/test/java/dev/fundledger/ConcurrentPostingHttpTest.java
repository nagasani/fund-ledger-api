package dev.fundledger;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static dev.fundledger.ReportHttpTest.assertTotals;
import static org.assertj.core.api.Assertions.assertThat;

class ConcurrentPostingHttpTest extends HttpTestSupport {
    @Test
    void concurrentRetriesProduceOnePostingAndOneReceipt() throws Exception {
        var fund = named("funds", ALPHA).id();
        var investor = named("investors", ALPHA).id();
        var input = entry(reference(), fund, investor, "CONTRIBUTION", "0.10", "2026-02-01");

        var replies = race(List.of(() -> postEntry(input), () -> postEntry(input),
                () -> postEntry(input), () -> postEntry(input)));
        assertThat(replies).extracting(Reply::status).containsExactlyInAnyOrder(201, 200, 200, 200);
        assertThat(replies).extracting(Reply::id).containsOnly(replies.getFirst().id());
        assertTotals(get(API + "/funds/" + fund + "/report", ALPHA).expect(200).body(), 1, "0.10", "0.00", "0.10");
    }

    @Test
    void competingCorrectionsCannotOverwriteEachOther() throws Exception {
        var fund = named("funds", ALPHA).id();
        var investor = named("investors", ALPHA).id();
        String ref = reference();
        var first = postEntry(entry(ref, fund, investor, "CONTRIBUTION", "10.00", "2026-01-01")).expect(201);
        String path = API + "/transactions/" + first.id();
        var a = entry(ref, fund, investor, "CONTRIBUTION", "12.00", "2026-01-01");
        var b = entry(ref, fund, investor, "CONTRIBUTION", "15.00", "2026-01-01");

        var replies = race(List.of(() -> request("PUT", path, ALPHA, a, first.etag()),
                () -> request("PUT", path, ALPHA, b, first.etag())));
        assertThat(replies).extracting(Reply::status).containsExactlyInAnyOrder(200, 412);
        var winner = replies.stream().filter(x -> x.status() == 200).findFirst().orElseThrow();
        assertThat(get(path, ALPHA).expect(200).body()).isEqualTo(winner.body());
        assertThat(get(path + "/history", ALPHA).expect(200).body().size()).isEqualTo(2);
    }

    private List<Reply> race(List<Callable<Reply>> calls) throws Exception {
        var ready = new CountDownLatch(calls.size());
        var start = new CountDownLatch(1);
        var futures = new ArrayList<Future<Reply>>();
        try (var pool = Executors.newFixedThreadPool(calls.size())) {
            for (var call : calls) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    if (!start.await(5, TimeUnit.SECONDS)) throw new AssertionError("Start timed out");
                    return call.call();
                }));
            }
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            var result = new ArrayList<Reply>();
            for (var future : futures) result.add(future.get(20, TimeUnit.SECONDS));
            return result;
        }
    }
}
