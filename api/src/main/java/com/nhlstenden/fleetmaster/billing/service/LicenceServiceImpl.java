package com.nhlstenden.fleetmaster.billing.service;

import java.math.BigDecimal;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nhlstenden.fleetmaster.billing.dto.LicenceLevelResponse;
import com.nhlstenden.fleetmaster.billing.dto.LicenceResponse;
import com.nhlstenden.fleetmaster.billing.entity.ActiveLicence;
import com.nhlstenden.fleetmaster.billing.repository.ActiveLicenceRepository;
import com.nhlstenden.fleetmaster.billing.repository.CompanyInvitationRepository;
import com.nhlstenden.fleetmaster.billing.repository.LicenceLevelRepository;
import com.nhlstenden.fleetmaster.billing.repository.LicenceProcedures;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;

@Service
public class LicenceServiceImpl implements LicenceService
{
    // Invitation discount: 10% for 3 months for both companies (business rule, see integrity.md)
    static final BigDecimal INVITATION_DISCOUNT_PERCENTAGE = new BigDecimal("10.00");
    static final int INVITATION_DISCOUNT_MONTHS = 3;

    private static final Logger log = LoggerFactory.getLogger(LicenceServiceImpl.class);

    private final ActiveLicenceRepository activeLicences;
    private final LicenceProcedures licenceProcedures;
    private final LicenceLevelRepository licenceLevels;
    private final CompanyInvitationRepository invitations;

    public LicenceServiceImpl(ActiveLicenceRepository activeLicences, LicenceProcedures licenceProcedures,
                              LicenceLevelRepository licenceLevels, CompanyInvitationRepository invitations)
    {
        this.activeLicences = activeLicences;
        this.licenceProcedures = licenceProcedures;
        this.licenceLevels = licenceLevels;
        this.invitations = invitations;
    }

    @Override
    public LicenceResponse getActiveLicence(Integer companyId)
    {
        return this.activeLicences.findById(companyId)
                .map(LicenceResponse::from)
                .orElseThrow(() -> new NotFoundException("Your company has no active licence"));
    }

    @Override
    public void checkCanAdd(Integer companyId, LimitType type, long currentCount)
    {
        ActiveLicence licence = this.activeLicences.findById(companyId)
                .orElseThrow(() -> new ConflictException(
                        "Your company has no active licence, so no " + type.label() + " can be added"));

        int max = type.maxFor(licence);
        if (currentCount >= max)
        {
            throw new ConflictException("Licence limit reached: your " + licence.getLevelName()
                    + " licence allows at most " + max + " " + type.label()
                    + ". Upgrade your licence to add more.");
        }
    }

    @Override
    @Transactional // joins the caller's transaction (registration); starts one if called on its own
    public void startTrial(Integer companyId)
    {
        this.licenceProcedures.startTrial(companyId);
    }

    @Override
    public List<LicenceLevelResponse> getLevels()
    {
        return this.licenceLevels.findAllByOrderByMonthlyPriceAsc().stream()
                .map(LicenceLevelResponse::from)
                .toList();
    }

    /**
     * Deliberately NOT @Transactional: both procedures start and commit their own transaction.
     * Inside a Spring transaction their START TRANSACTION would silently commit Spring's work.
     * Step 1 (the new licence) is committed before step 2 (the discount). If step 2 fails, the
     * paid licence stays and the discount can still be activated later; the error is logged.
     */
    @Override
    public LicenceResponse changeLevel(Integer companyId, String levelCode)
    {
        this.licenceProcedures.changeLevel(companyId, levelCode);

        // Use case: the discount starts once an INVITED company activates a paid licence.
        this.invitations.findFirstByInvitedCompanyIdAndStatus(companyId, "ACCEPTED")
                .ifPresent(invitation -> {
                    try
                    {
                        this.licenceProcedures.activateInvitationDiscount(invitation.getId(),
                                INVITATION_DISCOUNT_PERCENTAGE, INVITATION_DISCOUNT_MONTHS);
                    }
                    catch (ConflictException ex)
                    {
                        log.warn("Invitation discount for invitation {} not activated: {}",
                                invitation.getId(), ex.getMessage());
                    }
                });

        return getActiveLicence(companyId);
    }
}
