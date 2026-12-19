package com.reloop.market.entity;

import com.reloop.market.entity.enums.NegotiationAction;
import com.reloop.market.entity.enums.Role;
import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "exchange_request_history")
public class ExchangeRequestHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false, foreignKey = @ForeignKey(name = "fk_req_history_request"))
    private ExchangeRequest request;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "actor_user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_req_history_actor"))
    private User actorUser;

    @Enumerated(EnumType.STRING)
    @Column(name = "actor_role", nullable = false, length = 30)
    private Role actorRole;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NegotiationAction action;

    @Column(name = "proposed_qty", nullable = false, precision = 12, scale = 3)
    private BigDecimal proposedQty;

    @Column(name = "proposed_terms", length = 1000)
    private String proposedTerms;

    @Column(length = 500)
    private String note;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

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

    public User getActorUser() {
        return actorUser;
    }

    public void setActorUser(User actorUser) {
        this.actorUser = actorUser;
    }

    public Role getActorRole() {
        return actorRole;
    }

    public void setActorRole(Role actorRole) {
        this.actorRole = actorRole;
    }

    public NegotiationAction getAction() {
        return action;
    }

    public void setAction(NegotiationAction action) {
        this.action = action;
    }

    public BigDecimal getProposedQty() {
        return proposedQty;
    }

    public void setProposedQty(BigDecimal proposedQty) {
        this.proposedQty = proposedQty;
    }

    public String getProposedTerms() {
        return proposedTerms;
    }

    public void setProposedTerms(String proposedTerms) {
        this.proposedTerms = proposedTerms;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
