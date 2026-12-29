package com.memorytrust.core.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;

/**
 * BillingService handles billing, invoicing, and payment processing
 *
 * Features:
 * - Usage-based billing
 * - Invoice generation
 * - Stripe integration
 * - Payment webhook handling
 * - Subscription management
 * - Revenue recognition
 *
 * @version 1.0.0
 * @since 2024-12-29
 */
@Service
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "memorytrust.billing.enabled", havingValue = "true")
@Transactional
public class BillingService {

    public interface UsageAnalyticsService {
        UsageMetrics getMonthlyUsage(UUID tenantId, YearMonth month);
    }

    @lombok.Value
    public static class UsageMetrics {
        long totalMemoriesCreated;
        long totalApiCalls;
    }

    public interface StripeIntegration {
        void syncInvoice(Invoice invoice);
        String createSubscription(String customerId, String tier, double price);
        void updateSubscriptionTier(String subscriptionId, String tier);
        void cancelSubscription(String subscriptionId);
    }

    public interface InvoiceRepository {
        Invoice save(Invoice invoice);
        Optional<Invoice> findById(UUID id);
        Optional<Invoice> findByStripePaymentIntentId(String id);
    }

    public interface SubscriptionRepository {
        Subscription save(Subscription subscription);
        Optional<Subscription> findLatestByTenantId(UUID id);
        Optional<Subscription> findByStripeSubscriptionId(String id);
    }

    public interface RefundRepository { Refund save(Refund refund); }

    @Autowired
    private RefundRepository refundRepository;

    public interface PaymentRepository {
        Payment save(Payment payment);
        Optional<Payment> findByStripeChargeId(String id);
    }


    private static final Logger logger = LoggerFactory.getLogger(BillingService.class);

    @Autowired
    private UsageAnalyticsService usageAnalytics;

    @Autowired
    private StripeIntegration stripeIntegration;

    @Autowired
    private InvoiceRepository invoiceRepository;

    @Autowired
    private SubscriptionRepository subscriptionRepository;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private org.springframework.context.ApplicationEventPublisher eventPublisher;

    @Value("${stripe.api.key}")
    private String stripeApiKey;

    /**
     * Pricing configuration
     */
    private static final Map<String, TierPricing> TIER_PRICING = Map.of(
        "STARTER", new TierPricing(
            "STARTER",
            29.0,              // Base monthly
            10_000,            // 10K memories/month
            10,                // 10 GB storage
            1000,              // 1000 req/min rate limit
            0.003,             // $0.003 per additional memory
            0.001              // $0.001 per additional API call
        ),
        "PROFESSIONAL", new TierPricing(
            "PROFESSIONAL",
            99.0,              // Base monthly
            100_000,           // 100K memories/month
            100,               // 100 GB storage
            10_000,            // 10000 req/min rate limit
            0.001,             // $0.001 per additional memory
            0.0001             // $0.0001 per additional API call
        ),
        "ENTERPRISE", new TierPricing(
            "ENTERPRISE",
            0.0,               // Custom pricing
            Long.MAX_VALUE,    // Unlimited
            Long.MAX_VALUE,    // Unlimited
            Integer.MAX_VALUE, // Unlimited
            0.0,
            0.0
        )
    );

    /**
     * Calculate monthly invoice for tenant
     */
    public Invoice calculateMonthlyInvoice(UUID tenantId, YearMonth month) {
        logger.info("Calculating invoice for tenant {} for {}", tenantId, month);

        // Get subscription details
        Subscription subscription = subscriptionRepository.findLatestByTenantId(tenantId)
            .orElseThrow(() -> new SubscriptionNotFoundException(tenantId));

        // Get usage for the month
        UsageMetrics usage = usageAnalytics.getMonthlyUsage(tenantId, month);

        // Calculate charges
        TierPricing pricing = TIER_PRICING.get(subscription.getTier());
        InvoiceLineItems lineItems = calculateLineItems(usage, pricing);

        // Create invoice
        Invoice invoice = new Invoice(
            UUID.randomUUID(),
            tenantId,
            month,
            lineItems.getSubtotal(),
            calculateTax(lineItems.getSubtotal()),
            lineItems.getSubtotal() + calculateTax(lineItems.getSubtotal()),
            lineItems,
            "DRAFT"
        );

        return invoice;
    }

