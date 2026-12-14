package com.falcon.booking.feature.boarding.controller;

import com.falcon.booking.common.enums.BoardingPassStatus;
import com.falcon.booking.common.enums.SeatClass;
import com.falcon.booking.feature.boarding.dto.BoardingPassValidationResponseDto;
import com.falcon.booking.feature.boarding.exception.BoardingPassNotFoundException;
import com.falcon.booking.feature.boarding.service.BoardingService;
import com.falcon.booking.feature.reservation.exception.InvalidReservationAccessException;
import com.falcon.booking.feature.reservation.exception.PassengerReservationNotFoundException;
import com.falcon.booking.persistence.entity.PassengerReservationEntity;
import com.falcon.booking.persistence.entity.ReservationEntity;
import com.falcon.booking.persistence.entity.UserEntity;
import com.falcon.booking.persistence.repository.PassengerReservationRepository;
import com.falcon.booking.persistence.repository.ReservationRepository;
import com.falcon.booking.security.config.SecurityConfig;
import com.falcon.booking.security.evaluator.ReservationSecurityEvaluator;
import com.falcon.booking.security.jwt.JwtPayload;
import com.falcon.booking.security.jwt.JwtUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(BoardingController.class)
@Import({SecurityConfig.class, ReservationSecurityEvaluator.class})
class BoardingControllerIT {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private BoardingService boardingService;

    @MockitoBean
    private ReservationRepository reservationRepository;

    @MockitoBean
    private PassengerReservationRepository passengerReservationRepository;

