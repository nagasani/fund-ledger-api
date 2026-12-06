package dev.fundledger.ledger;

import dev.fundledger.api.HttpContract;
import dev.fundledger.directory.DirectoryKind;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@HttpContract.Authenticated
@HttpContract.Validated
@RequestMapping("/api/v1")
@Tag(name = "Reports")
public class ReportController {
    private final ReportingService reports;

    public ReportController(ReportingService reports) {
        this.reports = reports;
    }

    @HttpContract.RequiresResource
    @HttpContract.Ok
    @GetMapping("/funds/{id}/report")
    @Operation(summary = "Fund cash activity across its investors, with inclusive date bounds")
    public ActivityReport fund(@Parameter(hidden = true) @RequestAttribute long clientId, @PathVariable UUID id,
                               @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to) {
        return reports.report(DirectoryKind.FUND, clientId, id, from, to);
    }

    @HttpContract.RequiresResource
    @HttpContract.Ok
    @GetMapping("/investors/{id}/report")
    @Operation(summary = "An investor's activity across funds, using each fund's cash-flow signs")
    public ActivityReport investor(@Parameter(hidden = true) @RequestAttribute long clientId, @PathVariable UUID id,
                                   @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to) {
        return reports.report(DirectoryKind.INVESTOR, clientId, id, from, to);
    }
}