    /**
     * Generate and send monthly invoice
     */
    public Invoice generateAndSendInvoice(UUID tenantId, YearMonth month) {
        logger.info("Generating invoice for tenant {} for {}", tenantId, month);

        Invoice invoice = calculateMonthlyInvoice(tenantId, month);

        // Generate PDF
        byte[] pdfContent = generateInvoicePDF(invoice);
        invoice.setPdfContent(pdfContent);

        // Save to database
        invoice = invoiceRepository.save(invoice);

        // Send via email
        sendInvoiceEmail(tenantId, invoice);

        // Send to billing system (Stripe, QuickBooks, etc.)
        stripeIntegration.syncInvoice(invoice);

        invoice.setStatus("SENT");
        invoiceRepository.save(invoice);

        eventPublisher.publishEvent(new InvoiceGeneratedEvent(tenantId, invoice.getId(), month));

        logger.info("Invoice generated and sent for tenant {}: {}", tenantId, invoice.getId());
        return invoice;
    }

    /**
     * Process payment webhook from Stripe
     */
    public void handlePaymentWebhook(StripePaymentEvent event) {
        logger.info("Processing payment webhook: event_type={}, charge_id={}",
            event.getType(), event.getChargeId());

        switch (event.getType()) {
            case "payment_intent.succeeded":
                handlePaymentSucceeded(event);
                break;
            case "payment_intent.payment_failed":
                handlePaymentFailed(event);
                break;
            case "charge.refunded":
                handleRefund(event);
                break;
            case "subscription_updated":
                handleSubscriptionUpdate(event);
                break;
            default:
                logger.warn("Unknown payment event type: {}", event.getType());
        }
    }

    /**
     * Handle successful payment
     */
    private void handlePaymentSucceeded(StripePaymentEvent event) {
        logger.info("Payment succeeded: {}", event.getChargeId());

        // Find associated invoice
        Invoice invoice = invoiceRepository.findByStripePaymentIntentId(event.getPaymentIntentId())
            .orElseThrow(() -> new InvoiceNotFoundException(event.getPaymentIntentId()));

        // Record payment
        Payment payment = new Payment(
            UUID.randomUUID(),
            invoice.getTenantId(),
            invoice.getId(),
            event.getAmount(),
            "STRIPE",
            event.getChargeId(),
            "COMPLETED",
            LocalDateTime.now()
        );

        paymentRepository.save(payment);

        // Update invoice status
        invoice.setStatus("PAID");
        invoice.setPaidAt(LocalDateTime.now());
        invoiceRepository.save(invoice);

        // Record revenue if not already recorded
        if (!invoice.isRevenueRecognized()) {
            recognizeRevenue(invoice);
        }

        eventPublisher.publishEvent(new PaymentProcessedEvent(
            invoice.getTenantId(),
            invoice.getId(),
            event.getAmount()
        ));

        logger.info("Payment recorded for invoice {}", invoice.getId());
    }

    /**
     * Handle payment failure
     */
    private void handlePaymentFailed(StripePaymentEvent event) {
        logger.warn("Payment failed: {}", event.getChargeId());

        // Record failed payment attempt
        Invoice invoice = invoiceRepository.findByStripePaymentIntentId(event.getPaymentIntentId())
            .orElseThrow(() -> new InvoiceNotFoundException(event.getPaymentIntentId()));

        invoice.incrementFailedPaymentAttempts();

        // After 3 failed attempts, suspend service
        if (invoice.getFailedPaymentAttempts() >= 3) {
            logger.error("Service suspension triggered for tenant {} - failed payments",
                invoice.getTenantId());
            suspendService(invoice.getTenantId(), "Failed payments - 3 attempts");
        }

        invoiceRepository.save(invoice);

        eventPublisher.publishEvent(new PaymentFailedEvent(
            invoice.getTenantId(),
            invoice.getId(),
            event.getErrorMessage()
        ));
    }

