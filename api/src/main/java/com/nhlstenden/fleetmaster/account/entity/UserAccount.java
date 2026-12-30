package com.nhlstenden.fleetmaster.account.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "user_account")
public class UserAccount
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Integer id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AccountStatus status = AccountStatus.PENDING_VERIFICATION;

    @Column(name = "activated_at")
    private LocalDateTime activatedAt;

    @Column(name = "blocked_until")
    private LocalDateTime blockedUntil;

    @Column(name = "failed_login_attempts", nullable = false)
    private int failedLoginAttempts;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "role_id", nullable = false)
    private AppRole role;

    // The warehouse a WAREHOUSE employee works at (V2). Read-only here: set when the user is created.
    @Column(name = "location_id", insertable = false, updatable = false)
    private Integer locationId;

    protected UserAccount()
    {
    }

    public UserAccount(String email, String passwordHash, String fullName, Company company, AppRole role)
    {
        this.email = email;
        this.passwordHash = passwordHash;
        this.fullName = fullName;
        this.company = company;
        this.role = role;
    }

    public Integer getId()
    {
        return id;
    }

    public String getEmail()
    {
        return email;
    }

    public String getPasswordHash()
    {
        return passwordHash;
    }

    public String getFullName()
    {
        return fullName;
    }

    public AccountStatus getStatus()
    {
        return status;
    }

    public LocalDateTime getBlockedUntil()
    {
        return blockedUntil;
    }

    public int getFailedLoginAttempts()
    {
        return failedLoginAttempts;
    }

    public Company getCompany()
    {
        return company;
    }

    public AppRole getRole()
    {
        return role;
    }

    public Integer getLocationId()
    {
        return locationId;
    }

    public void activate(LocalDateTime now)
    {
        status = AccountStatus.ACTIVE;
        activatedAt = now;
    }

    public boolean isBlocked(LocalDateTime now)
    {
        return blockedUntil != null && blockedUntil.isAfter(now);
    }

    public void recordFailedLogin(int maximumAttempts, LocalDateTime blockedUntil)
    {
        failedLoginAttempts++;
        if (failedLoginAttempts >= maximumAttempts)
        {
            this.blockedUntil = blockedUntil;
            failedLoginAttempts = 0;
        }
    }

    public void recordSuccessfulLogin()
    {
        failedLoginAttempts = 0;
        blockedUntil = null;
    }
}
