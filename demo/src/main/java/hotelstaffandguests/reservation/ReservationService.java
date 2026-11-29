
package hotelstaffandguests.reservation;

import hotelstaffandguests.room.RoomRepository;
import hotelstaffandguests.guest.GuestRepository;
import hotelstaffandguests.room.Room;
import java.util.Optional;
import hotelstaffandguests.guest.Guest;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import hotelstaffandguests.reservation.dto.ReservationCreateRequest;
import java.util.HashSet;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.LinkedHashMap;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import java.time.Instant;
import org.springframework.transaction.annotation.Isolation;
import hotelstaffandguests.task.Task;
import hotelstaffandguests.employee.Employee;
import hotelstaffandguests.account.UserAccount;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.LockModeType;
import org.springframework.security.core.context.SecurityContextHolder;
import hotelstaffandguests.notification.NotificationService;

@Service
@Transactional(readOnly = true)
public class ReservationService {


    @PersistenceContext
    private EntityManager entityManager;

    private final ReservationRepository reservationRepository;

    private final ReservationGuestRepository reservationGuestRepository;

    private final RoomRepository roomRepository;

    private final NotificationService notificationService;

    private final GuestRepository guestRepository;


    public ReservationService(
            ReservationRepository reservationRepository,
            ReservationGuestRepository reservationGuestRepository,
            RoomRepository roomRepository,
            GuestRepository guestRepository,
            NotificationService notificationService) {

        this.reservationRepository = reservationRepository;
        this.reservationGuestRepository = reservationGuestRepository;
        this.roomRepository = roomRepository;
        this.guestRepository = guestRepository;
        this.notificationService = notificationService;
    }



    // ==============================
    // TARIFARE DINAMICA - DYNAMIC_V1
    // ==============================

    private record GuestComposition(
            int adults,
            List<Integer> childAges
    ) {
    }

    private GuestComposition resolveComposition(
            int guestCount,
            Integer adultCount,
            List<Integer> childAges
    ) {

        // Compatibilitate cu cererile existente.
        // Daca lipsesc ambele campuri,
        // consideram ca toti oaspetii sunt adulti.
        if (adultCount == null && childAges == null) {

            if (guestCount < 1) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Rezervarea necesita cel putin un adult."
                );
            }