    /**
     * Handle refund
     */
    private void handleRefund(StripePaymentEvent event) {
        logger.info("Processing refund: {}", event.getChargeId());

        Payment originalPayment = paymentRepository.findByStripeChargeId(event.getChargeId())
            .orElseThrow(() -> new PaymentNotFoundException(event.getChargeId()));

        // Create refund record
        Refund refund = new Refund(
            UUID.randomUUID(),
            originalPayment.getId(),
            event.getRefundAmount(),
            event.getReason(),
            "COMPLETED",
            LocalDateTime.now()
        );

        // Save refund
        refundRepository.save(refund);

        // Reverse revenue recognition if needed
        if (originalPayment.getInvoiceId() != null) {
            Invoice invoice = invoiceRepository.findById(originalPayment.getInvoiceId()).orElse(null);
            if (invoice != null && invoice.isRevenueRecognized()) {
                reverseRevenueRecognition(invoice);
            }
        }

        eventPublisher.publishEvent(new RefundProcessedEvent(
            originalPayment.getTenantId(),
            originalPayment.getInvoiceId(),
            event.getRefundAmount()
        ));

        logger.info("Refund processed: {}", refund.getId());
    }

    /**
     * Handle subscription updates
     */
    private void handleSubscriptionUpdate(StripePaymentEvent event) {
        logger.info("Updating subscription: {}", event.getSubscriptionId());

        Subscription subscription = subscriptionRepository.findByStripeSubscriptionId(event.getSubscriptionId())
            .orElseThrow(() -> new SubscriptionNotFoundException(UUID.fromString(event.getSubscriptionId())));

        // Update tier if changed
        if (!subscription.getTier().equals(event.getNewTier())) {
            String oldTier = subscription.getTier();
            subscription.setTier(event.getNewTier());
            subscription.setUpdatedAt(LocalDateTime.now());
            subscriptionRepository.save(subscription);

            logger.info("Subscription tier updated for tenant {}: {} -> {}",
                subscription.getTenantId(), oldTier, event.getNewTier());

            eventPublisher.publishEvent(new SubscriptionUpgradedEvent(
                subscription.getTenantId(),
                oldTier,
                event.getNewTier()
            ));
        }
    }

    /**
     * Create subscription for tenant
     */
    public Subscription createSubscription(UUID tenantId, String tier, String stripeCustomerId) {
        logger.info("Creating subscription for tenant {} with tier {}", tenantId, tier);

        Subscription subscription = new Subscription(
            UUID.randomUUID(),
            tenantId,
            tier,
            "ACTIVE",
            LocalDateTime.now(),
            null,
            stripeCustomerId,
            null
        );

        subscription = subscriptionRepository.save(subscription);

        // Create Stripe subscription
        try {
            String stripeSubscriptionId = stripeIntegration.createSubscription(
                stripeCustomerId,
                tier,
                TIER_PRICING.get(tier).getBasePriceMonthly()
            );
            subscription.setStripeSubscriptionId(stripeSubscriptionId);
            subscriptionRepository.save(subscription);
        } catch (Exception e) {
            logger.error("Failed to create Stripe subscription", e);
        }

        eventPublisher.publishEvent(new SubscriptionCreatedEvent(tenantId, tier));
        return subscription;
    }

    /**
     * Upgrade subscription to higher tier
     */
    public Subscription upgradeSubscription(UUID tenantId, String newTier) {
        logger.info("Upgrading subscription for tenant {} to tier {}", tenantId, newTier);

        Subscription subscription = subscriptionRepository.findLatestByTenantId(tenantId)
            .orElseThrow(() -> new SubscriptionNotFoundException(tenantId));

        String oldTier = subscription.getTier();

        // Validate upgrade path
        if (!isValidUpgrade(oldTier, newTier)) {
            throw new InvalidUpgradeException(oldTier, newTier);
        }

        // Calculate pro-rata refund
        double proRataRefund = calculateProRataRefund(subscription);

        // Apply credit
        if (proRataRefund > 0) {
            recordCredit(tenantId, proRataRefund, "Pro-rata refund for " + oldTier);
        }

        // Update subscription
        subscription.setTier(newTier);
        subscription.setUpdatedAt(LocalDateTime.now());
        subscriptionRepository.save(subscription);

        // Update in Stripe
        stripeIntegration.updateSubscriptionTier(subscription.getStripeSubscriptionId(), newTier);

        eventPublisher.publishEvent(new SubscriptionUpgradedEvent(tenantId, oldTier, newTier));
        logger.info("Subscription upgraded for tenant {}: {} -> {}", tenantId, oldTier, newTier);

        return subscription;
    }

