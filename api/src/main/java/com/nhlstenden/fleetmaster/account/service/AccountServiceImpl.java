package com.nhlstenden.fleetmaster.account.service;

import com.nhlstenden.fleetmaster.account.dto.AuthResponse;
import com.nhlstenden.fleetmaster.account.dto.LoginRequest;
import com.nhlstenden.fleetmaster.account.dto.RegisterRequest;
import com.nhlstenden.fleetmaster.account.dto.RegistrationResponse;
import com.nhlstenden.fleetmaster.account.entity.AccountStatus;
import com.nhlstenden.fleetmaster.account.entity.AppRole;
import com.nhlstenden.fleetmaster.account.entity.Company;
import com.nhlstenden.fleetmaster.account.entity.EmailVerificationToken;
import com.nhlstenden.fleetmaster.account.entity.UserAccount;
import com.nhlstenden.fleetmaster.account.exception.AccountException;
import com.nhlstenden.fleetmaster.account.repository.AppRoleRepository;
import com.nhlstenden.fleetmaster.account.repository.CompanyRepository;
import com.nhlstenden.fleetmaster.account.repository.EmailVerificationTokenRepository;
import com.nhlstenden.fleetmaster.account.repository.UserAccountRepository;
import com.nhlstenden.fleetmaster.billing.service.LicenceService;
import com.nhlstenden.fleetmaster.config.SecurityProperties;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class AccountServiceImpl implements AccountService
{
    private final CompanyRepository companies;
    private final UserAccountRepository users;
    private final AppRoleRepository roles;
    private final EmailVerificationTokenRepository verificationTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final VerificationNotifier notifier;
    private final SecurityProperties security;
    private final LicenceService licenceService;
    private final SecureRandom secureRandom = new SecureRandom();

    public AccountServiceImpl(CompanyRepository companies, UserAccountRepository users,
                              AppRoleRepository roles, EmailVerificationTokenRepository verificationTokens,
                              PasswordEncoder passwordEncoder, JwtService jwtService,
                              VerificationNotifier notifier, SecurityProperties security,
                              LicenceService licenceService)
    {
        this.companies = companies;
        this.users = users;
        this.roles = roles;
        this.verificationTokens = verificationTokens;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.notifier = notifier;
        this.security = security;
        this.licenceService = licenceService;
    }

    @Transactional
    @Override
    public RegistrationResponse register(RegisterRequest request)
    {
        String email = normalizeEmail(request.email());
        if (users.existsByEmailIgnoreCase(email))
        {
            throw new AccountException(HttpStatus.CONFLICT, "An account with this email already exists");
        }

        AppRole adminRole = roles.findByCode("COMPANY_ADMIN")
                .orElseThrow(() -> new IllegalStateException("COMPANY_ADMIN reference role is missing"));
        Company company = companies.save(new Company(request.companyName().trim(), email));
        // Use case: new organisations start with a 90-day trial. Same transaction as the
        // registration, so a company never exists without its trial (Member 4, billing).
        licenceService.startTrial(company.getId());
        UserAccount admin = users.save(new UserAccount(email, passwordEncoder.encode(request.password()),
                request.administratorName().trim(), company, adminRole));

        String rawToken = newToken();
        LocalDateTime expiresAt = now().plusHours(security.verificationTokenHours());
        verificationTokens.save(new EmailVerificationToken(hash(rawToken), admin, expiresAt));
        notifier.send(email, rawToken);
        return new RegistrationResponse(company.getId(),
                "Company registered. Use the verification link written to the API log.");
    }

    @Transactional
    @Override
    public void verifyEmail(String rawToken)
    {
        if (rawToken == null || rawToken.isBlank())
        {
            throw new AccountException(HttpStatus.BAD_REQUEST, "Verification token is required");
        }
        EmailVerificationToken token = verificationTokens.findByTokenHash(hash(rawToken))
                .orElseThrow(() -> new AccountException(HttpStatus.BAD_REQUEST, "Verification token is invalid"));
        LocalDateTime now = now();
        if (!token.isUsable(now))
        {
            throw new AccountException(HttpStatus.BAD_REQUEST, "Verification token is expired or already used");
        }
        UserAccount user = token.getUser();
        user.activate(now);
        user.getCompany().activate();
        token.markUsed(now);
    }

    @Transactional(noRollbackFor = AccountException.class)
    @Override
    public AuthResponse login(LoginRequest request)
    {
        UserAccount user = users.findByEmailIgnoreCase(normalizeEmail(request.email()))
                .orElseThrow(() -> invalidCredentials());
        LocalDateTime now = now();
        if (user.isBlocked(now))
        {
            throw new AccountException(HttpStatus.LOCKED, "Account is temporarily blocked; try again later");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash()))
        {
            user.recordFailedLogin(security.maxLoginAttempts(), now.plusMinutes(security.loginBlockMinutes()));
            users.save(user);
            throw invalidCredentials();
        }
        if (user.getStatus() != AccountStatus.ACTIVE || user.getCompany().getStatus() != AccountStatus.ACTIVE)
        {
            throw new AccountException(HttpStatus.FORBIDDEN, "Verify the account before signing in");
        }
        user.recordSuccessfulLogin();
        String accessToken = jwtService.createAccessToken(user);
        return new AuthResponse(accessToken, "Bearer", security.accessTokenMinutes() * 60,
                AuthResponse.UserProfile.from(user));
    }

    @Transactional(readOnly = true)
    @Override
    public AuthResponse.UserProfile profile(String email)
    {
        return users.findByEmailIgnoreCase(normalizeEmail(email))
                .map(AuthResponse.UserProfile::from)
                .orElseThrow(() -> new AccountException(HttpStatus.NOT_FOUND, "Account not found"));
    }

    private AccountException invalidCredentials()
    {
        return new AccountException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
    }

    private String newToken()
    {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String value)
    {
        try
        {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible)
        {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private String normalizeEmail(String email)
    {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private LocalDateTime now()
    {
        return LocalDateTime.now(ZoneOffset.UTC);
    }
}
