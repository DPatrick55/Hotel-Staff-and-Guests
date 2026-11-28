
package hotelstaffandguests.guest;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import hotelstaffandguests.guest.dto.GuestRequest;
import hotelstaffandguests.guest.dto.GuestUpdateRequest;
import org.springframework.dao.DataIntegrityViolationException;

@Service
@Transactional(readOnly = true)
public class GuestService {

    private final GuestRepository guestRepository;

    public GuestService(GuestRepository guestRepository) {
        this.guestRepository = guestRepository;
    }

    // GET /api/v1/guests
    // Returneaza lista paginata a oaspetilor.
    public Page<Guest> findAll(Pageable pageable) {
        return guestRepository.findAll(pageable);
    }

    // Returneaza lista paginata a oaspetilor,
    // filtrata optional dupa nume si stare activa.
    public Page<Guest> findFiltered(
            String lastName,
            Boolean active,
            Pageable pageable
    ) {
        return guestRepository.findFiltered(
                lastName,
                active,
                pageable
        );
    }

    // GET /api/v1/guests/{id}
    // Returneaza oaspetele sau 404 daca nu exista.
    public Guest findById(Long id) {
        return guestRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Oaspetele nu exista."
                ));
    }

    // Creeaza un oaspete nou.
    @Transactional
    public Guest create(GuestRequest request) {

        if (request.firstName() == null
                || request.firstName().isBlank()
                || request.firstName().trim().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Prenumele este obligatoriu si trebuie sa aiba maximum 100 de caractere."
            );
        }

        if (request.lastName() == null
                || request.lastName().isBlank()
                || request.lastName().trim().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numele este obligatoriu si trebuie sa aiba maximum 100 de caractere."
            );
        }

        if (request.phone() == null
                || request.phone().isBlank()
                || request.phone().trim().length() > 30) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Telefonul este obligatoriu si trebuie sa aiba maximum 30 de caractere."
            );
        }

        String email = request.email();

        if (email != null) {
            email = email.trim();

            if (email.isEmpty()) {
                email = null;
            } else if (email.length() > 254
                    || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Adresa de email este invalida."
                );
            }
        }

        Guest guest = new Guest();
        guest.setFirstName(request.firstName().trim());
        guest.setLastName(request.lastName().trim());
        guest.setEmail(email);
        guest.setPhone(request.phone().trim());

        return guestRepository.save(guest);
    }

    // Actualizeaza datele unui oaspete existent.
    @Transactional
    public Guest update(Long id, GuestUpdateRequest request) {

        Guest guest = findById(id);

        if (request.firstName() == null
                || request.firstName().isBlank()
                || request.firstName().trim().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Prenumele este obligatoriu si trebuie sa aiba maximum 100 de caractere."
            );
        }

        if (request.lastName() == null
                || request.lastName().isBlank()
                || request.lastName().trim().length() > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Numele este obligatoriu si trebuie sa aiba maximum 100 de caractere."
            );
        }

        if (request.phone() == null
                || request.phone().isBlank()
                || request.phone().trim().length() > 30) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Telefonul este obligatoriu si trebuie sa aiba maximum 30 de caractere."
            );
        }

        String email = request.email();

        if (email != null) {
            email = email.trim();

            if (email.isEmpty()) {
                email = null;
            } else if (email.length() > 254
                    || !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Adresa de email este invalida."
                );
            }
        }

        guest.setFirstName(request.firstName().trim());
        guest.setLastName(request.lastName().trim());
        guest.setEmail(email);
        guest.setPhone(request.phone().trim());

        // Daca active lipseste, pastram valoarea existenta.
        if (request.active() != null) {
            guest.setActive(request.active());
        }

        return guestRepository.save(guest);
    }

    // Sterge un oaspete numai daca nu incalca
    // integritatea datelor asociate.
    @Transactional
    public void delete(Long id) {

        Guest guest = findById(id);

        try {
            guestRepository.delete(guest);
            guestRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Oaspetele nu poate fi sters deoarece exista date asociate.",
                    ex
            );
        }
    }

}
