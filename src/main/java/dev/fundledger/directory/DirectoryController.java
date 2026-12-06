package dev.fundledger.directory;

import dev.fundledger.api.HttpContract;
import dev.fundledger.api.NameRequest;
import dev.fundledger.api.Preconditions;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

/** Funds and investors expose the same directory operations and version contract. */
@HttpContract.Authenticated
@HttpContract.Validated
public abstract class DirectoryController {
    private final DirectoryService service;
    private final DirectoryKind kind;
    private final String path;

    protected DirectoryController(DirectoryService service, DirectoryKind kind, String path) {
        this.service = service;
        this.kind = kind;
        this.path = path;
    }

    @PostMapping
    @ApiResponse(responseCode = "201", description = "Created", useReturnTypeSchema = true,
            headers = {@Header(name = "Location", description = "URI of created resource"), @Header(name = "ETag", description = "Quoted version")})
    @Operation(summary = "Create a resource")
    public ResponseEntity<NamedResource> create(@Parameter(hidden = true) @RequestAttribute long clientId,
                                                 @Valid @RequestBody NameRequest body) {
        var item = service.create(kind, clientId, body.name());
        return ResponseEntity.created(URI.create(path + "/" + item.id()))
                .eTag(Preconditions.etag(item.version())).body(item);
    }

    @HttpContract.Ok
    @GetMapping
    @Operation(summary = "List resources ordered by name and ID")
    public List<NamedResource> list(@Parameter(hidden = true) @RequestAttribute long clientId,
                                    @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit,
                                    @RequestParam(defaultValue = "0") @Min(0) int offset) {
        return service.list(kind, clientId, limit, offset);
    }

    @HttpContract.RequiresResource
    @HttpContract.VersionedResource
    @GetMapping("/{id}")
    public ResponseEntity<NamedResource> get(@Parameter(hidden = true) @RequestAttribute long clientId,
                                              @PathVariable UUID id) {
        var item = service.find(kind, clientId, id);
        return ResponseEntity.ok().eTag(Preconditions.etag(item.version())).body(item);
    }

    @HttpContract.RequiresResource
    @HttpContract.ConditionalWrite
    @HttpContract.VersionedResource
    @PutMapping("/{id}")
    public ResponseEntity<NamedResource> rename(@Parameter(hidden = true) @RequestAttribute long clientId,
                                                @PathVariable UUID id, @Valid @RequestBody NameRequest body,
                                                @Parameter(required = true, example = "\"1\"")
                                                @RequestHeader(value = "If-Match", required = false) String ifMatch) {
        var item = service.rename(kind, clientId, id, body.name(), Preconditions.version(ifMatch));
        return ResponseEntity.ok().eTag(Preconditions.etag(item.version())).body(item);
    }

    @HttpContract.RequiresResource
    @HttpContract.ConditionalWrite
    @HttpContract.CanConflict
    @DeleteMapping("/{id}")
    @ApiResponse(responseCode = "204", description = "Deleted")
    @Operation(summary = "Delete a resource with no ledger history")
    public ResponseEntity<Void> delete(@Parameter(hidden = true) @RequestAttribute long clientId, @PathVariable UUID id,
                                       @Parameter(required = true, example = "\"1\"")
                                       @RequestHeader(value = "If-Match", required = false) String ifMatch) {
        service.delete(kind, clientId, id, Preconditions.version(ifMatch));
        return ResponseEntity.noContent().build();
    }
}
