package com.reloop.market.entity;

import com.reloop.market.entity.enums.ExchangeStatus;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "exchanges",
    uniqueConstraints = @UniqueConstraint(name = "uq_exchanges_request_id", columnNames = "request_id")
)
public class Exchange extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false, foreignKey = @ForeignKey(name = "fk_exchanges_request"))
    private ExchangeRequest request;

    @Column(name = "agreed_qty", nullable = false, precision = 12, scale = 3)
    private BigDecimal agreedQty;

    @Column(name = "pickup_slot")
    private LocalDateTime pickupSlot;

    @Column(name = "pickup_notes", length = 500)
    private String pickupNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "scheduled_by_user_id", foreignKey = @ForeignKey(name = "fk_exchanges_scheduler"))
    private User scheduledByUser;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ExchangeStatus status = ExchangeStatus.RESERVED;

    @OneToOne(mappedBy = "exchange", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private HandoverProof handoverProof;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public ExchangeRequest getRequest() {
        return request;
    }

    public void setRequest(ExchangeRequest request) {
        this.request = request;
    }

    public BigDecimal getAgreedQty() {
        return agreedQty;
    }

    public void setAgreedQty(BigDecimal agreedQty) {
        this.agreedQty = agreedQty;
    }

    public LocalDateTime getPickupSlot() {
        return pickupSlot;
    }

    public void setPickupSlot(LocalDateTime pickupSlot) {
        this.pickupSlot = pickupSlot;
    }

    public String getPickupNotes() {
        return pickupNotes;
    }

    public void setPickupNotes(String pickupNotes) {
        this.pickupNotes = pickupNotes;
    }

    public User getScheduledByUser() {
        return scheduledByUser;
    }

    public void setScheduledByUser(User scheduledByUser) {
        this.scheduledByUser = scheduledByUser;
    }

    public ExchangeStatus getStatus() {
        return status;
    }

    public void setStatus(ExchangeStatus status) {
        this.status = status;
    }

    public HandoverProof getHandoverProof() {
        return handoverProof;
    }

    public void setHandoverProof(HandoverProof handoverProof) {
        this.handoverProof = handoverProof;
    }
}
