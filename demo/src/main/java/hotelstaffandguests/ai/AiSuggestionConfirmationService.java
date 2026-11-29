package hotelstaffandguests.ai;

import hotelstaffandguests.account.UserAccount;
import hotelstaffandguests.account.UserAccountRepository;
import hotelstaffandguests.room.Room;
import hotelstaffandguests.room.RoomRepository;
import hotelstaffandguests.task.Task;
import hotelstaffandguests.task.TaskRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@Service
public class AiSuggestionConfirmationService {

    private final AiInteractionRepository aiInteractionRepository;
    private final UserAccountRepository userAccountRepository;
    private final RoomRepository roomRepository;
    private final TaskRepository taskRepository;
    private final AiSuggestionValidator aiSuggestionValidator;

    public AiSuggestionConfirmationService(
            AiInteractionRepository aiInteractionRepository,
            UserAccountRepository userAccountRepository,
            RoomRepository roomRepository,
            TaskRepository taskRepository,
            AiSuggestionValidator aiSuggestionValidator) {

        this.aiInteractionRepository = aiInteractionRepository;
        this.userAccountRepository = userAccountRepository;
        this.roomRepository = roomRepository;
        this.taskRepository = taskRepository;
        this.aiSuggestionValidator = aiSuggestionValidator;
    }

    @Transactional
    public Long confirm(
            Long interactionId,
            AiSuggestionConfirmRequest request,
            String username) {

        // 1. Validam solicitarea.
        if (interactionId == null || interactionId <= 0
                || request == null
                || request.dueAt() == null
                || !request.dueAt().isAfter(Instant.now())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Termenul-limita trebuie sa fie in viitor."
            );
        }

        // 2. Identificam utilizatorul autentificat.
        UserAccount account = userAccountRepository
                .findByUsername(username)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "Contul nu exista."
                        )
                );

        // 3. Verificam daca utilizatorul este activ.
        if (!account.isActive()
                || !account.getEmployee().isActive()) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Contul sau angajatul este inactiv."
            );
        }

        // 4. Verificam rolul utilizatorului.
        if (account.getRole() != UserAccount.Role.ADMIN
                && account.getRole()
                != UserAccount.Role.RECEPTIONIST) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Nu aveti permisiunea de a confirma sugestii AI."
            );
        }

        // 5. Blocam interactiunea AI.
        AiInteraction interaction = aiInteractionRepository
                .findByIdForUpdate(interactionId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Interactiunea AI nu exista."
                        )
                );

        // Numai solicitantul initial sau ADMIN poate confirma.
        if (account.getRole() != UserAccount.Role.ADMIN
                && !account.getId().equals(
                        interaction.getRequestedBy().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Nu aveti permisiunea de a confirma aceasta sugestie."
            );
        }

        // 6. Blocam si verificam camera asociata.
        Room room = roomRepository
                .findByIdForUpdate(
                        interaction.getRoom().getId()
                )
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Camera nu exista."
                        )
                );

        // 7. Verificam apartenenta la acelasi hotel.
        if (!account.getEmployee().getHotel().getId()
                .equals(room.getHotel().getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Interactiunea AI apartine altui hotel."
            );
        }

        // 8. Prevenim utilizarea repetata a sugestiei.
        if (interaction.getStatus() == AiInteraction.Status.USED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Sugestia AI a fost deja utilizata."
            );
        }

        // 9. Acceptam doar sugestiile READY.
        if (interaction.getStatus() != AiInteraction.Status.READY) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Sugestia AI nu este disponibila pentru confirmare."
            );
        }

        // 10. Verificam starea actuala a camerei.
        if (room.getOperationalStatus()
                == Room.OperationalStatus.RETIRED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Camera este retrasa din utilizare."
            );
        }

        // 11. Validam din nou sugestia salvata.
        AiTaskSuggestion suggestion;

        try {

            suggestion = aiSuggestionValidator.validate(
                    interaction.getSuggestionJson()
            );

        } catch (IllegalArgumentException exception) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Sugestia AI salvata este invalida."
            );
        }

        // 12. Construim sarcina pe baza sugestiei.
        Task task = new Task();

        task.setRoom(room);
        task.setCreatedBy(account);
        task.setAiInteraction(interaction);

        task.setTitle(suggestion.title());
        task.setDescription(suggestion.description());
        task.setType(suggestion.type());
        task.setDepartment(suggestion.department());
        task.setPriority(suggestion.priority());

        task.setStatus(Task.Status.OPEN);
        task.setDueAt(request.dueAt());
        task.setAssignedTo(null);

        // 13. Salvam sarcina.
        Task savedTask = taskRepository.saveAndFlush(task);

        // 14. Marcam sugestia ca utilizata.
        interaction.setStatus(AiInteraction.Status.USED);

        aiInteractionRepository.saveAndFlush(interaction);

        // 15. Returnam identificatorul sarcinii create.
        return savedTask.getId();
    }
}