            return new GuestComposition(
                    guestCount,
                    List.of()
            );
        }

        if (adultCount == null
                || adultCount < 1
                || childAges == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Completeaza numarul adultilor si lista varstelor copiilor."
            );
        }

        for (Integer age : childAges) {

            if (age == null || age < 0 || age > 17) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Varsta copilului trebuie sa fie intre 0 si 17 ani."
                );
            }
        }

        long totalGuests =
                (long) adultCount + childAges.size();

        if (totalGuests != guestCount) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numarul adultilor si copiilor trebuie sa corespunda listei oaspetilor."
            );
        }

        return new GuestComposition(
                adultCount,
                List.copyOf(childAges)
        );
    }

    private void applyDynamicPricing(
            Reservation reservation,
            BigDecimal baseRate,
            long nights,
            GuestComposition composition
    ) {

        ReservationPricing.Quote quote;

        try {

            quote = ReservationPricing.calculate(
                    baseRate,
                    nights,
                    composition.adults(),
                    composition.childAges()
            );

        } catch (IllegalArgumentException ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    ex.getMessage()
            );
        }

        // Verificam limitele coloanelor DECIMAL din MySQL.
        if (quote.nightlyRate().precision() > 10
                || quote.standardRate().precision() > 10
                || quote.totalAmount().precision() > 12
                || quote.adultsAmount().precision() > 12
                || quote.childrenAmount().precision() > 12
                || quote.longStayDiscountAmount().precision() > 12) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Valoarea rezervarii depaseste limita monetara admisa."
            );
        }

        reservation.setPricingPolicy(
                Reservation.PricingPolicy.DYNAMIC_V1
        );

        reservation.setAdultCount(
                composition.adults()
        );

        reservation.setChildAges(
                composition.childAges()
        );

        reservation.setBaseRateSnapshot(
                quote.standardRate()
        );

        reservation.setAdultsAmount(
                quote.adultsAmount()
        );

        reservation.setChildrenAmount(
                quote.childrenAmount()
        );

        reservation.setLongStayDiscountAmount(
                quote.longStayDiscountAmount()
        );

        reservation.setNightlyRate(
                quote.nightlyRate()
        );

        reservation.setTotalAmount(
                quote.totalAmount()
        );
    }

    private void putPricingDetails(
            Map<String, Object> response,
            Reservation reservation
    ) {

        response.put(
                "pricingPolicy",
                reservation.getPricingPolicy().name()
        );

        response.put(
                "adultCount",
                reservation.getAdultCount()
        );

        response.put(
                "childCount",
                reservation.getChildCount()
        );

        response.put(
                "childAges",
                reservation.getChildAges()
        );

        response.put(
                "baseRateSnapshot",
                reservation.getBaseRateSnapshot()
        );

        response.put(
                "adultsAmount",
                reservation.getAdultsAmount()
        );

        response.put(
                "childrenAmount",
                reservation.getChildrenAmount()
        );

        response.put(
                "longStayDiscountAmount",
                reservation.getLongStayDiscountAmount()
        );
    }


    // ==============================
    // CLASIFICAREA INDIVIDUALA A OASPETILOR
    // ==============================

    private Map<Long, Integer> resolveChildGuestAges(
            Reservation reservation,
            List<Long> guestIds,
            Long primaryGuestId,
            Map<Long, Integer> provided
    ) {

        // Rezervarile istorice nu primesc
        // clasificari inventate.
        if (!reservation.hasDynamicPricing()) {

            if (provided != null && !provided.isEmpty()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Clasificarea copiilor necesita tarifare dinamica."
                );
            }

            return null;
        }

        List<Integer> expectedAges =
                reservation.getChildAges();

        if (expectedAges == null) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Datele tarifare ale rezervarii sunt incomplete."
            );
        }

        // Pentru rezervarile fara copii,
        // campul poate lipsi.
        Map<Long, Integer> children =
                provided == null
                        ? Map.of()
                        : new LinkedHashMap<>(provided);

        if (children.size() != expectedAges.size()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Fiecare copil trebuie asociat unui oaspete distinct."
            );
        }

        // Titularul trebuie declarat adult.
        if (children.containsKey(primaryGuestId)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Titularul rezervarii trebuie sa fie adult."
            );
        }

        Set<Long> selectedGuestIds =
                new HashSet<>(guestIds);

        for (Map.Entry<Long, Integer> entry
                : children.entrySet()) {

            Long guestId = entry.getKey();

            Integer age = entry.getValue();

            if (guestId == null
                    || guestId <= 0
                    || !selectedGuestIds.contains(guestId)) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Copilul trebuie inclus in lista oaspetilor."
                );
            }

            if (age == null || age < 0 || age > 17) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Varsta copilului trebuie sa fie intre 0 si 17 ani."
                );
            }
        }

        // Verificam daca varstele individuale
        // coincid cu cele folosite la tarifare.
        List<Integer> actualAges =
                new ArrayList<>(children.values());

        List<Integer> pricingAges =
                new ArrayList<>(expectedAges);

        actualAges.sort(Integer::compareTo);

        pricingAges.sort(Integer::compareTo);

        if (!actualAges.equals(pricingAges)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Varstele individuale nu corespund tarifarii."
            );
        }

        int actualAdults =
                guestIds.size() - children.size();

        if (actualAdults < 1
                || reservation.getAdultCount() == null
                || actualAdults != reservation.getAdultCount()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numarul adultilor nu corespunde rezervarii."
            );
        }

        return children;
    }

    private void applyGuestClassification(
            ReservationGuest participant,
            Map<Long, Integer> childGuestAges
    ) {

        if (childGuestAges == null) {

            participant.clearClassification();

            return;
        }

        Long guestId =
                participant.getGuest().getId();

        if (childGuestAges.containsKey(guestId)) {

            participant.classifyAsChild(
                    childGuestAges.get(guestId)
            );

        } else {

            participant.classifyAsAdult();
        }
    }

    private List<Map<String, Object>> buildParticipants(
            List<ReservationGuest> reservationGuests,
            Long primaryGuestId
    ) {

        List<Map<String, Object>> participants =
                new ArrayList<>();

        for (ReservationGuest participant
                : reservationGuests) {

            Guest guest = participant.getGuest();

            Map<String, Object> item =
                    new LinkedHashMap<>();

            item.put("guestId", guest.getId());

            item.put("firstName", guest.getFirstName());

            item.put("lastName", guest.getLastName());

            item.put(
                    "primary",
                    guest.getId().equals(primaryGuestId)
            );

            item.put(
                    "participantType",
                    participant.getParticipantType().name()
            );

            item.put(
                    "childAge",
                    participant.getChildAge()
            );

            participants.add(item);
        }

        return participants;
    }

    // C02 - Verifica datele primite pentru o rezervare noua.
    private void validateCreateRequest(ReservationCreateRequest request) {

        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele rezervarii sunt obligatorii."
            );
        }

        if (request.getRoomId() == null
                || request.getPrimaryGuestId() == null
                || request.getCheckIn() == null
                || request.getCheckOut() == null) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Camera, titularul si datele sejurului sunt obligatorii."
            );
        }

        if (!request.getCheckIn().isBefore(request.getCheckOut())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Data plecarii trebuie sa fie dupa data sosirii."
            );
        }

        if (request.getGuestIds() == null
                || request.getGuestIds().isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Lista oaspetilor nu poate fi goala."
            );

        }

        Set<Long> guestIds = new HashSet<>();

        boolean titularGasit = false;

        for (Long guestId : request.getGuestIds()) {

            if (guestId == null || guestId <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "ID-ul oaspetelui este invalid."
                );
            }

            if (guestIds.contains(guestId)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Lista contine oaspeti duplicati."
                );
            }

            guestIds.add(guestId);

            if (guestId.equals(request.getPrimaryGuestId())) {
                titularGasit = true;
            }
        }

        if (!titularGasit) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Titularul trebuie sa fie inclus in lista oaspetilor."
            );
        }

    }

    private Room findActiveRoomForCreate(Long roomId) {

        Optional<Room> optionalRoom =
                roomRepository.findByIdForUpdate(roomId);

        if (optionalRoom.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Camera nu exista."
            );
        }

        Room room = optionalRoom.get();

        if (room.getOperationalStatus()
                != Room.OperationalStatus.ACTIVE) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Camera nu este activa."
            );
        }

        return room;
    }

    private void validateRoomCapacity(
            Room room,
            ReservationCreateRequest request) {

        int guestCount = request.getGuestIds().size();

        int capacity = room.getRoomType().getCapacity();

        if (guestCount > capacity) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numarul oaspetilor depaseste capacitatea camerei."
            );
        }
    }

    private List<Guest> findActiveGuests(
            ReservationCreateRequest request) {

        List<Guest> guests = new ArrayList<>();

        for (Long guestId : request.getGuestIds()) {

            Optional<Guest> optionalGuest =
                    guestRepository.findById(guestId);

            if (optionalGuest.isEmpty()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Unul dintre oaspeti nu exista."
                );
            }

            Guest guest = optionalGuest.get();

            if (!guest.isActive()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Unul dintre oaspeti este inactiv."
                );
            }

            guests.add(guest);
        }

        return guests;
    }

    private void validateNoBlockingReservations(
            Room room,
            ReservationCreateRequest request) {

        LocalDate today = LocalDate.now(
                ZoneId.of("Europe/Bucharest")
        );

        long blockingCount =
                reservationRepository.countBlockingReservations(
                        room.getId(),
                        request.getCheckIn(),
                        request.getCheckOut(),
                        today
                );

        if (blockingCount > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Camera este deja rezervata in intervalul selectat."
            );
        }
    }
    // Notificam administratorii si receptionerii activi.
    private void notifyReservationChanged(Reservation reservation) {

        List<UserAccount> recipients = entityManager.createQuery(
                        "SELECT a FROM UserAccount a " +
                                "WHERE a.active = true " +
                                "AND a.employee.active = true " +
                                "AND a.employee.hotel.id = :hotelId " +
                                "AND a.role IN :roles",
                        UserAccount.class
                )
                .setParameter(
                        "hotelId",
                        reservation.getHotel().getId()
                )
                .setParameter(
                        "roles",
                        List.of(
                                UserAccount.Role.ADMIN,
                                UserAccount.Role.RECEPTIONIST
                        )
                )
                .getResultList();

        String payloadJson =
                "{\"reservationId\":" + reservation.getId()
                        + ",\"version\":"
                        + reservation.getVersion() + "}";

        for (UserAccount recipient : recipients) {

            notificationService.createNotification(
                    recipient,
                    "RESERVATION_CHANGED",
                    "RESERVATION",
                    reservation.getId(),
                    payloadJson
            );
        }
    }
    @Transactional
    public Reservation create(ReservationCreateRequest request) {

        // 1. Verificam datele trimise.
        validateCreateRequest(request);

        // 2. Blocam camera si verificam daca este activa.
        Room room = findActiveRoomForCreate(request.getRoomId());

        // 3. Verificam capacitatea camerei.
        validateRoomCapacity(room, request);

        // 4. Verificam rezervarile suprapuse.
        validateNoBlockingReservations(room, request);

        // 5. Verificam oaspetii.
        List<Guest> guests = findActiveGuests(request);

        // 6. Identificam titularul rezervarii.
        Guest primaryGuest = null;

        for (Guest guest : guests) {
            if (guest.getId().equals(request.getPrimaryGuestId())) {
                primaryGuest = guest;
                break;
            }
        }

        if (primaryGuest == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Titularul rezervarii nu a fost gasit."
            );
        }

        // 7. Calculam tariful dinamic pe server.
        long nights = ChronoUnit.DAYS.between(
                request.getCheckIn(),
                request.getCheckOut()
        );

        GuestComposition composition =
                resolveComposition(
                        guests.size(),
                        request.getAdultCount(),
                        request.getChildAges()
                );

        // 8. Construim rezervarea.
        Reservation reservation = new Reservation();

        reservation.setHotel(room.getHotel());
        reservation.setRoom(room);
        reservation.setPrimaryGuest(primaryGuest);
        reservation.setCheckIn(request.getCheckIn());
        reservation.setCheckOut(request.getCheckOut());
        reservation.setGuestCount(guests.size());

        applyDynamicPricing(
                reservation,
                room.getRoomType().getBaseRate(),
                nights,
                composition
        );

        reservation.setStatus(
                Reservation.Status.CONFIRMED
        );


        Map<Long, Integer> childGuestAges =
                resolveChildGuestAges(
                        reservation,
                        request.getGuestIds(),
                        request.getPrimaryGuestId(),
                        request.getChildGuestAges()
                );

        // 9. Salvam rezervarea.
        Reservation savedReservation =
                reservationRepository.save(reservation);

        // 10. Salvam toti oaspetii asociati rezervarii.
        for (Guest guest : guests) {

            ReservationGuest reservationGuest =
                    new ReservationGuest();

            reservationGuest.setReservation(savedReservation);
            reservationGuest.setGuest(guest);

            applyGuestClassification(
                    reservationGuest,
                    childGuestAges
            );

            reservationGuestRepository.save(reservationGuest);
        }
