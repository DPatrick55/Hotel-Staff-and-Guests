
package hotelstaffandguests.exception;

import org.junit.jupiter.api.Test;

import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalExceptionHandler500Test {

    // Controller folosit exclusiv in test.
    @RestController
    public static class TestController {

        @GetMapping("/__test__/error500")
        public void simulateError() {
            throw new IllegalStateException(
                    "INTERNAL_DIAGNOSTIC_MARKER"
            );
        }
    }

    @Test
    void testInternalServerErrorResponse() throws Exception {

        // 1. Pregatim un mediu MVC izolat.
        // Nu pornim aplicatia si nu accesam MySQL.
        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new TestController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        // 2. Simulam o eroare interna.
        mockMvc.perform(get("/__test__/error500"))

                // 3. Verificam codul HTTP.
                .andExpect(status().isInternalServerError())

                // 4. Verificam formatul JSON.
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))

                // 5. Verificam campurile standard.
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error")
                        .value("Internal Server Error"))
                .andExpect(jsonPath("$.message")
                        .value("A aparut o eroare interna a serverului."))
                .andExpect(jsonPath("$.path")
                        .value("/__test__/error500"))
                .andExpect(jsonPath("$.timestamp").exists())

                // 6. Verificam ca detaliile interne
                // nu sunt expuse in raspuns.
                .andExpect(content().string(
                        not(containsString(
                                "INTERNAL_DIAGNOSTIC_MARKER"
                        ))
                ));
    }
}
