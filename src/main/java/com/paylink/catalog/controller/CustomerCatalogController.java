package com.paylink.catalog.controller;

import com.paylink.catalog.api.BillInquiryRequest;
import com.paylink.catalog.api.BillInquiryResponse;
import com.paylink.catalog.api.BillerResponse;
import com.paylink.catalog.service.BillInquiryService;
import com.paylink.catalog.service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/catalog")
public class CustomerCatalogController {

    private final CatalogService catalogService;
    private final BillInquiryService billInquiryService;

    public CustomerCatalogController(
            CatalogService catalogService,
            BillInquiryService billInquiryService) {
        this.catalogService = catalogService;
        this.billInquiryService = billInquiryService;
    }

    // US-07: Browse active billers & required input schemas
    @GetMapping("/billers")
    public List<BillerResponse> listActiveBillers() {
        return catalogService.getActiveBillers();
    }

    // US-08: Pre-payment bill inquiry & fee breakdown
    @PostMapping("/inquiries")
    public BillInquiryResponse inquireBill(@Valid @RequestBody BillInquiryRequest request) {
        return billInquiryService.inquire(request);
    }
}