// 11. Generam notificari pentru rezervarea creata.
        entityManager.flush();
        notifyReservationChanged(savedReservation);
        return savedReservation;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getById(Long id) {

        Optional<Reservation> optionalReservation =
                reservationRepository.findById(id);

        if (optionalReservation.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Rezervarea nu exista."
            );
        }

        Reservation reservation = optionalReservation.get();

        List<ReservationGuest> reservationGuests =
                reservationGuestRepository.findByReservation_Id(id);

        List<Long> guestIds = new ArrayList<>();

        for (ReservationGuest reservationGuest : reservationGuests) {
            guestIds.add(reservationGuest.getGuest().getId());
        }

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("id", reservation.getId());
        result.put("status", reservation.getStatus().name());
        result.put("version", reservation.getVersion());
        result.put("roomId", reservation.getRoom().getId());
        result.put("primaryGuestId",
                reservation.getPrimaryGuest().getId());
        result.put("guestIds", guestIds);

        result.put(
                "participants",
                buildParticipants(
                        reservationGuests,
                        reservation.getPrimaryGuest().getId()
                )
        );
        result.put("guestCount", reservation.getGuestCount());
        result.put("checkIn", reservation.getCheckIn());
        result.put("checkOut", reservation.getCheckOut());
        result.put("nightlyRate", reservation.getNightlyRate());
        result.put("totalAmount", reservation.getTotalAmount());
        putPricingDetails(result, reservation);

        return result;
    }


    @Transactional(readOnly = true)
    public Map<String, Object> getAll(
            Long roomId,
            Long guestId,
            Reservation.Status status,
            LocalDate fromDate,
            LocalDate toDate,
            int page,
            int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Parametrii de paginare sunt invalizi."
            );
        }

        if (fromDate != null && toDate != null) {
            if (!fromDate.isBefore(toDate)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Intervalul de cautare este invalid."
                );
            }
        }

        Page<Reservation> reservations =
                reservationRepository.findFiltered(
                        roomId,
                        guestId,
                        status,
                        fromDate,
                        toDate,
                        PageRequest.of(
                                page,
                                size,
                                Sort.by(Sort.Direction.DESC, "id")
                        )
                );

        List<Map<String, Object>> items = new ArrayList<>();

        for (Reservation reservation : reservations.getContent()) {

            Map<String, Object> item = new LinkedHashMap<>();

            item.put("id", reservation.getId());
            item.put("status", reservation.getStatus().name());
            item.put("version", reservation.getVersion());
            item.put("roomId", reservation.getRoom().getId());
            item.put("primaryGuestId",
                    reservation.getPrimaryGuest().getId());
            item.put("checkIn", reservation.getCheckIn());
            item.put("checkOut", reservation.getCheckOut());
            item.put("guestCount", reservation.getGuestCount());
            item.put("nightlyRate", reservation.getNightlyRate());
            item.put("totalAmount", reservation.getTotalAmount());
            putPricingDetails(item, reservation);

            items.add(item);
        }

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("items", items);
        result.put("page", page);
        result.put("size", size);
        result.put("total", reservations.getTotalElements());

        return result;
    }

    @Transactional
    public Reservation cancel(Long id, Long expectedVersion) {

        // 1. Verificam versiunea primita.
        if (expectedVersion == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Versiunea rezervarii este obligatorie."
            );
        }

        // 2. Cautam rezervarea.
        Optional<Reservation> optionalReservation =
                reservationRepository.findById(id);

        if (optionalReservation.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Rezervarea nu exista."
            );
        }

        Reservation reservation = optionalReservation.get();

        // 3. Daca este deja anulata, nu repetam operatia.
        if (reservation.getStatus() == Reservation.Status.CANCELLED) {
            return reservation;
        }

        // 4. Verificam daca rezervarea poate fi anulata.
        if (reservation.getStatus() != Reservation.Status.CONFIRMED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Numai rezervarile confirmate pot fi anulate."
            );
        }

        // 5. Verificam versiunea pentru modificari concurente.
        if (!reservation.getVersion().equals(expectedVersion)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Rezervarea a fost modificata intre timp."
            );
        }

        // 6. Anulam rezervarea.
        reservation.setStatus(Reservation.Status.CANCELLED);