    /**
     * Downgrade subscription to lower tier
     */
    public Subscription downgradeSubscription(UUID tenantId, String newTier) {
        logger.info("Downgrading subscription for tenant {} to tier {}", tenantId, newTier);

        Subscription subscription = subscriptionRepository.findLatestByTenantId(tenantId)
            .orElseThrow(() -> new SubscriptionNotFoundException(tenantId));

        String oldTier = subscription.getTier();

        // Validate downgrade
        if (!isValidDowngrade(oldTier, newTier)) {
            throw new InvalidDowngradeException(oldTier, newTier);
        }

        // Check if usage exceeds new tier limits
        YearMonth currentMonth = YearMonth.now();
        UsageMetrics usage = usageAnalytics.getMonthlyUsage(tenantId, currentMonth);
        TierPricing newPricing = TIER_PRICING.get(newTier);

        if (usage.getTotalMemoriesCreated() > newPricing.getIncludedMemoriesPerMonth()) {
            logger.warn("Usage exceeds new tier limits, may incur overage charges");
        }

        // Update subscription
        subscription.setTier(newTier);
        subscription.setUpdatedAt(LocalDateTime.now());
        subscriptionRepository.save(subscription);

        // Update in Stripe
        stripeIntegration.updateSubscriptionTier(subscription.getStripeSubscriptionId(), newTier);

        eventPublisher.publishEvent(new SubscriptionDowngradedEvent(tenantId, oldTier, newTier));
        logger.info("Subscription downgraded for tenant {}: {} -> {}", tenantId, oldTier, newTier);

        return subscription;
    }

    /**
     * Cancel subscription
     */
    public void cancelSubscription(UUID tenantId, String reason) {
        logger.info("Cancelling subscription for tenant {}: reason={}", tenantId, reason);

        Subscription subscription = subscriptionRepository.findLatestByTenantId(tenantId)
            .orElseThrow(() -> new SubscriptionNotFoundException(tenantId));

        // Calculate refund for unused period
        double refund = calculateCancellationRefund(subscription);

        // Record credit for future use or refund
        if (refund > 0) {
            recordCredit(tenantId, refund, "Subscription cancellation refund");
        }

        // Cancel in Stripe
        stripeIntegration.cancelSubscription(subscription.getStripeSubscriptionId());

        // Mark subscription as cancelled
        subscription.setStatus("CANCELLED");
        subscription.setCancelledAt(LocalDateTime.now());
        subscriptionRepository.save(subscription);

        eventPublisher.publishEvent(new SubscriptionCancelledEvent(tenantId, reason, refund));
        logger.info("Subscription cancelled for tenant {}", tenantId);
    }

    /**
     * Record credit to customer account
     */
    public void recordCredit(UUID tenantId, double amount, String reason) {
        logger.info("Recording credit for tenant {}: amount={}, reason={}", tenantId, amount, reason);

        Credit credit = new Credit(
            UUID.randomUUID(),
            tenantId,
            amount,
            reason,
            LocalDateTime.now(),
            null
        );

        // Save credit (would use CreditRepository)
    }

    /**
     * Apply credit to invoice
     */
    private double applyCredit(UUID tenantId, Invoice invoice) {
        // Find available credits for tenant
        List<Credit> credits = null; // creditRepository.findByTenantIdAndUnused(tenantId);

        double appliedCredit = 0.0;
        for (Credit credit : credits != null ? credits : List.<Credit>of()) {
            if (credit.getAmountRemaining() >= invoice.getTotal()) {
                // Apply full credit to invoice
                invoice.setDiscountAmount(invoice.getTotal());
                credit.setAmountUsed(credit.getAmountRemaining());
                credit.setUsedAt(LocalDateTime.now());
                appliedCredit = invoice.getTotal();
                break;
            } else if (credit.getAmountRemaining() > 0) {
                // Partial credit
                invoice.setDiscountAmount(credit.getAmountRemaining());
                credit.setAmountUsed(credit.getAmountRemaining());
                credit.setUsedAt(LocalDateTime.now());
                appliedCredit = credit.getAmountRemaining();
            }
        }

        return appliedCredit;
    }

