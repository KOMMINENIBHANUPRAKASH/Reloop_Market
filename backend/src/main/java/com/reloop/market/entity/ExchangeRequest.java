package com.reloop.market.entity;

import com.reloop.market.entity.enums.ExchangeRequestStatus;
import com.reloop.market.entity.enums.PendingActorRole;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "exchange_requests")
public class ExchangeRequest extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "listing_id", nullable = false, foreignKey = @ForeignKey(name = "fk_requests_listing"))
    private MaterialListing listing;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "buyer_id", nullable = false, foreignKey = @ForeignKey(name = "fk_requests_buyer"))
    private BusinessProfile buyer;

    @Column(name = "requested_qty", nullable = false, precision = 12, scale = 3)
    private BigDecimal requestedQty;

    @Column(name = "proposed_terms", length = 1000)
    private String proposedTerms;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ExchangeRequestStatus status = ExchangeRequestStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "pending_actor_role", nullable = false, length = 20)
    private PendingActorRole pendingActorRole = PendingActorRole.SUPPLIER;

    @OneToMany(mappedBy = "request", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<ExchangeRequestHistory> history = new ArrayList<>();

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public MaterialListing getListing() {
        return listing;
    }

    public void setListing(MaterialListing listing) {
        this.listing = listing;
    }

    public BusinessProfile getBuyer() {
        return buyer;
    }

    public void setBuyer(BusinessProfile buyer) {
        this.buyer = buyer;
    }

    public BigDecimal getRequestedQty() {
        return requestedQty;
    }

    public void setRequestedQty(BigDecimal requestedQty) {
        this.requestedQty = requestedQty;
    }

    public String getProposedTerms() {
        return proposedTerms;
    }

    public void setProposedTerms(String proposedTerms) {
        this.proposedTerms = proposedTerms;
    }

    public ExchangeRequestStatus getStatus() {
        return status;
    }

    public void setStatus(ExchangeRequestStatus status) {
        this.status = status;
    }

    public PendingActorRole getPendingActorRole() {
        return pendingActorRole;
    }

    public void setPendingActorRole(PendingActorRole pendingActorRole) {
        this.pendingActorRole = pendingActorRole;
    }

    public List<ExchangeRequestHistory> getHistory() {
        return history;
    }

    public void setHistory(List<ExchangeRequestHistory> history) {
        this.history = history;
    }
}
