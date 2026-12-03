package br.com.fpo.sgc.common.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.ProblemDetail;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import static org.assertj.core.api.Assertions.assertThat;

class GlobalExceptionHandlerNotFoundTest {

    @Test
    void rotaInexistenteRetorna404EmVezDe500() {
        ProblemDetail pd = new GlobalExceptionHandler().handleNoResourceFoundException(
                new NoResourceFoundException(HttpMethod.GET, "/api/v1/naoexiste", "api/v1/naoexiste"));

        assertThat(pd.getStatus()).isEqualTo(404);
        assertThat(pd.getType().toString()).endsWith("/errors/not-found");
    }
}
