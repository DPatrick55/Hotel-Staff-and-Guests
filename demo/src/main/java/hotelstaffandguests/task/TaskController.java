
package hotelstaffandguests.task;

import hotelstaffandguests.task.dto.TaskResponse;
import hotelstaffandguests.task.dto.TaskAssignRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import hotelstaffandguests.task.dto.TaskCreateRequest;
import org.springframework.web.bind.annotation.PathVariable;

import org.springframework.web.bind.annotation.DeleteMapping;

import hotelstaffandguests.task.dto.TaskUpdateRequest;
import org.springframework.web.bind.annotation.PutMapping;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;


import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/tasks")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    // GET /api/v1/tasks
    // Returneaza lista paginata a sarcinilor.
    public Map<String, Object> findAll(int page, int size) {
        return findAll(page, size, null, null);
    }

    @GetMapping
    public Map<String, Object> findAll(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(name = "status", required = false)
            Task.Status status,
            @RequestParam(name = "priority", required = false)
            Task.Priority priority
    ) {

        // Verificam valorile pentru paginare.
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Pagina sau dimensiunea este invalida."
            );
        }

        // Citim sarcinile din serviciu.
        PageRequest pageRequest = PageRequest.of(
                page,
                size,
                Sort.by("id")
        );

        Page<Task> result = taskService.findAll(
                pageRequest,
                status,
                priority
        );

        // Transformam fiecare sarcina intr-un DTO.
        List<TaskResponse> items = new ArrayList<TaskResponse>();

        for (Task task : result.getContent()) {
            TaskResponse response = TaskResponse.from(task);
            items.add(response);
        }

        // Construim raspunsul API.
        return Map.of(
                "items", items,
                "page", result.getNumber(),
                "size", result.getSize(),
                "total", result.getTotalElements()
        );
    }

    // POST /api/v1/tasks
// Creeaza o sarcina noua.
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TaskResponse create(@RequestBody TaskCreateRequest request) {

        Task task = taskService.create(request);

        TaskResponse response = TaskResponse.from(task);

        return response;
    }

    // GET /api/v1/tasks/{id}
// Returneaza detaliile unei sarcini.
    @GetMapping("/{id}")
    public TaskResponse findById(@PathVariable Long id) {

        Task task = taskService.findById(id);

        TaskResponse response = TaskResponse.from(task);

        return response;
    }

    // PUT /api/v1/tasks/{id}
// Modifica o sarcina existenta.
    @PutMapping("/{id}")
    public TaskResponse update(
            @PathVariable Long id,
            @RequestBody TaskUpdateRequest request
    ) {

        Task task = taskService.update(id, request);

        TaskResponse response = TaskResponse.from(task);

        return response;
    }

    // DELETE /api/v1/tasks/{id}
// Sterge o sarcina daca respecta regulile de integritate.
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {

        taskService.delete(id);
    }

}
