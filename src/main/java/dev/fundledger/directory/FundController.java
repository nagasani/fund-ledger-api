package dev.fundledger.directory;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(FundController.PATH)
@Tag(name = "Funds")
public class FundController extends DirectoryController {
    static final String PATH = "/api/v1/funds";

    public FundController(DirectoryService service) {
        super(service, DirectoryKind.FUND, PATH);
    }
}
