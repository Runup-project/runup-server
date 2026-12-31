package com.runup.server.global.exception;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.runup.server.domain.health.HealthController;
import com.runup.server.global.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = HealthController.class)
@Import(GlobalExceptionHandlerTest.TestController.class)
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("성공 응답은 5개 필드를 모두 보낸다")
    void success() throws Exception {
        expectFormat(mockMvc.perform(get("/api/health")), 200, "OK", true)
                .andExpect(jsonPath("$.data").value("OK"))
                .andExpect(jsonPath("$.errors").isEmpty());
    }

    @Test
    @DisplayName("입력값이 틀리면 400과 틀린 필드를 모두 보낸다")
    void invalidBody() throws Exception {
        expectError(mockMvc.perform(post("/test/goals").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nickname\":\"\",\"weeklyGoal\":8}")), 400, "INVALID_INPUT")
                .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("nickname", "weeklyGoal")))
                .andExpect(jsonPath("$.errors[0].reason").isNotEmpty());
    }

    @Test
    @DisplayName("JSON이 깨지면 400을 보낸다")
    void brokenJson() throws Exception {
        expectError(mockMvc.perform(post("/test/goals").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nickname\":")), 400, "INVALID_INPUT")
                .andExpect(jsonPath("$.errors").isEmpty());
    }

    @Test
    @DisplayName("JSON이 아닌 형식으로 보내면 400을 보낸다")
    void unsupportedMediaType() throws Exception {
        expectError(mockMvc.perform(post("/test/goals").contentType(MediaType.TEXT_PLAIN)
                .content("hello")), 400, "INVALID_INPUT");
    }

    @Test
    @DisplayName("필수 파라미터가 없으면 400과 파라미터 이름을 보낸다")
    void missingParameter() throws Exception {
        expectError(mockMvc.perform(get("/test/items")), 400, "INVALID_INPUT")
                .andExpect(jsonPath("$.errors[0].field").value("size"));
    }

    @Test
    @DisplayName("파라미터 범위가 틀리면 400과 파라미터 이름을 보낸다")
    void parameterOutOfRange() throws Exception {
        expectError(mockMvc.perform(get("/test/items").param("size", "101")), 400, "INVALID_INPUT")
                .andExpect(jsonPath("$.errors[0].field").value("size"));
    }

    @Test
    @DisplayName("주소의 값 타입이 틀리면 400과 이름을 보낸다")
    void typeMismatch() throws Exception {
        expectError(mockMvc.perform(get("/test/items/abc")), 400, "INVALID_INPUT")
                .andExpect(jsonPath("$.errors[0].field").value("id"));
    }

    @Test
    @DisplayName("없는 주소는 404를 보낸다")
    void unknownPath() throws Exception {
        expectError(mockMvc.perform(get("/api/unknown")), 404, "NOT_FOUND");
    }

    @Test
    @DisplayName("지원하지 않는 메서드는 405를 보낸다")
    void methodNotAllowed() throws Exception {
        expectError(mockMvc.perform(delete("/api/health")), 405, "METHOD_NOT_ALLOWED")
                .andExpect(header().string("Allow", containsString("GET")));
    }

    @Test
    @DisplayName("BusinessException은 에러 코드에 정한 상태로 보낸다")
    void businessException() throws Exception {
        expectError(mockMvc.perform(get("/test/forbidden")), 403, "FORBIDDEN")
                .andExpect(jsonPath("$.message").value(ErrorCode.FORBIDDEN.getMessage()));
    }

    @Test
    @DisplayName("예상하지 못한 오류는 500을 보내고 내부 정보를 숨긴다")
    void unexpected() throws Exception {
        expectError(mockMvc.perform(get("/test/crash")), 500, "INTERNAL_ERROR")
                .andExpect(content().string(not(containsString("secret"))));
    }

    private ResultActions expectError(ResultActions result, int status, String code) throws Exception {
        return expectFormat(result, status, code, false)
                .andExpect(jsonPath("$.data").value((Object) null));
    }

    private ResultActions expectFormat(ResultActions result, int status, String code, boolean success)
            throws Exception {
        return result
                .andExpect(status().is(status))
                .andExpect(jsonPath("$.keys()",
                        containsInAnyOrder("success", "code", "message", "data", "errors")))
                .andExpect(jsonPath("$.success").value(success))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.errors").isArray());
    }

    record GoalRequest(@NotBlank String nickname, @Min(1) @Max(7) int weeklyGoal) {
    }

    @RestController
    static class TestController {

        @PostMapping("/test/goals")
        ApiResponse<Void> goals(@Valid @RequestBody GoalRequest request) {
            return null;
        }

        @GetMapping("/test/items")
        ApiResponse<Void> items(@RequestParam("size") @Max(100) int size) {
            return null;
        }

        @GetMapping("/test/items/{id}")
        ApiResponse<Void> item(@PathVariable("id") Long id) {
            return null;
        }

        @GetMapping("/test/forbidden")
        ApiResponse<Void> forbidden() {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }

        @GetMapping("/test/crash")
        ApiResponse<Void> crash() {
            throw new IllegalStateException("secret");
        }
    }
}
