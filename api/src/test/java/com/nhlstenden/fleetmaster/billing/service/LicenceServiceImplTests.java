package com.nhlstenden.fleetmaster.billing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.nhlstenden.fleetmaster.billing.dto.LicenceResponse;
import com.nhlstenden.fleetmaster.billing.entity.ActiveLicence;
import com.nhlstenden.fleetmaster.billing.repository.ActiveLicenceRepository;
import com.nhlstenden.fleetmaster.billing.repository.CompanyInvitationRepository;
import com.nhlstenden.fleetmaster.billing.repository.LicenceLevelRepository;
import com.nhlstenden.fleetmaster.billing.repository.LicenceProcedures;
import com.nhlstenden.fleetmaster.billing.entity.CompanyInvitation;
import com.nhlstenden.fleetmaster.billing.entity.LicenceLevel;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;

// Unit tests: the repository is a Mockito mock, so no database is needed.
@ExtendWith(MockitoExtension.class)
class LicenceServiceImplTests
{
    private static final int COMPANY_ID = 1;

    @Mock
    private ActiveLicenceRepository activeLicences;

    @Mock
    private LicenceProcedures licenceProcedures;

    @Mock
    private LicenceLevelRepository licenceLevels;

    @Mock
    private CompanyInvitationRepository invitations;

    @InjectMocks
    private LicenceServiceImpl licenceService;

    // Basic: max 5 vehicles, 10 drivers, 50 active orders
    private ActiveLicence basicLicence()
    {
        return new ActiveLicence(COMPANY_ID, 10, "BASIC", "Basic", new BigDecimal("49.00"),
                5, 10, 50, LocalDate.of(2026, 12, 1), null, false, null, null);
    }

    @Test
    void getActiveLicenceReturnsTheCompanysLicence()
    {
        when(this.activeLicences.findById(COMPANY_ID)).thenReturn(Optional.of(basicLicence()));

        LicenceResponse response = this.licenceService.getActiveLicence(COMPANY_ID);

        assertThat(response.levelCode()).isEqualTo("BASIC");
        assertThat(response.maxVehicles()).isEqualTo(5);
        assertThat(response.trial()).isFalse();
    }

    @Test
    void getActiveLicenceWithoutLicenceThrowsNotFound()
    {
        when(this.activeLicences.findById(COMPANY_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> this.licenceService.getActiveLicence(COMPANY_ID))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("no active licence");
    }

    @Test
    void checkCanAddBelowTheLimitIsAllowed()
    {
        when(this.activeLicences.findById(COMPANY_ID)).thenReturn(Optional.of(basicLicence()));

        assertThatCode(() -> this.licenceService.checkCanAdd(COMPANY_ID, LimitType.VEHICLES, 4))
                .doesNotThrowAnyException();
    }

    @Test
    void checkCanAddAtTheLimitThrowsConflict()
    {
        when(this.activeLicences.findById(COMPANY_ID)).thenReturn(Optional.of(basicLicence()));

        assertThatThrownBy(() -> this.licenceService.checkCanAdd(COMPANY_ID, LimitType.VEHICLES, 5))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("at most 5 vehicles");
    }

    @Test
    void checkCanAddUsesTheLimitOfTheRequestedType()
    {
        when(this.activeLicences.findById(COMPANY_ID)).thenReturn(Optional.of(basicLicence()));

        assertThatCode(() -> this.licenceService.checkCanAdd(COMPANY_ID, LimitType.DRIVERS, 9))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> this.licenceService.checkCanAdd(COMPANY_ID, LimitType.ACTIVE_ORDERS, 50))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("at most 50 active transport orders");
    }

    @Test
    void checkCanAddWithoutLicenceThrowsConflict()
    {
        when(this.activeLicences.findById(COMPANY_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> this.licenceService.checkCanAdd(COMPANY_ID, LimitType.VEHICLES, 0))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("no active licence");
    }

    @Test
    void startTrialCallsTheStoredProcedureForThatCompany()
    {
        this.licenceService.startTrial(COMPANY_ID);

        verify(this.licenceProcedures).startTrial(COMPANY_ID);
    }

    // ---- Task 5: change licence level ----

    private ActiveLicence professionalLicence()
    {
        return new ActiveLicence(COMPANY_ID, 11, "PROFESSIONAL", "Professional", new BigDecimal("149.00"),
                25, 50, 250, LocalDate.of(2026, 12, 10), null, false, null, null);
    }

    @Test
    void getLevelsReturnsThePriceList()
    {
        when(this.licenceLevels.findAllByOrderByMonthlyPriceAsc()).thenReturn(List.of(
                new LicenceLevel("BASIC", "Basic", new BigDecimal("49.00"), 5, 10, 50),
                new LicenceLevel("PROFESSIONAL", "Professional", new BigDecimal("149.00"), 25, 50, 250)));

        assertThat(this.licenceService.getLevels()).extracting("code").containsExactly("BASIC", "PROFESSIONAL");
    }

    @Test
    void changeLevelWithoutInvitationOnlyChangesTheLicence()
    {
        when(this.invitations.findFirstByInvitedCompanyIdAndStatus(COMPANY_ID, "ACCEPTED")).thenReturn(Optional.empty());
        when(this.activeLicences.findById(COMPANY_ID)).thenReturn(Optional.of(professionalLicence()));

        LicenceResponse response = this.licenceService.changeLevel(COMPANY_ID, "PROFESSIONAL");

        verify(this.licenceProcedures).changeLevel(COMPANY_ID, "PROFESSIONAL");
        verify(this.licenceProcedures, never()).activateInvitationDiscount(anyInt(), any(), anyInt());
        assertThat(response.levelCode()).isEqualTo("PROFESSIONAL");
        assertThat(response.trial()).isFalse();
    }

    @Test
    void changeLevelOfAnInvitedCompanyActivatesTheDiscountForBoth()
    {
        CompanyInvitation accepted = new CompanyInvitation(7, 2, "Old Transport BV", "boss@new.nl", COMPANY_ID,
                "New Logistics BV", LocalDateTime.of(2026, 12, 10, 15, 0), LocalDateTime.of(2026, 12, 10, 16, 0),
                LocalDate.of(2027, 1, 9), "ACCEPTED");
        when(this.invitations.findFirstByInvitedCompanyIdAndStatus(COMPANY_ID, "ACCEPTED")).thenReturn(Optional.of(accepted));
        when(this.activeLicences.findById(COMPANY_ID)).thenReturn(Optional.of(professionalLicence()));

        this.licenceService.changeLevel(COMPANY_ID, "PROFESSIONAL");

        verify(this.licenceProcedures).activateInvitationDiscount(7,
                LicenceServiceImpl.INVITATION_DISCOUNT_PERCENTAGE, LicenceServiceImpl.INVITATION_DISCOUNT_MONTHS);
    }

    @Test
    void changeLevelRefusedByTheProcedureIs409AndNoDiscountIsTried()
    {
        doThrow(new ConflictException("Your company has 7 vehicles; the Basic licence allows at most 5. Remove vehicles first."))
                .when(this.licenceProcedures).changeLevel(COMPANY_ID, "BASIC");

        assertThatThrownBy(() -> this.licenceService.changeLevel(COMPANY_ID, "BASIC"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("at most 5");
        verify(this.licenceProcedures, never()).activateInvitationDiscount(anyInt(), any(), anyInt());
    }
}