    /**
     * Suspend service for non-payment
     */
    private void suspendService(UUID tenantId, String reason) {
        logger.error("Suspending service for tenant {}: {}", tenantId, reason);

        // Mark all agents as suspended
        // Mark APIs as rate-limited to 0
        // Send urgent notification

        eventPublisher.publishEvent(new ServiceSuspendedEvent(tenantId, reason));
    }

    // ===================== Helpers =====================

    private InvoiceLineItems calculateLineItems(UsageMetrics usage, TierPricing pricing) {
        List<LineItem> items = new ArrayList<>();

        // Base subscription
        items.add(new LineItem("Base subscription - " + pricing.getTier(),
            pricing.getBasePriceMonthly(), 1.0));

        // Overage charges for memories
        long overageMemories = Math.max(0,
            usage.getTotalMemoriesCreated() - pricing.getIncludedMemoriesPerMonth());
        if (overageMemories > 0) {
            double overageCharge = overageMemories * pricing.getPricePerAdditionalMemory();
            items.add(new LineItem("Memory overage (" + overageMemories + " memories)",
                overageCharge, 1.0));
        }

        // Overage charges for API calls
        long overageApiCalls = Math.max(0,
            usage.getTotalApiCalls() - (long) pricing.getApiRateLimit() * 60 * 24 * 30);
        if (overageApiCalls > 0) {
            double overageCharge = overageApiCalls * pricing.getPricePerAdditionalApiCall();
            items.add(new LineItem("API call overage (" + overageApiCalls + " calls)",
                overageCharge, 1.0));
        }

        double subtotal = items.stream()
            .mapToDouble(item -> item.getAmount())
            .sum();

        return new InvoiceLineItems(items, subtotal);
    }

    private double calculateTax(double subtotal) {
        // Calculate tax based on tenant location
        // Simplified: 20% VAT for EU customers
        return subtotal * 0.20;
    }

    private double calculateProRataRefund(Subscription subscription) {
        // Calculate refund for unused portion of current billing cycle
        LocalDateTime nextBillingDate = subscription.getNextBillingDate();
        if (nextBillingDate == null) return 0.0;

        long daysRemaining = java.time.temporal.ChronoUnit.DAYS.between(LocalDateTime.now(), nextBillingDate);
        if (daysRemaining <= 0) return 0.0;

        TierPricing pricing = TIER_PRICING.get(subscription.getTier());
        double dailyRate = pricing.getBasePriceMonthly() / 30.0;
        return daysRemaining * dailyRate;
    }

    private double calculateCancellationRefund(Subscription subscription) {
        return calculateProRataRefund(subscription);
    }

    private void recognizeRevenue(Invoice invoice) {
        logger.info("Recognizing revenue for invoice {}: ${}", invoice.getId(), invoice.getTotal());
        // Record in accounting system
        invoice.setRevenueRecognized(true);
        invoice.setRevenueRecognizedAt(LocalDateTime.now());
    }

    private void reverseRevenueRecognition(Invoice invoice) {
        logger.info("Reversing revenue for invoice {}", invoice.getId());
        invoice.setRevenueRecognized(false);
    }

    private boolean isValidUpgrade(String fromTier, String toTier) {
        List<String> tierOrder = List.of("STARTER", "PROFESSIONAL", "ENTERPRISE");
        return tierOrder.indexOf(toTier) > tierOrder.indexOf(fromTier);
    }

    private boolean isValidDowngrade(String fromTier, String toTier) {
        List<String> tierOrder = List.of("STARTER", "PROFESSIONAL", "ENTERPRISE");
        return tierOrder.indexOf(toTier) < tierOrder.indexOf(fromTier);
    }

    private byte[] generateInvoicePDF(Invoice invoice) {
        // Generate PDF using iText or similar library
        return new byte[0]; // Placeholder
    }

    private void sendInvoiceEmail(UUID tenantId, Invoice invoice) {
        // Send invoice email to customer
        logger.info("Sending invoice email for tenant {}: invoice_id={}", tenantId, invoice.getId());
    }

    // ===================== Inner Classes =====================