// 7. Salvam modificarea.
        Reservation savedReservation =
                reservationRepository.saveAndFlush(reservation);

// 8. Generam notificari pentru anularea rezervarii.
        entityManager.createNativeQuery(
    "UPDATE parking_bookings SET status='CANCELLED', " +
    "closed_at=CURRENT_TIMESTAMP " +
    "WHERE reservation_id=:id AND status='ACTIVE'")
    .setParameter("id", reservation.getId())
    .executeUpdate();

        notifyReservationChanged(savedReservation);

        return savedReservation;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Reservation checkIn(Long id, Long expectedVersion) {

        // 1. Verificam versiunea primita.
        if (expectedVersion == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Versiunea rezervarii este obligatorie."
            );
        }

        // 2. Cautam rezervarea.
        Optional<Reservation> optionalReservation =
                reservationRepository.findById(id);

        if (optionalReservation.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Rezervarea nu exista."
            );
        }

        Reservation reservation = optionalReservation.get();

        // 3. Daca check-in-ul a fost deja efectuat,
        // returnam rezervarea fara a repeta operatia.
        if (reservation.getStatus() == Reservation.Status.CHECKED_IN) {
            return reservation;
        }

        // 4. Verificam starea rezervarii.
        if (reservation.getStatus() != Reservation.Status.CONFIRMED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Rezervarea nu permite check-in."
            );
        }

        // 5. Verificam versiunea.
        if (!reservation.getVersion().equals(expectedVersion)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Rezervarea a fost modificata intre timp."
            );
        }

        // 6. Check-in numai in ziua sosirii.
        LocalDate today =
                LocalDate.now(ZoneId.of("Europe/Bucharest"));

        if (!today.equals(reservation.getCheckIn())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Check-in-ul este permis doar in ziua sosirii."
            );
        }

        // 7. Blocam camera in tranzactie.
        Optional<Room> optionalRoom =
                roomRepository.findByIdForUpdate(
                        reservation.getRoom().getId()
                );

        if (optionalRoom.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Camera nu exista."
            );
        }

        Room room = optionalRoom.get();

        // 8. Camera trebuie sa fie activa si curata.
        if (room.getOperationalStatus()
                != Room.OperationalStatus.ACTIVE) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Camera nu este activa."
            );
        }

        if (room.getCleaningStatus()
                != Room.CleaningStatus.CLEAN) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Camera nu este curata."
            );
        }

        // 9. Nu permitem doua cazari active
        // in aceeasi camera.
        long occupied =
                reservationRepository.countByRoom_IdAndStatusAndIdNot(
                        room.getId(),
                        Reservation.Status.CHECKED_IN,
                        reservation.getId()
                );

        if (occupied > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Camera este deja ocupata."
            );
        }

        // 10. Verificam lista oaspetilor.
        List<ReservationGuest> guests =
                reservationGuestRepository.findByReservation_Id(id);

        if (guests.size() != reservation.getGuestCount()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Lista oaspetilor este incompleta."
            );
        }

        boolean primaryGuestFound = false;

        for (ReservationGuest reservationGuest : guests) {
            if (reservationGuest.getGuest().getId()
                    .equals(reservation.getPrimaryGuest().getId())) {

                primaryGuestFound = true;
            }
        }

        if (!primaryGuestFound) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Titularul lipseste din lista oaspetilor."
            );
        }

        // 11. Efectuam check-in-ul.
        reservation.setStatus(Reservation.Status.CHECKED_IN);
        reservation.setCheckedInAt(Instant.now());

        Reservation savedReservation =
                reservationRepository.saveAndFlush(reservation);

