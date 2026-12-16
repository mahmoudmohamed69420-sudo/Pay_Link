package com.paylink.catalog.domain;

import com.paylink.catalog.api.InputFieldDto;
import com.paylink.shared.contract.ServiceCategory;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "biller_services")
public class BillerServiceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "biller_id", nullable = false)
    private BillerEntity biller;

    @Column(nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ServiceCategory category;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal minAmount;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal maxAmount;

    @Column(nullable = false)
    private boolean active = true;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "service_input_fields", joinColumns = @JoinColumn(name = "service_id"))
    private List<InputFieldEmbeddable> inputFields = new ArrayList<>();

    public UUID getId() { return id; }
    public BillerEntity getBiller() { return biller; }
    public void setBiller(BillerEntity biller) { this.biller = biller; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public ServiceCategory getCategory() { return category; }
    public void setCategory(ServiceCategory category) { this.category = category; }
    public BigDecimal getMinAmount() { return minAmount; }
    public void setMinAmount(BigDecimal minAmount) { this.minAmount = minAmount; }
    public BigDecimal getMaxAmount() { return maxAmount; }
    public void setMaxAmount(BigDecimal maxAmount) { this.maxAmount = maxAmount; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public List<InputFieldDto> getInputFieldDtos() {
        return inputFields.stream()
                .map(f -> new InputFieldDto(f.getFieldName(), f.getDataType(), f.isRequired()))
                .toList();
    }

    public void setInputFieldDtos(List<InputFieldDto> dtos) {
        this.inputFields.clear();
        for (InputFieldDto dto : dtos) {
            this.inputFields.add(new InputFieldEmbeddable(dto.fieldName(), dto.dataType(), dto.required()));
        }
    }

    @Embeddable
    public static class InputFieldEmbeddable {
        private String fieldName;
        private String dataType;
        private boolean required;

        public InputFieldEmbeddable() {}
        public InputFieldEmbeddable(String fieldName, String dataType, boolean required) {
            this.fieldName = fieldName;
            this.dataType = dataType;
            this.required = required;
        }

        public String getFieldName() { return fieldName; }
        public String getDataType() { return dataType; }
        public boolean isRequired() { return required; }
    }
}
