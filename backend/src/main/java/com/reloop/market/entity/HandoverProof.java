package com.reloop.market.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "handover_proofs",
    uniqueConstraints = @UniqueConstraint(name = "uq_handover_proofs_exchange_id", columnNames = "exchange_id")
)
public class HandoverProof extends BaseAuditEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exchange_id", nullable = false, foreignKey = @ForeignKey(name = "fk_handover_exchange"))
    private Exchange exchange;

    @Column(name = "supplier_qty", precision = 12, scale = 3)
    private BigDecimal supplierQty;

    @Column(name = "buyer_qty", precision = 12, scale = 3)
    private BigDecimal buyerQty;

    @Column(name = "supplier_confirmed_at")
    private LocalDateTime supplierConfirmedAt;

    @Column(name = "buyer_confirmed_at")
    private LocalDateTime buyerConfirmedAt;

    @Column(name = "supplier_notes", length = 500)
    private String supplierNotes;

    @Column(name = "buyer_notes", length = 500)
    private String buyerNotes;

    @Column(name = "proof_url", length = 500)
    private String proofUrl;

    @Column(name = "discrepancy_flag", nullable = false)
    private Boolean discrepancyFlag = Boolean.FALSE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verifier_id", foreignKey = @ForeignKey(name = "fk_handover_verifier"))
    private User verifier;

    @Column(name = "verified_qty", precision = 12, scale = 3)
    private BigDecimal verifiedQty;

    @Column(name = "resolution_notes", length = 1000)
    private String resolutionNotes;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Exchange getExchange() {
        return exchange;
    }

    public void setExchange(Exchange exchange) {
        this.exchange = exchange;
    }

    public BigDecimal getSupplierQty() {
        return supplierQty;
    }

    public void setSupplierQty(BigDecimal supplierQty) {
        this.supplierQty = supplierQty;
    }

    public BigDecimal getBuyerQty() {
        return buyerQty;
    }

    public void setBuyerQty(BigDecimal buyerQty) {
        this.buyerQty = buyerQty;
    }

    public LocalDateTime getSupplierConfirmedAt() {
        return supplierConfirmedAt;
    }

    public void setSupplierConfirmedAt(LocalDateTime supplierConfirmedAt) {
        this.supplierConfirmedAt = supplierConfirmedAt;
    }

    public LocalDateTime getBuyerConfirmedAt() {
        return buyerConfirmedAt;
    }

    public void setBuyerConfirmedAt(LocalDateTime buyerConfirmedAt) {
        this.buyerConfirmedAt = buyerConfirmedAt;
    }

    public String getSupplierNotes() {
        return supplierNotes;
    }

    public void setSupplierNotes(String supplierNotes) {
        this.supplierNotes = supplierNotes;
    }

    public String getBuyerNotes() {
        return buyerNotes;
    }

    public void setBuyerNotes(String buyerNotes) {
        this.buyerNotes = buyerNotes;
    }

    public String getProofUrl() {
        return proofUrl;
    }

    public void setProofUrl(String proofUrl) {
        this.proofUrl = proofUrl;
    }

    public Boolean getDiscrepancyFlag() {
        return discrepancyFlag;
    }

    public void setDiscrepancyFlag(Boolean discrepancyFlag) {
        this.discrepancyFlag = discrepancyFlag;
    }

    public User getVerifier() {
        return verifier;
    }

    public void setVerifier(User verifier) {
        this.verifier = verifier;
    }

    public BigDecimal getVerifiedQty() {
        return verifiedQty;
    }

    public void setVerifiedQty(BigDecimal verifiedQty) {
        this.verifiedQty = verifiedQty;
    }

    public String getResolutionNotes() {
        return resolutionNotes;
    }

    public void setResolutionNotes(String resolutionNotes) {
        this.resolutionNotes = resolutionNotes;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }

    public void setConfirmedAt(LocalDateTime confirmedAt) {
        this.confirmedAt = confirmedAt;
    }
}
