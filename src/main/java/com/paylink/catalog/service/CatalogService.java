package com.paylink.catalog.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.catalog.api.*;
import com.paylink.catalog.domain.Biller;
import com.paylink.catalog.domain.BillerServiceEntity;
import com.paylink.catalog.repository.BillerRepository;
import com.paylink.catalog.repository.BillerServiceRepository;
import com.paylink.shared.ports.AuditPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class CatalogService {

    private final BillerRepository billerRepository;
    private final BillerServiceRepository serviceRepository;
    private final AuditPort auditPort;
    private final ObjectMapper objectMapper;

    public CatalogService(
            BillerRepository billerRepository,
            BillerServiceRepository serviceRepository,
            AuditPort auditPort,
            ObjectMapper objectMapper) {
        this.billerRepository = billerRepository;
        this.serviceRepository = serviceRepository;
        this.auditPort = auditPort;
        this.objectMapper = objectMapper;
    }

    // US-07: Customer listing of active billers and active services
    @Transactional(readOnly = true)
    public List<BillerResponse> getActiveBillers() {
        return billerRepository.findByActiveTrue().stream()
            .map(this::toBillerResponseActiveOnly)
            .toList();
    }

    // US-06: Admin create biller
    @Transactional
    public BillerResponse createBiller(BillerRequest request, String adminId, String reason) {
        if (billerRepository.existsByCode(request.code())) {
            throw new IllegalArgumentException("Biller code already exists: " + request.code());
        }

        Biller biller = new Biller();
        biller.setId(UUID.randomUUID());
        biller.setCode(request.code());
        biller.setName(request.name());
        biller.setCategory(request.category());
        biller.setActive(true);
        biller.setUpdatedAt(Instant.now());

        Biller saved = billerRepository.save(biller);

        auditPort.record(new AuditPort.AuditCommand(
            adminId, "ADMIN", "CREATE_BILLER", "BILLER", saved.getId().toString(),
            null, "{\"code\":\"" + saved.getCode() + "\"}", reason
        ));

        return toBillerResponseAll(saved);
    }

    // US-06: Admin add service to biller
    @Transactional
    public ServiceResponse addService(UUID billerId, ServiceRequest request, String adminId, String reason) {
        Biller biller = billerRepository.findById(billerId)
            .orElseThrow(() -> new IllegalArgumentException("Biller not found: " + billerId));

        BillerServiceEntity entity = new BillerServiceEntity();
        entity.setId(UUID.randomUUID());
        entity.setBiller(biller);
        entity.setServiceCode(request.serviceCode());
        entity.setName(request.name());
        entity.setSupportsLiveInquiry(request.supportsLiveInquiry());
        entity.setActive(true);
        entity.setMinAmount(request.minAmount());
        entity.setMaxAmount(request.maxAmount());
        entity.setInputSchemaJson(serializeFields(request.inputFields()));
        entity.setUpdatedAt(Instant.now());

        BillerServiceEntity saved = serviceRepository.save(entity);

        auditPort.record(new AuditPort.AuditCommand(
            adminId, "ADMIN", "CREATE_BILLER_SERVICE", "BILLER_SERVICE", saved.getId().toString(),
            null, "{\"serviceCode\":\"" + saved.getServiceCode() + "\"}", reason
        ));

        return toServiceResponse(saved);
    }

    // US-06: Admin enable/disable biller
    @Transactional
    public BillerResponse setBillerActive(UUID billerId, boolean active, String adminId, String reason) {
        Biller biller = billerRepository.findById(billerId)
            .orElseThrow(() -> new IllegalArgumentException("Biller not found: " + billerId));

        boolean prev = biller.isActive();
        biller.setActive(active);
        biller.setUpdatedAt(Instant.now());
        Biller saved = billerRepository.save(biller);

        auditPort.record(new AuditPort.AuditCommand(
            adminId, "ADMIN", "TOGGLE_BILLER_STATUS", "BILLER", billerId.toString(),
            "{\"active\":" + prev + "}", "{\"active\":" + active + "}", reason
        ));

        return toBillerResponseAll(saved);
    }

    // US-06: Admin enable/disable specific service
    @Transactional
    public ServiceResponse setServiceActive(UUID serviceId, boolean active, String adminId, String reason) {
        BillerServiceEntity service = serviceRepository.findById(serviceId)
            .orElseThrow(() -> new IllegalArgumentException("Service not found: " + serviceId));

        boolean prev = service.isActive();
        service.setActive(active);
        service.setUpdatedAt(Instant.now());
        BillerServiceEntity saved = serviceRepository.save(service);

        auditPort.record(new AuditPort.AuditCommand(
            adminId, "ADMIN", "TOGGLE_SERVICE_STATUS", "BILLER_SERVICE", serviceId.toString(),
            "{\"active\":" + prev + "}", "{\"active\":" + active + "}", reason
        ));

        return toServiceResponse(saved);
    }

    private BillerResponse toBillerResponseActiveOnly(Biller b) {
        List<ServiceResponse> activeServices = b.getServices().stream()
            .filter(BillerServiceEntity::isActive)
            .map(this::toServiceResponse)
            .toList();
        return new BillerResponse(b.getId(), b.getCode(), b.getName(), b.getCategory(), b.isActive(), activeServices);
    }

    private BillerResponse toBillerResponseAll(Biller b) {
        List<ServiceResponse> services = b.getServices().stream()
            .map(this::toServiceResponse)
            .toList();
        return new BillerResponse(b.getId(), b.getCode(), b.getName(), b.getCategory(), b.isActive(), services);
    }

    private ServiceResponse toServiceResponse(BillerServiceEntity s) {
        return new ServiceResponse(
            s.getId(),
            s.getServiceCode(),
            s.getName(),
            s.isSupportsLiveInquiry(),
            s.isActive(),
            s.getMinAmount(),
            s.getMaxAmount(),
            deserializeFields(s.getInputSchemaJson())
        );
    }

    private String serializeFields(List<InputFieldDto> fields) {
        try {
            return objectMapper.writeValueAsString(fields == null ? Collections.emptyList() : fields);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid input fields schema", e);
        }
    }

    private List<InputFieldDto> deserializeFields(String json) {
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}