    public static class TierPricing {
        private String tier;
        private double basePriceMonthly;
        private long includedMemoriesPerMonth;
        private long includedStorageGB;
        private int apiRateLimit;
        private double pricePerAdditionalMemory;
        private double pricePerAdditionalApiCall;

        public TierPricing(String tier, double basePrice, long memories, long storage, int rateLimit,
                          double memoryPrice, double apiPrice) {
            this.tier = tier;
            this.basePriceMonthly = basePrice;
            this.includedMemoriesPerMonth = memories;
            this.includedStorageGB = storage;
            this.apiRateLimit = rateLimit;
            this.pricePerAdditionalMemory = memoryPrice;
            this.pricePerAdditionalApiCall = apiPrice;
        }

        public String getTier() { return tier; }
        public double getBasePriceMonthly() { return basePriceMonthly; }
        public long getIncludedMemoriesPerMonth() { return includedMemoriesPerMonth; }
        public long getIncludedStorageGB() { return includedStorageGB; }
        public int getApiRateLimit() { return apiRateLimit; }
        public double getPricePerAdditionalMemory() { return pricePerAdditionalMemory; }
        public double getPricePerAdditionalApiCall() { return pricePerAdditionalApiCall; }
    }

    public static class InvoiceLineItems {
        private List<LineItem> items;
        private double subtotal;

        public InvoiceLineItems(List<LineItem> items, double subtotal) {
            this.items = items;
            this.subtotal = subtotal;
        }

        public List<LineItem> getItems() { return items; }
        public double getSubtotal() { return subtotal; }
    }

    public static class LineItem {
        private String description;
        private double amount;
        private double quantity;

        public LineItem(String description, double amount, double quantity) {
            this.description = description;
            this.amount = amount;
            this.quantity = quantity;
        }

        public String getDescription() { return description; }
        public double getAmount() { return amount; }
        public double getQuantity() { return quantity; }
    }

    // ===================== Exceptions =====================

    public static class SubscriptionNotFoundException extends RuntimeException {
        public SubscriptionNotFoundException(UUID tenantId) {
            super("Subscription not found for tenant: " + tenantId);
        }
    }

    public static class InvoiceNotFoundException extends RuntimeException {
        public InvoiceNotFoundException(String id) {
            super("Invoice not found: " + id);
        }
    }

    public static class PaymentNotFoundException extends RuntimeException {
        public PaymentNotFoundException(String chargeId) {
            super("Payment not found: " + chargeId);
        }
    }

    public static class InvalidUpgradeException extends RuntimeException {
        public InvalidUpgradeException(String from, String to) {
            super("Invalid upgrade: " + from + " -> " + to);
        }
    }

    public static class InvalidDowngradeException extends RuntimeException {
        public InvalidDowngradeException(String from, String to) {
            super("Invalid downgrade: " + from + " -> " + to);
        }
    }

    // ===================== Events =====================

    public static class InvoiceGeneratedEvent {
        private UUID tenantId;
        private UUID invoiceId;
        private YearMonth month;

        public InvoiceGeneratedEvent(UUID tenantId, UUID invoiceId, YearMonth month) {
            this.tenantId = tenantId;
            this.invoiceId = invoiceId;
            this.month = month;
        }

        public UUID getTenantId() { return tenantId; }
        public UUID getInvoiceId() { return invoiceId; }
        public YearMonth getMonth() { return month; }
    }

    public static class PaymentProcessedEvent {
        private UUID tenantId;
        private UUID invoiceId;
        private double amount;

        public PaymentProcessedEvent(UUID tenantId, UUID invoiceId, double amount) {
            this.tenantId = tenantId;
            this.invoiceId = invoiceId;
            this.amount = amount;
        }

        public UUID getTenantId() { return tenantId; }
        public UUID getInvoiceId() { return invoiceId; }
        public double getAmount() { return amount; }
    }

    public static class PaymentFailedEvent {
        private UUID tenantId;
        private UUID invoiceId;
        private String error;

        public PaymentFailedEvent(UUID tenantId, UUID invoiceId, String error) {
            this.tenantId = tenantId;
            this.invoiceId = invoiceId;
            this.error = error;
        }

