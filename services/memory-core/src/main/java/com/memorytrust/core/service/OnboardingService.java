package com.memorytrust.core.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * OnboardingService handles new customer onboarding workflow
 *
 * Features:
 * - Tenant provisioning
 * - Initial configuration
 * - Checklist tracking
 * - Welcome communications
 * - API key generation
 *
 * @version 1.0.0
 * @since 2024-12-29
 */
@Service
@org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name = "memorytrust.onboarding.enabled", havingValue = "true")
@Transactional
public class OnboardingService {

    @lombok.Getter
    @lombok.Setter
    public static class Tenant {
        private UUID id;
        private String name, tier, status;
        private LocalDateTime createdAt;
        private Map<String, Object> configuration;
    }

    @lombok.Getter
    @lombok.Setter
    public static class TenantAdmin {
        private UUID id, tenantId;
        private String email, name, role;
        private LocalDateTime createdAt;
    }

    public interface TenantRepository {
        Tenant save(Tenant tenant);
        Optional<Tenant> findById(UUID id);
    }

    public interface TenantAdminRepository {
        TenantAdmin save(TenantAdmin admin);
        Optional<TenantAdmin> findByTenantIdAndRole(UUID tenantId, String role);
    }

    public interface ApiKeyService {
        String generateApiKey(UUID tenantId);
    }

    public interface EmailService {
        void sendEmail(String recipient, String subject, String body);
    }


    private static final Logger logger = LoggerFactory.getLogger(OnboardingService.class);

    @Autowired
    private TenantRepository tenantRepository;

    @Autowired
    private TenantAdminRepository userRepository;

    @Autowired
    private ApiKeyService apiKeyService;

    @Autowired
    private EmailService emailService;

    @Autowired
    private org.springframework.context.ApplicationEventPublisher eventPublisher;

    /**
     * Onboarding checklist items
     */
    public enum OnboardingStep {
        ACCOUNT_CREATED("Account created", "Your MemoryTrust account is ready", 0),
        PROFILE_SETUP("Set up organization profile", "Tell us about your organization", 10),
        FIRST_API_KEY("Generate first API key", "Create API key for integration", 20),
        READ_DOCUMENTATION("Read getting started guide", "Learn the basics", 30),
        FIRST_MEMORY("Store first memory", "Test the platform with real data", 40),
        FIRST_SEARCH("Perform first search", "Find memories with semantic search", 50),
        CONTRADICTION_TEST("Test contradiction detection", "See how the system detects conflicts", 60),
        REPAIR_TEST("Trigger memory repair", "Understand the repair workflow", 70),
        CONFIGURE_WEBHOOKS("Set up webhooks (optional)", "Get real-time event notifications", 80),
        INTEGRATION_COMPLETE("Complete integration", "Connect your AI agent", 100);

        private final String title;
        private final String description;
        private final int completionPercent;

        OnboardingStep(String title, String description, int completionPercent) {
            this.title = title;
            this.description = description;
            this.completionPercent = completionPercent;
        }

        public String getTitle() { return title; }
        public String getDescription() { return description; }
        public int getCompletionPercent() { return completionPercent; }
    }

