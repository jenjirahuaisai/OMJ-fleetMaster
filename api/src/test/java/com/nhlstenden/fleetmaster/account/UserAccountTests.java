package com.nhlstenden.fleetmaster.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import com.nhlstenden.fleetmaster.account.entity.UserAccount;
import org.junit.jupiter.api.Test;

class UserAccountTests {
    @Test
    void thirdFailedLoginBlocksAccountAndResetsCounter() {
        UserAccount user = new UserAccount("driver@example.com", "hash", "Driver",
                null, null);
        LocalDateTime now = LocalDateTime.of(2026, 11, 29, 12, 0);

        user.recordFailedLogin(3, now.plusMinutes(15));
        user.recordFailedLogin(3, now.plusMinutes(15));
        assertThat(user.isBlocked(now)).isFalse();
        assertThat(user.getFailedLoginAttempts()).isEqualTo(2);

        user.recordFailedLogin(3, now.plusMinutes(15));
        assertThat(user.isBlocked(now)).isTrue();
        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.isBlocked(now.plusMinutes(16))).isFalse();
    }

    @Test
    void successfulLoginClearsFailuresAndBlock() {
        UserAccount user = new UserAccount("driver@example.com", "hash", "Driver",
                null, null);
        LocalDateTime now = LocalDateTime.of(2026, 11, 29, 12, 0);
        user.recordFailedLogin(1, now.plusMinutes(15));

        user.recordSuccessfulLogin();

        assertThat(user.getFailedLoginAttempts()).isZero();
        assertThat(user.getBlockedUntil()).isNull();
    }
}
