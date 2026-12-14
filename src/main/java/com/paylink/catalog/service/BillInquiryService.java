package com.paylink.catalog.service;

import com.paylink.catalog.api.BillInquiryRequest;
import com.paylink.catalog.api.BillInquiryResponse;
import com.paylink.catalog.domain.Biller;
import com.paylink.catalog.domain.BillerServiceEntity;
import com.paylink.catalog.repository.BillerServiceRepository;
import com.paylink.shared.ports.BillerPort;
import com.paylink.shared.ports.PricingPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;

@Service
public class BillInquiryService {

    private final BillerServiceRepository serviceRepository;
    private final BillerPort billerPort;
    private final PricingPort pricingPort;

    public BillInquiryService(
            BillerServiceRepository serviceRepository,
            BillerPort billerPort,
            PricingPort pricingPort) {
        this.serviceRepository = serviceRepository;
        this.billerPort = billerPort;
        this.pricingPort = pricingPort;
    }

    // US-08: Pre-payment bill inquiry returning due amount, service fee, and total
    @Transactional(readOnly = true)
    public BillInquiryResponse inquire(BillInquiryRequest request) {
        BillerServiceEntity service = serviceRepository.findByServiceCode(request.serviceCode())
            .orElseThrow(() -> new IllegalArgumentException("Unknown service code: " + request.serviceCode()));

        Biller biller = service.getBiller();

        if (!biller.isActive() || !service.isActive()) {
            throw new IllegalStateException("Biller or service is currently unavailable");
        }
        if (!service.isSupportsLiveInquiry()) {
            throw new UnsupportedOperationException("Live inquiry is not supported for this service");
        }

        BigDecimal dueAmount = billerPort.inquireDueAmount(biller.getCode(), request.inputs());

        PricingPort.FeeQuote quote = pricingPort.calculateFee(
            biller.getId(),
            biller.getCategory(),
            dueAmount,
            Instant.now()
        );

        return new BillInquiryResponse(
            biller.getCode(),
            service.getServiceCode(),
            quote.billAmount(),
            quote.serviceFee(),
            quote.totalAmount()
        );
    }
}
