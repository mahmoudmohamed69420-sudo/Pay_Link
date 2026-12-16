package com.paylink.catalog.api;

import com.paylink.catalog.service.CatalogService;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/billers")
public class AdminBillerController {

    private final CatalogService catalogService;

    public AdminBillerController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BillerResponse createBiller(@Valid @RequestBody BillerRequest request) {
        return catalogService.createBiller(request);
    }

    @PutMapping("/{billerId}")
    public BillerResponse updateBiller(
            @PathVariable UUID billerId,
            @Valid @RequestBody BillerRequest request) {
        return catalogService.updateBiller(billerId, request);
    }

    @PostMapping("/{billerId}/services")
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceResponse addService(
            @PathVariable UUID billerId,
            @Valid @RequestBody ServiceRequest request) {
        return catalogService.addService(billerId, request);
    }
}
