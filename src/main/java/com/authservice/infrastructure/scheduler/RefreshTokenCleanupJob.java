package com.authservice.infrastructure.scheduler;

import com.authservice.domain.port.RefreshTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Nettoyage périodique des refresh tokens expirés ou révoqués.
 * Rétention configurée via app.refresh-token.cleanup-retention-days.
 * Désactiver : app.refresh-token.cleanup-enabled=false
 */
@Component
@ConditionalOnProperty(name = "app.refresh-token.cleanup-enabled", havingValue = "true", matchIfMissing = true)
public class RefreshTokenCleanupJob {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenCleanupJob.class);

    private final RefreshTokenRepository refreshTokenRepository;
    private final int retentionDays;

    public RefreshTokenCleanupJob(RefreshTokenRepository refreshTokenRepository,
                                  @Value("${app.refresh-token.cleanup-retention-days:7}") int retentionDays) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.retentionDays = retentionDays;
    }

    @Scheduled(cron = "${app.refresh-token.cleanup-cron:0 0 2 * * ?}")
    public void cleanup() {
        Instant before = Instant.now().minusSeconds(retentionDays * 86400L);
        try {
            refreshTokenRepository.deleteExpiredAndRevokedBefore(before);
            log.debug("Refresh token cleanup completed (retention: {} days)", retentionDays);
        } catch (Exception e) {
            log.error("Refresh token cleanup failed");
        }
    }
}
