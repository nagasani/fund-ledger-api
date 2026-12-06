package dev.fundledger.ledger;

import dev.fundledger.api.HttpContract;
import dev.fundledger.api.Preconditions;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@HttpContract.Authenticated
@HttpContract.Validated
@RequestMapping(TransactionController.PATH)
@Tag(name = "Transactions")
public class TransactionController {
    static final String PATH = "/api/v1/transactions";
    private final LedgerService service;
    private final LedgerStore store;

    public TransactionController(LedgerService service, LedgerStore store) {
        this.service = service;
        this.store = store;
    }

    @HttpContract.RequiresResource
    @HttpContract.CanConflict
    @PostMapping
    @ApiResponse(responseCode = "201", description = "New posting", useReturnTypeSchema = true,
            headers = {@Header(name = "Location", description = "Transaction URI"), @Header(name = "ETag", description = "Quoted version")})
    @ApiResponse(responseCode = "200", description = "Original receipt replayed", useReturnTypeSchema = true)
    @Operation(summary = "Post a transaction or replay the original receipt for the same reference")
    public ResponseEntity<LedgerTransaction> post(@Parameter(hidden = true) @RequestAttribute long clientId,
                                                   @Valid @RequestBody TransactionInput input) {
        var result = service.post(clientId, input);
        var item = result.transaction();
        var status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).location(URI.create(PATH + "/" + item.id()))
                .eTag(Preconditions.etag(item.version())).body(item);
    }

    @HttpContract.Ok
    @GetMapping
    @Operation(summary = "Filter active transactions, newest transaction date first")
    public List<LedgerTransaction> list(@Parameter(hidden = true) @RequestAttribute long clientId,
                                        @RequestParam(required = false) UUID fundId,
                                        @RequestParam(required = false) UUID investorId,
                                        @RequestParam(required = false) LocalDate from,
                                        @RequestParam(required = false) LocalDate to,
                                        @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit,
                                        @RequestParam(defaultValue = "0") @Min(0) int offset) {
        return store.list(clientId, new LedgerFilter(fundId, investorId, from, to), limit, offset);
    }

    @HttpContract.RequiresResource
    @HttpContract.VersionedResource
    @GetMapping("/{id}")
    public ResponseEntity<LedgerTransaction> get(@Parameter(hidden = true) @RequestAttribute long clientId,
                                                 @PathVariable UUID id) {
        var item = store.current(clientId, id);
        return ResponseEntity.ok().eTag(Preconditions.etag(item.version())).body(item);
    }

    @HttpContract.RequiresResource
    @HttpContract.Ok
    @GetMapping("/{id}/history")
    @Operation(summary = "Read immutable revisions including corrections and voids, oldest first")
    public List<LedgerTransaction> history(@Parameter(hidden = true) @RequestAttribute long clientId,
                                           @PathVariable UUID id,
                                           @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit,
                                           @RequestParam(defaultValue = "0") @Min(0) int offset) {
        return store.history(clientId, id, limit, offset);
    }

    @HttpContract.RequiresResource
    @HttpContract.ConditionalWrite
    @HttpContract.CanConflict
    @HttpContract.VersionedResource
    @PutMapping("/{id}")
    @Operation(summary = "Correct a transaction and retain the superseded revision")
    public ResponseEntity<LedgerTransaction> amend(@Parameter(hidden = true) @RequestAttribute long clientId,
                                                    @PathVariable UUID id, @Valid @RequestBody TransactionInput input,
                                                    @Parameter(required = true, example = "\"1\"")
                                                    @RequestHeader(value = "If-Match", required = false) String ifMatch) {
        var item = service.amend(clientId, id, Preconditions.version(ifMatch), input);
        return ResponseEntity.ok().eTag(Preconditions.etag(item.version())).body(item);
    }

    @HttpContract.RequiresResource
    @HttpContract.ConditionalWrite
    @DeleteMapping("/{id}")
    @ApiResponse(responseCode = "204", description = "Voided")
    @Operation(summary = "Void a transaction and withdraw it from current reports")
    public ResponseEntity<Void> voidEntry(@Parameter(hidden = true) @RequestAttribute long clientId, @PathVariable UUID id,
                                          @Parameter(required = true, example = "\"1\"")
                                          @RequestHeader(value = "If-Match", required = false) String ifMatch) {
        service.voidEntry(clientId, id, Preconditions.version(ifMatch));
        return ResponseEntity.noContent().build();
    }
}
