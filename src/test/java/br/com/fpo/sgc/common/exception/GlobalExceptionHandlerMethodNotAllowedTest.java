package br.com.fpo.sgc.common.exception;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerMethodNotAllowedTest {

    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new SomenteLeituraController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    // Antes caía no handler genérico e respondia 500.
    @Test
    void metodoHttpErradoRetorna405ComAllowEmVezDe500() throws Exception {
        mockMvc.perform(delete("/somente-leitura"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(header().string("Allow", containsString("GET")))
                .andExpect(content().string(containsString("/errors/method-not-allowed")));
    }

    @RestController
    static class SomenteLeituraController {
        @GetMapping("/somente-leitura")
        String get() {
            return "ok";
        }
    }
}
