package com.nhlstenden.fleetmaster.billing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.nhlstenden.fleetmaster.billing.dto.InvitationResponse;
import com.nhlstenden.fleetmaster.billing.entity.CompanyInvitation;
import com.nhlstenden.fleetmaster.billing.repository.CompanyInvitationRepository;
import com.nhlstenden.fleetmaster.billing.repository.InvitationProcedures;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;

// Unit tests: repository, procedures and notifier are Mockito mocks, so no database is needed.
@ExtendWith(MockitoExtension.class)
class InvitationServiceImplTests
{
    private static final int INVITER = 1;
    private static final int NEW_COMPANY = 2;
    private static final String EMAIL = "boss@newcompany.nl";

    @Mock private CompanyInvitationRepository invitations;
    @Mock private InvitationProcedures invitationProcedures;
    @Mock private InvitationNotifier notifier;

    @InjectMocks private InvitationServiceImpl invitationService;

    private static CompanyInvitation sentInvitation()
    {
        return new CompanyInvitation(7, INVITER, "Old Transport BV", EMAIL, null, null,
                LocalDateTime.of(2026, 12, 10, 15, 0), null, LocalDate.of(2027, 1, 9), "SENT");
    }

    private static CompanyInvitation acceptedInvitation()
    {
        return new CompanyInvitation(7, INVITER, "Old Transport BV", EMAIL, NEW_COMPANY, "New Logistics BV",
                LocalDateTime.of(2026, 12, 10, 15, 0), LocalDateTime.of(2026, 12, 11, 9, 0),
                LocalDate.of(2027, 1, 9), "ACCEPTED");
    }

    @Test
    void sendStoresTheInvitationWithANormalisedEmailAndNotifies()
    {
        when(this.invitations.findByInvitingCompanyIdAndInvitedEmail(INVITER, EMAIL))
                .thenReturn(Optional.of(sentInvitation()));

        InvitationResponse response = this.invitationService.send(INVITER, "  Boss@NewCompany.nl ");

        verify(this.invitationProcedures).send(INVITER, EMAIL);
        verify(this.notifier).send(EMAIL, "Old Transport BV");
        assertThat(response.status()).isEqualTo("SENT");
        assertThat(response.validUntil()).isEqualTo(LocalDate.of(2027, 1, 9));
    }

    @Test
    void sendPassesARuleFromTheProcedureOnAsConflictAndDoesNotNotify()
    {
        doThrow(new ConflictException("Your company has already invited this email address"))
                .when(this.invitationProcedures).send(INVITER, EMAIL);

        assertThatThrownBy(() -> this.invitationService.send(INVITER, EMAIL))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already invited");
        verify(this.notifier, never()).send(anyString(), anyString());
    }

    @Test
    void sentListsTheInvitationsOfMyCompany()
    {
        when(this.invitations.findByInvitingCompanyIdOrderBySentAtDesc(INVITER))
                .thenReturn(List.of(sentInvitation()));

        assertThat(this.invitationService.sent(INVITER)).extracting(InvitationResponse::invitedEmail)
                .containsExactly(EMAIL);
    }

    @Test
    void receivedLooksUpByTheNormalisedAdminEmail()
    {
        when(this.invitations.findByInvitedEmailOrderBySentAtDesc(EMAIL)).thenReturn(List.of(sentInvitation()));

        assertThat(this.invitationService.received("BOSS@newcompany.nl")).hasSize(1);
    }

    @Test
    void acceptCallsTheProcedureAndReturnsTheAcceptedInvitation()
    {
        when(this.invitations.findById(7))
                .thenReturn(Optional.of(sentInvitation()), Optional.of(acceptedInvitation()));

        InvitationResponse response = this.invitationService.accept(7, NEW_COMPANY, EMAIL);

        verify(this.invitationProcedures).accept(7, NEW_COMPANY, EMAIL);
        assertThat(response.status()).isEqualTo("ACCEPTED");
        assertThat(response.invitedCompanyName()).isEqualTo("New Logistics BV");
    }

    @Test
    void acceptOfAnInvitationForSomeoneElseIs404AndChangesNothing()
    {
        when(this.invitations.findById(7)).thenReturn(Optional.of(sentInvitation()));

        assertThatThrownBy(() -> this.invitationService.accept(7, 3, "other@company.nl"))
                .isInstanceOf(NotFoundException.class);
        verify(this.invitationProcedures, never()).accept(anyInt(), anyInt(), any());
    }

    @Test
    void acceptOfAnUnknownInvitationIs404()
    {
        when(this.invitations.findById(99)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> this.invitationService.accept(99, NEW_COMPANY, EMAIL))
                .isInstanceOf(NotFoundException.class);
    }
}
