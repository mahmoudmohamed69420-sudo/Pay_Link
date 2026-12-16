package com.paylink.catalog.api;

import com.paylink.catalog.service.CatalogService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class CustomerCatalogController {

    private final CatalogService catalogService;

    public CustomerCatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    /** GET /api/v1/billers returns only active billers and active services. */
    @GetMapping("/billers")
    public List<BillerResponse> getActiveBillers() {
        return catalogService.getActiveCatalog();
    }

    /** POST /api/v1/inquiries. */
    @PostMapping("/inquiries")
    public BillInquiryResponse createInquiry(@Valid @RequestBody BillInquiryRequest request) {
        return catalogService.inquireBill(request);
    }
}