        public UUID getTenantId() { return tenantId; }
        public UUID getInvoiceId() { return invoiceId; }
        public String getError() { return error; }
    }

    public static class RefundProcessedEvent {
        private UUID tenantId;
        private UUID invoiceId;
        private double amount;

        public RefundProcessedEvent(UUID tenantId, UUID invoiceId, double amount) {
            this.tenantId = tenantId;
            this.invoiceId = invoiceId;
            this.amount = amount;
        }

        public UUID getTenantId() { return tenantId; }
        public UUID getInvoiceId() { return invoiceId; }
        public double getAmount() { return amount; }
    }

    public static class SubscriptionCreatedEvent {
        private UUID tenantId;
        private String tier;

        public SubscriptionCreatedEvent(UUID tenantId, String tier) {
            this.tenantId = tenantId;
            this.tier = tier;
        }

        public UUID getTenantId() { return tenantId; }
        public String getTier() { return tier; }
    }

    public static class SubscriptionUpgradedEvent {
        private UUID tenantId;
        private String fromTier;
        private String toTier;

        public SubscriptionUpgradedEvent(UUID tenantId, String fromTier, String toTier) {
            this.tenantId = tenantId;
            this.fromTier = fromTier;
            this.toTier = toTier;
        }

        public UUID getTenantId() { return tenantId; }
        public String getFromTier() { return fromTier; }
        public String getToTier() { return toTier; }
    }

    public static class SubscriptionDowngradedEvent {
        private UUID tenantId;
        private String fromTier;
        private String toTier;

        public SubscriptionDowngradedEvent(UUID tenantId, String fromTier, String toTier) {
            this.tenantId = tenantId;
            this.fromTier = fromTier;
            this.toTier = toTier;
        }

        public UUID getTenantId() { return tenantId; }
        public String getFromTier() { return fromTier; }
        public String getToTier() { return toTier; }
    }

    public static class SubscriptionCancelledEvent {
        private UUID tenantId;
        private String reason;
        private double refund;

        public SubscriptionCancelledEvent(UUID tenantId, String reason, double refund) {
            this.tenantId = tenantId;
            this.reason = reason;
            this.refund = refund;
        }

        public UUID getTenantId() { return tenantId; }
        public String getReason() { return reason; }
        public double getRefund() { return refund; }
    }

    public static class ServiceSuspendedEvent {
        private UUID tenantId;
        private String reason;

        public ServiceSuspendedEvent(UUID tenantId, String reason) {
            this.tenantId = tenantId;
            this.reason = reason;
        }

        public UUID getTenantId() { return tenantId; }
        public String getReason() { return reason; }
    }

    // ===================== Placeholder Classes =====================

    // These would normally be separate entity classes
    public static class Invoice {
        private UUID id, tenantId;
        private YearMonth month;
        private double subtotal, tax, total;
        private InvoiceLineItems lineItems;
        private String status;
        private byte[] pdfContent;
        private LocalDateTime paidAt;
        private int failedPaymentAttempts;
        private boolean revenueRecognized;
        private LocalDateTime revenueRecognizedAt;
        private String stripePaymentIntentId;
        private double discountAmount;

        public Invoice(UUID id, UUID tenantId, YearMonth month, double subtotal, double tax, double total,
                      InvoiceLineItems lineItems, String status) {
            this.id = id;
            this.tenantId = tenantId;
            this.month = month;
            this.subtotal = subtotal;
            this.tax = tax;
            this.total = total;
            this.lineItems = lineItems;
            this.status = status;
            this.failedPaymentAttempts = 0;
            this.discountAmount = 0;
        }

        public UUID getId() { return id; }
        public UUID getTenantId() { return tenantId; }
        public double getTotal() { return total; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public void setPdfContent(byte[] content) { this.pdfContent = content; }
        public void setPaidAt(LocalDateTime dateTime) { this.paidAt = dateTime; }
        public void incrementFailedPaymentAttempts() { this.failedPaymentAttempts++; }
        public int getFailedPaymentAttempts() { return failedPaymentAttempts; }
        public void setRevenueRecognized(boolean recognized) { this.revenueRecognized = recognized; }
        public boolean isRevenueRecognized() { return revenueRecognized; }
        public void setRevenueRecognizedAt(LocalDateTime dateTime) { this.revenueRecognizedAt = dateTime; }
        public void setDiscountAmount(double amount) { this.discountAmount = amount; }
        public void setStripePaymentIntentId(String id) { this.stripePaymentIntentId = id; }
    }

