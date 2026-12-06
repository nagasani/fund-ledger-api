package dev.fundledger;

import dev.fundledger.api.ClientKeys;
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeIn;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import io.swagger.v3.oas.annotations.servers.Server;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(ClientKeys.class)
@OpenAPIDefinition(info = @Info(title = "Fund Ledger API", version = "1.0",
        description = "Record and report client-scoped fund activity in USD. Use demo-alpha to explore the local API."),
        servers = @Server(url = "/"), security = @SecurityRequirement(name = "clientKey"))
@SecurityScheme(name = "clientKey", type = SecuritySchemeType.APIKEY,
        in = SecuritySchemeIn.HEADER, paramName = "X-API-Key")
public class FundLedgerApplication {
    public static void main(String[] args) {
        SpringApplication.run(FundLedgerApplication.class, args);
    }
}