    private Authentication adminAuth() {
        JwtPayload payload = new JwtPayload(99L, "admin@test.com", List.of("ADMIN"));
        return new UsernamePasswordAuthenticationToken(
                payload, null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
    }

    private Authentication clientAuth(Long userId, String email) {
        JwtPayload payload = new JwtPayload(userId, email, List.of("CLIENT"));
        return new UsernamePasswordAuthenticationToken(
                payload, null, List.of(new SimpleGrantedAuthority("ROLE_CLIENT")));
    }

    @DisplayName("Should return 401 when anonymous validates boarding pass")
    @Test
    void shouldReturn401_validateBoardingPass_anonymous() throws Exception {
        mockMvc.perform(get("/v1/boarding-passes/{qrToken}", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @DisplayName("Should return 403 when CLIENT validates boarding pass")
    @Test
    void shouldReturn403_validateBoardingPass_client() throws Exception {
        mockMvc.perform(get("/v1/boarding-passes/{qrToken}", UUID.randomUUID())
                        .with(authentication(clientAuth(1L, "client@test.com"))))
                .andExpect(status().isForbidden());
    }

    @DisplayName("Should return 200 OK and boarding pass details on validation for ADMIN")
    @Test
    void shouldReturn200_validateBoardingPass() throws Exception {
        UUID qrToken = UUID.randomUUID();
        BoardingPassValidationResponseDto responseDto = new BoardingPassValidationResponseDto(
                qrToken, "ANA PEREZ", "12345", "AV1234",
                "BOG", "MDE", OffsetDateTime.now().plusHours(2),
                SeatClass.ECONOMY, 12, "3B", BoardingPassStatus.ISSUED);

        given(boardingService.validate(qrToken)).willReturn(responseDto);

        ResultActions response = mockMvc.perform(get("/v1/boarding-passes/{qrToken}", qrToken)
                .with(authentication(adminAuth())));

        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.qrToken").value(qrToken.toString()))
                .andExpect(jsonPath("$.passengerName").value("ANA PEREZ"))
                .andExpect(jsonPath("$.flightNumber").value("AV1234"))
                .andExpect(jsonPath("$.seatClass").value("ECONOMY"))
                .andExpect(jsonPath("$.seatLabel").value("3B"))
                .andExpect(jsonPath("$.status").value("ISSUED"));
    }

    @DisplayName("Should return 404 when boarding pass is not found")
    @Test
    void shouldReturn404_validateBoardingPass() throws Exception {
        UUID qrToken = UUID.randomUUID();
        given(boardingService.validate(qrToken)).willThrow(new BoardingPassNotFoundException(qrToken));

        ResultActions response = mockMvc.perform(get("/v1/boarding-passes/{qrToken}", qrToken)
                .with(authentication(adminAuth())));

        response.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("boarding-pass-not-found"));
    }

    @DisplayName("Should return 401 when anonymous boards passenger via QR")
    @Test
    void shouldReturn401_boardPassengerViaQr_anonymous() throws Exception {
        mockMvc.perform(patch("/v1/boarding-passes/board/{qrToken}", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @DisplayName("Should return 403 when CLIENT boards passenger via QR")
    @Test
    void shouldReturn403_boardPassengerViaQr_client() throws Exception {
        mockMvc.perform(patch("/v1/boarding-passes/board/{qrToken}", UUID.randomUUID())
                        .with(authentication(clientAuth(1L, "client@test.com"))))
                .andExpect(status().isForbidden());
    }

    @DisplayName("Should return 200 OK when passenger is boarded via QR by ADMIN")
    @Test
    void shouldReturn200_boardPassengerViaQr() throws Exception {
        UUID qrToken = UUID.randomUUID();

        ResultActions response = mockMvc.perform(patch("/v1/boarding-passes/board/{qrToken}", qrToken)
                .with(authentication(adminAuth())));

        response.andExpect(status().isOk());
    }

    @DisplayName("Should return 200 and PDF when ADMIN downloads boarding pass")
    @Test
    void shouldReturn200_downloadBoardingPass_admin() throws Exception {
        Long passengerReservationId = 10L;
        byte[] pdfBytes = {1, 2, 3, 4, 5};

        given(boardingService.generatePdf(passengerReservationId)).willReturn(pdfBytes);

        ResultActions response = mockMvc.perform(get("/v1/boarding-passes/{passengerReservationId}/download", passengerReservationId)
                .with(authentication(adminAuth())));

        response.andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(content().bytes(pdfBytes));
    }

    @DisplayName("Should return 200 and PDF when owner CLIENT downloads boarding pass")
    @Test
    void shouldReturn200_downloadBoardingPass_ownerClient() throws Exception {
        Long passengerReservationId = 10L;
        byte[] pdfBytes = {1, 2, 3, 4, 5};
        UserEntity owner = new UserEntity();
        owner.setId(1L);
        ReservationEntity reservation = new ReservationEntity();
        reservation.setUser(owner);
        PassengerReservationEntity passengerReservation = new PassengerReservationEntity(null, reservation, 1, SeatClass.ECONOMY);

        given(passengerReservationRepository.findById(passengerReservationId)).willReturn(Optional.of(passengerReservation));
        given(boardingService.generatePdf(passengerReservationId)).willReturn(pdfBytes);

        mockMvc.perform(get("/v1/boarding-passes/{passengerReservationId}/download", passengerReservationId)
                        .with(authentication(clientAuth(1L, "owner@test.com"))))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(content().bytes(pdfBytes));
    }

    @DisplayName("Should return 403 Forbidden when another CLIENT downloads someone else's boarding pass")
    @Test
    void shouldReturn403_downloadBoardingPass_otherClient() throws Exception {
        Long passengerReservationId = 10L;
        UserEntity owner = new UserEntity();
        owner.setId(1L);
        ReservationEntity reservation = new ReservationEntity();
        reservation.setUser(owner);
        PassengerReservationEntity passengerReservation = new PassengerReservationEntity(null, reservation, 1, SeatClass.ECONOMY);

        given(passengerReservationRepository.findById(passengerReservationId)).willReturn(Optional.of(passengerReservation));

        mockMvc.perform(get("/v1/boarding-passes/{passengerReservationId}/download", passengerReservationId)
                        .with(authentication(clientAuth(2L, "other@test.com"))))
                .andExpect(status().isForbidden());
    }

    @DisplayName("Should return 200 and PDF when guest downloads boarding pass with valid contactEmail")
    @Test
    void shouldReturn200_downloadBoardingPass_guestWithContactEmail() throws Exception {
        Long passengerReservationId = 10L;
        byte[] pdfBytes = {1, 2, 3, 4, 5};

        given(boardingService.generatePdf(passengerReservationId)).willReturn(pdfBytes);

        mockMvc.perform(get("/v1/boarding-passes/{passengerReservationId}/download", passengerReservationId)
                        .param("contactEmail", "guest@test.com"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/pdf"))
                .andExpect(content().bytes(pdfBytes));

        then(boardingService).should().validateGuestAccess(passengerReservationId, "guest@test.com");
    }

    @DisplayName("Should return 404 when guest downloads boarding pass without contactEmail")
    @Test
    void shouldReturn404_downloadBoardingPass_guestWithoutContactEmail() throws Exception {
        mockMvc.perform(get("/v1/boarding-passes/{passengerReservationId}/download", 10L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("invalid-reservation-access"));
    }

    @DisplayName("Should return 404 when guest downloads boarding pass with invalid contactEmail")
    @Test
    void shouldReturn404_downloadBoardingPass_guestWithInvalidContactEmail() throws Exception {
        willThrow(new InvalidReservationAccessException())
                .given(boardingService).validateGuestAccess(10L, "wrong@test.com");

        mockMvc.perform(get("/v1/boarding-passes/{passengerReservationId}/download", 10L)
                        .param("contactEmail", "wrong@test.com"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("invalid-reservation-access"));
    }

    @DisplayName("Should return 404 when downloading boarding pass for non-existent reservation")
    @Test
    void shouldReturn404_downloadBoardingPass() throws Exception {
        Long passengerReservationId = 99L;

        given(boardingService.generatePdf(passengerReservationId))
                .willThrow(new PassengerReservationNotFoundException(passengerReservationId));

        ResultActions response = mockMvc.perform(get("/v1/boarding-passes/{passengerReservationId}/download", passengerReservationId)
                .with(authentication(adminAuth())));

        response.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("passenger-reservation-does-not-exist"));
    }
}
