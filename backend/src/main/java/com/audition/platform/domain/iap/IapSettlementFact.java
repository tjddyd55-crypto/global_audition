package com.audition.platform.domain.iap;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "iap_settlement_facts")
public class IapSettlementFact {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.RANDOM)
    private UUID id;

    @Column(name = "payment_order_id", nullable = false)
    private UUID paymentOrderId;

    @Column(name = "receipt_id")
    private UUID receiptId;

    @Column(nullable = false, length = 16)
    private String channel;

    @Column(name = "charge_currency", length = 3)
    private String chargeCurrency;

    @Column(name = "charge_amount_minor")
    private Long chargeAmountMinor;

    @Column(name = "credits_issued")
    private Long creditsIssued;

    @Column(name = "credits_used", nullable = false)
    private long creditsUsed;

    @Column(name = "free_point_credits", nullable = false)
    private long freePointCredits;

    @Column(name = "store_fee_minor")
    private Long storeFeeMinor;

    @Column(name = "tax_minor")
    private Long taxMinor;

    @Column(name = "refund_minor", nullable = false)
    private long refundMinor;

    @Column(name = "net_proceeds_minor")
    private Long netProceedsMinor;

    @Column(name = "applicant_country", length = 2)
    private String applicantCountry;

    @Column(name = "store_country", length = 2)
    private String storeCountry;

    @Column(name = "agency_country", length = 2)
    private String agencyCountry;

    @Column(name = "settlement_country", length = 2)
    private String settlementCountry;

    @Column(name = "hq_share_minor")
    private Long hqShareMinor;

    @Column(name = "country_share_minor")
    private Long countryShareMinor;

    @Column(name = "contract_version_id")
    private UUID contractVersionId;

    @Column(name = "country_share_bps")
    private Integer countryShareBps;

    @Column(name = "share_terms_captured", nullable = false)
    private boolean shareTermsCaptured;

    @Column(nullable = false, length = 16)
    private String phase = "EXPECTED";

    @Column(name = "fee_source", length = 32)
    private String feeSource;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public UUID getId() {
        return id;
    }

    public void setId(UUID id) {
        this.id = id;
    }

    public UUID getPaymentOrderId() {
        return paymentOrderId;
    }

    public void setPaymentOrderId(UUID paymentOrderId) {
        this.paymentOrderId = paymentOrderId;
    }

    public UUID getReceiptId() {
        return receiptId;
    }

    public void setReceiptId(UUID receiptId) {
        this.receiptId = receiptId;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getChargeCurrency() {
        return chargeCurrency;
    }

    public void setChargeCurrency(String chargeCurrency) {
        this.chargeCurrency = chargeCurrency;
    }

    public Long getChargeAmountMinor() {
        return chargeAmountMinor;
    }

    public void setChargeAmountMinor(Long chargeAmountMinor) {
        this.chargeAmountMinor = chargeAmountMinor;
    }

    public Long getCreditsIssued() {
        return creditsIssued;
    }

    public void setCreditsIssued(Long creditsIssued) {
        this.creditsIssued = creditsIssued;
    }

    public long getCreditsUsed() {
        return creditsUsed;
    }

    public void setCreditsUsed(long creditsUsed) {
        this.creditsUsed = creditsUsed;
    }

    public long getFreePointCredits() {
        return freePointCredits;
    }

    public void setFreePointCredits(long freePointCredits) {
        this.freePointCredits = freePointCredits;
    }

    public Long getStoreFeeMinor() {
        return storeFeeMinor;
    }

    public void setStoreFeeMinor(Long storeFeeMinor) {
        this.storeFeeMinor = storeFeeMinor;
    }

    public Long getTaxMinor() {
        return taxMinor;
    }

    public void setTaxMinor(Long taxMinor) {
        this.taxMinor = taxMinor;
    }

    public long getRefundMinor() {
        return refundMinor;
    }

    public void setRefundMinor(long refundMinor) {
        this.refundMinor = refundMinor;
    }

    public Long getNetProceedsMinor() {
        return netProceedsMinor;
    }

    public void setNetProceedsMinor(Long netProceedsMinor) {
        this.netProceedsMinor = netProceedsMinor;
    }

    public String getApplicantCountry() {
        return applicantCountry;
    }

    public void setApplicantCountry(String applicantCountry) {
        this.applicantCountry = applicantCountry;
    }

    public String getStoreCountry() {
        return storeCountry;
    }

    public void setStoreCountry(String storeCountry) {
        this.storeCountry = storeCountry;
    }

    public String getAgencyCountry() {
        return agencyCountry;
    }

    public void setAgencyCountry(String agencyCountry) {
        this.agencyCountry = agencyCountry;
    }

    public String getSettlementCountry() {
        return settlementCountry;
    }

    public void setSettlementCountry(String settlementCountry) {
        this.settlementCountry = settlementCountry;
    }

    public Long getHqShareMinor() {
        return hqShareMinor;
    }

    public void setHqShareMinor(Long hqShareMinor) {
        this.hqShareMinor = hqShareMinor;
    }

    public Long getCountryShareMinor() {
        return countryShareMinor;
    }

    public void setCountryShareMinor(Long countryShareMinor) {
        this.countryShareMinor = countryShareMinor;
    }

    public UUID getContractVersionId() {
        return contractVersionId;
    }

    public void setContractVersionId(UUID contractVersionId) {
        this.contractVersionId = contractVersionId;
    }

    public Integer getCountryShareBps() {
        return countryShareBps;
    }

    public void setCountryShareBps(Integer countryShareBps) {
        this.countryShareBps = countryShareBps;
    }

    public boolean isShareTermsCaptured() {
        return shareTermsCaptured;
    }

    public void setShareTermsCaptured(boolean shareTermsCaptured) {
        this.shareTermsCaptured = shareTermsCaptured;
    }

    public String getPhase() {
        return phase;
    }

    public void setPhase(String phase) {
        this.phase = phase;
    }

    public String getFeeSource() {
        return feeSource;
    }

    public void setFeeSource(String feeSource) {
        this.feeSource = feeSource;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}