// 12. Generam notificari pentru check-in.
        notifyReservationChanged(savedReservation);

        return savedReservation;
    }

    @Transactional
    public Reservation checkOut(Long id, Long expectedVersion) {

        if (expectedVersion == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Versiunea este obligatorie."
            );
        }

        // 1. Blocam rezervarea.
        Optional<Reservation> optionalReservation =
                reservationRepository.findByIdForUpdate(id);

        if (optionalReservation.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Rezervarea nu exista."
            );
        }

        Reservation reservation = optionalReservation.get();

        // 2. Nu repetam un check-out deja efectuat.
        if (reservation.getStatus()
                == Reservation.Status.CHECKED_OUT) {
            return reservation;
        }

        // 3. Verificam starea.
        if (reservation.getStatus()
                != Reservation.Status.CHECKED_IN) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Check-out permis doar dupa check-in."
            );
        }

        // 4. Verificam versiunea.
        if (!reservation.getVersion().equals(expectedVersion)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Rezervarea a fost modificata intre timp."
            );
        }

        Instant now = Instant.now();

        if (reservation.getCheckedInAt() == null
                || !now.isAfter(reservation.getCheckedInAt())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Data de check-in este invalida."
            );
        }

        // 5. Blocam camera.
        Optional<Room> optionalRoom =
                roomRepository.findByIdForUpdate(
                        reservation.getRoom().getId()
                );

        if (optionalRoom.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Camera nu exista."
            );
        }

        Room room = optionalRoom.get();

        // 6. Identificam contul care face check-out.
        String username = SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getName();

        List<UserAccount> accounts =
                entityManager.createQuery(
                                "SELECT a FROM UserAccount a " +
                                        "WHERE a.username = :username",
                                UserAccount.class
                        )
                        .setParameter("username", username)
                        .getResultList();

        if (accounts.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Contul autentificat nu exista."
            );
        }

        UserAccount currentAccount = accounts.get(0);

        // 7. Actualizam rezervarea.
        Long pendingGuestRequests = entityManager.createQuery(
                "SELECT COUNT(t) FROM Task t " +
                "WHERE t.createdBy.guest.id = :guestId " +
                "AND t.room.id = :roomId " +
                "AND t.status IN :statuses",
                Long.class)
                .setParameter("guestId",
                        reservation.getPrimaryGuest().getId())
                .setParameter("roomId",
                        reservation.getRoom().getId())
                .setParameter("statuses", java.util.List.of(
                        Task.Status.OPEN,
                        Task.Status.IN_PROGRESS))
                .getSingleResult();

        if (pendingGuestRequests > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Finalizati sau anulati solicitarile clientului inainte de check-out."
            );
        }

        reservation.setStatus(Reservation.Status.CHECKED_OUT);
        reservation.setCheckedOutAt(now);

        // 8. Camera necesita curatenie.
        room.setCleaningStatus(Room.CleaningStatus.DIRTY);

        // 9. Cream sarcina automata.
        Task task = new Task();

        task.setRoom(room);
        task.setCreatedBy(currentAccount);
        task.setSourceReservation(reservation);

        task.setTitle("Curatenie camera " + room.getNumber());

        task.setDescription(
                "Curatenie dupa check-out pentru rezervarea "
                        + reservation.getId()
        );

        task.setType(Task.TaskType.CLEANING);

        task.setDepartment(Employee.Department.HOUSEKEEPING);

        task.setPriority(Task.Priority.NORMAL);
        task.setStatus(Task.Status.OPEN);

        // Termen provizoriu: executie imediata.
        task.setDueAt(now);

        // 10. Salvam toate modificarile
        // in aceeasi tranzactie.
        roomRepository.save(room);
        reservationRepository.save(reservation);


        entityManager.persist(task);
        entityManager.flush();

