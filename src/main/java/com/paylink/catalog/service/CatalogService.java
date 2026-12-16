package com.paylink.catalog.service;

import com.paylink.catalog.api.*;
import com.paylink.catalog.domain.BillerEntity;
import com.paylink.catalog.domain.BillerServiceEntity;
import com.paylink.catalog.repository.BillerRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CatalogService {

    private final BillerRepository billerRepository;

    public CatalogService(BillerRepository billerRepository) {
        this.billerRepository = billerRepository;
    }

    // US-06: Admin create biller
    @Transactional
    public BillerResponse createBiller(BillerRequest request) {
        BillerEntity biller = new BillerEntity();
        biller.setName(request.name());
        biller.setCode(request.code());
        biller.setIntegrationType(request.integrationType());
        biller.setActive(request.active());
        return toBillerResponse(billerRepository.save(biller), false);
    }

    // US-06: Admin update biller (including active = false to disable)
    @Transactional
    public BillerResponse updateBiller(UUID billerId, BillerRequest request) {
        BillerEntity biller = billerRepository.findById(billerId)
                .orElseThrow(() -> new IllegalArgumentException("Biller not found: " + billerId));
        biller.setName(request.name());
        biller.setCode(request.code());
        biller.setIntegrationType(request.integrationType());
        biller.setActive(request.active());
        return toBillerResponse(billerRepository.save(biller), false);
    }

    // US-06: Admin add service under a biller
    @Transactional
    public ServiceResponse addService(UUID billerId, ServiceRequest request) {
        BillerEntity biller = billerRepository.findById(billerId)
                .orElseThrow(() -> new IllegalArgumentException("Biller not found: " + billerId));

        BillerServiceEntity service = new BillerServiceEntity();
        service.setBiller(biller);
        service.setName(request.name());
        service.setCategory(request.category());
        service.setMinAmount(request.minAmount());
        service.setMaxAmount(request.maxAmount());
        service.setActive(request.active());
        service.setInputFieldDtos(request.inputFields());

        biller.getServices().add(service);
        billerRepository.save(biller);
        return toServiceResponse(service);
    }

    // US-07: Customer gets only active billers and active services
    @Transactional(readOnly = true)
    public List<BillerResponse> getActiveCatalog() {
        return billerRepository.findByActiveTrue().stream()
                .map(biller -> toBillerResponse(biller, true))
                .toList();
    }

    // US-08: Pre-payment bill inquiry
    @Transactional(readOnly = true)
    public BillInquiryResponse inquireBill(BillInquiryRequest request) {
        BillerEntity biller = billerRepository.findByServiceId(request.serviceId())
                .orElseThrow(() -> new IllegalArgumentException("Service not found: " + request.serviceId()));

        BillerServiceEntity service = biller.getServices().stream()
                .filter(s -> s.getId().equals(request.serviceId()))
                .findFirst()
                .orElseThrow();

        if (!biller.isActive() || !service.isActive()) {
            throw new IllegalStateException("Biller or service is currently unavailable");
        }

        // Note: Connect BillerPort.inquire() & PricingPort.calculateFee() here once merged from shared
        BigDecimal billAmount = new BigDecimal("350.0000").setScale(4, RoundingMode.HALF_UP);
        BigDecimal serviceFee = new BigDecimal("2.5000").setScale(4, RoundingMode.HALF_UP);
        BigDecimal totalAmount = billAmount.add(serviceFee);

        return new BillInquiryResponse(
                UUID.randomUUID(),
                service.getId(),
                billAmount,
                serviceFee,
                totalAmount,
                false,
                Instant.now().plus(15, ChronoUnit.MINUTES)
        );
    }

    private BillerResponse toBillerResponse(BillerEntity biller, boolean onlyActiveServices) {
        List<ServiceResponse> services = biller.getServices().stream()
                .filter(s -> !onlyActiveServices || s.isActive())
                .map(this::toServiceResponse)
                .toList();

        return new BillerResponse(
                biller.getId(),
                biller.getName(),
                biller.getCode(),
                biller.isActive(),
                services
        );
    }

    private ServiceResponse toServiceResponse(BillerServiceEntity s) {
        return new ServiceResponse(
                s.getId(),
                s.getName(),
                s.getCategory(),
                s.getMinAmount(),
                s.getMaxAmount(),
                s.isActive(),
                s.getInputFieldDtos()
        );
    }
}
