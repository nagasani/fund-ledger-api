package dev.fundledger.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping(ClientController.PATH)
@Tag(name = "Clients")
public class ClientController {
    static final String PATH = "/api/v1/clients";
    private final ClientRegistry registry;

    public ClientController(ClientRegistry registry) {
        this.registry = registry;
    }

    @HttpContract.Validated
    @PostMapping
    @SecurityRequirements
    @Operation(summary = "Register a client and issue its API key once")
    @ApiResponse(responseCode = "201", description = "Created with newly issued key", useReturnTypeSchema = true)
    public ResponseEntity<ClientRegistry.Registration> register(@Valid @RequestBody NameRequest input) {
        var registration = registry.register(input.name());
        return ResponseEntity.created(URI.create(PATH + "/me")).body(registration);
    }

    @HttpContract.Authenticated
    @HttpContract.Ok
    @GetMapping("/me")
    @Operation(summary = "Read the client associated with the supplied key")
    public ClientRegistry.Client me(@Parameter(hidden = true) @RequestAttribute ClientRegistry.Client client) {
        return client;
    }
}