// 11. Identificam administratorii si receptionerii activi.
        List<UserAccount> recipients =
                entityManager.createQuery(
                                "SELECT a FROM UserAccount a " +
                                        "WHERE a.active = true " +
                                        "AND a.employee.active = true " +
                                        "AND a.role IN :roles",
                                UserAccount.class
                        )
                        .setParameter("roles", List.of(
                                UserAccount.Role.ADMIN,
                                UserAccount.Role.RECEPTIONIST
                        ))
                        .getResultList();

// 12. Construim continutul notificarii.
        String payloadJson =
                "{\"roomId\":" + room.getId()
                        + ",\"reservationId\":" + reservation.getId()
                        + ",\"taskId\":" + task.getId()
                        + "}";

// 13. Generam notificarile ROOM_DIRTY.
        for (UserAccount recipient : recipients) {

            notificationService.createNotification(
                    recipient,
                    "ROOM_DIRTY",
                    "ROOM",
                    room.getId(),
                    payloadJson
            );
        }

// 14. Generam notificarile pentru check-out.
        entityManager.createNativeQuery(
    "UPDATE parking_bookings SET status='RELEASED', " +
    "closed_at=CURRENT_TIMESTAMP " +
    "WHERE reservation_id=:id AND status='ACTIVE'")
    .setParameter("id", reservation.getId())
    .executeUpdate();

        notifyReservationChanged(reservation);
        return reservation;


    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Reservation update(
            Long id,
            ReservationUpdateRequest request) {

        // 1. Validam datele primite.
        validateUpdateRequest(request);

        // 2. Blocam rezervarea pentru modificare.
        Reservation reservation =
                reservationRepository.findByIdForUpdate(id)
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Rezervarea nu exista."
                                )
                        );

        // 3. Modificam doar rezervari confirmate.
        if (reservation.getStatus()
                != Reservation.Status.CONFIRMED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Doar rezervarile confirmate pot fi modificate."
            );
        }

        // 4. Verificam versiunea.
        if (!reservation.getVersion()
                .equals(request.getExpectedVersion())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Rezervarea a fost modificata intre timp."
            );
        }

        // 5. Blocam camerele in ordinea ID-urilor.
        Long oldRoomId = reservation.getRoom().getId();
        Long newRoomId = request.getRoomId();

        Long firstRoomId = Math.min(oldRoomId, newRoomId);
        Long secondRoomId = Math.max(oldRoomId, newRoomId);

        Room firstRoom =
                roomRepository.findByIdForUpdate(firstRoomId)
                        .orElseThrow(() ->
                                new ResponseStatusException(
                                        HttpStatus.NOT_FOUND,
                                        "Camera nu exista."
                                )
                        );

        Room selectedRoom = firstRoom;

        if (!firstRoomId.equals(secondRoomId)) {

            Room secondRoom =
                    roomRepository.findByIdForUpdate(secondRoomId)
                            .orElseThrow(() ->
                                    new ResponseStatusException(
                                            HttpStatus.NOT_FOUND,
                                            "Camera nu exista."
                                    )
                            );

            if (secondRoomId.equals(newRoomId)) {
                selectedRoom = secondRoom;
            }
        }

        // 6. Camera trebuie sa fie activa.
        if (selectedRoom.getOperationalStatus()
                != Room.OperationalStatus.ACTIVE) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Camera selectata nu este activa."
            );
        }

        // Camera trebuie sa apartina aceluiasi hotel.
        if (!selectedRoom.getHotel().getId()
                .equals(reservation.getHotel().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Camera apartine altui hotel."
            );
        }

        // 7. Verificam capacitatea camerei.
        if (request.getGuestIds().size()
                > selectedRoom.getRoomType().getCapacity()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numarul oaspetilor depaseste capacitatea."
            );
        }

        // 8. Verificam suprapunerile, excluzand
        // rezervarea pe care o modificam.
        LocalDate today =
                LocalDate.now(ZoneId.of("Europe/Bucharest"));

        long blockingCount =
                reservationRepository
                        .countBlockingReservationsExcludingId(
                                newRoomId,
                                id,
                                request.getCheckIn(),
                                request.getCheckOut(),
                                today
                        );

        if (blockingCount > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Camera este deja rezervata in acest interval."
            );
        }

        // 9. Verificam oaspetii.
        List<Guest> guests = new ArrayList<>();
        Guest primaryGuest = null;

        for (Long guestId : request.getGuestIds()) {

            Guest guest =
                    guestRepository.findById(guestId)
                            .orElseThrow(() ->
                                    new ResponseStatusException(
                                            HttpStatus.BAD_REQUEST,
                                            "Unul dintre oaspeti nu exista."
                                    )
                            );

            if (!guest.isActive()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Unul dintre oaspeti este inactiv."
                );
            }

            guests.add(guest);

            if (guest.getId()
                    .equals(request.getPrimaryGuestId())) {
                primaryGuest = guest;
            }
        }

        // 10. Recalculam tariful rezervarii.

        long nights = ChronoUnit.DAYS.between(
                request.getCheckIn(),
                request.getCheckOut()
        );

        boolean sameRoom =
                oldRoomId.equals(newRoomId);

        boolean compositionProvided =
                request.getAdultCount() != null
                        || request.getChildAges() != null;

        if (reservation.hasDynamicPricing()
                || compositionProvided) {

            GuestComposition composition;

            if (!compositionProvided
                    && reservation.hasDynamicPricing()) {

                // Pastram componenta initiala daca
                // nu sunt trimise valori noi.
                composition = resolveComposition(
                        guests.size(),
                        reservation.getAdultCount(),
                        reservation.getChildAges()
                );

            } else {

                composition = resolveComposition(
                        guests.size(),
                        request.getAdultCount(),
                        request.getChildAges()
                );
            }

            BigDecimal baseRate;

            if (sameRoom) {

                baseRate = reservation.hasDynamicPricing()
                        ? reservation.getBaseRateSnapshot()
                        : reservation.getNightlyRate();

            } else {

                baseRate = selectedRoom
                        .getRoomType()
                        .getBaseRate();
            }

            applyDynamicPricing(
                    reservation,
                    baseRate,
                    nights,
                    composition
            );

        } else {

            // Rezervarile LEGACY pastreaza
            // mecanismul anterior de tarifare.
            BigDecimal nightlyRate =
                    reservation.getNightlyRate();

            if (!sameRoom) {

                nightlyRate = selectedRoom
                        .getRoomType()
                        .getBaseRate();
            }

            BigDecimal totalAmount =
                    nightlyRate.multiply(
                            BigDecimal.valueOf(nights)
                    );

            reservation.setNightlyRate(nightlyRate);

            reservation.setTotalAmount(totalAmount);
        }

        // 11. Actualizam datele rezervarii.
        reservation.setRoom(selectedRoom);
        reservation.setPrimaryGuest(primaryGuest);
        reservation.setCheckIn(request.getCheckIn());
        reservation.setCheckOut(request.getCheckOut());
        reservation.setGuestCount(guests.size());


        Map<Long, Integer> childGuestAges =
                resolveChildGuestAges(
                        reservation,
                        request.getGuestIds(),
                        request.getPrimaryGuestId(),
                        request.getChildGuestAges()
                );

        // 12. Actualizam lista de oaspeti.
        List<ReservationGuest> existingGuests =
                reservationGuestRepository.findByReservation_Id(id);

        Set<Long> requestedIds =
                new HashSet<>(request.getGuestIds());

        Set<Long> keptIds = new HashSet<>();

        for (ReservationGuest reservationGuest : existingGuests) {

            Long guestId =
                    reservationGuest.getGuest().getId();

            if (requestedIds.contains(guestId)) {
                keptIds.add(guestId);

                applyGuestClassification(
                        reservationGuest,
                        childGuestAges
                );
            } else {
                entityManager.remove(reservationGuest);
            }
        }

        // Adaugam doar oaspetii care lipsesc.
        for (Guest guest : guests) {

            if (!keptIds.contains(guest.getId())) {

                ReservationGuest reservationGuest =
                        new ReservationGuest();

                reservationGuest.setReservation(reservation);
                reservationGuest.setGuest(guest);

            applyGuestClassification(
                    reservationGuest,
                    childGuestAges
            );

                entityManager.persist(reservationGuest);
            }
        }

        // 13. Incrementam versiunea inclusiv atunci
        // cand se modifica numai lista de oaspeti.
        entityManager.lock(
                reservation,
                LockModeType.OPTIMISTIC_FORCE_INCREMENT
        );

        // 14. Salvam toate modificarile.

