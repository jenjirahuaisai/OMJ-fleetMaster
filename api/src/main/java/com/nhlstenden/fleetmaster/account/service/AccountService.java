package com.nhlstenden.fleetmaster.account.service;

import com.nhlstenden.fleetmaster.account.dto.AuthResponse;
import com.nhlstenden.fleetmaster.account.dto.LoginRequest;
import com.nhlstenden.fleetmaster.account.dto.RegisterRequest;
import com.nhlstenden.fleetmaster.account.dto.RegistrationResponse;
import com.nhlstenden.fleetmaster.account.exception.AccountException;
import org.springframework.transaction.annotation.Transactional;

public interface AccountService
{
    @Transactional
    RegistrationResponse register(RegisterRequest request);

    @Transactional
    void verifyEmail(String rawToken);

    @Transactional(noRollbackFor = AccountException.class)
    AuthResponse login(LoginRequest request);

    @Transactional(readOnly = true)
    AuthResponse.UserProfile profile(String email);
}
