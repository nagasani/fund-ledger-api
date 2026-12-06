package dev.fundledger.directory;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(InvestorController.PATH)
@Tag(name = "Investors")
public class InvestorController extends DirectoryController {
    static final String PATH = "/api/v1/investors";

    public InvestorController(DirectoryService service) {
        super(service, DirectoryKind.INVESTOR, PATH);
    }
}
