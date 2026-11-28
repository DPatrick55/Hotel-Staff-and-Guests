package hotelstaffandguests.ai;

import hotelstaffandguests.employee.Employee;
import hotelstaffandguests.task.Task;

public record AiTaskSuggestion(
        String title,
        String description,
        Task.TaskType type,
        Employee.Department department,
        Task.Priority priority
) {
}