// 14. Salvam modificarea rezervarii.
        reservationRepository.saveAndFlush(reservation);
        entityManager.flush();

// 15. Identificam administratorii si receptionerii activi.
        entityManager.createNativeQuery(
    "UPDATE parking_bookings SET status='CANCELLED', " +
    "closed_at=CURRENT_TIMESTAMP " +
    "WHERE reservation_id=:id AND status='ACTIVE' " +
    "AND (guest_id<>:guestId OR start_date<:startDate " +
    "OR end_date>:endDate)")
    .setParameter("id", reservation.getId())
    .setParameter("guestId", reservation.getPrimaryGuest().getId())
    .setParameter("startDate", reservation.getCheckIn())
    .setParameter("endDate", reservation.getCheckOut())
    .executeUpdate();

        List<?> recipientIds = entityManager.createNativeQuery(
                "SELECT ua.id FROM user_accounts ua " +
                        "JOIN employees e ON e.id = ua.employee_id " +
                        "WHERE ua.active = 1 " +
                        "AND e.active = 1 " +
                        "AND ua.role IN ('ADMIN', 'RECEPTIONIST')"
        ).getResultList();

// 16. Pregatim informatiile notificarii.
        String payloadJson =
                "{\"reservationId\":" + reservation.getId() +
                        ",\"version\":" + reservation.getVersion() +
                        "}";

