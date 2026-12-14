package com.falcon.booking.feature.checkIn.service;

import com.falcon.booking.common.enums.PassengerReservationStatus;
import com.falcon.booking.common.enums.SeatClass;
import com.falcon.booking.feature.boarding.service.BoardingEmailService;
import com.falcon.booking.feature.boarding.service.BoardingPassCreationService;
import com.falcon.booking.feature.checkIn.exception.InvalidCheckInPassengerReservationStatusException;
import com.falcon.booking.feature.checkIn.exception.SeatNumberAlreadyTakenException;
import com.falcon.booking.feature.checkIn.exception.SeatNumberOutOfRangeException;
import com.falcon.booking.feature.flight.service.FlightQueryService;
import com.falcon.booking.feature.passenger.service.PassengerService;
import com.falcon.booking.feature.reservation.dto.ResponsePassengerReservationDto;
import com.falcon.booking.feature.reservation.exception.FlightCapacityExceededException;
import com.falcon.booking.feature.reservation.exception.PassengerNotFoundInReservationException;
import com.falcon.booking.feature.reservation.mapper.PassengerReservationMapper;
import com.falcon.booking.feature.reservation.service.ReservationAccessService;
import com.falcon.booking.feature.reservation.service.ReservationQueryService;
import com.falcon.booking.persistence.entity.BoardingPassEntity;
import com.falcon.booking.persistence.entity.FlightEntity;
import com.falcon.booking.persistence.entity.PassengerEntity;
import com.falcon.booking.persistence.entity.PassengerReservationEntity;
import com.falcon.booking.persistence.entity.ReservationEntity;
import com.falcon.booking.persistence.repository.PassengerReservationRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
public class CheckInService {

    private final PassengerService passengerService;
    private final PassengerReservationMapper passengerReservationMapper;
    private final ReservationQueryService reservationQueryService;
    private final ReservationAccessService reservationAccessService;
    private final PassengerReservationRepository passengerReservationRepository;
    private final FlightQueryService flightQueryService;
    private final BoardingPassCreationService boardingPassCreationService;
    private final BoardingEmailService boardingEmailService;

    public CheckInService(PassengerService passengerService,
                          PassengerReservationMapper passengerReservationMapper,
                          ReservationQueryService reservationQueryService,
                          ReservationAccessService reservationAccessService,
                          PassengerReservationRepository passengerReservationRepository,
                          FlightQueryService flightQueryService,
                          BoardingPassCreationService boardingPassCreationService,
                          BoardingEmailService boardingEmailService) {
        this.passengerService = passengerService;
        this.passengerReservationMapper = passengerReservationMapper;
        this.reservationQueryService = reservationQueryService;
        this.reservationAccessService = reservationAccessService;
        this.passengerReservationRepository = passengerReservationRepository;
        this.flightQueryService = flightQueryService;
        this.boardingPassCreationService = boardingPassCreationService;
        this.boardingEmailService = boardingEmailService;
    }

    @Transactional
    public ResponsePassengerReservationDto checkInByIdentificationNumber(String reservationNumber, String contactEmail, String identificationNumber, String countryIsoCode, Integer seatNumber) {
        reservationAccessService.getReservationByNumberAndContactEmail(reservationNumber, contactEmail);
        PassengerEntity passenger = passengerService.getPassengerEntityByIdentificationNumber(identificationNumber, countryIsoCode);
        PassengerReservationEntity checkedInPassenger = checkIn(reservationNumber, passenger, seatNumber);
        BoardingPassEntity boardingPass = boardingPassCreationService.createBoardingPass(checkedInPassenger.getId());
        boardingPass.markAsEmailed();

        Long passengerReservationId = checkedInPassenger.getId();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    boardingEmailService.generateAndSendBoardingPassEmail(passengerReservationId);
                }
            });
        } else {
            boardingEmailService.generateAndSendBoardingPassEmail(passengerReservationId);
        }

        return passengerReservationMapper.toResponseDto(checkedInPassenger);
    }

    public PassengerReservationEntity checkIn(String reservationNumber, PassengerEntity passenger, Integer seatNumber) {
        ReservationEntity reservationEntity = reservationQueryService.getReservationEntityByNumber(reservationNumber);
        FlightEntity flight = flightQueryService.getFlightEntityWithLock(reservationEntity.getFlight().getId());

        PassengerReservationEntity passengerReservation = reservationEntity.getPassengerReservations().stream()
                .filter(pr -> pr.getPassenger().equals(passenger))
                .findFirst()
                .orElseThrow(() ->
                        new PassengerNotFoundInReservationException(passenger.getIdentificationNumber(), passenger.getCountryNationality().getIsoCode(), reservationNumber));

        checkPassengerReservationIsReserved(passengerReservation);

        List<PassengerReservationEntity> allReservations = passengerReservationRepository.findAllByFlight(flight);

        Integer finalSeat = validateOrGenerateSeatNumber(seatNumber, flight, passengerReservation.getSeatClass(), allReservations);
        log.info("Passenger with id: {} has checked in for reservation {}", passenger.getId(), reservationEntity.getNumber());
        return reservationEntity.checkInPassenger(passenger, finalSeat);
    }

    private void checkPassengerReservationIsReserved(PassengerReservationEntity passengerReservation){
        if (!passengerReservation.isReserved()) {
            throw new InvalidCheckInPassengerReservationStatusException(passengerReservation.getStatus());
        }
    }

    private Integer validateOrGenerateSeatNumber(Integer requestedSeatNumber, FlightEntity flight, SeatClass seatClass, List<PassengerReservationEntity> allReservations) {
        int firstClassSeats = flight.getAirplaneType().getFirstClassSeats();
        int totalSeats = flight.getAirplaneType().getTotalSeats();

        int minSeat = seatClass == SeatClass.FIRST_CLASS ? 1 : firstClassSeats + 1;
        int maxSeat = seatClass == SeatClass.FIRST_CLASS ? firstClassSeats : totalSeats;

        Set<Integer> takenSeats = allReservations.stream()
                .filter(pr -> pr.getSeatNumber() != null && !pr.getStatus().equals(PassengerReservationStatus.CANCELED))
                .map(PassengerReservationEntity::getSeatNumber)
                .collect(Collectors.toSet());

        if (requestedSeatNumber != null) {
            if (requestedSeatNumber < minSeat || requestedSeatNumber > maxSeat)
                throw new SeatNumberOutOfRangeException(requestedSeatNumber,minSeat, maxSeat);
            if (takenSeats.contains(requestedSeatNumber))
                throw new SeatNumberAlreadyTakenException(requestedSeatNumber, flight.getId());
            return requestedSeatNumber;
        } else {
            for (int i = minSeat; i <= maxSeat; i++) {
                if (!takenSeats.contains(i)) {
                    return i;
                }
            }
            throw new FlightCapacityExceededException(flight.getId());
        }
    }

    public List<PassengerReservationEntity> getPassengerReservationsByFlight(FlightEntity flight) {
        return passengerReservationRepository.findAllByFlight(flight);
    }
}