    /**
     * Create new tenant and initialize onboarding
     */
    public OnboardingResult onboardNewCustomer(OnboardingRequest request) {
        logger.info("Starting onboarding for organization: {}", request.getOrganizationName());

        // 1. Create tenant
        Tenant tenant = new Tenant();
        tenant.setId(UUID.randomUUID());
        tenant.setName(request.getOrganizationName());
        tenant.setTier(request.getPricingTier());
        tenant.setStatus("ACTIVE");
        tenant.setCreatedAt(LocalDateTime.now());
        tenant.setConfiguration(initializeTenantConfiguration(request.getPricingTier()));

        tenant = tenantRepository.save(tenant);
        logger.info("Created tenant: {}", tenant.getId());

        // 2. Create admin user
        TenantAdmin adminUser = new TenantAdmin();
        adminUser.setId(UUID.randomUUID());
        adminUser.setTenantId(tenant.getId());
        adminUser.setEmail(request.getAdminEmail());
        adminUser.setName(request.getAdminName());
        adminUser.setRole("ADMIN");
        adminUser.setCreatedAt(LocalDateTime.now());

        adminUser = userRepository.save(adminUser);
        logger.info("Created admin user: {}", adminUser.getEmail());

        // 3. Generate initial API key
        String apiKey = apiKeyService.generateApiKey(tenant.getId());
        logger.info("Generated API key for tenant: {}", tenant.getId());

        // 4. Send welcome email
        try {
            sendWelcomeEmail(adminUser, tenant, apiKey);
            logger.info("Sent welcome email to: {}", adminUser.getEmail());
        } catch (Exception e) {
            logger.error("Failed to send welcome email", e);
        }

        // 5. Initialize onboarding checklist
        OnboardingChecklist checklist = initializeChecklist(tenant.getId());

        // 6. Publish onboarding event
        eventPublisher.publishEvent(new TenantCreatedEvent(
            tenant.getId(),
            tenant.getName(),
            request.getPricingTier()
        ));

        return new OnboardingResult(
            tenant.getId(),
            apiKey,
            checklist,
            "Welcome to MemoryTrust! Check your email for next steps."
        );
    }

    /**
     * Get onboarding status for tenant
     */
    public OnboardingStatus getOnboardingStatus(UUID tenantId) {
        logger.debug("Fetching onboarding status for tenant: {}", tenantId);

        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new TenantNotFoundException(tenantId));

        OnboardingChecklist checklist = getOrCreateChecklist(tenantId);

        // Calculate overall progress
        List<Boolean> completedSteps = Arrays.stream(OnboardingStep.values())
            .map(step -> checklist.isCompleted(step))
            .collect(Collectors.toList());

        int completedCount = (int) completedSteps.stream()
            .filter(completed -> completed)
            .count();

        int overallProgress = (completedCount * 100) / OnboardingStep.values().length;

