package com.hcms.fs.ms.rag.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.hcms.fs.ms.rag.RateLimiter;
import com.hcms.fs.ms.rag.ask.Answer;
import com.hcms.fs.ms.rag.ask.AnswerService;
import com.hcms.fs.ms.rag.config.SecurityConfig;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Uses no database and no AI. Each test starts with unused limits. */
@WebMvcTest(
        controllers = {VisitorController.class, AskController.class},
        properties = {
            "jwt.secret=dGVzdC1vbmx5LXNlY3JldC10aGF0LWlzLWxvbmctZW5vdWdoLTEyMw==",
            "rag.visitors.per-minute=2"
        })
@Import(SecurityConfig.class)
@DirtiesContext(classMode = ClassMode.AFTER_EACH_TEST_METHOD)
class VisitorControllerTests {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private AnswerService answers;

    @MockitoBean
    private RateLimiter limiter;

    @BeforeEach
    void answer() {
        var answer = new Answer(true, "4 to 7 pm.", List.of(new Answer.Place("Visitors", 2)), List.of());
        when(answers.ask(any(), any(), anyBoolean())).thenReturn(new AnswerService.Result(answer, List.of()));
    }

    private ResultActions ask(String path, String body) throws Exception {
        return mvc.perform(post("/api/v1/rag/" + path).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void answersWithoutALoginFromTheDocumentsForEveryone() throws Exception {
        // A visitor cannot ask for more by adding fields.
        ask("visitors/ask", """
                {"question": "When can I visit?", "staff": true, "history": [{"fromPerson": false, "text": "x"}]}
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.text").value("4 to 7 pm."))
                .andExpect(jsonPath("$.data.sources[0].title").value("Visitors"));
        verify(answers).ask("When can I visit?", List.of(), false);
    }

    @Test
    void stopsAtTheLimitForAllVisitors() throws Exception {
        String body = "{\"question\": \"When can I visit?\"}";
        ask("visitors/ask", body).andExpect(status().isOk());
        ask("visitors/ask", body).andExpect(status().isOk());
        ask("visitors/ask", body).andExpect(status().isTooManyRequests());
    }

    @Test
    void refusesEmptyAndLongQuestions() throws Exception {
        ask("visitors/ask", "{\"question\": \" \"}").andExpect(status().isBadRequest());
        ask("visitors/ask", "{\"question\": \"" + "a".repeat(301) + "\"}").andExpect(status().isBadRequest());
        verify(answers, never()).ask(any(), any(), anyBoolean());
    }

    @ParameterizedTest
    @ValueSource(strings = {"ask", "documents", "evals"})
    void everythingElseStillNeedsALogin(String path) throws Exception {
        ask(path, "{\"question\": \"When can I visit?\", \"history\": []}").andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/rag/visitors/ask")).andExpect(status().isUnauthorized());
    }
}