    public static class Subscription {
        private UUID id, tenantId;
        private String tier, status, stripeCustomerId, stripeSubscriptionId;
        private LocalDateTime createdAt, updatedAt, cancelledAt, nextBillingDate;

        public Subscription(UUID id, UUID tenantId, String tier, String status, LocalDateTime createdAt,
                           LocalDateTime updatedAt, String stripeCustomerId, String stripeSubscriptionId) {
            this.id = id;
            this.tenantId = tenantId;
            this.tier = tier;
            this.status = status;
            this.createdAt = createdAt;
            this.updatedAt = updatedAt;
            this.stripeCustomerId = stripeCustomerId;
            this.stripeSubscriptionId = stripeSubscriptionId;
        }

        public UUID getTenantId() { return tenantId; }
        public String getTier() { return tier; }
        public void setTier(String tier) { this.tier = tier; }
        public void setUpdatedAt(LocalDateTime dateTime) { this.updatedAt = dateTime; }
        public void setStatus(String status) { this.status = status; }
        public void setCancelledAt(LocalDateTime dateTime) { this.cancelledAt = dateTime; }
        public LocalDateTime getNextBillingDate() { return nextBillingDate; }
        public String getStripeSubscriptionId() { return stripeSubscriptionId; }
        public void setStripeSubscriptionId(String id) { this.stripeSubscriptionId = id; }
    }

    public static class Payment {
        public UUID getId() { return id; }
        private UUID id, tenantId, invoiceId;
        private double amount;
        private String provider, stripeChargeId, status;
        private LocalDateTime createdAt;

        public Payment(UUID id, UUID tenantId, UUID invoiceId, double amount, String provider,
                      String chargeId, String status, LocalDateTime createdAt) {
            this.id = id;
            this.tenantId = tenantId;
            this.invoiceId = invoiceId;
            this.amount = amount;
            this.provider = provider;
            this.stripeChargeId = chargeId;
            this.status = status;
            this.createdAt = createdAt;
        }

        public UUID getTenantId() { return tenantId; }
        public UUID getInvoiceId() { return invoiceId; }
    }

    public static class Refund {
        public UUID getId() { return id; }
        private UUID id, paymentId;
        private double amount;
        private String reason, status;
        private LocalDateTime createdAt;

        public Refund(UUID id, UUID paymentId, double amount, String reason, String status, LocalDateTime createdAt) {
            this.id = id;
            this.paymentId = paymentId;
            this.amount = amount;
            this.reason = reason;
            this.status = status;
            this.createdAt = createdAt;
        }
    }

    public static class Credit {
        private UUID id, tenantId;
        private double amount, amountRemaining, amountUsed;
        private String reason;
        private LocalDateTime createdAt, usedAt;

        public Credit(UUID id, UUID tenantId, double amount, String reason, LocalDateTime createdAt, LocalDateTime usedAt) {
            this.id = id;
            this.tenantId = tenantId;
            this.amount = amount;
            this.amountRemaining = amount;
            this.amountUsed = 0;
            this.reason = reason;
            this.createdAt = createdAt;
            this.usedAt = usedAt;
        }

        public double getAmountRemaining() { return amountRemaining; }
        public void setAmountUsed(double amount) { this.amountUsed = amount; }
        public void setUsedAt(LocalDateTime dateTime) { this.usedAt = dateTime; }
    }

    public static class StripePaymentEvent {
        private String type, paymentIntentId, chargeId, subscriptionId, newTier, reason, errorMessage;
        private double amount, refundAmount;

        // Getters
        public String getType() { return type; }
        public String getPaymentIntentId() { return paymentIntentId; }
        public String getChargeId() { return chargeId; }
        public String getSubscriptionId() { return subscriptionId; }
        public String getNewTier() { return newTier; }
        public String getReason() { return reason; }
        public String getErrorMessage() { return errorMessage; }
        public double getAmount() { return amount; }
        public double getRefundAmount() { return refundAmount; }
    }
}
