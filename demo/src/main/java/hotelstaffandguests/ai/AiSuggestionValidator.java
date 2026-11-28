package hotelstaffandguests.ai;

import hotelstaffandguests.employee.Employee;
import hotelstaffandguests.task.Task;

import org.springframework.stereotype.Component;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class AiSuggestionValidator {

    private final JsonMapper objectMapper = JsonMapper.builder()
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
            .build();

    public AiTaskSuggestion validate(String suggestionJson) {

        // 1. Verificam existenta raspunsului.
        if (suggestionJson == null || suggestionJson.isBlank()) {

            throw new IllegalArgumentException(
                    "Sugestia AI este goala."
            );
        }

        JsonNode root;

        // 2. Verificam formatul JSON.
        try {

            root = objectMapper.readTree(suggestionJson);

        } catch (JacksonException exception) {

            throw new IllegalArgumentException(
                    "Sugestia AI nu contine un JSON valid."
            );
        }

        // 3. Verificam structura obiectului.
        if (root == null || !root.isObject() || root.size() != 5) {

            throw new IllegalArgumentException(
                    "Structura sugestiei AI este invalida."
            );
        }

        // 4. Extragem si validam campurile obligatorii.
        String title = requiredText(root, "title");
        String description = requiredText(root, "description");

        if (title.length() > 150) {

            throw new IllegalArgumentException(
                    "Titlul sugestiei depaseste 150 de caractere."
            );
        }

        if (description.length() > 4000) {

            throw new IllegalArgumentException(
                    "Descrierea sugestiei depaseste 4000 de caractere."
            );
        }

        // 5. Verificam valorile enum.
        Task.TaskType type = parseEnum(
                Task.TaskType.class,
                requiredText(root, "type")
        );

        Employee.Department department = parseEnum(
                Employee.Department.class,
                requiredText(root, "department")
        );

        Task.Priority priority = parseEnum(
                Task.Priority.class,
                requiredText(root, "priority")
        );

        // 6. Determinam departamentul corespunzator.
        Employee.Department expectedDepartment = switch (type) {

            case CLEANING -> Employee.Department.HOUSEKEEPING;

            case MAINTENANCE -> Employee.Department.MAINTENANCE;

            case GUEST_SERVICE -> Employee.Department.GUEST_SERVICES;
        };

        // 7. Verificam compatibilitatea departamentului.
        if (department != expectedDepartment) {

            throw new IllegalArgumentException(
                    "Departamentul nu este compatibil cu tipul sarcinii."
            );
        }

        // 8. Returnam sugestia validata.
        return new AiTaskSuggestion(
                title,
                description,
                type,
                department,
                priority
        );
    }

    private String requiredText(JsonNode root, String field) {

        JsonNode value = root.get(field);

        if (value == null || !value.isTextual()) {

            throw new IllegalArgumentException(
                    "Camp AI lipsa sau invalid: " + field
            );
        }

        String text = value.stringValue().strip();

        if (text.isBlank()) {

            throw new IllegalArgumentException(
                    "Camp AI obligatoriu: " + field
            );
        }

        return text;
    }

    private <E extends Enum<E>> E parseEnum(
            Class<E> enumType,
            String value) {

        try {

            return Enum.valueOf(enumType, value);

        } catch (IllegalArgumentException exception) {

            throw new IllegalArgumentException(
                    "Valoare AI invalida pentru "
                            + enumType.getSimpleName()
            );
        }
    }
}