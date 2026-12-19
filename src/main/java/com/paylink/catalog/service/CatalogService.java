package com.paylink.catalog.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paylink.catalog.api.*;
import com.paylink.catalog.domain.BillerEntity;
import com.paylink.catalog.domain.BillerServiceEntity;
import com.paylink.catalog.repository.BillerRepository;
import com.paylink.shared.contract.BillInquiryCommand;
import com.paylink.shared.contract.BillInquiryResult;
import com.paylink.shared.error.UnauthorizedException;
import com.paylink.shared.port.BillerPort;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class CatalogService {

  private final BillerRepository billerRepository;
  private final List<BillerPort> billerPorts;

  @Autowired(required = false)
  private JdbcTemplate jdbcTemplate;

  @Autowired(required = false)
  private ObjectMapper objectMapper;

  @Autowired
  public CatalogService(
      BillerRepository billerRepository,
      @Autowired(required = false) List<BillerPort> billerPorts) {
    this.billerRepository = billerRepository;
    this.billerPorts = billerPorts != null ? billerPorts : Collections.emptyList();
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
    BillerEntity biller =
        billerRepository
            .findById(billerId)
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
    BillerEntity biller =
        billerRepository
            .findById(billerId)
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

  // US-08: Pre-payment bill inquiry using BillerPort
  @Transactional
  public BillInquiryResponse inquireBill(BillInquiryRequest request) {
    BillerEntity biller =
        billerRepository
            .findByServiceId(request.serviceId())
            .orElseThrow(
                () -> new IllegalArgumentException("Service not found: " + request.serviceId()));

    BillerServiceEntity service =
        biller.getServices().stream()
            .filter(s -> s.getId().equals(request.serviceId()))
            .findFirst()
            .orElseThrow();

    if (!biller.isActive() || !service.isActive()) {
      throw new IllegalStateException("Biller or service is currently unavailable");
    }

    // Find the matching BillerPort adapter by billerCode()
    BillerPort adapter =
        billerPorts.stream()
            .filter(port -> port.billerCode().equalsIgnoreCase(biller.getCode()))
            .findFirst()
            .orElseThrow(
                () ->
                    new IllegalStateException(
                        "No biller adapter configured for: " + biller.getCode()));

    BillInquiryResult inquiryResult =
        adapter.inquire(new BillInquiryCommand(biller.getCode(), request.inputFields()));

    if (!inquiryResult.found()) {
      throw new IllegalArgumentException(
          inquiryResult.errorMessage() != null ? inquiryResult.errorMessage() : "Bill not found");
    }

    BigDecimal billAmount = inquiryResult.amountDue().setScale(4, RoundingMode.HALF_UP);
    // Default 2.50 EGP fee; will connect PricingPort once Branch 2 merges
    BigDecimal serviceFee = new BigDecimal("2.5000").setScale(4, RoundingMode.HALF_UP);
    BigDecimal totalAmount = billAmount.add(serviceFee);
    UUID inquiryId = UUID.randomUUID();
    Instant expiresAt = Instant.now().plus(15, ChronoUnit.MINUTES);

    persistInquiry(
        inquiryId, service.getId(), request, billAmount, serviceFee, totalAmount, expiresAt);

    return new BillInquiryResponse(
        inquiryId, service.getId(), billAmount, serviceFee, totalAmount, false, expiresAt);
  }

  private void persistInquiry(
      UUID inquiryId,
      UUID serviceId,
      BillInquiryRequest request,
      BigDecimal billAmount,
      BigDecimal serviceFee,
      BigDecimal totalAmount,
      Instant expiresAt) {
    if (jdbcTemplate == null || objectMapper == null) {
      return;
    }
    UUID userId = resolveUserId();
    String payload;
    try {
      payload = objectMapper.writeValueAsString(request.inputFields());
    } catch (JsonProcessingException e) {
      throw new IllegalStateException("Could not serialize inquiry input", e);
    }
    jdbcTemplate.update(
        """
        INSERT INTO bill_inquiries
          (inquiry_id, user_id, service_id, input_payload, bill_amount, fee_amount, total_amount, expires_at)
        VALUES (?, ?, ?, CAST(? AS jsonb), ?, ?, ?, ?)
        """,
        inquiryId,
        userId,
        serviceId,
        payload,
        billAmount,
        serviceFee,
        totalAmount,
        Timestamp.from(expiresAt));
  }

  private UUID resolveUserId() {
    RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
    if (attrs instanceof ServletRequestAttributes servletAttrs) {
      String header = servletAttrs.getRequest().getHeader("X-User-Id");
      if (header != null && !header.isBlank()) {
        try {
          return UUID.fromString(header.trim());
        } catch (IllegalArgumentException e) {
          throw new UnauthorizedException("UNAUTHENTICATED", "Invalid X-User-Id header");
        }
      }
    }
    throw new UnauthorizedException("UNAUTHENTICATED", "Missing X-User-Id header");
  }

  private BillerResponse toBillerResponse(BillerEntity biller, boolean onlyActiveServices) {
    List<ServiceResponse> services =
        biller.getServices().stream()
            .filter(s -> !onlyActiveServices || s.isActive())
            .map(this::toServiceResponse)
            .toList();

    return new BillerResponse(
        biller.getId(),
        biller.getName(),
        biller.getCode(),
        biller.getIntegrationType(),
        biller.isActive(),
        services);
  }

  private ServiceResponse toServiceResponse(BillerServiceEntity s) {
    return new ServiceResponse(
        s.getId(),
        s.getName(),
        s.getCategory(),
        s.getMinAmount(),
        s.getMaxAmount(),
        s.isActive(),
        s.getInputFieldDtos());
  }
}
