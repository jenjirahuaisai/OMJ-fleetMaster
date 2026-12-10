package com.nhlstenden.fleetmaster.billing.controller;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.nhlstenden.fleetmaster.billing.dto.InvitationResponse;
import com.nhlstenden.fleetmaster.billing.service.InvitationService;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;

/**
 * Security + web layer of the invitations API: real SecurityConfig, controller and error
 * handler, a fake InvitationService and a fake JWT (no database needed).
 */
@SpringBootTest
@AutoConfigureMockMvc
class InvitationControllerTests
{
    private static final String ADMIN_EMAIL = "boss@newcompany.nl";

    @Autowired private MockMvc mockMvc;

    @MockitoBean private InvitationService invitationService;

    /** A fake token for company 1 whose subject (login email) is ADMIN_EMAIL. */
    private static JwtRequestPostProcessor as(String role)
    {
        return jwt().jwt(token -> token.subject(ADMIN_EMAIL).claim("company_id", 1))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static InvitationResponse invitation(String status)
    {
        return new InvitationResponse(7, "Old Transport BV", "friend@other.nl", null,
                LocalDateTime.of(2026, 12, 10, 15, 0), null, LocalDate.of(2027, 1, 9), status);
    }

    @Test
    void withoutTokenSendingIs401() throws Exception
    {
        this.mockMvc.perform(post("/api/v1/invitations")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"friend@other.nl\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void plannerMayNotInvite() throws Exception
    {
        this.mockMvc.perform(post("/api/v1/invitations").with(as("PLANNER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"friend@other.nl\"}"))
                .andExpect(status().isForbidden());

        verify(this.invitationService, never()).send(anyInt(), anyString());
    }

    @Test
    void adminSendsAnInvitationFor201() throws Exception
    {
        when(this.invitationService.send(1, "friend@other.nl")).thenReturn(invitation("SENT"));

        this.mockMvc.perform(post("/api/v1/invitations").with(as("COMPANY_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"friend@other.nl\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.status").value("SENT"));
    }

    @Test
    void invalidEmailIs400WithTheFieldError() throws Exception
    {
        this.mockMvc.perform(post("/api/v1/invitations").with(as("COMPANY_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("email"));

        verify(this.invitationService, never()).send(anyInt(), anyString());
    }

    @Test
    void sameAddressTwiceIs409WithTheRuleAsMessage() throws Exception
    {
        when(this.invitationService.send(1, "friend@other.nl"))
                .thenThrow(new ConflictException("Your company has already invited this email address"));

        this.mockMvc.perform(post("/api/v1/invitations").with(as("COMPANY_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"friend@other.nl\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Your company has already invited this email address"));
    }

    @Test
    void sentListsTheInvitationsOfTheCompanyInTheToken() throws Exception
    {
        when(this.invitationService.sent(1)).thenReturn(List.of(invitation("SENT")));

        this.mockMvc.perform(get("/api/v1/invitations/sent").with(as("COMPANY_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].invitedEmail").value("friend@other.nl"));
    }

    @Test
    void receivedUsesTheEmailFromTheToken() throws Exception
    {
        when(this.invitationService.received(ADMIN_EMAIL)).thenReturn(List.of(invitation("SENT")));

        this.mockMvc.perform(get("/api/v1/invitations/received").with(as("COMPANY_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].invitingCompanyName").value("Old Transport BV"));
    }

    @Test
    void acceptReturnsTheAcceptedInvitation() throws Exception
    {
        when(this.invitationService.accept(7, 1, ADMIN_EMAIL)).thenReturn(invitation("ACCEPTED"));

        this.mockMvc.perform(post("/api/v1/invitations/7/accept").with(as("COMPANY_ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"));
    }

    @Test
    void acceptOfSomeoneElsesInvitationIs404() throws Exception
    {
        when(this.invitationService.accept(8, 1, ADMIN_EMAIL)).thenThrow(new NotFoundException("Invitation not found"));

        this.mockMvc.perform(post("/api/v1/invitations/8/accept").with(as("COMPANY_ADMIN")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Invitation not found"));
    }
}