// 17. Cream cate o notificare pentru fiecare destinatar.
        for (Object recipientId : recipientIds) {

            Long accountId = ((Number) recipientId).longValue();

            UserAccount recipient =
                    entityManager.find(UserAccount.class, accountId);

            notificationService.createNotification(
                    recipient,
                    "RESERVATION_CHANGED",
                    "RESERVATION",
                    reservation.getId(),
                    payloadJson
            );
        }

// Toate modificarile participa la aceeasi tranzactie.
        return reservation;

    }

    private void validateUpdateRequest(
            ReservationUpdateRequest request) {

        // 1. Verificam existenta cererii.
        if (request == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele rezervarii sunt obligatorii."
            );
        }

        // 2. Verificam identificatorii.
        if (request.getRoomId() == null
                || request.getRoomId() <= 0
                || request.getPrimaryGuestId() == null
                || request.getPrimaryGuestId() <= 0
                || request.getExpectedVersion() == null
                || request.getExpectedVersion() < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Camera, titularul si versiunea sunt obligatorii."
            );
        }

        // 3. Verificam perioada.
        LocalDate checkIn = request.getCheckIn();
        LocalDate checkOut = request.getCheckOut();

        if (checkIn == null || checkOut == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Datele de check-in si check-out sunt obligatorii."
            );
        }

        LocalDate today = LocalDate.now(
                ZoneId.of("Europe/Bucharest")
        );

        if (checkIn.isBefore(today)
                || !checkOut.isAfter(checkIn)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Perioada rezervarii este invalida."
            );
        }

        // 4. Verificam lista de oaspeti.
        List<Long> guestIds = request.getGuestIds();

        if (guestIds == null || guestIds.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Rezervarea necesita cel putin un oaspete."
            );
        }

        Set<Long> uniqueGuestIds = new HashSet<>();

        for (Long guestId : guestIds) {

            if (guestId == null
                    || guestId <= 0
                    || !uniqueGuestIds.add(guestId)) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Lista de oaspeti contine ID-uri invalide sau duplicate."
                );
            }
        }

        // 5. Titularul trebuie sa fie in lista.
        if (!uniqueGuestIds.contains(
                request.getPrimaryGuestId())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Titularul trebuie inclus in lista de oaspeti."
            );
        }
    }


}
