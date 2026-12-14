package com.falcon.booking.security.evaluator;

import com.falcon.booking.persistence.entity.PassengerReservationEntity;
import com.falcon.booking.persistence.entity.ReservationEntity;
import com.falcon.booking.persistence.repository.PassengerReservationRepository;
import com.falcon.booking.persistence.repository.ReservationRepository;
import com.falcon.booking.security.jwt.JwtPayload;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class ReservationSecurityEvaluator {

    private final ReservationRepository reservationRepository;
    private final PassengerReservationRepository passengerReservationRepository;

    public ReservationSecurityEvaluator(ReservationRepository reservationRepository,
                                        PassengerReservationRepository passengerReservationRepository) {
        this.reservationRepository = reservationRepository;
        this.passengerReservationRepository = passengerReservationRepository;
    }

    public boolean isReservationOwnerOrAdmin(String reservationNumber, Authentication authentication) {
        JwtPayload payload = extractJwtPayload(authentication);
        if (payload == null) {
            return false;
        }

        if (payload.roles().contains("ADMIN")) {
            return true;
        }

        Optional<ReservationEntity> reservationOpt = reservationRepository.findByNumber(reservationNumber);
        if (reservationOpt.isEmpty()) {
            return true;
        }

        ReservationEntity reservation = reservationOpt.get();
        return reservation.getUser() != null && reservation.getUser().getId().equals(payload.userId());
    }

    public boolean isPassengerReservationOwnerOrAdmin(Long passengerReservationId, Authentication authentication) {
        JwtPayload payload = extractJwtPayload(authentication);
        if (payload == null) {
            return false;
        }

        if (payload.roles().contains("ADMIN")) {
            return true;
        }

        Optional<PassengerReservationEntity> passengerReservationOpt = passengerReservationRepository.findById(passengerReservationId);
        if (passengerReservationOpt.isEmpty()) {
            return true;
        }

        ReservationEntity reservation = passengerReservationOpt.get().getReservation();
        return reservation.getUser() != null && reservation.getUser().getId().equals(payload.userId());
    }

    private JwtPayload extractJwtPayload(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }

        if (!(authentication.getPrincipal() instanceof JwtPayload payload)) {
            return null;
        }

        return payload;
    }
}