        return new OnboardingStatus(
            tenantId,
            overallProgress,
            completedCount,
            OnboardingStep.values().length,
            checklist,
            getNextRecommendedStep(checklist)
        );
    }

    /**
     * Mark onboarding step as complete
     */
    public void completeOnboardingStep(UUID tenantId, OnboardingStep step) {
        logger.info("Marking onboarding step complete for tenant {}: {}", tenantId, step.name());

        OnboardingChecklist checklist = getOrCreateChecklist(tenantId);
        checklist.markComplete(step);

        // Check if fully onboarded
        if (checklist.isFullyComplete()) {
            logger.info("Onboarding complete for tenant: {}", tenantId);

            Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new TenantNotFoundException(tenantId));
            tenant.getConfiguration().put("onboarding_completed_at", LocalDateTime.now().toString());
            tenantRepository.save(tenant);

            // Send congratulations email
            TenantAdmin admin = userRepository.findByTenantIdAndRole(tenantId, "ADMIN")
                .stream().findFirst().orElse(null);
            if (admin != null) {
                sendOnboardingCompleteEmail(admin, tenant);
            }

            eventPublisher.publishEvent(new OnboardingCompletedEvent(tenantId));
        }
    }

    /**
     * Get provisioned resources for tenant
     */
    public TenantResources getTenantResources(UUID tenantId) {
        logger.debug("Fetching provisioned resources for tenant: {}", tenantId);

        Tenant tenant = tenantRepository.findById(tenantId)
            .orElseThrow(() -> new TenantNotFoundException(tenantId));

        Map<String, Object> config = tenant.getConfiguration();

        return new TenantResources(
            tenantId,
            getString(config, "database_name", "memorytrust_" + tenantId.toString().substring(0, 8)),
            getString(config, "redis_namespace", "tenant:" + tenantId),
            getString(config, "kafka_topic", "tenant-" + tenantId.toString()),
            getString(config, "storage_bucket", "memorytrust-" + tenantId.toString()),
            getStorageQuota(tenant.getTier()),
            getApiRateLimit(tenant.getTier())
        );
    }

    /**
     * Initialize onboarding checklist
     */
    private OnboardingChecklist initializeChecklist(UUID tenantId) {
        OnboardingChecklist checklist = new OnboardingChecklist(tenantId);

        // First step is always completed (account creation)
        checklist.markComplete(OnboardingStep.ACCOUNT_CREATED);

        return checklist;
    }

    /**
     * Get or create checklist for tenant
     */
    private OnboardingChecklist getOrCreateChecklist(UUID tenantId) {
        // In real implementation, would fetch from database
        // For now, returning in-memory representation
        return new OnboardingChecklist(tenantId);
    }

    /**
     * Get next recommended step
     */
    private OnboardingStep getNextRecommendedStep(OnboardingChecklist checklist) {
        return Arrays.stream(OnboardingStep.values())
            .filter(step -> !checklist.isCompleted(step))
            .findFirst()
            .orElse(null);
    }

    /**
     * Initialize tenant configuration based on tier
     */
    private Map<String, Object> initializeTenantConfiguration(String tier) {
        Map<String, Object> config = new LinkedHashMap<>();

        config.put("tier", tier);
        config.put("created_at", LocalDateTime.now().toString());
        config.put("storage_quota_gb", getStorageQuota(tier));
        config.put("api_rate_limit", getApiRateLimit(tier));
        config.put("max_agents", getMaxAgents(tier));
        config.put("retention_days", getRetentionDays(tier));
        config.put("support_level", getSupportLevel(tier));
        config.put("sla_uptime_percent", getSlaUptime(tier));

        return config;
    }

    /**
     * Send welcome email to new customer
     */
    private void sendWelcomeEmail(TenantAdmin user, Tenant tenant, String apiKey) {
        String subject = "Welcome to MemoryTrust!";
        String template = """
            Hi {name},

            Welcome to MemoryTrust! Your organization "{org}" is now set up and ready to use.

            Getting Started:
            1. Your first API key: {apiKey}
            2. Read the quickstart guide: https://docs.memorytrust.io/quickstart
            3. Try storing your first memory: https://dashboard.memorytrust.io

            Your plan: {tier}
            - Storage: {storage} GB
            - API calls: {rateLimit} per minute
            - Support: {support}

            Questions? Visit our docs or contact support@memorytrust.io

            Happy memory management!
            The MemoryTrust Team
            """;

        String content = template
            .replace("{name}", user.getName())
            .replace("{org}", tenant.getName())
            .replace("{apiKey}", formatApiKeyForEmail(apiKey))
            .replace("{tier}", tenant.getTier())
            .replace("{storage}", String.valueOf(getStorageQuota(tenant.getTier())))
            .replace("{rateLimit}", String.valueOf(getApiRateLimit(tenant.getTier())))
            .replace("{support}", getSupportLevel(tenant.getTier()));

        emailService.sendEmail(user.getEmail(), subject, content);
    }

    /**
     * Send onboarding completion email
     */
    private void sendOnboardingCompleteEmail(TenantAdmin user, Tenant tenant) {
        String subject = "🎉 You're all set with MemoryTrust!";
        String content = String.format("""
            Hi %s,

            Congratulations! You've successfully completed the MemoryTrust onboarding.

            Your organization "%s" is now fully integrated and ready for production use.

            What's next?
            - Monitor memory operations in your dashboard
            - Set up webhooks for real-time events
            - Integrate with more AI agents
            - Explore advanced features (contradiction resolution, repair workflows)

            Resources:
            - Documentation: https://docs.memorytrust.io
            - API Reference: https://docs.memorytrust.io/api
            - Support: support@memorytrust.io
            - Community: https://discord.gg/memorytrust

            Thank you for choosing MemoryTrust!

            Best regards,
            The MemoryTrust Team
            """, user.getName(), tenant.getName());

        emailService.sendEmail(user.getEmail(), subject, content);
    }

    /**
     * Get storage quota for pricing tier
     */
    private long getStorageQuota(String tier) {
        return switch(tier.toUpperCase()) {
            case "STARTER" -> 10L;           // 10 GB
            case "PROFESSIONAL" -> 100L;     // 100 GB
            case "ENTERPRISE" -> 1000L;      // 1 TB
            default -> 10L;
        };
    }

    /**
     * Get API rate limit for pricing tier
     */
    private int getApiRateLimit(String tier) {
        return switch(tier.toUpperCase()) {
            case "STARTER" -> 1000;          // 1000 req/min
            case "PROFESSIONAL" -> 10000;    // 10000 req/min
            case "ENTERPRISE" -> Integer.MAX_VALUE; // Unlimited
            default -> 1000;
        };
    }

    /**
     * Get max agents for pricing tier
     */
    private int getMaxAgents(String tier) {
        return switch(tier.toUpperCase()) {
            case "STARTER" -> 5;
            case "PROFESSIONAL" -> 50;
            case "ENTERPRISE" -> Integer.MAX_VALUE;
            default -> 5;
        };
    }

    /**
     * Get data retention days for pricing tier
     */
    private int getRetentionDays(String tier) {
        return switch(tier.toUpperCase()) {
            case "STARTER" -> 90;            // 3 months
            case "PROFESSIONAL" -> 365;      // 1 year
            case "ENTERPRISE" -> 2555;       // 7 years
            default -> 90;
        };
    }

    /**
     * Get support level for pricing tier
     */
    private String getSupportLevel(String tier) {
        return switch(tier.toUpperCase()) {
            case "STARTER" -> "Email (business hours)";
            case "PROFESSIONAL" -> "Priority email & chat";
            case "ENTERPRISE" -> "24/7 phone & dedicated support";
            default -> "Email";
        };
    }

    /**
     * Get SLA uptime percentage
     */
    private double getSlaUptime(String tier) {
        return switch(tier.toUpperCase()) {
            case "STARTER" -> 99.0;          // 99%
            case "PROFESSIONAL" -> 99.95;    // 99.95%
            case "ENTERPRISE" -> 99.99;      // 99.99%
            default -> 99.0;
        };
    }

    /**
     * Helper: Format API key for email (truncated for security)
     */
    private String formatApiKeyForEmail(String apiKey) {
        if (apiKey.length() < 16) return apiKey;
        return apiKey.substring(0, 8) + "..." + apiKey.substring(apiKey.length() - 8);
    }

    /**
     * Helper: Get string from config map
     */
    private String getString(Map<String, Object> map, String key, String defaultValue) {
        Object value = map.get(key);
        return value != null ? value.toString() : defaultValue;
    }

    // ===================== DTOs =====================

    public static class OnboardingRequest {
        private String organizationName;
        private String adminEmail;
        private String adminName;
        private String pricingTier;

        public OnboardingRequest(String organizationName, String adminEmail, String adminName, String pricingTier) {
            this.organizationName = organizationName;
            this.adminEmail = adminEmail;
            this.adminName = adminName;
            this.pricingTier = pricingTier;
        }

        public String getOrganizationName() { return organizationName; }
        public String getAdminEmail() { return adminEmail; }
        public String getAdminName() { return adminName; }
        public String getPricingTier() { return pricingTier; }
    }

    public static class OnboardingResult {
        private UUID tenantId;
        private String apiKey;
        private OnboardingChecklist checklist;
        private String message;

        public OnboardingResult(UUID tenantId, String apiKey, OnboardingChecklist checklist, String message) {
            this.tenantId = tenantId;
            this.apiKey = apiKey;
            this.checklist = checklist;
            this.message = message;
        }

        public UUID getTenantId() { return tenantId; }
        public String getApiKey() { return apiKey; }
        public OnboardingChecklist getChecklist() { return checklist; }
        public String getMessage() { return message; }
    }

    public static class OnboardingStatus {
        private UUID tenantId;
        private int overallProgress;
        private int completedSteps;
        private int totalSteps;
        private OnboardingChecklist checklist;
        private OnboardingStep nextStep;

        public OnboardingStatus(UUID tenantId, int progress, int completed, int total,
                               OnboardingChecklist checklist, OnboardingStep nextStep) {
            this.tenantId = tenantId;
            this.overallProgress = progress;
            this.completedSteps = completed;
            this.totalSteps = total;
            this.checklist = checklist;
            this.nextStep = nextStep;
        }

        public UUID getTenantId() { return tenantId; }
        public int getOverallProgress() { return overallProgress; }
        public int getCompletedSteps() { return completedSteps; }
        public int getTotalSteps() { return totalSteps; }
        public OnboardingChecklist getChecklist() { return checklist; }
        public OnboardingStep getNextStep() { return nextStep; }
    }

    public static class OnboardingChecklist {
        private UUID tenantId;
        private Set<OnboardingStep> completedSteps;
        private LocalDateTime createdAt;

        public OnboardingChecklist(UUID tenantId) {
            this.tenantId = tenantId;
            this.completedSteps = new HashSet<>();
            this.createdAt = LocalDateTime.now();
        }

        public void markComplete(OnboardingStep step) {
            completedSteps.add(step);
        }

        public boolean isCompleted(OnboardingStep step) {
            return completedSteps.contains(step);
        }

        public boolean isFullyComplete() {
            return completedSteps.size() == OnboardingStep.values().length;
        }

        public UUID getTenantId() { return tenantId; }
        public Set<OnboardingStep> getCompletedSteps() { return completedSteps; }
        public LocalDateTime getCreatedAt() { return createdAt; }
    }

    public static class TenantResources {
        private UUID tenantId;
        private String databaseName;
        private String redisNamespace;
        private String kafkaTopic;
        private String storageBucket;
        private long storageQuotaGB;
        private int apiRateLimit;

        public TenantResources(UUID tenantId, String dbName, String redisNs, String kafkaTopic,
                              String storageBucket, long storageQuota, int rateLimit) {
            this.tenantId = tenantId;
            this.databaseName = dbName;
            this.redisNamespace = redisNs;
            this.kafkaTopic = kafkaTopic;
            this.storageBucket = storageBucket;
            this.storageQuotaGB = storageQuota;
            this.apiRateLimit = rateLimit;
        }

        public UUID getTenantId() { return tenantId; }
        public String getDatabaseName() { return databaseName; }
        public String getRedisNamespace() { return redisNamespace; }
        public String getKafkaTopic() { return kafkaTopic; }
        public String getStorageBucket() { return storageBucket; }
        public long getStorageQuotaGB() { return storageQuotaGB; }
        public int getApiRateLimit() { return apiRateLimit; }
    }

    // ===================== Events =====================

    public static class TenantCreatedEvent {
        private UUID tenantId;
        private String tenantName;
        private String tier;

        public TenantCreatedEvent(UUID tenantId, String tenantName, String tier) {
            this.tenantId = tenantId;
            this.tenantName = tenantName;
            this.tier = tier;
        }

        public UUID getTenantId() { return tenantId; }
        public String getTenantName() { return tenantName; }
        public String getTier() { return tier; }
    }

    public static class OnboardingCompletedEvent {
        private UUID tenantId;

        public OnboardingCompletedEvent(UUID tenantId) {
            this.tenantId = tenantId;
        }

        public UUID getTenantId() { return tenantId; }
    }

    // ===================== Exceptions =====================

    public static class TenantNotFoundException extends RuntimeException {
        public TenantNotFoundException(UUID tenantId) {
            super("Tenant not found: " + tenantId);
        }
    }
}
