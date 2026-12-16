package com.paylink.catalog;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.paylink.catalog.api.*;
import com.paylink.catalog.domain.BillerEntity;
import com.paylink.catalog.domain.BillerServiceEntity;
import com.paylink.catalog.repository.BillerRepository;
import com.paylink.catalog.service.CatalogService;
import com.paylink.shared.contract.BillInquiryCommand;
import com.paylink.shared.contract.BillInquiryResult;
import com.paylink.shared.contract.IntegrationType;
import com.paylink.shared.contract.ServiceCategory;
import com.paylink.shared.port.BillerPort;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CatalogServiceTest {

    @Mock
    private BillerRepository billerRepository;

    @Mock
    private BillerPort electroCoPort;

    private CatalogService catalogService;

    private BillerEntity electroCo;
    private BillerServiceEntity electricityService;
    private UUID billerId;
    private UUID serviceId;

    @BeforeEach
    void setUp() throws Exception {
        catalogService = new CatalogService(billerRepository, List.of(electroCoPort));

        billerId = UUID.randomUUID();
        serviceId = UUID.randomUUID();

        electroCo = new BillerEntity();
        setPrivateId(electroCo, billerId);
        electroCo.setName("ElectroCo");
        electroCo.setCode("ELECTRO_CO");
        electroCo.setIntegrationType(IntegrationType.REST_JSON);
        electroCo.setActive(true);

        electricityService = new BillerServiceEntity();
        setPrivateId(electricityService, serviceId);
        electricityService.setBiller(electroCo);
        electricityService.setName("Electricity Bill");
        electricityService.setCategory(ServiceCategory.ELECTRICITY);
        electricityService.setMinAmount(new BigDecimal("5.00"));
        electricityService.setMaxAmount(new BigDecimal("10000.00"));
        electricityService.setActive(true);
        electricityService.setInputFieldDtos(
                List.of(new InputFieldDto("meter_number", "STRING", true)));

        electroCo.getServices().add(electricityService);
    }

    // US-06: Admin creates and updates a biller
    @Test
    void shouldCreateAndUpdateBiller() {
        when(billerRepository.save(any(BillerEntity.class))).thenAnswer(inv -> inv.getArgument(0));

        BillerRequest createReq = new BillerRequest("AquaCo", "AQUA_CO", IntegrationType.SOAP_XML, true);
        BillerResponse created = catalogService.createBiller(createReq);

        assertEquals("AquaCo", created.name());
        assertEquals("AQUA_CO", created.code());
        assertTrue(created.active());

        when(billerRepository.findById(billerId)).thenReturn(Optional.of(electroCo));
        BillerRequest disableReq = new BillerRequest("ElectroCo", "ELECTRO_CO", IntegrationType.REST_JSON, false);
        BillerResponse updated = catalogService.updateBiller(billerId, disableReq);

        assertFalse(updated.active());
    }

    // US-06: Admin adds a service under a biller
    @Test
    void shouldAddServiceToBiller() {
        when(billerRepository.findById(billerId)).thenReturn(Optional.of(electroCo));
        when(billerRepository.save(any(BillerEntity.class))).thenReturn(electroCo);

        ServiceRequest serviceReq = new ServiceRequest(
                "Prepaid Meter",
                ServiceCategory.ELECTRICITY,
                new BigDecimal("10.00"),
                new BigDecimal("5000.00"),
                true,
                List.of(new InputFieldDto("meter_number", "STRING", true)));

        ServiceResponse response = catalogService.addService(billerId, serviceReq);

        assertEquals("Prepaid Meter", response.name());
        assertEquals(ServiceCategory.ELECTRICITY, response.category());
        assertEquals(2, electroCo.getServices().size());
    }

    // US-07: Customer lists only active billers and active services
    @Test
    void shouldReturnOnlyActiveBillersAndServices() {
        BillerServiceEntity disabledService = new BillerServiceEntity();
        disabledService.setName("Legacy Tariff");
        disabledService.setCategory(ServiceCategory.ELECTRICITY);
        disabledService.setMinAmount(new BigDecimal("5.00"));
        disabledService.setMaxAmount(new BigDecimal("100.00"));
        disabledService.setActive(false);
        electroCo.getServices().add(disabledService);

        when(billerRepository.findByActiveTrue()).thenReturn(List.of(electroCo));

        List<BillerResponse> catalog = catalogService.getActiveCatalog();

        assertEquals(1, catalog.size());
        assertEquals("ElectroCo", catalog.get(0).name());
        assertEquals(1, catalog.get(0).services().size());
        assertEquals("meter_number", catalog.get(0).services().get(0).inputFields().get(0).fieldName());
    }

    // US-08: Pre-payment bill inquiry calls BillerPort and computes total
    @Test
    void shouldCalculateBillInquiryBreakdown() {
        when(billerRepository.findByServiceId(serviceId)).thenReturn(Optional.of(electroCo));
        when(electroCoPort.billerCode()).thenReturn("ELECTRO_CO");
        when(electroCoPort.inquire(any(BillInquiryCommand.class)))
                .thenReturn(new BillInquiryResult(true, new BigDecimal("350.00"), "REF-101", null));

        BillInquiryRequest request = new BillInquiryRequest(serviceId, Map.of("meter_number", "12345678"));
        BillInquiryResponse response = catalogService.inquireBill(request);

        assertEquals(serviceId, response.serviceId());
        assertEquals(0, new BigDecimal("350.0000").compareTo(response.billAmount()));
        assertEquals(0, new BigDecimal("2.5000").compareTo(response.serviceFee()));
        assertEquals(0, new BigDecimal("352.5000").compareTo(response.totalAmount()));
        assertNotNull(response.inquiryId());
        assertNotNull(response.expiresAt());
    }

    // US-08: Biller returns found = false (invalid meter number)
    @Test
    void shouldThrowWhenBillIsNotFoundAtBiller() {
        when(billerRepository.findByServiceId(serviceId)).thenReturn(Optional.of(electroCo));
        when(electroCoPort.billerCode()).thenReturn("ELECTRO_CO");
        when(electroCoPort.inquire(any(BillInquiryCommand.class)))
                .thenReturn(new BillInquiryResult(false, BigDecimal.ZERO, null, "Invalid meter number"));

        BillInquiryRequest request = new BillInquiryRequest(serviceId, Map.of("meter_number", "000000"));

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class, () -> catalogService.inquireBill(request));
        assertEquals("Invalid meter number", ex.getMessage());
    }

    // US-06 & US-08: Disabled biller rejects inquiry
    @Test
    void shouldRejectInquiryWhenBillerIsDisabled() {
        electroCo.setActive(false);
        when(billerRepository.findByServiceId(serviceId)).thenReturn(Optional.of(electroCo));

        BillInquiryRequest request = new BillInquiryRequest(serviceId, Map.of("meter_number", "12345678"));

        assertThrows(IllegalStateException.class, () -> catalogService.inquireBill(request));
    }

    private void setPrivateId(Object target, UUID id) throws Exception {
        Field idField = target.getClass().getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(target, id);
    }
}
