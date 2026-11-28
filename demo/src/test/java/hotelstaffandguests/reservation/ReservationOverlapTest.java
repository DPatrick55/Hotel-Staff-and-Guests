
package hotelstaffandguests.reservation;

import hotelstaffandguests.room.Room;
import hotelstaffandguests.room.RoomRepository;
import hotelstaffandguests.guest.GuestRepository;
import hotelstaffandguests.notification.NotificationService;
import hotelstaffandguests.reservation.dto.ReservationCreateRequest;
import hotelstaffandguests.guest.Guest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ReservationOverlapTest {

    @Test
    void rejectsOverlappingReservation() {

        // Simulam repository-urile si notificările.
        ReservationRepository reservationRepository =
                mock(ReservationRepository.class);

        ReservationGuestRepository reservationGuestRepository =
                mock(ReservationGuestRepository.class);

        RoomRepository roomRepository =
                mock(RoomRepository.class);

        GuestRepository guestRepository =
                mock(GuestRepository.class);

        NotificationService notificationService =
                mock(NotificationService.class);

        ReservationService service = new ReservationService(
                reservationRepository,
                reservationGuestRepository,
                roomRepository,
                guestRepository,
                notificationService
        );

        // Alegem un interval viitor.
        LocalDate checkIn = LocalDate.now(
                ZoneId.of("Europe/Bucharest")
        ).plusDays(10);

        LocalDate checkOut = checkIn.plusDays(3);

        // Simulam datele unei rezervari noi.
        ReservationCreateRequest request =
                mock(ReservationCreateRequest.class);

        when(request.getRoomId()).thenReturn(1L);
        when(request.getPrimaryGuestId()).thenReturn(1L);
        when(request.getGuestIds()).thenReturn(List.of(1L));
        when(request.getCheckIn()).thenReturn(checkIn);
        when(request.getCheckOut()).thenReturn(checkOut);

        // Simulam o camera activa, cu capacitate suficienta.
        Room room = mock(Room.class, RETURNS_DEEP_STUBS);

        when(room.getId()).thenReturn(1L);
        when(room.getOperationalStatus())
                .thenReturn(Room.OperationalStatus.ACTIVE);
        when(room.getRoomType().getCapacity()).thenReturn(2);

        when(roomRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(room));

        // Simulam existenta unei rezervari care blocheaza
        // intervalul solicitat.
        when(reservationRepository.countBlockingReservations(
                eq(1L),
                eq(checkIn),
                eq(checkOut),
                any(LocalDate.class)
        )).thenReturn(1L);

        // Aplicatia trebuie sa refuze rezervarea.
        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(request)
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        // Nu trebuie salvata nicio rezervare.
        verify(reservationRepository, never())
                .save(any(Reservation.class));

        // Nu trebuie salvati oaspeti sau create notificari.
        verifyNoInteractions(
                reservationGuestRepository,
                guestRepository,
                notificationService
        );
    }

    @Test
    void rejectsReservationWithInvalidDates() {

        ReservationRepository reservationRepository =
                mock(ReservationRepository.class);

        ReservationGuestRepository reservationGuestRepository =
                mock(ReservationGuestRepository.class);

        RoomRepository roomRepository =
                mock(RoomRepository.class);

        GuestRepository guestRepository =
                mock(GuestRepository.class);

        NotificationService notificationService =
                mock(NotificationService.class);

        ReservationService service = new ReservationService(
                reservationRepository,
                reservationGuestRepository,
                roomRepository,
                guestRepository,
                notificationService
        );

        ReservationCreateRequest request =
                mock(ReservationCreateRequest.class);

        LocalDate date = LocalDate.now(
                ZoneId.of("Europe/Bucharest")
        ).plusDays(10);

        when(request.getRoomId()).thenReturn(1L);
        when(request.getPrimaryGuestId()).thenReturn(1L);
        when(request.getCheckIn()).thenReturn(date);
        when(request.getCheckOut()).thenReturn(date);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(request)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                reservationRepository,
                reservationGuestRepository,
                roomRepository,
                guestRepository,
                notificationService
        );
    }

    @Test
    void rejectsReservationWithDuplicateGuests() {

        ReservationRepository reservationRepository =
                mock(ReservationRepository.class);

        ReservationGuestRepository reservationGuestRepository =
                mock(ReservationGuestRepository.class);

        RoomRepository roomRepository =
                mock(RoomRepository.class);

        GuestRepository guestRepository =
                mock(GuestRepository.class);

        NotificationService notificationService =
                mock(NotificationService.class);

        ReservationService service = new ReservationService(
                reservationRepository,
                reservationGuestRepository,
                roomRepository,
                guestRepository,
                notificationService
        );

        ReservationCreateRequest request =
                mock(ReservationCreateRequest.class);

        LocalDate checkIn = LocalDate.now(
                ZoneId.of("Europe/Bucharest")
        ).plusDays(10);

        when(request.getRoomId()).thenReturn(1L);
        when(request.getPrimaryGuestId()).thenReturn(1L);
        when(request.getCheckIn()).thenReturn(checkIn);
        when(request.getCheckOut())
                .thenReturn(checkIn.plusDays(2));

        // Acelasi oaspete apare de doua ori.
        when(request.getGuestIds())
                .thenReturn(List.of(1L, 1L));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(request)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(
                reservationRepository,
                reservationGuestRepository,
                roomRepository,
                guestRepository,
                notificationService
        );
    }

    @Test
    void rejectsReservationExceedingRoomCapacity() {

        ReservationRepository reservationRepository =
                mock(ReservationRepository.class);

        ReservationGuestRepository reservationGuestRepository =
                mock(ReservationGuestRepository.class);

        RoomRepository roomRepository =
                mock(RoomRepository.class);

        GuestRepository guestRepository =
                mock(GuestRepository.class);

        NotificationService notificationService =
                mock(NotificationService.class);

        ReservationService service = new ReservationService(
                reservationRepository,
                reservationGuestRepository,
                roomRepository,
                guestRepository,
                notificationService
        );

        ReservationCreateRequest request =
                mock(ReservationCreateRequest.class);

        LocalDate checkIn = LocalDate.now(
                ZoneId.of("Europe/Bucharest")
        ).plusDays(10);

        when(request.getRoomId()).thenReturn(1L);
        when(request.getPrimaryGuestId()).thenReturn(1L);
        when(request.getCheckIn()).thenReturn(checkIn);
        when(request.getCheckOut())
                .thenReturn(checkIn.plusDays(2));
        when(request.getGuestIds())
                .thenReturn(List.of(1L, 2L, 3L));

        // Simulam o camera activa cu capacitate de 2 persoane.
        Room room = mock(Room.class, RETURNS_DEEP_STUBS);

        when(room.getOperationalStatus())
                .thenReturn(Room.OperationalStatus.ACTIVE);

        when(room.getRoomType().getCapacity())
                .thenReturn(2);

        when(roomRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(room));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(request)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        // Rezervarea si oaspetii nu trebuie salvati.
        verify(reservationRepository, never())
                .save(any(Reservation.class));

        verifyNoInteractions(
                reservationRepository,
                reservationGuestRepository,
                guestRepository,
                notificationService
        );
    }

    @Test
    void rejectsReservationWithInactiveGuest() {

        ReservationRepository reservationRepository =
                mock(ReservationRepository.class);

        ReservationGuestRepository reservationGuestRepository =
                mock(ReservationGuestRepository.class);

        RoomRepository roomRepository =
                mock(RoomRepository.class);

        GuestRepository guestRepository =
                mock(GuestRepository.class);

        NotificationService notificationService =
                mock(NotificationService.class);

        ReservationService service = new ReservationService(
                reservationRepository,
                reservationGuestRepository,
                roomRepository,
                guestRepository,
                notificationService
        );

        ReservationCreateRequest request =
                mock(ReservationCreateRequest.class);

        LocalDate checkIn = LocalDate.now(
                ZoneId.of("Europe/Bucharest")
        ).plusDays(10);

        when(request.getRoomId()).thenReturn(1L);
        when(request.getPrimaryGuestId()).thenReturn(1L);
        when(request.getGuestIds()).thenReturn(List.of(1L));
        when(request.getCheckIn()).thenReturn(checkIn);
        when(request.getCheckOut())
                .thenReturn(checkIn.plusDays(2));

        // Camera este activa si are capacitate suficienta.
        Room room = mock(Room.class, RETURNS_DEEP_STUBS);

        when(room.getId()).thenReturn(1L);
        when(room.getOperationalStatus())
                .thenReturn(Room.OperationalStatus.ACTIVE);
        when(room.getRoomType().getCapacity())
                .thenReturn(2);

        when(roomRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(room));

        // Nu exista rezervari suprapuse.
        when(reservationRepository.countBlockingReservations(
                eq(1L),
                eq(checkIn),
                eq(checkIn.plusDays(2)),
                any(LocalDate.class)
        )).thenReturn(0L);

        // Oaspetele exista, dar este inactiv.
        Guest guest = mock(Guest.class);

        when(guest.isActive()).thenReturn(false);

        when(guestRepository.findById(1L))
                .thenReturn(Optional.of(guest));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.create(request)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        // Nu trebuie salvata nicio rezervare.
        verify(reservationRepository, never())
                .save(any(Reservation.class));

        // Nu trebuie salvate asocieri sau notificari.
        verifyNoInteractions(
                reservationGuestRepository,
                notificationService
        );
    }

}
