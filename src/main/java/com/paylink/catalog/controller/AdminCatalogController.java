package com.paylink.catalog.controller;

import com.paylink.catalog.api.BillerRequest;
import com.paylink.catalog.api.BillerResponse;
import com.paylink.catalog.api.ServiceRequest;
import com.paylink.catalog.api.ServiceResponse;
import com.paylink.catalog.service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/catalog")
public class AdminCatalogController {

    private final CatalogService catalogService;

    public AdminCatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @PostMapping("/billers")
    @ResponseStatus(HttpStatus.CREATED)
    public BillerResponse createBiller(
            @Valid @RequestBody BillerRequest request,
            @RequestHeader("X-Actor-Id") String adminId,
            @RequestHeader(value = "X-Audit-Reason", defaultValue = "Admin created biller") String reason) {
        return catalogService.createBiller(request, adminId, reason);
    }

    @PostMapping("/billers/{billerId}/services")
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceResponse addService(
            @PathVariable UUID billerId,
            @Valid @RequestBody ServiceRequest request,
            @RequestHeader("X-Actor-Id") String adminId,
            @RequestHeader(value = "X-Audit-Reason", defaultValue = "Admin added service") String reason) {
        return catalogService.addService(billerId, request, adminId, reason);
    }

    @PatchMapping("/billers/{billerId}/status")
    public BillerResponse toggleBiller(
            @PathVariable UUID billerId,
            @RequestParam boolean active,
            @RequestHeader("X-Actor-Id") String adminId,
            @RequestHeader("X-Audit-Reason") String reason) {
        return catalogService.setBillerActive(billerId, active, adminId, reason);
    }

    @PatchMapping("/services/{serviceId}/status")
    public ServiceResponse toggleService(
            @PathVariable UUID serviceId,
            @RequestParam boolean active,
            @RequestHeader("X-Actor-Id") String adminId,
            @RequestHeader("X-Audit-Reason") String reason) {
        return catalogService.setServiceActive(serviceId, active, adminId, reason);
    }
}
